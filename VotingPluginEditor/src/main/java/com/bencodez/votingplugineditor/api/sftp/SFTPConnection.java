
package com.bencodez.votingplugineditor.api.sftp;

import java.io.IOException;

import net.schmizz.sshj.SSHClient;
import net.schmizz.sshj.transport.verification.PromiscuousVerifier;

public class SFTPConnection {

    public static SSHClient createSession(String host, int port, String user, String password) throws IOException {
        return createSession(host, port, user, password, 0);
    }

    public static SSHClient createSession(String host, int port, String user, String password, int timeout)
            throws IOException {
        SSHClient sshClient = new SSHClient();
        sshClient.addHostKeyVerifier(new PromiscuousVerifier());
        if (timeout > 0) {
            sshClient.setConnectTimeout(timeout);
            sshClient.setTimeout(timeout);
        }
        try {
            sshClient.connect(host, port);
            sshClient.authPassword(user, password);
            return sshClient;
        } catch (IOException | RuntimeException failure) {
            try {
                sshClient.close();
            } catch (IOException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }
}
