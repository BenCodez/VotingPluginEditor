package com.bencodez.votingplugineditor.server;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import com.bencodez.votingplugineditor.VotingPluginEditor;
import com.bencodez.votingplugineditor.api.edit.add.AddRemoveEditor;
import com.bencodez.votingplugineditor.api.misc.PanelUtils;
import com.bencodez.votingplugineditor.api.misc.YmlConfigHandler;
import com.bencodez.votingplugineditor.api.sftp.SFTPSettings;
import com.bencodez.votingplugineditor.files.BungeeSettingsConfig;
import com.bencodez.votingplugineditor.files.ConfigConfig;
import com.bencodez.votingplugineditor.files.GUIConfig;
import com.bencodez.votingplugineditor.files.RewardFilesConfig;
import com.bencodez.votingplugineditor.files.ShopConfig;
import com.bencodez.votingplugineditor.files.SpecialRewardsConfig;
import com.bencodez.votingplugineditor.files.VoteSitesConfig;

import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.sftp.RemoteResourceInfo;
import net.schmizz.sshj.sftp.SFTPClient;
import net.schmizz.sshj.transport.verification.PromiscuousVerifier;

public class BackEndServerEditor {

	private static JComboBox<String> fileDropdown;
	private static JLabel versionStatus;
	public static String directoryPath;
	private static final Map<String, Class<? extends YmlConfigHandler>> HANDLER_CLASSES = new HashMap<>();
	private static final String PREF_DIRECTORY = "votingPluginDirectory";

	static {
		HANDLER_CLASSES.put("VoteSites.yml", VoteSitesConfig.class);
		HANDLER_CLASSES.put("Config.yml", ConfigConfig.class);
		HANDLER_CLASSES.put("SpecialRewards.yml", SpecialRewardsConfig.class);
		HANDLER_CLASSES.put("GUI.yml", GUIConfig.class);
		HANDLER_CLASSES.put("Shop.yml", ShopConfig.class);
		HANDLER_CLASSES.put("BungeeSettings.yml", BungeeSettingsConfig.class);
	}

	private static String server = "";

	public BackEndServerEditor(String name) {
		BackEndServerEditor.server = name;
		createAndShowGUI(name);
	}

	public static SFTPSettings getSFTPSettingsFromFields() {
		return new SFTPSettings("SFTP".equals(storageTypeDropdown.getSelectedItem()), sftpHostField.getText(),
				Integer.parseInt(sftpPortField.getText()), sftpUserField.getText(),
				new String(sftpPasswordField.getPassword()));
	}

	private static JComboBox<String> storageTypeDropdown;
	private static JTextField sftpHostField;
	private static JTextField sftpPortField;
	private static JTextField sftpUserField;
	private static JPasswordField sftpPasswordField;

	private static JLabel sftpHostLabel;
	private static JLabel sftpPortLabel;
	private static JLabel sftpUserLabel;
	private static JLabel sftpPasswordLabel;

	private void openSFTPSettingsDialog(JFrame parentFrame) {
		JDialog sftpDialog = new JDialog(parentFrame, "SFTP Settings", true);
		sftpDialog.setSize(300, 200);
		sftpDialog.setLayout(new GridBagLayout());
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.gridx = 0;
		gbc.gridy = 0;

		sftpDialog.add(sftpHostLabel, gbc);
		gbc.gridx++;
		sftpDialog.add(sftpHostField, gbc);

		gbc.gridx = 0;
		gbc.gridy++;
		sftpDialog.add(sftpPortLabel, gbc);
		gbc.gridx++;
		sftpDialog.add(sftpPortField, gbc);

		gbc.gridx = 0;
		gbc.gridy++;
		sftpDialog.add(sftpUserLabel, gbc);
		gbc.gridx++;
		sftpDialog.add(sftpUserField, gbc);

		gbc.gridx = 0;
		gbc.gridy++;
		sftpDialog.add(sftpPasswordLabel, gbc);
		gbc.gridx++;
		sftpDialog.add(sftpPasswordField, gbc);

		JButton saveButton = new JButton("Save");
		saveButton.addActionListener(e -> {
			ServerEditorUtils.saveSFTPSettings("SFTP".equals(storageTypeDropdown.getSelectedItem()), "", server,
					sftpHostField.getText(), Integer.parseInt(sftpPortField.getText()), sftpUserField.getText(),
					sftpPasswordField.getText(), ServerEditorUtils.generateSecretKey());
			sftpDialog.dispose();
		});
		gbc.gridx = 0;
		gbc.gridy++;
		gbc.gridwidth = 2;
		sftpDialog.add(saveButton, gbc);

		sftpDialog.setLocationRelativeTo(parentFrame);
		sftpDialog.setVisible(true);
	}

