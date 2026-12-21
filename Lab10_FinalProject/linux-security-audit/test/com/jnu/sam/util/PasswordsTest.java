package com.jnu.sam.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordsTest {

    @Test
    void hashAndVerify() {
        String salt = Passwords.newSalt();
        String hash = Passwords.hash("Admin@123", salt);
        assertTrue(Passwords.matches("Admin@123", salt, hash));
        assertFalse(Passwords.matches("Admin@124", salt, hash));
    }

    @Test
    void samePasswordWithDifferentSaltProducesDifferentHash() {
        String firstSalt = Passwords.newSalt();
        String secondSalt = Passwords.newSalt();
        assertNotEquals(firstSalt, secondSalt);
        assertNotEquals(Passwords.hash("Admin@123", firstSalt),
                Passwords.hash("Admin@123", secondSalt));
    }

    @Test
    void nullInputsAreRejected() {
        assertFalse(Passwords.matches(null, "salt", "hash"));
        assertFalse(Passwords.matches("raw", null, "hash"));
        assertFalse(Passwords.matches("raw", "salt", null));
    }
}
