package com.lifelink.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.CompositeConverter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Logback composite converter that masks PII and secrets (emails, phone numbers,
 * JWTs, reset/verification tokens, API keys, and passwords) before log lines are emitted.
 */
public class PiiMaskingConverter extends CompositeConverter<ILoggingEvent> {

    private static final Pattern BREVO_KEY_PATTERN =
            Pattern.compile("xkeysib-[A-Za-z0-9._-]{8,}");

    private static final Pattern JWT_PATTERN =
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}\\.[A-Za-z0-9_-]{6,}\\b");

    private static final Pattern BEARER_PATTERN =
            Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{8,}");

    private static final Pattern URL_TOKEN_PATTERN =
            Pattern.compile("(?i)((?:token|accessToken|refreshToken|resetToken|verificationToken|code)=|#token=)([A-Za-z0-9._~+/=-]{6,})");

    private static final Pattern SECRET_KV_PATTERN =
            Pattern.compile("(?i)([\"']?(?:password|currentPassword|newPassword|pass|token|refreshToken|accessToken|secret|apiKey|api-key|secretKey|secret-key|totpCode|recoveryCode)[\"']?\\s*[:=]\\s*[\"']?)(?!\\[REDACTED)([^\"'\\s,;}\\]]+)([\"']?)");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("\\b([A-Za-z0-9._%+-])([A-Za-z0-9._%+-]*)(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");

    private static final Pattern INDIAN_OR_INTL_PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(?:\\+\\d{1,3}[\\s-]?)?[6-9]\\d{9}(?!\\d)|(?<!\\d)\\+\\d{1,3}[\\s-]?(?:\\d[\\s-]?){7,12}\\d(?!\\d)");

    private static final Pattern LABELED_PHONE_PATTERN =
            Pattern.compile("(?i)(phone(?:Number)?[\"']?\\s*[:=]\\s*[\"']?)([+]?\\d[\\d\\s-]{6,16}\\d)([\"']?)");

    @Override
    protected String transform(ILoggingEvent event, String in) {
        return mask(in);
    }

    public static String mask(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String masked = input;
        masked = BREVO_KEY_PATTERN.matcher(masked).replaceAll("[REDACTED_KEY]");
        masked = JWT_PATTERN.matcher(masked).replaceAll("[REDACTED_JWT]");
        masked = BEARER_PATTERN.matcher(masked).replaceAll("$1[REDACTED_TOKEN]");
        masked = URL_TOKEN_PATTERN.matcher(masked).replaceAll("$1[REDACTED_TOKEN]");
        masked = SECRET_KV_PATTERN.matcher(masked).replaceAll("$1[REDACTED]$3");
        masked = LABELED_PHONE_PATTERN.matcher(masked).replaceAll("$1[REDACTED_PHONE]$3");
        masked = INDIAN_OR_INTL_PHONE_PATTERN.matcher(masked).replaceAll("[REDACTED_PHONE]");

        Matcher emailMatcher = EMAIL_PATTERN.matcher(masked);
        StringBuilder sb = new StringBuilder();
        while (emailMatcher.find()) {
            String replacement = Matcher.quoteReplacement(emailMatcher.group(1) + "***" + emailMatcher.group(3));
            emailMatcher.appendReplacement(sb, replacement);
        }
        emailMatcher.appendTail(sb);
        return sb.toString();
    }
}
