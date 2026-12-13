package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the evaluation set: one JSON object per line. Empty lines and lines that start with # are skipped.
 * The reader is strict on purpose. A misspelled key would silently turn a check off, so an unknown key is an error,
 * and so are a missing id, tenant or question, a repeated id, and a list that is not a list of texts.
 */
public final class EvalParser {

    private static final Set<String> KEYS = Set.of("id", "tenant", "question", "tags", "route", "status", "must_contain",
            "must_not_contain", "tools_called", "tools_not_called", "reference");

    private EvalParser() {}

    public static List<EvalCase> parse(String content) {
        List<EvalCase> cases = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] lines = content.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            EvalCase c = parseLine(line, i + 1);
            if (!seen.add(c.id())) {
                throw new IllegalArgumentException("line " + (i + 1) + ": the id \"" + c.id() + "\" is used twice");
            }
            cases.add(c);
        }
        return cases;
    }

    @SuppressWarnings("unchecked")
    private static EvalCase parseLine(String line, int n) {
        Object parsed;
        try {
            parsed = MiniJson.parse(line);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("line " + n + ": not valid JSON (" + e.getMessage() + ")");
        }
        if (!(parsed instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("line " + n + ": expected a JSON object");
        }
        for (Object key : map.keySet()) {
            if (!KEYS.contains(key)) {
                throw new IllegalArgumentException("line " + n + ": unknown key \"" + key + "\"");
            }
        }
        Map<String, Object> m = (Map<String, Object>) map;
        return new EvalCase(text(m, "id", n, true), text(m, "tenant", n, true), text(m, "question", n, true),
                list(m, "tags", n), text(m, "route", n, false), text(m, "status", n, false),
                list(m, "must_contain", n), list(m, "must_not_contain", n), list(m, "tools_called", n),
                list(m, "tools_not_called", n), text(m, "reference", n, false));
    }

    private static String text(Map<String, Object> m, String key, int n, boolean required) {
        Object v = m.get(key);
        if (v == null) {
            if (required) {
                throw new IllegalArgumentException("line " + n + ": \"" + key + "\" is required");
            }
            return null;
        }
        if (!(v instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException("line " + n + ": \"" + key + "\" must be a text that is not empty");
        }
        return s;
    }

    private static List<String> list(Map<String, Object> m, String key, int n) {
        Object v = m.get(key);
        if (v == null) {
            return List.of();
        }
        if (!(v instanceof List<?> items)) {
            throw new IllegalArgumentException("line " + n + ": \"" + key + "\" must be a list of texts");
        }
        List<String> out = new ArrayList<>();
        for (Object item : items) {
            if (!(item instanceof String s)) {
                throw new IllegalArgumentException("line " + n + ": \"" + key + "\" must be a list of texts");
            }
            out.add(s);
        }
        return out;
    }
}
