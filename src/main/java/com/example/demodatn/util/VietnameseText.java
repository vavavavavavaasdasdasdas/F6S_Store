package com.example.demodatn.util;

import java.text.Normalizer;
import java.util.Locale;

// Lớp tiện ích hỗ trợ: VietnameseText
public final class VietnameseText {
    private VietnameseText() {}

    // Xử lý chức năng clean
    public static String clean(String input) {
        return input == null ? "" : input.trim().replaceAll("\\s+", " ");
    }

    // Xử lý chức năng fold
    public static String fold(String input) {
        String cleaned = clean(input);
        if (cleaned.isEmpty()) return "";
        String decomposed = Normalizer.normalize(cleaned, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd');
        return decomposed.toLowerCase(Locale.ROOT);
    }

    // Xử lý chức năng folded
    public static boolean sameFolded(String a, String b) {
        String fa = fold(a);
        return !fa.isEmpty() && fa.equals(fold(b));
    }
}
