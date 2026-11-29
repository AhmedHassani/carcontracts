package com.ahd.backend.carcontracts.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PlaintextPasswordMigrationTest {

    @Test
    void detectsBcryptHashes() {
        String hash = new BCryptPasswordEncoder().encode("Secret123");
        assertTrue(PlaintextPasswordMigration.isBcrypt(hash), hash);
        assertTrue(PlaintextPasswordMigration.isBcrypt("$2b$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234"));
        assertFalse(PlaintextPasswordMigration.isBcrypt("Secret123"));
        assertFalse(PlaintextPasswordMigration.isBcrypt("$2a$10$short"));
        assertFalse(PlaintextPasswordMigration.isBcrypt(""));
        assertFalse(PlaintextPasswordMigration.isBcrypt(null));
    }

    @Test
    void hashedPlaintextStillMatchesOriginalPassword() {
        BCryptPasswordEncoder enc = new BCryptPasswordEncoder();
        String stored = enc.encode("Secret123");
        assertTrue(enc.matches("Secret123", stored));
        assertTrue(PlaintextPasswordMigration.isBcrypt(stored));
    }
}
