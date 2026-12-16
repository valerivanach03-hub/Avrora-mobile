package com.avrora.mobile;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Protect saved tabs and navigation metadata at rest with a device-local key. */
final class SessionVault {
    static final String PREFIX = "avrora-gcm-v1:";
    private static final String ALIAS = "avrora.session.v1";
    private static final byte[] AAD = "com.avrora.mobile/session_v1/v1".getBytes(StandardCharsets.UTF_8);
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

    static byte[] encrypt(SecretKey key, byte[] plain) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(AAD);
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != 12) throw new GeneralSecurityException("Invalid GCM nonce");
        byte[] ciphertext = cipher.doFinal(plain);
        byte[] envelope = Arrays.copyOf(iv, iv.length + ciphertext.length);
        System.arraycopy(ciphertext, 0, envelope, iv.length, ciphertext.length);
        return envelope;
    }

    static byte[] decrypt(SecretKey key, byte[] envelope) throws GeneralSecurityException {
        if (envelope.length < 28) throw new GeneralSecurityException("Invalid encrypted session");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, envelope, 0, 12));
        cipher.updateAAD(AAD);
        return cipher.doFinal(envelope, 12, envelope.length - 12);
    }

    String read() throws Exception {
        if (unreadable) throw new GeneralSecurityException("Session storage unavailable");
        try {
            String raw = prefs.getString(prefKey, "[]");
            if (raw.equals(cachedRaw)) return cachedPlain;
            String plain = raw.startsWith(PREFIX)
                ? new String(decrypt(key(false), Base64.decode(raw.substring(PREFIX.length()), Base64.NO_WRAP)), StandardCharsets.UTF_8)
                : raw;
            // Do not replace malformed legacy or decrypted data with an empty session.
            new org.json.JSONArray(plain);
            cachedRaw = raw;
            cachedPlain = plain;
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
        String raw = PREFIX + Base64.encodeToString(encrypt(key(true), plain.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        // Keep the existing session preference key for atomic replacement. No deletion before encryption.
        SharedPreferences.Editor editor = prefs.edit().putString(prefKey, raw).putInt("session_selected", selected);
        editor.apply();
        cachedRaw = raw;
        cachedPlain = plain;
    }
}
