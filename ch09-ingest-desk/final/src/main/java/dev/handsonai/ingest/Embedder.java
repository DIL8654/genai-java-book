package dev.handsonai.ingest;

/**
 * Turns text into a vector. Documents and questions are embedded in two ways, because some models are
 * trained to expect a different prefix for each. Vectors from different models can never be compared.
 */
public interface Embedder {

    float[] embedDocument(String text);

    float[] embedQuery(String text);

    /** How many numbers each vector has. The database column must have the same size. */
    int dimension();
}
