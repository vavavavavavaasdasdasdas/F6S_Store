package com.example.demodatn.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StrongPasswordPolicyTest {
    @Test
    void rejectsWeakPasswords() {
        assertFalse(StrongPasswordPolicy.isValid(null));
        assertFalse(StrongPasswordPolicy.isValid(""));
        assertFalse(StrongPasswordPolicy.isValid("Ab1!"));          // quá ngắn
        assertFalse(StrongPasswordPolicy.isValid("abcdef1!"));      // thiếu chữ hoa
        assertFalse(StrongPasswordPolicy.isValid("ABCDEF1!"));      // thiếu chữ thường
        assertFalse(StrongPasswordPolicy.isValid("Abcdefg!"));      // thiếu số
        assertFalse(StrongPasswordPolicy.isValid("Abcdefg1"));      // thiếu ký tự đặc biệt
        assertFalse(StrongPasswordPolicy.isValid("Abc def1!"));     // có khoảng trắng
        assertFalse(StrongPasswordPolicy.isValid("A1!" + "a".repeat(70))); // quá 72 byte
    }

    @Test
    void acceptsStrongPasswords() {
        assertTrue(StrongPasswordPolicy.isValid("Abcdef1!"));
        assertTrue(StrongPasswordPolicy.isValid("MậtKhẩu@2026"));
        assertTrue(StrongPasswordPolicy.violations("Abcdef1!").isEmpty());
        assertEquals(4, StrongPasswordPolicy.violations("abc").size()); // ngắn, hoa, số, đặc biệt
    }
}
