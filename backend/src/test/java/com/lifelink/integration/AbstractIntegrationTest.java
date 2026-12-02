package com.lifelink.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.TimeUnit;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTestConfig.class)
@Timeout(value = 10, unit = TimeUnit.SECONDS)
public abstract class AbstractIntegrationTest {
    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected DbCleaner dbCleaner;
    @Autowired
    protected TestData testData;
    @Autowired
    protected AuthHelper authHelper;

    @BeforeEach
    public void cleanDatabase() {
        dbCleaner.clean();
    }
}