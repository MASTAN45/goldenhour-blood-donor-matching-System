package com.lifelink.util;

import java.util.Locale;

public final class EmailDomainUtils {

    private EmailDomainUtils() {}

    /**
     * Checks if the given email belongs to a reserved test domain
     * (.test, .example, .invalid, .localhost, and example.com/org/net).
     */
    public static boolean isTestDomain(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String domain = email.substring(email.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT).trim();
        return domain.endsWith(".test")
                || domain.endsWith(".example")
                || domain.endsWith(".invalid")
                || domain.endsWith(".localhost")
                || domain.equals("example.com")
                || domain.equals("example.org")
                || domain.equals("example.net");
    }
}
