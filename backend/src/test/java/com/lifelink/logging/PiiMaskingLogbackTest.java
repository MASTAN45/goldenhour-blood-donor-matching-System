package com.lifelink.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskingLogbackTest {

    @Test
    void masksEmailsPhonesTokensApiKeysAndPasswordsInFormattedLogOutput() throws Exception {
        LoggerContext context = new LoggerContext();
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("logback-spring.xml")) {
            assertThat(is).as("logback-spring.xml must exist on classpath").isNotNull();
            configurator.doConfigure(is);
        }

        PatternLayoutEncoder encoder = new PatternLayoutEncoder();
        encoder.setContext(context);
        encoder.setPattern("%d{yyyy-MM-dd HH:mm:ss.SSS} %-5level %logger{36} - %mask(%msg%ex)%n");
        encoder.start();

        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.setContext(context);
        listAppender.start();

        Logger logger = context.getLogger(PiiMaskingLogbackTest.class);
        logger.addAppender(listAppender);

        String rawEmail = "donor.alice@gmail.com";
        String rawPhone = "+91 9876543210";
        String rawPhoneBare = "9123456789";
        String rawJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NSJ9.signaturepart12345";
        String rawResetUrl = "https://goldenhour.app/reset-password#token=abc123456789supersecret";
        String rawBrevoKey = "xkeysib-1234567890abcdef1234567890abcdef";
        String rawPassword = "MySuperSecretPassword!9";

        logger.info("User {} phone={} mobile {} jwt=Bearer {} url={} key={} password={}",
                rawEmail, rawPhone, rawPhoneBare, rawJwt, rawResetUrl, rawBrevoKey, rawPassword);
        logger.info("Date 2026-11-28 status=200 requestId=42 ok");

        assertThat(listAppender.list).hasSize(2);
        String renderedSensitive = new String(encoder.encode(listAppender.list.get(0)), StandardCharsets.UTF_8);
        String renderedNormal = new String(encoder.encode(listAppender.list.get(1)), StandardCharsets.UTF_8);

        assertThat(renderedSensitive).doesNotContain(rawEmail);
        assertThat(renderedSensitive).doesNotContain("donor.alice");
        assertThat(renderedSensitive).doesNotContain("9876543210");
        assertThat(renderedSensitive).doesNotContain(rawPhoneBare);
        assertThat(renderedSensitive).doesNotContain(rawJwt);
        assertThat(renderedSensitive).doesNotContain("abc123456789supersecret");
        assertThat(renderedSensitive).doesNotContain(rawBrevoKey);
        assertThat(renderedSensitive).doesNotContain(rawPassword);
        assertThat(renderedSensitive).contains("d***@gmail.com");
        assertThat(renderedSensitive).contains("[REDACTED_PHONE]");
        assertThat(renderedSensitive).contains("[REDACTED_JWT]");
        assertThat(renderedSensitive).contains("[REDACTED_TOKEN]");
        assertThat(renderedSensitive).contains("[REDACTED_KEY]");

        assertThat(renderedNormal).contains("Date 2026-11-28 status=200 requestId=42 ok");
        context.stop();
    }
}
