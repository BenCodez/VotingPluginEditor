package com.bencodez.votingplugineditor.server;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
import net.schmizz.sshj.sftp.OpenMode;
import net.schmizz.sshj.sftp.RemoteFile;
import net.schmizz.sshj.sftp.SFTPClient;

enum VotingPluginVersion {
	RELEASE_72, SNAPSHOT_72, UNSUPPORTED, UNKNOWN;

	private static final String SERVER_DATA = "serverdata.yml";
	private static final int MAX_BYTES = 4 * 1024 * 1024;

	static VotingPluginVersion detect(String directory, SFTPSettings settings) {
		try {
			if (settings.isEnabled()) {
				String path = directory.endsWith("/") ? directory + SERVER_DATA : directory + "/" + SERVER_DATA;
				try (SSHClient ssh = SFTPConnection.createSession(settings.getHost(), settings.getPort(),
						settings.getUser(), settings.getPassword());
						SFTPClient sftp = ssh.newSFTPClient();
						RemoteFile file = sftp.open(path, EnumSet.of(OpenMode.READ));
						InputStream stream = file.new RemoteFileInputStream()) {
					return read(stream);
				}
			}
			try (InputStream stream = Files.newInputStream(Path.of(directory, SERVER_DATA))) {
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

	boolean allowsEditing(boolean confirmed72) {
		return this == RELEASE_72 || this == SNAPSHOT_72 || (this == UNKNOWN && confirmed72);
	}
}
