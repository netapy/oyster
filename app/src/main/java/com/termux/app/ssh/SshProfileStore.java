package com.termux.app.ssh;

import android.content.Context;
import android.content.SharedPreferences;
import android.system.Os;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.shared.termux.TermuxConstants;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Stores SSH servers and reusable identities without persisting passwords or key passphrases. */
public final class SshProfileStore {

    private static final String PREFS_NAME = "oyster_ssh_profiles";
    private static final String KEY_PROFILES = "profiles";
    private static final String KEY_IDENTITIES = "identities";
    public static final String AUTH_PRIVATE_KEY = "private_key";
    public static final String AUTH_PASSWORD = "password";
    public static final String AUTH_TAILSCALE = "tailscale";
    public static final String AUTH_OPENSSH = "openssh";
    private static final int MAX_KEY_BYTES = 1024 * 1024;

    private final SharedPreferences preferences;
    private final File keyDirectory;

    public SshProfileStore(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        keyDirectory = new File(appContext.getNoBackupFilesDir(), "ssh-keys");
        migrateLegacyProfiles();
    }

    @NonNull
    public synchronized List<SshProfile> listProfiles() {
        List<SshProfile> profiles = readProfiles();
        return Collections.unmodifiableList(profiles);
    }

    @Nullable
    public synchronized SshProfile getProfile(@NonNull String id) {
        for (SshProfile profile : readProfiles()) {
            if (id.equals(profile.getId())) return profile;
        }
        return null;
    }

    @NonNull
    public synchronized SshProfile saveProfile(@NonNull SshProfile profile) {
        SshProfile valid = validateServer(profile);
        if (getIdentity(valid.getIdentityId()) == null)
            throw new IllegalArgumentException("select an identity");
        List<SshProfile> profiles = readProfiles();
        boolean replaced = false;
        for (int i = 0; i < profiles.size(); i++) {
            if (valid.getId().equals(profiles.get(i).getId())) {
                profiles.set(i, valid);
                replaced = true;
                break;
            }
        }
        if (!replaced) profiles.add(valid);
        writeProfiles(profiles);
        return valid;
    }

    public synchronized void deleteProfile(@NonNull String id) {
        List<SshProfile> profiles = readProfiles();
        for (int i = profiles.size() - 1; i >= 0; i--) {
            if (id.equals(profiles.get(i).getId())) profiles.remove(i);
        }
        writeProfiles(profiles);
    }

    @NonNull
    public synchronized List<SshIdentity> listIdentities() {
        return Collections.unmodifiableList(readIdentities());
    }

    @Nullable
    public synchronized SshIdentity getIdentity(@NonNull String id) {
        for (SshIdentity identity : readIdentities()) {
            if (id.equals(identity.getId())) return identity;
        }
        return null;
    }

    @NonNull
    public synchronized SshIdentity saveIdentity(@NonNull SshIdentity identity) {
        SshIdentity valid = validateIdentity(identity, keyDirectory);
        List<SshIdentity> identities = readIdentities();
        boolean replaced = false;
        for (int i = 0; i < identities.size(); i++) {
            if (valid.getId().equals(identities.get(i).getId())) {
                identities.set(i, valid);
                replaced = true;
                break;
            }
        }
        if (!replaced) identities.add(valid);
        writeIdentities(identities);
        return valid;
    }

    public synchronized void deleteIdentity(@NonNull String id) {
        for (SshProfile profile : readProfiles()) {
            if (id.equals(profile.getIdentityId()))
                throw new IllegalStateException("This identity is used by " + profile.getDisplayName());
        }
        List<SshIdentity> identities = readIdentities();
        for (int i = identities.size() - 1; i >= 0; i--) {
            SshIdentity identity = identities.get(i);
            if (!id.equals(identity.getId())) continue;
            if (identity.getKeyPath() != null && !deleteImportedKey(identity.getKeyPath()))
                throw new IllegalStateException("The imported private key could not be removed");
            identities.remove(i);
        }
        writeIdentities(identities);
    }