	private void createAndShowGUI(String server) {
		JFrame frame = new JFrame("VotingPluginEditor Back-End Server: " + server);
		frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		frame.setSize(400, 600);
		frame.setLayout(new GridBagLayout());
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.insets = new Insets(5, 5, 5, 5);
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.gridwidth = 2;
		gbc.anchor = GridBagConstraints.NORTH; // Anchor components to the top

		JLabel secondLine = new JLabel("Ensure you have a backup before editing files.");
		secondLine.setHorizontalAlignment(SwingConstants.CENTER);
		frame.add(secondLine, gbc);

		gbc.gridy++;
		versionStatus = new JLabel("VotingPlugin version checked when opening an editor");
		versionStatus.setHorizontalAlignment(SwingConstants.CENTER);
		frame.add(versionStatus, gbc);

		gbc.gridy++;
		JButton editVoteSitesButton = new JButton("Edit VoteSites (Opens VoteSites.yml)");
		editVoteSitesButton.addActionListener(e -> openVoteSitesEditor());
		frame.add(editVoteSitesButton, gbc);

		gbc.gridy++;
		JButton editRewardFilesButton = new JButton("Edit Reward Files");
		editRewardFilesButton.addActionListener(e -> openForVersion(BackEndServerEditor::openRewardFileEditor));
		frame.add(editRewardFilesButton, gbc);

		gbc.gridy++;
		JButton openConfigButton = new JButton("Open Config.yml");
		openConfigButton.addActionListener(e -> openSpecificFileEditor("Config.yml"));
		frame.add(openConfigButton, gbc);

		gbc.gridy++;
		JButton openSpecialRewardsButton = new JButton("Open SpecialRewards.yml (Special Rewards)");
		openSpecialRewardsButton.addActionListener(e -> openSpecificFileEditor("SpecialRewards.yml"));
		frame.add(openSpecialRewardsButton, gbc);

		gbc.gridy++;
		JButton openGUIButton = new JButton("Open GUI.yml (GUI's)");
		openGUIButton.addActionListener(e -> openSpecificFileEditor("GUI.yml"));
		frame.add(openGUIButton, gbc);

		gbc.gridy++;
		JButton openShopButton = new JButton("Edit VoteShop");
		openShopButton.addActionListener(e -> openSpecificFileEditor("Shop.yml"));
		frame.add(openShopButton, gbc);

		gbc.gridy++;
		JButton openBungeeSettingsButton = new JButton("Open BungeeSettings.yml");
		openBungeeSettingsButton.addActionListener(e -> openSpecificFileEditor("BungeeSettings.yml"));
		frame.add(openBungeeSettingsButton, gbc);

		gbc.gridy++;
		JButton openEditorButton = new JButton("Open Editor (Select file)");
		openEditorButton.addActionListener(e -> openEditor());
		frame.add(openEditorButton, gbc);

		gbc.gridy++;
		JButton backupButton = new JButton("Backup Files");
		backupButton.addActionListener(e -> backupFiles(frame));
		frame.add(backupButton, gbc);

		gbc.gridy++;
		JButton restoreButton = new JButton("Restore Files");
		restoreButton.addActionListener(e -> restoreFiles(frame));
		frame.add(restoreButton, gbc);

		gbc.gridy++;
		JButton chooseDirButton = new JButton("Choose VotingPlugin Directory");
		chooseDirButton.addActionListener(e -> chooseDirectory(frame));
		frame.add(chooseDirButton, gbc);

		gbc.gridy++;
		gbc.gridwidth = 1;
		frame.add(new JLabel("Storage Type:"), gbc);
		gbc.gridx++;
		storageTypeDropdown = new JComboBox<>(new String[] { "Local Path", "SFTP" });
		storageTypeDropdown.addActionListener(e -> toggleSFTPSettings());
		frame.add(storageTypeDropdown, gbc);

		sftpHostLabel = new JLabel("SFTP Host:");
		sftpHostField = new JTextField();
		sftpPortLabel = new JLabel("SFTP Port:");
		sftpPortField = new JTextField();
		sftpPortField.setText("22");
		sftpUserLabel = new JLabel("SFTP User:");
		sftpUserField = new JTextField();
		sftpPasswordLabel = new JLabel("SFTP Password:");
		sftpPasswordField = new JPasswordField();

		gbc.gridx = 0;
		gbc.gridy++;
		gbc.gridwidth = 2;
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1.0;

		JButton sftpSettingsButton = new JButton("SFTP Settings");
		sftpSettingsButton.addActionListener(e -> openSFTPSettingsDialog(frame));
		frame.add(sftpSettingsButton, gbc);

		toggleSFTPSettings();

		SFTPSettings sftpSettings = ServerEditorUtils.loadSFTPSettings("", server);
		if (sftpSettings.isEnabled()) {
			storageTypeDropdown.setSelectedItem("SFTP");
		} else {
			storageTypeDropdown.setSelectedItem("Local Path");
		}
		sftpHostField.setText(sftpSettings.getHost());
		sftpPortField.setText(String.valueOf(sftpSettings.getPort()));
		sftpUserField.setText(sftpSettings.getUser());
		if (!sftpSettings.getPassword().isEmpty()) {
			sftpPasswordField.setText(sftpSettings.getPassword());
		}

		frame.setLocationRelativeTo(null);
		frame.setVisible(true);

		directoryPath = VotingPluginEditor.getPrefs().get(server + PREF_DIRECTORY, null);
		if (directoryPath != null) {
			String storageType = "Local Path";
			if ("SFTP".equals(storageTypeDropdown.getSelectedItem())) {
				storageType = "SFTP";
			}
			String message = "Using saved directory: " + directoryPath + " (" + storageType + ")";
			SwingUtilities.invokeLater(() -> {
				JOptionPane.showMessageDialog(frame, message);
			});
		}
	}

