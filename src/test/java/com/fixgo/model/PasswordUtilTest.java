package com.fixgo.model;

import com.fixgo.util.PasswordUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void testRightPasswordIsAccepted() {
        String saved = PasswordUtil.hashAndSaltPassword("matkhau123");
        assertTrue(PasswordUtil.checkPassword("matkhau123", saved));
    }

    @Test
    void testWrongPasswordIsRejected() {
        String saved = PasswordUtil.hashAndSaltPassword("matkhau123");
        assertFalse(PasswordUtil.checkPassword("matkhau124", saved));
        assertFalse(PasswordUtil.checkPassword("MATKHAU123", saved));
        assertFalse(PasswordUtil.checkPassword(null, saved));
    }

    @Test
    void testSamePasswordGivesDifferentHash() {
        // mỗi lần băm có salt khác nhau nên chuỗi lưu khác nhau
        String first = PasswordUtil.hashAndSaltPassword("matkhau123");
        String second = PasswordUtil.hashAndSaltPassword("matkhau123");
        assertNotEquals(first, second);
        assertFalse(first.contains("matkhau123"));
    }

    @Test
    void testOldHashWithoutSaltIsRejected() {
        assertFalse(PasswordUtil.checkPassword("hash", "hash"));
    }
}