    /** Copies a key into private, non-backed-up app storage and returns its absolute path. */
    @NonNull
    public synchronized String importPrivateKey(@NonNull InputStream input) throws IOException {
        ensureKeyDirectory();
        File temporary = File.createTempFile("import-", ".tmp", keyDirectory);
        File destination = new File(keyDirectory, "key-" + UUID.randomUUID());
        int total = 0;
        StringBuilder header = new StringBuilder(256);
        byte[] buffer = new byte[8192];
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > MAX_KEY_BYTES) throw new IOException("SSH private key is too large");
                if (header.length() < 256)
                    header.append(new String(buffer, 0, Math.min(read, 256 - header.length()),
                        java.nio.charset.StandardCharsets.US_ASCII));
                output.write(buffer, 0, read);
            }
            output.getFD().sync();
        } catch (IOException e) {
            temporary.delete();
            throw e;
        }
        if (total == 0) {
            temporary.delete();
            throw new IOException("SSH private key is empty");
        }
        if (!header.toString().contains("-----BEGIN ") || !header.toString().contains("PRIVATE KEY-----")) {
            temporary.delete();
            throw new IOException("Selected file is not an SSH private key");
        }
        try {
            Os.chmod(temporary.getAbsolutePath(), 0600);
        } catch (Exception e) {
            temporary.delete();
            throw new IOException("Failed to protect SSH private key", e);
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete();
            throw new IOException("Failed to store SSH private key");
        }
        return destination.getAbsolutePath();
    }

    public synchronized boolean deleteImportedKey(@NonNull String keyPath) {
        try {
            File key = new File(keyPath).getCanonicalFile();
            return isInsideKeyDirectory(key) && key.isFile() && key.delete();
        } catch (IOException e) {
            return false;
        }
    }

    /** Returns an executable and argv separately, so no shell escaping or secret interpolation is needed. */
    @NonNull
    public SshCommand buildCommand(@NonNull SshProfile profile) {
        SshProfile valid = validateServer(profile);
        SshIdentity identity = getIdentity(valid.getIdentityId());
        if (identity == null) throw new IllegalArgumentException("identity not found");
        return buildCommand(valid, identity, keyDirectory);
    }

    @NonNull
    static SshCommand buildCommand(@NonNull SshProfile profile, @NonNull File keyDirectory) {
        SshProfile valid = validateLegacy(profile, keyDirectory);
        SshIdentity identity = validateIdentity(new SshIdentity(null, null, valid.getUser(),
            valid.getKeyPath() == null ? AUTH_PASSWORD : AUTH_PRIVATE_KEY, valid.getKeyPath()), keyDirectory);
        return buildCommand(valid, identity, keyDirectory);
    }

    @NonNull
    static SshCommand buildCommand(@NonNull SshProfile profile, @NonNull SshIdentity identity,
                                   @NonNull File keyDirectory) {
        SshIdentity validIdentity = validateIdentity(identity, keyDirectory);
        List<String> arguments = new ArrayList<>();
        arguments.add("-p");
        arguments.add(String.valueOf(profile.getPort()));
        if (AUTH_PRIVATE_KEY.equals(validIdentity.getAuthType())) {
            arguments.add("-i");
            arguments.add(validIdentity.getKeyPath());
            arguments.add("-o");
            arguments.add("IdentitiesOnly=yes");
        } else if (AUTH_PASSWORD.equals(validIdentity.getAuthType())) {
            arguments.add("-o");
            arguments.add("PreferredAuthentications=password,keyboard-interactive");
            arguments.add("-o");
            arguments.add("PubkeyAuthentication=no");
        } else if (AUTH_TAILSCALE.equals(validIdentity.getAuthType())) {
            if (profile.getPort() != 22)
                throw new IllegalArgumentException("Tailscale SSH uses port 22");
            arguments.add("-o");
            arguments.add("StrictHostKeyChecking=accept-new");
            arguments.add("-o");
            arguments.add("PubkeyAuthentication=no");
            arguments.add("-o");
            arguments.add("PasswordAuthentication=no");
            arguments.add("-o");
            arguments.add("KbdInteractiveAuthentication=no");
        }
        arguments.add(validIdentity.getUser() + "@" + profile.getHost());
        return new SshCommand(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh",
            arguments.toArray(new String[0]));
    }

    @NonNull
    private SshProfile validateServer(@NonNull SshProfile profile) {
        String id = trimToNull(profile.getId());
        String name = validateName(profile.getName());
        String host = requireArgument("host", profile.getHost());
        int port = profile.getPort();
        if (port < 1 || port > 65535) throw new IllegalArgumentException("port must be between 1 and 65535");
        String identityId = requireArgument("identity", profile.getIdentityId());
        return new SshProfile(id == null ? UUID.randomUUID().toString() : id, name, host, port, identityId);
    }

    @NonNull
    private static SshProfile validateLegacy(@NonNull SshProfile profile, @NonNull File keyDirectory) {
        String id = trimToNull(profile.getId());
        String name = validateName(profile.getName());
        String host = requireArgument("host", profile.getHost());
        String user = requireArgument("user", profile.getUser());
        int port = profile.getPort();
        if (port < 1 || port > 65535) throw new IllegalArgumentException("port must be between 1 and 65535");

        String keyPath = trimToNull(profile.getKeyPath());
        if (keyPath != null) {
            try {
                File key = new File(keyPath).getCanonicalFile();
                if (!isInsideKeyDirectory(keyDirectory, key) || !key.isFile())
                    throw new IllegalArgumentException("key must be imported into Oyster");
                keyPath = key.getAbsolutePath();
            } catch (IOException e) {
                throw new IllegalArgumentException("invalid key path", e);
            }
        }
        return new SshProfile(id == null ? UUID.randomUUID().toString() : id, name, host, user, port, keyPath);
    }

    @NonNull
    private static SshIdentity validateIdentity(@NonNull SshIdentity identity, @NonNull File keyDirectory) {
        String id = trimToNull(identity.getId());
        String name = validateName(identity.getName());
        String user = requireArgument("user", identity.getUser());
        String authType = identity.getAuthType();
        if (!AUTH_PRIVATE_KEY.equals(authType) && !AUTH_PASSWORD.equals(authType) &&
            !AUTH_TAILSCALE.equals(authType) && !AUTH_OPENSSH.equals(authType))
            throw new IllegalArgumentException("invalid authentication method");
        String keyPath = trimToNull(identity.getKeyPath());
        if (AUTH_PRIVATE_KEY.equals(authType)) {
            if (keyPath == null) throw new IllegalArgumentException("import a private key");
            try {
                File key = new File(keyPath).getCanonicalFile();
                if (!isInsideKeyDirectory(keyDirectory, key) || !key.isFile())
                    throw new IllegalArgumentException("key must be imported into Oyster");
                keyPath = key.getAbsolutePath();
            } catch (IOException e) {
                throw new IllegalArgumentException("invalid key path", e);
            }
        } else keyPath = null;
        return new SshIdentity(id == null ? UUID.randomUUID().toString() : id, name, user, authType, keyPath);
    }

    @Nullable
    private static String validateName(@Nullable String value) {
        String name = trimToNull(value);
        if (name != null) for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) throw new IllegalArgumentException("invalid name");
        }
        return name;
    }

    @NonNull
    private static String requireArgument(@NonNull String label, @Nullable String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null || trimmed.startsWith("-")) throw new IllegalArgumentException("invalid " + label);
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i)) || Character.isISOControl(trimmed.charAt(i)))
                throw new IllegalArgumentException("invalid " + label);
        }
        return trimmed;
    }

    @Nullable
    private static String trimToNull(@Nullable String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void ensureKeyDirectory() throws IOException {
        if ((!keyDirectory.isDirectory() && !keyDirectory.mkdirs()) || !keyDirectory.isDirectory())
            throw new IOException("Failed to create SSH key directory");
        try {
            Os.chmod(keyDirectory.getAbsolutePath(), 0700);
        } catch (Exception e) {
            throw new IOException("Failed to protect SSH key directory", e);
        }
    }

    private boolean isInsideKeyDirectory(@NonNull File file) throws IOException {
        return isInsideKeyDirectory(keyDirectory, file);
    }

    private static boolean isInsideKeyDirectory(@NonNull File keyDirectory, @NonNull File file) throws IOException {
        String directoryPath = keyDirectory.getCanonicalPath() + File.separator;
        return file.getCanonicalPath().startsWith(directoryPath);
    }

    @NonNull
    private List<SshProfile> readProfiles() {
        List<SshProfile> profiles = new ArrayList<>();
        try {
            JSONArray json = new JSONArray(preferences.getString(KEY_PROFILES, "[]"));
            for (int i = 0; i < json.length(); i++) {
                JSONObject item = json.getJSONObject(i);
                try {
                    String identityId = trimToNull(item.optString("identityId", null));
                    if (identityId != null) {
                        profiles.add(validateServer(new SshProfile(item.optString("id", null),
                            item.optString("name", null), item.getString("host"), item.optInt("port", 22), identityId)));
                    } else {
                        String keyPath = trimToNull(item.optString("keyPath", null));
                        if (keyPath != null) {
                            File key = new File(keyPath).getCanonicalFile();
                            if (!isInsideKeyDirectory(keyDirectory, key) || !key.isFile()) keyPath = null;
                        }
                        profiles.add(validateLegacy(new SshProfile(item.optString("id", null), item.optString("name", null),
                            item.getString("host"), item.getString("user"), item.optInt("port", 22), keyPath), keyDirectory));
                    }
                } catch (RuntimeException | JSONException | IOException ignored) {
                    // Skip a malformed entry without losing valid profiles.
                }
            }
        } catch (JSONException ignored) {
            // A corrupt preference is treated as an empty profile list.
        }
        return profiles;
    }

    private void writeProfiles(@NonNull List<SshProfile> profiles) {
        JSONArray json = new JSONArray();
        try {
            for (SshProfile profile : profiles) {
                JSONObject item = new JSONObject();
                item.put("id", profile.getId());
                item.put("name", profile.getName());
                item.put("host", profile.getHost());
                item.put("port", profile.getPort());
                item.put("identityId", profile.getIdentityId());
                if (profile.getIdentityId() == null) {
                    item.put("user", profile.getUser());
                    item.put("keyPath", profile.getKeyPath());
                }
                json.put(item);
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Failed to encode SSH profiles", e);
        }
        if (!preferences.edit().putString(KEY_PROFILES, json.toString()).commit())
            throw new IllegalStateException("Failed to save SSH profiles");
    }

    @NonNull
    private List<SshIdentity> readIdentities() {
        List<SshIdentity> identities = new ArrayList<>();
        try {
            JSONArray json = new JSONArray(preferences.getString(KEY_IDENTITIES, "[]"));
            for (int i = 0; i < json.length(); i++) {
                JSONObject item = json.getJSONObject(i);
                try {
                    identities.add(validateIdentity(new SshIdentity(
                        item.optString("id", null), item.optString("name", null), item.getString("user"),
                        item.getString("authType"), item.optString("keyPath", null)), keyDirectory));
                } catch (RuntimeException | JSONException ignored) {
                    // Skip a malformed identity without losing valid ones.
                }
            }
        } catch (JSONException ignored) {
            // A corrupt preference is treated as an empty identity list.
        }
        return identities;
    }

    private void writeIdentities(@NonNull List<SshIdentity> identities) {
        JSONArray json = new JSONArray();
        try {
            for (SshIdentity identity : identities) {
                JSONObject item = new JSONObject();
                item.put("id", identity.getId());
                item.put("name", identity.getName());
                item.put("user", identity.getUser());
                item.put("authType", identity.getAuthType());
                item.put("keyPath", identity.getKeyPath());
                json.put(item);
            }
        } catch (JSONException e) {
            throw new IllegalStateException("Failed to encode SSH identities", e);
        }
        if (!preferences.edit().putString(KEY_IDENTITIES, json.toString()).commit())
            throw new IllegalStateException("Failed to save SSH identities");
    }

    private synchronized void migrateLegacyProfiles() {
        List<SshProfile> profiles = readProfiles();
        List<SshIdentity> identities = readIdentities();
        boolean changed = false;
        for (int i = 0; i < profiles.size(); i++) {
            SshProfile profile = profiles.get(i);
            if (profile.getIdentityId() != null) continue;
            SshIdentity identity = null;
            for (SshIdentity candidate : identities) {
                if (candidate.getUser().equals(profile.getUser()) &&
                    java.util.Objects.equals(candidate.getKeyPath(), profile.getKeyPath())) {
                    identity = candidate;
                    break;
                }
            }
            if (identity == null) {
                identity = validateIdentity(new SshIdentity(null, null, profile.getUser(),
                    profile.getKeyPath() == null ? AUTH_PASSWORD : AUTH_PRIVATE_KEY, profile.getKeyPath()), keyDirectory);
                identities.add(identity);
            }
            profiles.set(i, new SshProfile(profile.getId(), profile.getName(), profile.getHost(),
                profile.getPort(), identity.getId()));
            changed = true;
        }
        if (changed) {
            writeIdentities(identities);
            writeProfiles(profiles);
        }
    }

    public static final class SshIdentity {
        private final String id;
        private final String name;
        private final String user;
        private final String authType;
        private final String keyPath;

        public SshIdentity(@Nullable String id, @Nullable String name, @NonNull String user,
                           @NonNull String authType, @Nullable String keyPath) {
            this.id = id;
            this.name = name;
            this.user = user;
            this.authType = authType;
            this.keyPath = keyPath;
        }

        @Nullable public String getId() { return id; }
        @Nullable public String getName() { return name; }
        @NonNull public String getUser() { return user; }
        @NonNull public String getAuthType() { return authType; }
        @Nullable public String getKeyPath() { return keyPath; }
        @NonNull public String getDisplayName() {
            return name == null || name.trim().isEmpty() ? user : name;
        }
    }

    public static final class SshCommand {
        private final String executable;
        private final String[] arguments;

        private SshCommand(@NonNull String executable, @NonNull String[] arguments) {
            this.executable = executable;
            this.arguments = arguments;
        }

        @NonNull
        public String getExecutable() {
            return executable;
        }

        @NonNull
        public String[] getArguments() {
            return arguments.clone();
        }
    }
}
