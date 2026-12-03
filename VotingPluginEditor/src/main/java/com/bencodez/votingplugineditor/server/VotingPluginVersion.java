package com.bencodez.votingplugineditor.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Map;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import com.bencodez.votingplugineditor.api.sftp.SFTPConnection;
import com.bencodez.votingplugineditor.api.sftp.SFTPSettings;

import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.sftp.FileMode;
import net.schmizz.sshj.sftp.OpenMode;
import net.schmizz.sshj.sftp.RemoteFile;
import net.schmizz.sshj.sftp.SFTPClient;

enum VotingPluginVersion {
	RELEASE_72, SNAPSHOT_72, UNSUPPORTED, UNKNOWN;

	private static final String SERVER_DATA = "ServerData.yml";
	private static final int MAX_BYTES = 4 * 1024 * 1024;

	private static final int SFTP_TIMEOUT_MS = 5000;

	static VotingPluginVersion detect(String directory, SFTPSettings settings) {
		try {
			if (settings.isEnabled()) {
				String path = directory.endsWith("/") ? directory + SERVER_DATA : directory + "/" + SERVER_DATA;
				try (SSHClient ssh = SFTPConnection.createSession(settings.getHost(), settings.getPort(),
						settings.getUser(), settings.getPassword(), SFTP_TIMEOUT_MS);
						SFTPClient sftp = ssh.newSFTPClient()) {
					if (sftp.lstat(path).getType() != FileMode.Type.REGULAR) {
						return UNKNOWN;
					}
					try (RemoteFile file = sftp.open(path, EnumSet.of(OpenMode.READ));
							InputStream stream = file.new RemoteFileInputStream()) {
						return read(stream);
					}
				}
			}
			Path path = Path.of(directory, SERVER_DATA);
			if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
				return UNKNOWN;
			}
			try (InputStream stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
				return read(stream);
			}
		} catch (IOException e) {
			return UNKNOWN;
		}
	}

	static VotingPluginVersion read(InputStream stream) throws IOException {
		byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
		if (bytes.length > MAX_BYTES) {
			return UNKNOWN;
		}
		LoaderOptions options = new LoaderOptions();
		options.setAllowDuplicateKeys(false);
		options.setMaxAliasesForCollections(0);
		try {
			Object document = new Yaml(new SafeConstructor(options)).load(new String(bytes, StandardCharsets.UTF_8));
			if (!(document instanceof Map<?, ?>)) {
				return UNKNOWN;
			}
			Object versions = ((Map<?, ?>) document).get("PluginVersions");
			if (!(versions instanceof Map<?, ?>)) {
				return UNKNOWN;
			}
			Object version = ((Map<?, ?>) versions).get("VotingPlugin");
			return version instanceof String ? classify((String) version) : UNKNOWN;
		} catch (YAMLException e) {
			return UNKNOWN;
		}
	}

	private static VotingPluginVersion classify(String version) {
		if (version.matches("7\\.2(?:\\.[0-9]+)?-SNAPSHOT")) {
			return SNAPSHOT_72;
		}
		if (version.matches("7\\.2(?:\\.[0-9]+)?")) {
			return RELEASE_72;
		}
		if (version.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?(?:-SNAPSHOT)?")) {
			return UNSUPPORTED;
		}
		return UNKNOWN;
	}

	enum Selection {
		VERSION_72("VotingPlugin 7.2"),
		OTHER_VERSION("Another VotingPlugin version"),
		LATEST("I don't know — use latest supported (7.2)"),
		CANCEL("Cancel");

		private final String label;

		Selection(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	enum SchemaChoice {
		DETECTED_RELEASE("Detected VotingPlugin 7.2 release", true),
		DETECTED_SNAPSHOT("Detected VotingPlugin 7.2 snapshot", true),
		SELECTED_72("Selected VotingPlugin 7.2", true),
		LATEST_DEFAULT("Version unknown — using latest supported schema (7.2)", true),
		UNSUPPORTED("This Editor supports VotingPlugin 7.2 only.", false),
		CANCELLED("Version selection cancelled", false);

		final String description;
		final boolean canEdit;

		SchemaChoice(String description, boolean canEdit) {
			this.description = description;
			this.canEdit = canEdit;
		}
	}

	SchemaChoice chooseSchema(Selection selection) {
		switch (this) {
		case RELEASE_72:
			return SchemaChoice.DETECTED_RELEASE;
		case SNAPSHOT_72:
			return SchemaChoice.DETECTED_SNAPSHOT;
		case UNSUPPORTED:
			return SchemaChoice.UNSUPPORTED;
		default:
			if (selection == Selection.VERSION_72) {
				return SchemaChoice.SELECTED_72;
			}
			if (selection == Selection.LATEST) {
				return SchemaChoice.LATEST_DEFAULT;
			}
			if (selection == Selection.OTHER_VERSION) {
				return SchemaChoice.UNSUPPORTED;
			}
			return SchemaChoice.CANCELLED;
		}
	}
}
