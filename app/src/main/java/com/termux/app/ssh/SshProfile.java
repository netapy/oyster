package com.termux.app.ssh;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Server metadata. Authentication belongs to a reusable identity. */
public final class SshProfile {

    private final String id;
    private final String name;
    private final String host;
    private final String user;
    private final int port;
    private final String identityId;
    // Kept only to migrate profiles created before reusable identities existed.
    private final String keyPath;

    public SshProfile(@Nullable String id, @Nullable String name, @NonNull String host,
                      @NonNull String user, int port, @Nullable String keyPath) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.user = user;
        this.port = port;
        this.identityId = null;
        this.keyPath = keyPath;
    }

    public SshProfile(@Nullable String id, @Nullable String name, @NonNull String host,
                      int port, @NonNull String identityId) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.user = null;
        this.port = port;
        this.identityId = identityId;
        this.keyPath = null;
    }

    @Nullable
    public String getId() {
        return id;
    }

    @Nullable
    public String getName() {
        return name;
    }

    @NonNull
    public String getHost() {
        return host;
    }

    @Nullable
    public String getUser() {
        return user;
    }

    public int getPort() {
        return port;
    }

    @Nullable
    public String getKeyPath() {
        return keyPath;
    }

    @Nullable
    public String getIdentityId() {
        return identityId;
    }

    @NonNull
    public String getDisplayName() {
        return name == null || name.trim().isEmpty() ? host : name;
    }
}
