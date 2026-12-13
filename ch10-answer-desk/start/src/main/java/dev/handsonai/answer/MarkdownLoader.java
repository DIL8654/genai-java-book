package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads Markdown. A section starts at each heading (# to ###) and runs to the next one.
 * The title of a section is its heading path, such as "Export your data and its limits > Timing".
 * An optional front matter block at the top ("---", lines like "product: cloud", "---") sets the product.
 */
public final class MarkdownLoader {

    public static final String DEFAULT_PRODUCT = "general";

    private MarkdownLoader() {}

    public static List<Section> sections(String source, String markdown) {
        String text = markdown.replace("\r\n", "\n");
        Map<String, String> meta = new LinkedHashMap<>();
        if (text.startsWith("---\n")) {
            int end = text.indexOf("\n---", 4);
            if (end > 0) {
                for (String line : text.substring(4, end).split("\n")) {
                    int colon = line.indexOf(':');
                    if (colon > 0) {
                        meta.put(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
                    }
                }
                int after = text.indexOf('\n', end + 1);
                text = after < 0 ? "" : text.substring(after + 1);
            }
        }
        String product = meta.getOrDefault("product", DEFAULT_PRODUCT);

        List<Section> out = new ArrayList<>();
        String[] path = new String[3];
        StringBuilder body = new StringBuilder();
        boolean inCode = false;
        for (String line : text.split("\n", -1)) {
            if (line.startsWith("```")) {
                inCode = !inCode;
            }
            int level = inCode ? 0 : headingLevel(line);
            if (level > 0) {
                flush(out, source, path, body, product);
                path[level - 1] = line.substring(level + 1).strip();
                for (int i = level; i < path.length; i++) {
                    path[i] = null;
                }
            } else {
                body.append(line).append('\n');
            }
        }
        flush(out, source, path, body, product);
        return out;
    }

    /** 1 to 3 for "# ", "## ", "### "; 0 for any other line. */
    static int headingLevel(String line) {
        for (int level = 1; level <= 3; level++) {
            if (line.startsWith("#".repeat(level) + " ")) {
                return level;
            }
        }
        return 0;
    }

    private static void flush(List<Section> out, String source, String[] path, StringBuilder body, String product) {
        String text = body.toString().strip();
        body.setLength(0);
        if (text.isEmpty()) {
            return;
        }
        List<String> parts = new ArrayList<>();
        for (String p : path) {
            if (p != null) {
                parts.add(p);
            }
        }
        out.add(new Section(parts.isEmpty() ? source : String.join(" > ", parts), text, product));
    }
}
