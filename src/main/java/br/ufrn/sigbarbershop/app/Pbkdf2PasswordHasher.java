package br.ufrn.sigbarbershop.app;

import br.ufrn.sigbarbershop.service.PasswordHasher;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * PBKDF2-HMAC-SHA256 (MIGRATION_PLAN §7.2): {@code pbkdf2_sha256$<iterations>$<salt b64>$<hash b64>},
 * 16-byte random salt, 32-byte hash, about 95 characters ({@code VARCHAR(255)}). Comparison in
 * constant time. The iterations come from {@code PBKDF2_ITERATIONS} (600 000 by default, OWASP);
 * {@link #verify} uses the count stored in the hash, so changing the setting keeps old hashes valid.
 */
public final class Pbkdf2PasswordHasher implements PasswordHasher {

    public static final String PREFIX = "pbkdf2_sha256";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    /** Upper bound accepted in {@link #verify}: a stored hash must not make a login take minutes. */
    static final int MAX_ITERATIONS = 10_000_000;

    private static final Base64.Encoder B64 = Base64.getEncoder();
    private static final Base64.Decoder B64_DECODER = Base64.getDecoder();

    private final int iterations;
    private final SecureRandom random;

    public Pbkdf2PasswordHasher(int iterations) {
        this(iterations, new SecureRandom());
    }

    Pbkdf2PasswordHasher(int iterations, SecureRandom random) {
        if (iterations <= 0 || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException("iterations must be in 1.." + MAX_ITERATIONS);
        }
        this.iterations = iterations;
        this.random = random;
    }

    @Override
    public String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] derived = derive(password, salt, iterations, HASH_BYTES);
        return PREFIX + "$" + iterations + "$" + B64.encodeToString(salt) + "$" + B64.encodeToString(derived);
    }

    @Override
    public boolean verify(/*@ nullable @*/ String hash, String password) {
        if (hash == null) {
            return false;
        }
        String[] parts = hash.split("\\$", -1);
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int stored = Integer.parseInt(parts[1]);
            byte[] salt = B64_DECODER.decode(parts[2]);
            byte[] expected = B64_DECODER.decode(parts[3]);
            if (stored <= 0 || stored > MAX_ITERATIONS || salt.length == 0 || expected.length == 0) {
                return false;
            }
            return MessageDigest.isEqual(expected, derive(password, salt, stored, expected.length));
        } catch (IllegalArgumentException e) { // NumberFormatException included
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations, int bytes) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, bytes * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(ALGORITHM + " unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }
}
