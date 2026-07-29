package com.QAQxianyuQAQ.www.util;

import java.text.Normalizer;
import java.util.regex.Pattern;

public final class TextSanitizer {
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cc}&&[^\\n\\r\\t]]");
    private static final Pattern HTML = Pattern.compile("<[^>]*>");
    private static final Pattern DANGEROUS_PROTOCOL = Pattern.compile(
            "(?i)(javascript|data|vbscript)\\s*:");

    private TextSanitizer() {}

    public static String plainText(String value) {
        if (value == null) return null;
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC);
        return CONTROL.matcher(normalized).replaceAll("").trim();
    }

    public static String markdown(String value) {
        String normalized = plainText(value);
        if (normalized == null) return "";
        normalized = HTML.matcher(normalized).replaceAll("");
        return DANGEROUS_PROTOCOL.matcher(normalized).replaceAll("");
    }

    public static int codePointLength(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }
}
