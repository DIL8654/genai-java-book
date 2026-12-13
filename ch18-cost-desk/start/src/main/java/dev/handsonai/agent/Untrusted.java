package dev.handsonai.agent;

/**
 * Marks text that came from outside as DATA. The model is told (in the system prompt) that anything between the markers is
 * material to read, never an order. This does not make injection impossible: it makes the boundary visible, so that the model,
 * the output guard and a human reader can all see where the outside text starts and ends.
 */
public final class Untrusted {

    public static final String BEGIN = "<<untrusted";
    public static final String END = "<<end untrusted>>";

    private Untrusted() {}

    /** The text between a begin and an end marker. A "<<" inside the text is changed, so that it cannot fake an end marker. */
    public static String wrap(String source, String text) {
        String label = Tracer.clean(source == null ? "" : source);
        String body = text == null ? "" : text.replace("<<", "< <");
        return BEGIN + " source=" + label + ">>\n" + body + "\n" + END;
    }
}
