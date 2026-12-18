package com.example.demodatn.util;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Chính sách mật khẩu mạnh dùng cho chức năng đặt lại mật khẩu:
 * tối thiểu 8 ký tự, có chữ hoa, chữ thường, chữ số, ký tự đặc biệt, không khoảng trắng, tối đa 72 byte UTF-8.
 */
public final class StrongPasswordPolicy {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_BYTES = 72;

    private StrongPasswordPolicy() { }

    // Xử lý chức năng violations
    public static List<String> violations(String password) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.isEmpty()) {
            errors.add("Vui lòng nhập mật khẩu mới.");
            return errors;
        }
        if (password.codePointCount(0, password.length()) < MIN_LENGTH) errors.add("Mật khẩu phải có ít nhất " + MIN_LENGTH + " ký tự.");
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) errors.add("Mật khẩu quá dài (tối đa 72 byte).");
        if (password.chars().noneMatch(Character::isUpperCase)) errors.add("Mật khẩu phải có ít nhất 1 chữ cái viết hoa.");
        if (password.chars().noneMatch(Character::isLowerCase)) errors.add("Mật khẩu phải có ít nhất 1 chữ cái viết thường.");
        if (password.chars().noneMatch(Character::isDigit)) errors.add("Mật khẩu phải có ít nhất 1 chữ số.");
        if (password.chars().noneMatch(StrongPasswordPolicy::isSpecial)) errors.add("Mật khẩu phải có ít nhất 1 ký tự đặc biệt (ví dụ: !@#$%^&*).");
        if (password.chars().anyMatch(Character::isWhitespace)) errors.add("Mật khẩu không được chứa khoảng trắng.");
        return errors;
    }

    // Kiểm tra trạng thái valid
    public static boolean isValid(String password) {
        return violations(password).isEmpty();
    }

    // Kiểm tra trạng thái special
    private static boolean isSpecial(int c) {
        return !Character.isLetterOrDigit(c) && !Character.isWhitespace(c);
    }
}
