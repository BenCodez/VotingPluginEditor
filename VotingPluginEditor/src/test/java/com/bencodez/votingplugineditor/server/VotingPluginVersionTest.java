package com.bencodez.votingplugineditor.server;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.bencodez.votingplugineditor.api.sftp.SFTPSettings;
import com.bencodez.votingplugineditor.server.VotingPluginVersion.SchemaChoice;
import com.bencodez.votingplugineditor.server.VotingPluginVersion.Selection;

public class VotingPluginVersionTest {
	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	@Test
	public void readsTheProducedVersionKeyWithoutWritingServerData() throws Exception {
		Path directory = temporary.getRoot().toPath();
		SFTPSettings local = new SFTPSettings(false, "", 0, "", "");
		assertEquals(VotingPluginVersion.UNKNOWN, VotingPluginVersion.detect(directory.toString(), local));

		Path file = directory.resolve("ServerData.yml");
		byte[] original = ("PluginVersions:\n  VotingPlugin: 7.2-SNAPSHOT\n"
				+ "UnknownData:\n  Values: [0, 'yes', true]\n").getBytes(StandardCharsets.UTF_8);
		Files.write(file, original);
		assertEquals(VotingPluginVersion.SNAPSHOT_72, VotingPluginVersion.detect(directory.toString(), local));
		assertArrayEquals(original, Files.readAllBytes(file));
		Files.writeString(file, "PluginVersions: {VotingPlugin: 7.1.1}");
		assertEquals(VotingPluginVersion.UNSUPPORTED, VotingPluginVersion.detect(directory.toString(), local));
	}

	@Test
	public void classifiesTheSameVersionBytesUsedForLocalAndRemoteReads() throws Exception {
		assertEquals(VotingPluginVersion.RELEASE_72, parse("PluginVersions: {VotingPlugin: '7.2'}"));
		assertEquals(VotingPluginVersion.RELEASE_72, parse("PluginVersions: {VotingPlugin: 7.2.1}"));
		assertEquals(VotingPluginVersion.UNSUPPORTED, parse("PluginVersions: {VotingPlugin: 7.1.1}"));
		assertEquals(VotingPluginVersion.UNSUPPORTED, parse("PluginVersions: {VotingPlugin: 7.20.1}"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersion: 7.2-SNAPSHOT"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersions: {AdvancedCore: 7.2-SNAPSHOT}"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersions: {VotingPlugin: 7.2}"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersions: {VotingPlugin: [7.2-SNAPSHOT]}"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersions: {VotingPlugin: ["));
		assertEquals(VotingPluginVersion.UNKNOWN, parse("PluginVersions:\n  VotingPlugin: 7.1.1\n"
				+ "  VotingPlugin: 7.2-SNAPSHOT\n"));
		assertEquals(VotingPluginVersion.UNKNOWN, parse(" ".repeat(4 * 1024 * 1024 + 1)));
	}

	@Test
	public void selectsTheLatestSchemaWhenTheUserDoesNotKnowTheVersion() {
		assertEquals(SchemaChoice.DETECTED_SNAPSHOT, VotingPluginVersion.SNAPSHOT_72.chooseSchema(null));
		assertEquals(SchemaChoice.DETECTED_RELEASE, VotingPluginVersion.RELEASE_72.chooseSchema(null));
		assertEquals(SchemaChoice.UNSUPPORTED, VotingPluginVersion.UNSUPPORTED.chooseSchema(Selection.LATEST));
		assertEquals(SchemaChoice.SELECTED_72, VotingPluginVersion.UNKNOWN.chooseSchema(Selection.VERSION_72));
		assertEquals(SchemaChoice.LATEST_DEFAULT, VotingPluginVersion.UNKNOWN.chooseSchema(Selection.LATEST));
		assertEquals(SchemaChoice.UNSUPPORTED, VotingPluginVersion.UNKNOWN.chooseSchema(Selection.OTHER_VERSION));
		assertEquals(SchemaChoice.CANCELLED, VotingPluginVersion.UNKNOWN.chooseSchema(Selection.CANCEL));
		assertEquals(SchemaChoice.CANCELLED, VotingPluginVersion.UNKNOWN.chooseSchema(null));
		assertTrue(SchemaChoice.LATEST_DEFAULT.canEdit);
		assertFalse(SchemaChoice.UNSUPPORTED.canEdit);
		assertFalse(SchemaChoice.CANCELLED.canEdit);
	}

	private static VotingPluginVersion parse(String contents) throws Exception {
		return VotingPluginVersion.read(new ByteArrayInputStream(contents.getBytes(StandardCharsets.UTF_8)));
	}
}
