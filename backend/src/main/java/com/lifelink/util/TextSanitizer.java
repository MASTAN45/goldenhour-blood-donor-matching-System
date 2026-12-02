package com.lifelink.util;

import org.springframework.stereotype.Component;

@Component
public class TextSanitizer {

    public static String clean(String input) {
        if (input == null) return null;
        String cleaned = input.replaceAll("[\\p{Cntrl}&&[^\n\r\t]]", "");
        cleaned = cleaned.replaceAll("<[^>]*>", "");
        return cleaned.trim();
    }

    public static String cleanAndLimit(String input, int maxLength) {
        String cleaned = clean(input);
        if (cleaned == null) return null;
        return cleaned.length() > maxLength ? cleaned.substring(0, maxLength) : cleaned;
    }

    public String sanitize(String input) {
        return clean(input);
    }

    public String sanitizeAndLimit(String input, int maxLength) {
        return cleanAndLimit(input, maxLength);
    }
}
