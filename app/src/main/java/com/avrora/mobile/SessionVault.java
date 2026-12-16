package com.avrora.mobile;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.GeneralSecurityException;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** Protect saved tabs and navigation metadata at rest with a device-local key. */
final class SessionVault {
    static final String PREFIX = "avrora-gcm-v1:";
    private static final String ALIAS = "avrora.session.v1";
    private final SharedPreferences prefs;
    private final String prefKey;
    private SecretKey key;
    private String cachedRaw, cachedPlain;
    private boolean unreadable;

    SessionVault(SharedPreferences prefs, String prefKey) {
        this.prefs = prefs;
        this.prefKey = prefKey;
    }

    private SecretKey key(boolean create) throws Exception {
        if (key != null) return key;
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(ALIAS, null);
        if (existing instanceof SecretKey) return key = (SecretKey) existing;
        if (!create || existing != null) throw new GeneralSecurityException("Session key unavailable");
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build());
        return key = generator.generateKey();
    }

    String read() throws Exception {
        if (unreadable) throw new GeneralSecurityException("Session storage unavailable");
        try {
            String raw = prefs.getString(prefKey, "[]");
            if (raw.equals(cachedRaw)) return cachedPlain;
            String plain = raw.startsWith(PREFIX)
                ? new String(SessionCipher.decrypt(key(false), Base64.decode(raw.substring(PREFIX.length()), Base64.NO_WRAP)), StandardCharsets.UTF_8)
                : raw;
            // Do not replace malformed legacy or decrypted data with an empty session.
            new org.json.JSONArray(plain);
            cachedRaw = raw;
            cachedPlain = plain;
            if(raw.startsWith(PREFIX)) android.util.Log.i("AvroraSession", "Encrypted session authenticated");
            return plain;
        } catch (Exception e) {
            unreadable = true;
            throw e;
        }
    }

    void save(String plain, int selected) throws Exception {
        String previous = read();
        if (cachedRaw.startsWith(PREFIX) && plain.equals(previous)) {
            if (selected != prefs.getInt("session_selected", -1)) prefs.edit().putInt("session_selected", selected).apply();
            return;
        }
        // Never fall back to plaintext on key or encryption errors.
        String raw = PREFIX + Base64.encodeToString(SessionCipher.encrypt(key(true), plain.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        // Keep the existing session preference key for atomic replacement. No deletion before encryption.
        SharedPreferences.Editor editor = prefs.edit().putString(prefKey, raw).putInt("session_selected", selected);
        editor.apply();
        cachedRaw = raw;
        cachedPlain = plain;
    }
}
