package com.avrora.mobile;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

public final class SessionCipherTest {
    private static void reject(SecretKey key, byte[] input) throws Exception {
        try {
            SessionCipher.decrypt(key, input);
            throw new AssertionError("Invalid ciphertext accepted");
        } catch (GeneralSecurityException expected) {}
    }
    public static void main(String[] args) throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(256);
        SecretKey key = generator.generateKey();
        byte[] plain = "[{\"url\":\"https://example.org/\",\"title\":\"Тест\"}]".getBytes(StandardCharsets.UTF_8);
        byte[] one = SessionCipher.encrypt(key, plain);
        byte[] two = SessionCipher.encrypt(key, plain);
        if (!Arrays.equals(plain, SessionCipher.decrypt(key, one))) throw new AssertionError("Roundtrip");
        if (Arrays.equals(Arrays.copyOf(one, 12), Arrays.copyOf(two, 12))) throw new AssertionError("Nonce reused");
        byte[] modified = one.clone();
        modified[modified.length-1] ^= 1;
        reject(key, modified);
        reject(generator.generateKey(), one);
        reject(key, Arrays.copyOf(one, 20));
        System.out.println("Session AES-GCM roundtrip, nonce uniqueness, tampering, wrong key and truncation checks passed");
    }
}
