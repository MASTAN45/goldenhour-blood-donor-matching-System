package com.lifelink.chat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class FaqEngine {
    private static final Logger log = LoggerFactory.getLogger(FaqEngine.class);
    private static final Set<String> STOP_WORDS = Set.of(
        "i","me","my","we","our","you","your","the","a","an","is","am","are","was","were",
        "be","been","being","have","has","had","do","does","did","will","would","shall",
        "should","may","might","can","could","to","of","in","for","on","with","at","by",
        "from","it","its","this","that","these","those","and","but","or","not","no","so",
        "if","then","than","when","what","which","who","how","about","after","before","up",
        "out","just","also","very","too","all","any","some","each","every","both","few"
    );

    private List<ChatDtos.FaqEntry> entries = new ArrayList<>();

    @PostConstruct
    public void init() {
        try {
            InputStream is = new ClassPathResource("chat/faq.json").getInputStream();
            entries = new ObjectMapper().readValue(is, new TypeReference<>() {});
            log.info("Jaanu FAQ loaded: {} entries", entries.size());
        } catch (Exception e) {
            log.warn("Could not load chat/faq.json: {}", e.getMessage());
        }
    }

    public List<ChatDtos.FaqEntry> getAllEntries() {
        return Collections.unmodifiableList(entries);
    }

    public List<ChatDtos.FaqEntry> getEntriesForRole(String role) {
        String r = normalizeRole(role);
        return entries.stream()
            .filter(e -> e.roles() == null || e.roles().isEmpty() || e.roles().contains(r))
            .collect(Collectors.toList());
    }

    public record FaqMatch(ChatDtos.FaqEntry entry, int score) {}

    public FaqMatch findBest(String query, String role) {
        String normalizedQuery = normalizeText(query);
        List<String> tokens = tokenize(query);
        String r = normalizeRole(role);
        FaqMatch best = null;

        for (ChatDtos.FaqEntry e : entries) {
            if (e.roles() != null && !e.roles().isEmpty() && !e.roles().contains(r)) continue;
            int score = 0;

            String normalizedQuestion = normalizeText(e.question());
            if (!normalizedQuery.isEmpty() && normalizedQuery.equals(normalizedQuestion)) {
                score += 20;
            }

            // Keyword hits: multi-word phrases require full normalized query match (+10);
            // single words match stemmed tokens (+3).
            if (e.keywords() != null) {
                for (String kw : e.keywords()) {
                    String kwLower = normalizeText(kw);
                    if (kwLower.isEmpty()) continue;
                    if (kwLower.contains(" ")) {
                        if (normalizedQuery.contains(kwLower)) {
                            score += 10;
                        }
                    } else {
                        String kwStem = stem(kwLower);
                        if (tokens.stream().anyMatch(t -> t.equals(kwLower) || t.equals(kwStem) || t.contains(kwLower))) {
                            score += 3;
                        }
                    }
                }
            }
            // Question token overlap: 1 point each
            List<String> qTokens = tokenize(e.question());
            for (String qt : qTokens) {
                if (tokens.contains(qt)) score += 1;
            }
            if (best == null || score > best.score()) {
                best = new FaqMatch(e, score);
            }
        }
        return best;
    }

    private String normalizeText(String text) {
        if (text == null) return "";
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public List<String> getSuggestions(String role, int limit) {
        String r = normalizeRole(role);
        return entries.stream()
            .filter(e -> e.roles() == null || e.roles().isEmpty() || e.roles().contains(r))
            .limit(limit)
            .map(ChatDtos.FaqEntry::question)
            .collect(Collectors.toList());
    }

    public List<String> getRelated(ChatDtos.FaqEntry matched, String role, int limit) {
        String r = normalizeRole(role);
        String cat = matched.category();
        return entries.stream()
            .filter(e -> !e.id().equals(matched.id()))
            .filter(e -> e.roles() == null || e.roles().isEmpty() || e.roles().contains(r))
            .filter(e -> cat != null && cat.equals(e.category()))
            .limit(limit)
            .map(ChatDtos.FaqEntry::question)
            .collect(Collectors.toList());
    }

    private List<String> tokenize(String text) {
        if (text == null) return List.of();
        return Arrays.stream(text.toLowerCase().replaceAll("[^a-z0-9\\s]", "").split("\\s+"))
            .map(this::stem)
            .filter(t -> t.length() > 1 && !STOP_WORDS.contains(t))
            .collect(Collectors.toList());
    }

    private String stem(String word) {
        if (word.endsWith("ing") && word.length() > 5) return word.substring(0, word.length() - 3);
        if (word.endsWith("tion") && word.length() > 5) return word.substring(0, word.length() - 4);
        if (word.endsWith("ness") && word.length() > 5) return word.substring(0, word.length() - 4);
        if (word.endsWith("ment") && word.length() > 5) return word.substring(0, word.length() - 4);
        if (word.endsWith("ly") && word.length() > 4) return word.substring(0, word.length() - 2);
        if (word.endsWith("ed") && word.length() > 4) return word.substring(0, word.length() - 2);
        if (word.endsWith("er") && word.length() > 4) return word.substring(0, word.length() - 2);
        if (word.endsWith("es") && word.length() > 4) return word.substring(0, word.length() - 2);
        if (word.endsWith("s") && word.length() > 3) return word.substring(0, word.length() - 1);
        return word;
    }

    private String normalizeRole(String role) {
        if (role == null) return "donor";
        return switch (role.toUpperCase()) {
            case "DONOR" -> "donor";
            case "REQUESTER" -> "hospital";
            case "ADMIN" -> "admin";
            default -> "donor";
        };
    }
}