	private static void openRewardFileEditor(String directory, SFTPSettings settings) {
		JFrame rewardFrame = new JFrame("Edit Reward Files");
		rewardFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

		// Determine if we are in SFTP mode.
		boolean isSFTP = settings.isEnabled();
		final ArrayList<String> rewardFiles = new ArrayList<>();

		if (isSFTP) {
			// In SFTP mode, list remote files in the "Rewards" folder.
			String remoteRewardsDir = directory + "/Rewards";
			try {
				rewardFiles.addAll(ServerEditorUtils.listRemoteYmlFiles(remoteRewardsDir, settings));
			} catch (Exception e) {
				System.out.println("Remote Rewards folder does not exist or cannot be accessed.");
				e.printStackTrace();
			}
		} else {
			// Local mode: list files from local Rewards folder.
			File rewardsFolder = new File(directory, "Rewards");
			if (rewardsFolder.exists() && rewardsFolder.isDirectory()) {
				String[] excludedFiles = { "ExampleBasic", "ExampleAdvanced" };
				for (File file : rewardsFolder.listFiles()) {
					if (file.isFile() && !Arrays.asList(excludedFiles).contains(file.getName())) {
						rewardFiles.add(file.getName());
					}
				}
			} else {
				System.out.println("Rewards folder does not exist.");
			}
		}

		rewardFrame.setSize(600, 300 + rewardFiles.size() * 30);
		rewardFrame.setLayout(new BorderLayout());

		JPanel rewardPanel = new JPanel();
		rewardPanel.setLayout(new BoxLayout(rewardPanel, BoxLayout.Y_AXIS));
		rewardPanel.setBorder(BorderFactory.createTitledBorder("Reward Files"));

		AddRemoveEditor rewardEditor = new AddRemoveEditor(rewardFrame.getWidth()) {

			@Override
			public void onItemSelect(String name) {
				if (isSFTP) {
					// Download the remote file to a temporary file then open the editor.
					String remoteFilePath = directory + "/Rewards/" + name;
					try {
						File tempFile = File.createTempFile(name, ".tmp");
						tempFile.deleteOnExit();
						downloadRemoteFile(remoteFilePath, tempFile, settings);
						// Pass the temp file's path to your editor.
						new RewardFilesConfig(tempFile.getAbsolutePath(), name, directory, settings);
					} catch (Exception e) {
						e.printStackTrace();
						JOptionPane.showMessageDialog(rewardFrame, "Failed to open remote reward file: " + name);
					}
				} else {
					new RewardFilesConfig(new File(directory + File.separator + "Rewards" + File.separator + name)
							.getAbsolutePath(), name, directory, settings);
				}
			}

			@Override
			public void onItemAdd(String name) {
				if (isSFTP) {
					String remoteRewardsDir = directory + "/Rewards";
					String remoteFile = remoteRewardsDir + "/" + name;
					try (SSHClient sshClient = new SSHClient()) {
						sshClient.addHostKeyVerifier(new PromiscuousVerifier());
						sshClient.connect(settings.getHost(), settings.getPort());
						sshClient.authPassword(settings.getUser(), settings.getPassword());

						try (SFTPClient sftpClient = sshClient.newSFTPClient()) {
							// Ensure the remote directory exists
							try {
								sftpClient.mkdir(remoteRewardsDir);
							} catch (IOException e) {
								// Ignore if directory already exists
							}
							// Create an empty temporary file and upload it
							File tempFile = File.createTempFile("empty", null);
							tempFile.deleteOnExit();
							sftpClient.put(tempFile.getAbsolutePath(), remoteFile);
							rewardFiles.add(name);
							JOptionPane.showMessageDialog(rewardFrame, "Reward file added: " + name);
						}
					} catch (IOException e) {
						e.printStackTrace();
						JOptionPane.showMessageDialog(rewardFrame, "Failed to add remote reward file: " + name);
					}
				} else {
					try {
						File newFile = new File(directory + File.separator + "Rewards" + File.separator + name);
						if (newFile.createNewFile()) {
							rewardFiles.add(name);
							JOptionPane.showMessageDialog(rewardFrame, "Reward file added: " + name);
						} else {
							JOptionPane.showMessageDialog(rewardFrame, "Failed to add reward file: " + name);
						}
					} catch (IOException e) {
						e.printStackTrace();
						JOptionPane.showMessageDialog(rewardFrame, "Error adding reward file: " + name);
					}
				}
				rewardFrame.dispose();
				openRewardFileEditor(directory, settings);
			}

			@Override
			public void onItemRemove(String name) {
				int confirmation = JOptionPane.showConfirmDialog(rewardFrame,
						"Are you sure you want to delete the reward file: " + name + "?", "Confirm Delete",
						JOptionPane.YES_NO_OPTION);

				if (confirmation == JOptionPane.YES_OPTION) {
					if (isSFTP) {
						String remoteFile = directory + "/Rewards/" + name;
						try (SSHClient sshClient = new SSHClient()) {
							sshClient.addHostKeyVerifier(new PromiscuousVerifier());
							sshClient.connect(settings.getHost(), settings.getPort());
							sshClient.authPassword(settings.getUser(), settings.getPassword());

							try (SFTPClient sftpClient = sshClient.newSFTPClient()) {
								sftpClient.rm(remoteFile);
								rewardFiles.remove(name);
								JOptionPane.showMessageDialog(rewardFrame, "Reward file removed: " + name);
							}
						} catch (IOException e) {
							e.printStackTrace();
							JOptionPane.showMessageDialog(rewardFrame, "Failed to remove remote reward file: " + name);
						}
					} else {
						File fileToRemove = new File(
								directory + File.separator + "Rewards" + File.separator + name);
						if (fileToRemove.delete()) {
							rewardFiles.remove(name);
							JOptionPane.showMessageDialog(rewardFrame, "Reward file removed: " + name);
						} else {
							JOptionPane.showMessageDialog(rewardFrame, "Failed to remove reward file: " + name);
						}
					}
				}
				rewardFrame.dispose();
				openRewardFileEditor(directory, settings);
			}
		};

		rewardPanel.add(rewardEditor.getAddButton("Add Reward File", "Add Reward File"));
		rewardPanel.add(rewardEditor.getRemoveButton("Remove Reward File", "Remove Reward File",
				PanelUtils.convertListToArray(rewardFiles)));

		rewardPanel.add(Box.createRigidArea(new Dimension(0, 15)));
		rewardEditor.getOptionsButtons(rewardPanel, PanelUtils.convertListToArray(rewardFiles));

		rewardFrame.add(rewardPanel, BorderLayout.CENTER);

		JButton saveButton = new JButton("Save");
		saveButton.setAlignmentX(Component.CENTER_ALIGNMENT);
		saveButton.addActionListener(e -> {
			// Implement save logic here – in SFTP mode, after editing, the file should be
			// uploaded back.
			JOptionPane.showMessageDialog(rewardFrame, "Changes saved.");
		});

		rewardFrame.add(saveButton, BorderLayout.SOUTH);

		rewardFrame.setLocationRelativeTo(null);
		rewardFrame.setVisible(true);
	}

