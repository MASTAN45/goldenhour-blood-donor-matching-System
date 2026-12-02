package com.lifelink.security;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Static verification (Control 03): ensures all @Query, native queries, and JPA/JDBC calls
 * use parameterized bindings only and never concatenate variables or interpolate expressions into SQL/JPQL.
 */
class QueryParameterSafetyTest {

    private static final Pattern DYNAMIC_QUERY_CALL = Pattern.compile(
            "(createNativeQuery|createQuery|JdbcTemplate|NamedParameterJdbcTemplate|jdbcTemplate)\\s*\\(([^;)]*)\\)",
            Pattern.DOTALL
    );

    private static final Pattern QUERY_ANNOTATION = Pattern.compile(
            "@Query\\s*\\((.*?)\\)\\s*(?:@\\w+(?:\\([^)]*\\))?\\s*)*(?:int|long|boolean|void|Optional|List|Page|[A-Z]\\w*(?:<[^>]+>)?)\\s+\\w+\\s*\\(",
            Pattern.DOTALL
    );

    @Test
    void allQueriesUseBindParametersWithoutStringConcatenationOrInterpolation() throws IOException {
        Path mainJava = Path.of("src/main/java");
        assertThat(mainJava).exists();

        List<String> violations = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(mainJava)) {
            List<Path> javaFiles = walk.filter(p -> p.toString().endsWith(".java")).toList();
            for (Path file : javaFiles) {
                String content = Files.readString(file);

                Matcher dynMatcher = DYNAMIC_QUERY_CALL.matcher(content);
                while (dynMatcher.find()) {
                    String args = dynMatcher.group(2);
                    if (args.contains("+") || args.contains("${") || args.contains("String.format")) {
                        violations.add(file + " -> dynamic query call with concatenation/format: " + args);
                    }
                }

                Matcher queryMatcher = QUERY_ANNOTATION.matcher(content);
                while (queryMatcher.find()) {
                    String body = queryMatcher.group(1);
                    // Only string literals may be concatenated inside @Query(...) (e.g., "SELECT ..." + " FROM ...").
                    // Strip all quoted string literals first, then ensure no '+' or '${' or identifier concatenation remains.
                    String withoutQuotedStrings = body.replaceAll("\"([^\"\\\\]|\\\\.)*\"", "\"STR\"");
                    if (withoutQuotedStrings.contains("${") || withoutQuotedStrings.contains("String.format")) {
                        violations.add(file + " -> @Query interpolation/format: " + body);
                    }
                    // Verify '+' only joins "STR" literals: after stripping ("STR" + )* "STR", no bare '+' remains
                    String collapsedLiterals = withoutQuotedStrings.replaceAll("\"STR\"(?:\\s*\\+\\s*\"STR\")*", "\"STR\"");
                    if (collapsedLiterals.contains("+")) {
                        violations.add(file + " -> @Query concatenates non-literal expression: " + body);
                    }
                }
            }
        }

        assertThat(violations)
                .as("All SQL/JPQL queries must bind parameters and never concatenate variables")
                .isEmpty();
    }
}
