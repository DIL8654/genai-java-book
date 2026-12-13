package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.List;

/**
 * Cuts the sections of a document into pieces of at most {@code maxChars} (a little more only when a single
 * sentence is longer). It never cuts inside a sentence, and it repeats a little of the end of a piece at the
 * start of the next one (the overlap), so an idea that crosses a boundary is whole in at least one piece.
 */
public final class Chunker {

    private record Unit(String text, boolean newParagraph) {}

    private Chunker() {}

    public static List<Chunk> split(String source, List<Section> sections, int maxChars, int overlapChars) {
        List<Chunk> chunks = new ArrayList<>();
        for (Section section : sections) {
            List<Unit> current = new ArrayList<>();
            for (Unit unit : units(section.text(), maxChars)) {
                if (!current.isEmpty() && length(current, unit) > maxChars) {
                    chunks.add(chunk(source, chunks.size(), section, current));
                    current = tail(current, overlapChars);
                    if (!current.isEmpty() && length(current, unit) > maxChars) {
                        current = new ArrayList<>();
                    }
                }
                current.add(unit);
            }
            if (!current.isEmpty()) {
                chunks.add(chunk(source, chunks.size(), section, current));
            }
        }
        return chunks;
    }

    /** Paragraphs. A paragraph longer than the limit becomes sentences. */
    private static List<Unit> units(String text, int maxChars) {
        List<Unit> units = new ArrayList<>();
        for (String paragraph : text.strip().split("\\n\\s*\\n")) {
            String p = paragraph.strip();
            if (p.isEmpty()) {
                continue;
            }
            if (p.length() <= maxChars) {
                units.add(new Unit(p, true));
                continue;
            }
            boolean first = true;
            for (String sentence : p.split("(?<=[.!?])\\s+")) {
                units.add(new Unit(sentence, first));
                first = false;
            }
        }
        return units;
    }

    /** The last units of a finished piece that fit in the overlap. */
    private static List<Unit> tail(List<Unit> units, int overlapChars) {
        List<Unit> out = new ArrayList<>();
        int total = 0;
        for (int i = units.size() - 1; i >= 0; i--) {
            total += units.get(i).text().length() + (out.isEmpty() ? 0 : 1);
            if (total > overlapChars) {
                break;
            }
            out.add(0, units.get(i));
        }
        return out;
    }

    private static int length(List<Unit> current, Unit next) {
        return join(current).length() + (next.newParagraph() ? 2 : 1) + next.text().length();
    }

    private static String join(List<Unit> units) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < units.size(); i++) {
            if (i > 0) {
                sb.append(units.get(i).newParagraph() ? "\n\n" : " ");
            }
            sb.append(units.get(i).text());
        }
        return sb.toString();
    }

    private static Chunk chunk(String source, int index, Section section, List<Unit> units) {
        return new Chunk(source, index, section.title(), join(units), section.product());
    }
}