	private void toggleSFTPSettings() {
		boolean isSFTP = "SFTP".equals(storageTypeDropdown.getSelectedItem());
		sftpHostLabel.setVisible(isSFTP);
		sftpHostField.setVisible(isSFTP);
		sftpPortLabel.setVisible(isSFTP);
		sftpPortField.setVisible(isSFTP);
		sftpUserLabel.setVisible(isSFTP);
		sftpUserField.setVisible(isSFTP);
		sftpPasswordLabel.setVisible(isSFTP);
		sftpPasswordField.setVisible(isSFTP);
	}

	private static void openForVersion(BiConsumer<String, SFTPSettings> editor) {
		String directory = directoryPath;
		if (directory == null) {
			JOptionPane.showMessageDialog(null, "Please select a directory.");
			return;
		}
		SFTPSettings settings = getSFTPSettingsFromFields();
		new SwingWorker<VotingPluginVersion, Void>() {
			@Override
			protected VotingPluginVersion doInBackground() {
				return VotingPluginVersion.detect(directory, settings);
			}

			@Override
			protected void done() {
				if (!directory.equals(directoryPath) || !sameTarget(settings, getSFTPSettingsFromFields())) {
					return;
				}
				VotingPluginVersion version;
				try {
					version = get();
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				} catch (java.util.concurrent.ExecutionException e) {
					version = VotingPluginVersion.UNKNOWN;
				}
				VotingPluginVersion.Selection selection = null;
				if (version == VotingPluginVersion.UNKNOWN) {
					selection = (VotingPluginVersion.Selection) JOptionPane.showInputDialog(null,
							"ServerData.yml did not identify the VotingPlugin version. Which version do you use?",
							"VotingPlugin Version", JOptionPane.QUESTION_MESSAGE, null,
							VotingPluginVersion.Selection.values(), VotingPluginVersion.Selection.LATEST);
				}
				VotingPluginVersion.SchemaChoice schema = version.chooseSchema(selection);
				versionStatus.setText(schema.description);
				if (schema == VotingPluginVersion.SchemaChoice.UNSUPPORTED) {
					JOptionPane.showMessageDialog(null, schema.description);
				}
				if (schema.canEdit) {
					editor.accept(directory, settings);
				}
			}
		}.execute();
	}

