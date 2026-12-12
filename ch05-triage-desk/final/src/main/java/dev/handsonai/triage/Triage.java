package dev.handsonai.triage;

import java.util.List;

/** What we want from the model: a small, typed record instead of free text. */
public record Triage(String category, String priority, String summary, boolean needsHuman, String customerId) {

    /** The only values the model may use. Code decides this list, not the model. */
    public static final List<String> CATEGORIES = List.of("billing", "bug", "access", "question", "other");
    public static final List<String> PRIORITIES = List.of("low", "normal", "high", "urgent");
    public static final int MAX_SUMMARY = 200;
}
