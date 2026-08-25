package com.termux.app.ssh;

import java.io.File;
import org.junit.Assert;
import org.junit.Test;

public class SshProfileStoreTest {

    @Test
    public void buildsCommandWithoutShellInterpolation() {
        SshProfile profile = new SshProfile(null, "Server", "example.com", "oyster", 2222, null);

        SshProfileStore.SshCommand command = SshProfileStore.buildCommand(profile, new File("."));

        Assert.assertTrue(command.getExecutable().endsWith("/bin/ssh"));
        Assert.assertArrayEquals(new String[]{"-p", "2222", "-o",
            "PreferredAuthentications=password,keyboard-interactive", "-o", "PubkeyAuthentication=no",
            "oyster@example.com"}, command.getArguments());
    }

    @Test
    public void buildsCredentialFreeTailscaleCommand() {
        SshProfile profile = new SshProfile(null, "Server", "server.tailnet.ts.net", 22, "identity");
        SshProfileStore.SshIdentity identity = new SshProfileStore.SshIdentity(
            "identity", "Tailscale", "oyster", SshProfileStore.AUTH_TAILSCALE, null);

        SshProfileStore.SshCommand command = SshProfileStore.buildCommand(profile, identity, new File("."));

        Assert.assertArrayEquals(new String[]{"-p", "22", "-o", "StrictHostKeyChecking=accept-new",
            "-o", "PubkeyAuthentication=no", "-o", "PasswordAuthentication=no", "-o",
            "KbdInteractiveAuthentication=no", "oyster@server.tailnet.ts.net"}, command.getArguments());
    }

    @Test
    public void leavesAuthenticationToOpenSshConfig() {
        SshProfile profile = new SshProfile(null, "Server", "example.com", 22, "identity");
        SshProfileStore.SshIdentity identity = new SshProfileStore.SshIdentity(
            "identity", "Config", "oyster", SshProfileStore.AUTH_OPENSSH, null);

        SshProfileStore.SshCommand command = SshProfileStore.buildCommand(profile, identity, new File("."));

        Assert.assertArrayEquals(new String[]{"-p", "22", "oyster@example.com"}, command.getArguments());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonStandardTailscalePort() {
        SshProfile profile = new SshProfile(null, "Server", "example.com", 2222, "identity");
        SshProfileStore.SshIdentity identity = new SshProfileStore.SshIdentity(
            "identity", "Tailscale", "oyster", SshProfileStore.AUTH_TAILSCALE, null);

        SshProfileStore.buildCommand(profile, identity, new File("."));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsOptionLikeHost() {
        SshProfileStore.buildCommand(new SshProfile(null, null, "-oProxyCommand=bad", "user", 22, null), new File("."));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsControlCharactersInName() {
        SshProfileStore.buildCommand(new SshProfile(null, "Server\nspoofed", "example.com", "user", 22, null), new File("."));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidPort() {
        SshProfileStore.buildCommand(new SshProfile(null, null, "example.com", "user", 65536, null), new File("."));
    }
}