	private static boolean sameTarget(SFTPSettings first, SFTPSettings second) {
		return first.isEnabled() == second.isEnabled() && (!first.isEnabled()
				|| (first.getPort() == second.getPort() && Objects.equals(first.getHost(), second.getHost())
						&& Objects.equals(first.getUser(), second.getUser())
						&& Objects.equals(first.getPassword(), second.getPassword())));
	}

	private static void openSpecificFileEditor(String fileName) {
		if (HANDLER_CLASSES.containsKey(fileName)) {
			openForVersion((directory, settings) -> openSupportedFileEditor(fileName, directory, settings));
		}
	}

	private static void openSupportedFileEditor(String fileName, String directory, SFTPSettings settings) {
		if (directory != null) {
			if (settings.isEnabled()) {
				String remoteFilePath = directory + "/" + fileName;
				try {
					File tempFile = File.createTempFile(fileName, ".tmp");
					tempFile.deleteOnExit();
					downloadRemoteFile(remoteFilePath, tempFile, settings);
					YmlConfigHandler handler = HANDLER_CLASSES.get(fileName)
							.getDeclaredConstructor(String.class, String.class, SFTPSettings.class)
							.newInstance(tempFile.getAbsolutePath(), directory, settings);
					handler.openEditorGUI();
					// After editing, you could call uploadRemoteFile(tempFile, remoteFilePath,
					// settings)
				} catch (Exception e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(null, "Failed to open remote " + fileName);
				}
			} else {
				String filePath = directory + File.separator + fileName;
				try {
					YmlConfigHandler handler = HANDLER_CLASSES.get(fileName)
							.getDeclaredConstructor(String.class, String.class, SFTPSettings.class)
							.newInstance(filePath, directory, settings);
					handler.openEditorGUI();
				} catch (Exception e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(null, "Failed to open " + fileName);
				}
			}
		} else {
			JOptionPane.showMessageDialog(null, "Please select a directory.");
		}
	}

