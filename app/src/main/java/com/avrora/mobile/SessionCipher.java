package com.avrora.mobile;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class SessionCipher {
    private static final byte[] AAD = "com.avrora.mobile/session_v1/v1".getBytes(StandardCharsets.UTF_8);
    private SessionCipher() {}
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

}
