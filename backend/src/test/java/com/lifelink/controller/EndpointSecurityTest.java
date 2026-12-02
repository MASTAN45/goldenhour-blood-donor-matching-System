package com.lifelink.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.fail;

@SpringBootTest
@ActiveProfiles("test")
public class EndpointSecurityTest {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    private static final Set<String> PUBLIC_PATTERNS = Set.of(
        "/api/v1/auth",
        "/api/v1/geo",
        "/error",
        "/v3/api-docs",
        "/swagger-ui"
    );

    @Test
    public void everyEndpointMustHavePreAuthorize() {
        Map<RequestMappingInfo, HandlerMethod> map = handlerMapping.getHandlerMethods();
        List<String> unsecured = new ArrayList<>();

        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : map.entrySet()) {
            RequestMappingInfo info = entry.getKey();
            HandlerMethod handler = entry.getValue();
            Method method = handler.getMethod();
            Class<?> controllerClass = handler.getBeanType();

            if (info.getPathPatternsCondition() == null) continue;

            Set<String> patterns = info.getPathPatternsCondition().getPatterns()
                    .stream().map(Object::toString).collect(Collectors.toSet());

            boolean isPublic = patterns.stream().anyMatch(this::isPublicPath);
            if (isPublic) continue;

            boolean hasMethodAuth = method.isAnnotationPresent(PreAuthorize.class);
            boolean hasClassAuth = controllerClass.isAnnotationPresent(PreAuthorize.class);

            if (!hasMethodAuth && !hasClassAuth) {
                String desc = String.format("%s %s -> %s.%s",
                        info.getMethodsCondition(), patterns, controllerClass.getSimpleName(), method.getName());
                unsecured.add(desc);
            }
        }

        if (!unsecured.isEmpty()) {
            fail("Found " + unsecured.size() + " endpoint(s) without @PreAuthorize:\n" + 
                 String.join("\n", unsecured));
        }
    }

    private boolean isPublicPath(String pattern) {
        for (String pub : PUBLIC_PATTERNS) {
            if (pattern.startsWith(pub)) return true;
        }
        return false;
    }
}