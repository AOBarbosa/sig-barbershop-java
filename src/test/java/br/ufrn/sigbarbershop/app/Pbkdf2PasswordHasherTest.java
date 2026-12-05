package br.ufrn.sigbarbershop.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class Pbkdf2PasswordHasherTest {

    /** Low cost in tests (production: PBKDF2_ITERATIONS, 600 000 by default). */
    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);

    @Test
    void hashThenVerify() {
        String h = hasher.hash("admin123");
        assertTrue(hasher.verify(h, "admin123"));
        assertFalse(hasher.verify(h, "admin124"));
        assertFalse(hasher.verify(h, "Admin123"));
        assertFalse(hasher.verify(h, ""));
    }

    @Test
    void formatAndLength() {
        String h = hasher.hash("cliente123");
        String[] parts = h.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2_sha256", parts[0]);
        assertEquals("1000", parts[1]);
        assertEquals(16, Base64.getDecoder().decode(parts[2]).length);
        assertEquals(32, Base64.getDecoder().decode(parts[3]).length);
        assertTrue(h.length() <= 255);
        assertTrue(new Pbkdf2PasswordHasher(600_000).hash("x").length() <= 255, "fits VARCHAR(255)");
    }

    @Test
    void emptyAndNonAsciiPasswords() {
        assertTrue(hasher.verify(hasher.hash(""), ""));
        assertTrue(hasher.verify(hasher.hash("çãé-ñ"), "çãé-ñ"));
        assertFalse(hasher.verify(hasher.hash("çãé-ñ"), "cae-n"));
    }

    @Test
    void randomSaltGivesDifferentHashes() {
        assertNotEquals(hasher.hash("func123"), hasher.hash("func123"));
    }

    @Test
    void verifyUsesTheStoredIterationCount() {
        String old = new Pbkdf2PasswordHasher(500).hash("senha");
        assertTrue(hasher.verify(old, "senha"), "changing PBKDF2_ITERATIONS keeps old hashes valid");
    }

    @Test
    void knownVectorIsStable() {
        // PBKDF2-HMAC-SHA256("password", "salt", 1 iteration, 32 bytes), computed with Python's
        // hashlib.pbkdf2_hmac: the hex is the usual test vector 120fb6cf...0be17b.
        String salt = Base64.getEncoder().encodeToString("salt".getBytes());
        String dk = "Eg+2z/z4syxD5yJSVsT4N6hlSMkszDVICAWYfLcL4Xs=";
        assertTrue(hasher.verify("pbkdf2_sha256$1$" + salt + "$" + dk, "password"));
    }

    @Test
    void invalidFormatsAreFalseNotExceptions() {
        assertFalse(hasher.verify(null, "x"));
        assertFalse(hasher.verify("", "x"));
        assertFalse(hasher.verify("$2b$12$ZMOipqUt2yP85Cj7p1BUh.zsqbsSxCx90SRyyelkaA3w2vkdNTfvu", "cliente123"),
                "old bcrypt hashes of the original seed");
        assertFalse(hasher.verify("pbkdf2_sha256$abc$c2FsdA==$c2FsdA==", "x"));
        assertFalse(hasher.verify("pbkdf2_sha256$0$c2FsdA==$c2FsdA==", "x"));
        assertFalse(hasher.verify("pbkdf2_sha256$99999999$c2FsdA==$c2FsdA==", "x"), "absurd cost refused");
        assertFalse(hasher.verify("pbkdf2_sha256$1000$***$c2FsdA==", "x"));
        assertFalse(hasher.verify("pbkdf2_sha256$1000$$", "x"));
        assertFalse(hasher.verify("pbkdf2_sha256$1000$c2FsdA==", "x"));
        assertFalse(hasher.verify("md5$1000$c2FsdA==$c2FsdA==", "x"));
    }

    @Test
    void iterationsMustBeReasonable() {
        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2PasswordHasher(0));
        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2PasswordHasher(Pbkdf2PasswordHasher.MAX_ITERATIONS + 1));
    }
}