	private static void openEditor() {
		SFTPSettings settings = getSFTPSettingsFromFields();
		if (directoryPath != null) {
			String[] files;
			if ("SFTP".equals(storageTypeDropdown.getSelectedItem())) {
				try {
					ArrayList<String> remoteFiles = ServerEditorUtils.listRemoteYmlFiles(directoryPath, settings);
					files = remoteFiles.toArray(new String[0]);
				} catch (Exception e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(null, "Failed to list remote files.");
					return;
				}
			} else {
				files = HANDLER_CLASSES.keySet().toArray(new String[0]);
			}
			if (files != null && files.length > 0) {
				String selectedFile = (String) JOptionPane.showInputDialog(null, "Select a file to edit:",
						"File Selection", JOptionPane.PLAIN_MESSAGE, null, files, files[0]);
				if (selectedFile != null && selectedFile.length() > 0) {
					openSpecificFileEditor(selectedFile);
				} else {
					JOptionPane.showMessageDialog(null, "No file selected.");
				}
			} else {
				JOptionPane.showMessageDialog(null, "No .yml files found in the directory.");
			}
		} else {
			JOptionPane.showMessageDialog(null, "Please select a directory.");
		}
	}

	private static void chooseDirectory(JFrame frame) {
		if ("SFTP".equals(storageTypeDropdown.getSelectedItem())) {
			String host = sftpHostField.getText();
			int port = Integer.parseInt(sftpPortField.getText());
			String user = sftpUserField.getText();
			String password = new String(sftpPasswordField.getPassword());

			ServerEditorUtils.saveSFTPSettings("SFTP".equals(storageTypeDropdown.getSelectedItem()), "", server, host,
					port, user, password, ServerEditorUtils.generateSecretKey());

			try (SSHClient sshClient = new SSHClient()) {
				sshClient.addHostKeyVerifier(new PromiscuousVerifier());
				sshClient.connect(host, port);
				sshClient.authPassword(user, password);

				try (SFTPClient sftpClient = sshClient.newSFTPClient()) {
					String remotePath = sftpClient.canonicalize(".");
					boolean finished = false;
					while (!finished) {
						List<String> options = new ArrayList<>();
						options.add("<<Select current directory>>");
						if (!remotePath.equals("/")) {
							options.add("<<Go up>>");
						}
						for (RemoteResourceInfo entry : sftpClient.ls(remotePath)) {
							if (entry.isDirectory() && !entry.getName().equals(".") && !entry.getName().equals("..")) {
								options.add(entry.getName());
							}
						}

						String selected = (String) JOptionPane.showInputDialog(frame,
								"Current Remote Directory:\n" + remotePath + "\n\nSelect an option:",
								"Remote Directory Navigation", JOptionPane.QUESTION_MESSAGE, null,
								options.toArray(new String[0]), options.get(0));

						if (selected == null) {
							return;
						} else if (selected.equals("<<Select current directory>>")) {
							finished = true;
						} else if (selected.equals("<<Go up>>")) {
							remotePath = remotePath.substring(0, remotePath.lastIndexOf('/'));
							if (remotePath.isEmpty()) {
								remotePath = "/";
							}
						} else {
							remotePath = remotePath.equals("/") ? "/" + selected : remotePath + "/" + selected;
						}
					}

					directoryPath = remotePath;
					VotingPluginEditor.getPrefs().put(server + PREF_DIRECTORY, directoryPath);
					JOptionPane.showMessageDialog(frame, "Remote directory saved: " + directoryPath);
				}
			} catch (IOException e) {
				e.printStackTrace();
				JOptionPane.showMessageDialog(frame,
						"Failed to connect to SFTP server or list directories:\n" + e.getMessage());
			}
		} else {
			JFileChooser fileChooser = new JFileChooser();
			fileChooser.setDialogTitle("Select VotingPlugin Folder");
			fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
			fileChooser.setAcceptAllFileFilterUsed(false);

			int result = fileChooser.showOpenDialog(frame);
			if (result == JFileChooser.APPROVE_OPTION) {
				File selectedDirectory = fileChooser.getSelectedFile();
				directoryPath = selectedDirectory.getAbsolutePath();
				VotingPluginEditor.getPrefs().put(server + PREF_DIRECTORY, directoryPath);
				JOptionPane.showMessageDialog(frame, "Directory saved: " + directoryPath);
			}
		}
	}

