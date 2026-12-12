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
        // LAB: write the checks here (book section 5.9).
        //  - category: text, one of Triage.CATEGORIES
        //  - priority: text, one of Triage.PRIORITIES
        //  - summary: text, not blank, at most Triage.MAX_SUMMARY characters
        //  - needsHuman: a true or false value
        //  - customerId: missing or null, or text that matches c-1234 (c- and four digits)
        // Add one message per problem to `errors`, written so the model can fix it.
        // Helpers you can use: checkChoice and CUSTOMER_ID below.
        return errors;
    }

    private static void checkChoice(JsonNode node, String field, List<String> allowed, List<String> errors) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || !allowed.contains(value.asText())) {
            errors.add(field + " must be one of " + String.join(", ", allowed) + ".");
        }
    }
}
