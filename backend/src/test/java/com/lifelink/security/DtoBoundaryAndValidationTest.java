package com.lifelink.security;

import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Control 06 (DTO boundary):
 * 1) No @RestController accepts or returns a JPA @Entity (even wrapped in ResponseEntity/List/Page/Optional).
 * 2) DTO request/response payloads use records or primitives/standard value types, not persistence entities.
 */
class DtoBoundaryAndValidationTest {

    @Test
    void noRestControllerAcceptsOrReturnsJpaEntity() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        Set<BeanDefinition> defs = scanner.findCandidateComponents("com.lifelink");
        assertThat(defs).isNotEmpty();

        List<String> violations = new ArrayList<>();
        for (BeanDefinition def : defs) {
            Class<?> controllerClass = Class.forName(def.getBeanClassName());
            for (Method m : controllerClass.getDeclaredMethods()) {
                if (!Modifier.isPublic(m.getModifiers()) || !isHandlerMethod(m)) {
                    continue;
                }
                checkTypeNoEntity(m.getGenericReturnType(),
                        controllerClass.getSimpleName() + "." + m.getName() + "() return",
                        violations);
                for (Parameter p : m.getParameters()) {
                    if (p.isAnnotationPresent(RequestBody.class)) {
                        checkTypeNoEntity(p.getParameterizedType(),
                                controllerClass.getSimpleName() + "." + m.getName() + "(" + p.getName() + ")",
                                violations);
                    }
                }
            }
        }

        assertThat(violations)
                .as("Controllers must exchange DTO records/views, never JPA @Entity types")
                .isEmpty();
    }

    private boolean isHandlerMethod(Method m) {
        return m.isAnnotationPresent(RequestMapping.class)
                || m.isAnnotationPresent(GetMapping.class)
                || m.isAnnotationPresent(PostMapping.class)
                || m.isAnnotationPresent(PutMapping.class)
                || m.isAnnotationPresent(PatchMapping.class)
                || m.isAnnotationPresent(DeleteMapping.class);
    }

    private void checkTypeNoEntity(Type type, String location, List<String> violations) {
        if (type instanceof Class<?> clazz) {
            if (clazz.isAnnotationPresent(Entity.class)) {
                violations.add(location + " exposes JPA @Entity " + clazz.getSimpleName());
            }
            if (clazz.isArray()) {
                checkTypeNoEntity(clazz.getComponentType(), location, violations);
            }
        } else if (type instanceof ParameterizedType pt) {
            checkTypeNoEntity(pt.getRawType(), location, violations);
            for (Type arg : pt.getActualTypeArguments()) {
                checkTypeNoEntity(arg, location, violations);
            }
        } else if (type instanceof WildcardType wt) {
            for (Type upper : wt.getUpperBounds()) {
                checkTypeNoEntity(upper, location, violations);
            }
            for (Type lower : wt.getLowerBounds()) {
                checkTypeNoEntity(lower, location, violations);
            }
        }
    }
}