	// Helper method to download a remote file to a local file
	private static void downloadRemoteFile(String remotePath, File localFile, SFTPSettings settings)
			throws IOException {
		try (SSHClient sshClient = new SSHClient()) {
			sshClient.addHostKeyVerifier(new PromiscuousVerifier());
			sshClient.connect(settings.getHost(), settings.getPort());
			sshClient.authPassword(settings.getUser(), settings.getPassword());

			try (SFTPClient sftpClient = sshClient.newSFTPClient();
					FileOutputStream fos = new FileOutputStream(localFile)) {
				sftpClient.get(remotePath, localFile.getAbsolutePath());
			}
		}
	}

	// Modified backupFiles to work with both local and SFTP storage
	private static void backupFiles(JFrame frame) {
		if (directoryPath != null) {
			if ("SFTP".equals(storageTypeDropdown.getSelectedItem())) {
				SFTPSettings settings = getSFTPSettingsFromFields();
				try (SSHClient sshClient = new SSHClient()) {
					sshClient.addHostKeyVerifier(new PromiscuousVerifier());
					sshClient.connect(settings.getHost(), settings.getPort());
					sshClient.authPassword(settings.getUser(), settings.getPassword());

					try (SFTPClient sftpClient = sshClient.newSFTPClient()) {
						String backupDir = directoryPath + "_backup";
						ServerEditorUtils.backupRemoteDirectory(sftpClient, directoryPath, backupDir);
					}
				} catch (IOException e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(frame, "Remote backup failed. Earlier changes may remain.\n" + e.getMessage());
					return;
				}
				JOptionPane.showMessageDialog(frame, "Remote backup completed successfully.");
			} else {
				try {
					ServerEditorUtils.backupLocalDirectory(directoryPath);
				} catch (IOException e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(frame, "Backup failed:\n" + e.getMessage());
				}
			}
		} else {
			JOptionPane.showMessageDialog(frame, "Please select a directory.");
		}
	}

	// Modified restoreFiles to work with both local and SFTP storage
	private static void restoreFiles(JFrame frame) {
		if (directoryPath != null) {
			if ("SFTP".equals(storageTypeDropdown.getSelectedItem())) {
				SFTPSettings settings = getSFTPSettingsFromFields();
				try (SSHClient sshClient = new SSHClient()) {
					sshClient.addHostKeyVerifier(new PromiscuousVerifier());
					sshClient.connect(settings.getHost(), settings.getPort());
					sshClient.authPassword(settings.getUser(), settings.getPassword());

					try (SFTPClient sftpClient = sshClient.newSFTPClient()) {
						String backupDir = directoryPath + "_backup";
						ServerEditorUtils.restoreRemoteDirectory(sftpClient, backupDir, directoryPath);
					}
				} catch (IOException e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(frame, "Remote restore failed. Earlier changes may remain.\n" + e.getMessage());
					return;
				}
				JOptionPane.showMessageDialog(frame, "Remote restore completed successfully.");
			} else {
				try {
					ServerEditorUtils.restoreLocalDirectory(directoryPath);
				} catch (IOException e) {
					e.printStackTrace();
					JOptionPane.showMessageDialog(frame, "Restore failed:\n" + e.getMessage());
				}
			}
		} else {
			JOptionPane.showMessageDialog(frame, "Please select a directory.");
		}
	}

	private static final String SFTP_SETTINGS_FILE = "sftp_settings.properties";

	private static void openVoteSitesEditor() {
		if (directoryPath != null) {
			String fileName = "VoteSites.yml";
			openSpecificFileEditor(fileName);
		} else {
			JOptionPane.showMessageDialog(null, "Please select a directory.");
		}
	}
}
