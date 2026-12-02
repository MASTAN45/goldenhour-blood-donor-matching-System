package com.lifelink.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextSanitizerTest {
    private final TextSanitizer sanitizer = new TextSanitizer();

    @Test
    void removesControlCharacters() {
        String input = "Hello\u0000World\u0007Test";
        assertEquals("HelloWorldTest", sanitizer.sanitize(input));
    }

    @Test
    void removesHtmlTags() {
        String input = "<script>alert('xss')</script>Hello<b>World</b>";
        assertEquals("alert('xss')HelloWorld", sanitizer.sanitize(input));
    }

    @Test
    void preservesNewlinesAndTabs() {
        String input = "Line1\nLine2\tTabbed";
        assertEquals("Line1\nLine2\tTabbed", sanitizer.sanitize(input));
    }

    @Test
    void limitsLength() {
        String input = "123456789012345";
        assertEquals("12345", sanitizer.sanitizeAndLimit(input, 5));
    }

    @Test
    void handlesNullInput() {
        assertNull(sanitizer.sanitize(null));
        assertNull(sanitizer.sanitizeAndLimit(null, 10));
    }
}