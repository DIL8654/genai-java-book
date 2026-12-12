package dev.handsonai.search;

import java.util.ArrayList;
import java.util.List;

/** Cuts an article into pieces at paragraph breaks. Chapter 9 adds smarter ways to cut. */
public final class Chunker {

    private Chunker() {}

    /**
     * Split on blank lines, then join neighbouring paragraphs while the piece stays within {@code maxChars}.
     * A single paragraph longer than the limit is kept whole: we never cut in the middle of a paragraph.
     * The title is the first "# " heading, or the source name if there is none.
     */
    public static List<Chunk> split(String source, String markdown, int maxChars) {
        String title = source;
        List<String> paragraphs = new ArrayList<>();
        for (String p : markdown.strip().split("\\n\\s*\\n")) {
            String para = p.strip();
            if (para.isEmpty()) {
                continue;
            }
            if (para.startsWith("# ") && !para.contains("\n")) {
                title = para.substring(2).strip();
                continue;
            }
            paragraphs.add(para);
        }
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String para : paragraphs) {
            if (current.length() > 0 && current.length() + 2 + para.length() > maxChars) {
                chunks.add(new Chunk(source, chunks.size(), title, current.toString()));
                current.setLength(0);
            }
            if (current.length() > 0) {
                current.append("\n\n");
            }
            current.append(para);
        }
        if (current.length() > 0) {
            chunks.add(new Chunk(source, chunks.size(), title, current.toString()));
        }
        return chunks;
    }
}
