package com.futurepath.service;

import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class TotpService {

    private static final int SECRET_BYTES = 20;
    private static final int TIME_STEP_SECONDS = 30;
    private static final int CODE_DIGITS = 6;
    private static final int ALLOWED_TIME_STEPS = 1;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        secureRandom.nextBytes(bytes);
        return Base32.encode(bytes);
    }

    public String otpAuthUri(String issuer, String accountName, String secret) {
        String label = URLEncoder.encode(issuer + ":" + accountName, StandardCharsets.UTF_8)
                .replace("+", "%20");
        String issuerParam = URLEncoder.encode(issuer, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/" + label
                + "?secret=" + secret
                + "&issuer=" + issuerParam
                + "&digits=" + CODE_DIGITS
                + "&period=" + TIME_STEP_SECONDS;
    }

    public boolean verify(String secret, String code) {
        if (secret == null || secret.isBlank() || code == null) {
            return false;
        }
        String normalizedCode = code.trim().replaceAll("\\s+", "");
        if (!normalizedCode.matches("\\d{" + CODE_DIGITS + "}")) {
            return false;
        }
        long currentCounter = System.currentTimeMillis() / 1000L / TIME_STEP_SECONDS;
        for (int offset = -ALLOWED_TIME_STEPS; offset <= ALLOWED_TIME_STEPS; offset++) {
            String expected = generateCode(secret, currentCounter + offset);
            if (expected.equals(normalizedCode)) {
                return true;
            }
        }
        return false;
    }

    private String generateCode(String secret, long counter) {
        try {
            byte[] key = Base32.decode(secret);
            byte[] counterBytes = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(counterBytes);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % 1_000_000;
            return String.format("%06d", otp);
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("TOTP generation failed", exception);
        }
    }

    private static final class Base32 {
        private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

        static String encode(byte[] data) {
            StringBuilder result = new StringBuilder();
            int buffer = 0;
            int bitsLeft = 0;
            for (byte b : data) {
                buffer = (buffer << 8) | (b & 0xFF);
                bitsLeft += 8;
                while (bitsLeft >= 5) {
                    result.append(ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1F));
                    bitsLeft -= 5;
                }
            }
            if (bitsLeft > 0) {
                result.append(ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
            }
            return result.toString();
        }

        static byte[] decode(String encoded) {
            String cleaned = encoded.trim().toUpperCase().replaceAll("[^A-Z2-7]", "");
            int buffer = 0;
            int bitsLeft = 0;
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            for (char c : cleaned.toCharArray()) {
                int value = ALPHABET.indexOf(c);
                if (value < 0) {
                    continue;
                }
                buffer = (buffer << 5) | value;
                bitsLeft += 5;
                if (bitsLeft >= 8) {
                    output.write((buffer >> (bitsLeft - 8)) & 0xFF);
                    bitsLeft -= 8;
                }
            }
            return output.toByteArray();
        }
    }
}
