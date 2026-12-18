package com.avrora.mobile;

import android.content.res.AssetManager;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Properties;

/** Local defense-in-depth; the official APK signature is the trust anchor. */
final class SecurityAssets {
    private static final int LIMIT = 262144;

    private SecurityAssets() {}

    private static byte[] read(AssetManager assets, String name, int limit) throws IOException {
        try (InputStream input = assets.open(name); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = input.read(buffer)) != -1) {
                if (n > limit - output.size()) throw new IOException("Oversized security asset");
                output.write(buffer, 0, n);
            }
            return output.toByteArray();
        }
    }

    static String verifiedScript(AssetManager assets, String name) throws IOException {
        if (!"shield_overlay.js".equals(name) && !"privacy_fingerprint.js".equals(name)) {
            throw new IOException("Unknown security asset");
        }
        Properties manifest = new Properties();
        manifest.load(new java.io.ByteArrayInputStream(read(assets, "avrora-security-assets.properties", 2048)));
        String expected = manifest.getProperty(name, "");
        byte[] bytes = read(assets, name, LIMIT);
        if (!matches(bytes, expected)) throw new IOException("Security asset integrity check failed");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    static boolean matches(byte[] bytes, String expected) throws IOException {
        if (bytes.length == 0 || bytes.length > LIMIT || expected == null || !expected.matches("[0-9a-f]{64}")) return false;
        byte[] digest;
        try {
            digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 unavailable", e);
        }
        byte[] reference = new byte[32];
        for (int i = 0; i < reference.length; i++) {
            reference[i] = (byte) Integer.parseInt(expected.substring(2*i, 2*i+2), 16);
        }
        return MessageDigest.isEqual(digest, reference);
    }
}
