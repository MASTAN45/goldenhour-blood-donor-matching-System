package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.email.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicLong;

@TestConfiguration
public class IntegrationTestConfig {
    
    private static final Logger log = LoggerFactory.getLogger(IntegrationTestConfig.class);
    
    /**
     * Test-only EmailSender that returns a fake provider ID so emails reach SENT status
     * instead of LOGGED_ONLY. This allows OutboxAuditContractTest to verify full email workflow.
     */
    @Bean
    @Primary
    public EmailSender testEmailSender() {
        return new EmailSender() {
            private final AtomicLong messageIdCounter = new AtomicLong(1);
            
            @Override
            public String send(String to, String subject, String htmlBody) {
                String messageId = "test-msg-" + messageIdCounter.getAndIncrement();
                log.info("[TEST EMAIL SENDER] to={} subject={} messageId={}", to, subject, messageId);
                return messageId;
            }
            
@Override
            public String providerName() {
                return "brevo";
            }
        };
    }
    
    @Bean
    public AuthHelper authHelper(MockMvc mvc, ObjectMapper json) {
        return new AuthHelper(mvc, json);
    }
    
    @Bean
    public TestData testData() {
        return new TestData();
    }
    
    @Bean
    public DbCleaner dbCleaner(JdbcTemplate jdbc, DataSource dataSource) {
        return new DbCleaner(jdbc, dataSource);
    }
}