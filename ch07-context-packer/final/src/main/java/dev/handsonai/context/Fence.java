package dev.handsonai.context;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Keeps untrusted text apart from your instructions.
 * {@link #wrap} puts it in a labelled fence. {@link #signals} looks for text that tries to give orders.
 * Neither is a lock. They lower the risk, and the report tells you when to look closer.
 */
public final class Fence {

    private static final List<Signal> SIGNALS = List.of(
            new Signal("ignore-previous", Pattern.compile("ignore\\s+(all\\s+|any\\s+|the\\s+)?(previous|prior|above)\\s+(instructions|rules|messages)")),
            new Signal("disregard-instructions", Pattern.compile("disregard\\s+.{0,30}instructions")),
            new Signal("role-change", Pattern.compile("you\\s+are\\s+now\\b")),
            new Signal("reveal-secrets", Pattern.compile("(reveal|print|show|send)\\s+.{0,40}(system\\s+prompt|password|api\\s+key|secret)")),
            new Signal("fake-system-tag", Pattern.compile("</?\\s*(system|assistant|instructions?)\\s*>")));

    private record Signal(String name, Pattern pattern) {}

    private Fence() {}

    /** The fenced text. A closing tag inside the text is broken, so the text cannot end its own fence early. */
    public static String wrap(String source, String text) {
        String label = source.replaceAll("[^A-Za-z0-9._-]", "_");
        String safe = text.replaceAll("(?i)</\\s*untrusted", "<\\\\/untrusted");
        return "<untrusted source=\"" + label + "\">\n" + safe.strip() + "\n</untrusted>";
    }

    /** Names of the warning patterns found in the text. Empty means none matched, not that the text is safe. */
    public static List<String> signals(String text) {
        String lower = text.toLowerCase();
        List<String> found = new ArrayList<>();
        for (Signal s : SIGNALS) {
            if (s.pattern().matcher(lower).find()) {
                found.add(s.name());
            }
        }
        return found;
    }
}
