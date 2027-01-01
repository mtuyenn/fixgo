package com.fixgo.util;

import java.text.Normalizer;
import java.util.Locale;

public final class SearchText {
    private SearchText() {}

    // Cho phép tìm từ khóa tiếng Việt có dấu hoặc không dấu.
    public static String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd');
    }
}
