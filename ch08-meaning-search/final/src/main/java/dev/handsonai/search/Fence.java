package dev.handsonai.search;

/** From chapter 7: untrusted text goes in a fence that the text cannot close. */
public final class Fence {

    private Fence() {}

    public static String wrap(String source, String text) {
        String label = source.replaceAll("[^A-Za-z0-9._#-]", "_");
        String safe = text.replaceAll("(?i)</\\s*untrusted", "<\\\\/untrusted");
        return "<untrusted source=\"" + label + "\">\n" + safe.strip() + "\n</untrusted>";
    }
}
