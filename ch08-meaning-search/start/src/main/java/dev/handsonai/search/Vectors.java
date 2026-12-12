package dev.handsonai.search;

/** The small amount of maths vector search needs. */
public final class Vectors {

    private Vectors() {}

    /** Cosine similarity: 1 means the same direction, 0 unrelated, -1 opposite. Zero vectors score 0. */
    public static double cosine(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("Vectors have different sizes: " + a.length + " and " + b.length);
        }
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            na += (double) a[i] * a[i];
            nb += (double) b[i] * b[i];
        }
        return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    /** The text form that pgvector reads: [0.1,0.2,0.3]. Always uses a dot, whatever the computer's language. */
    public static String toLiteral(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Float.toString(v[i]));
        }
        return sb.append(']').toString();
    }
}
