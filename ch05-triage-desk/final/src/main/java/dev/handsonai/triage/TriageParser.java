package dev.handsonai.triage;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Turns the model's text into a checked Triage.
 * Models often wrap JSON in prose or code fences, so we cut the object out first.
 * Then we check every field. We never trust the model to follow the shape.
 */
public final class TriageParser {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern CUSTOMER_ID = Pattern.compile("c-\\d{4}");

    private TriageParser() {}

    public static ParseResult parse(String modelText) {
        String json = extractJson(modelText);
        if (json == null) {
            return ParseResult.failed("No JSON object found in the reply.");
        }
        JsonNode node;
        try {
            node = JSON.readTree(json);
        } catch (JsonProcessingException e) {
            return ParseResult.failed("The reply is not valid JSON: " + e.getOriginalMessage());
        }
        if (node == null || !node.isObject()) {
            return ParseResult.failed("The reply must be one JSON object.");
        }
        List<String> errors = validate(node);
        if (!errors.isEmpty()) {
            return new ParseResult(null, errors);
        }
        String customerId = node.path("customerId").isNull() || node.path("customerId").isMissingNode()
                ? null
                : node.get("customerId").asText();
        Triage triage = new Triage(
                node.get("category").asText(),
                node.get("priority").asText(),
                node.get("summary").asText().strip(),
                node.get("needsHuman").asBoolean(),
                customerId);
        return new ParseResult(triage, List.of());
    }

    /** From the first { to the last }. Anything around it (prose, ```json fences) is dropped. */
    static String extractJson(String text) {
        if (text == null) {
            return null;
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        return start >= 0 && end > start ? text.substring(start, end + 1) : null;
    }

    /** The rules. Each problem is a sentence the model can read and fix. */
    static List<String> validate(JsonNode node) {
        List<String> errors = new ArrayList<>();
        // One message per problem, written so the model can read it and fix it.
        checkChoice(node, "category", Triage.CATEGORIES, errors);
        checkChoice(node, "priority", Triage.PRIORITIES, errors);
        JsonNode summary = node.path("summary");
        if (!summary.isTextual() || summary.asText().isBlank()) {
            errors.add("summary must be a non-empty string.");
        } else if (summary.asText().strip().length() > Triage.MAX_SUMMARY) {
            errors.add("summary must be at most " + Triage.MAX_SUMMARY + " characters.");
        }
        if (!node.path("needsHuman").isBoolean()) {
            errors.add("needsHuman must be true or false (not a string).");
        }
        JsonNode id = node.path("customerId");
        if (!id.isMissingNode() && !id.isNull()
                && !(id.isTextual() && CUSTOMER_ID.matcher(id.asText()).matches())) {
            errors.add("customerId must be null or look like c-1234.");
        }
        return errors;
    }

    private static void checkChoice(JsonNode node, String field, List<String> allowed, List<String> errors) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || !allowed.contains(value.asText())) {
            errors.add(field + " must be one of " + String.join(", ", allowed) + ".");
        }
    }
}
