package dev.handsonai.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads a JSON file of FAQ records: [{"question": "...", "answer": "...", "product": "cloud"}, ...].
 * One record becomes one section. The question is the title, and the answer is the text.
 */
public final class JsonLoader {

    private JsonLoader() {}

    public static List<Section> sections(String source, String json) {
        Object root = MiniJson.parse(json);
        if (!(root instanceof List<?> records)) {
            throw new IllegalArgumentException(source + ": expected a JSON array of records");
        }
        List<Section> out = new ArrayList<>();
        int n = 0;
        for (Object item : records) {
            n++;
            if (!(item instanceof Map<?, ?> record)) {
                throw new IllegalArgumentException(source + ": record " + n + " is not an object");
            }
            String question = text(record.get("question"));
            String answer = text(record.get("answer"));
            if (question.isEmpty() || answer.isEmpty()) {
                throw new IllegalArgumentException(source + ": record " + n + " needs a question and an answer");
            }
            String product = text(record.get("product"));
            out.add(new Section(question, answer, product.isEmpty() ? MarkdownLoader.DEFAULT_PRODUCT : product));
        }
        return out;
    }

    private static String text(Object o) {
        return o instanceof String s ? s.strip() : "";
    }
}
