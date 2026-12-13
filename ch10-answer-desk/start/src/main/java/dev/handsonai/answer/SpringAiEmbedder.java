package dev.handsonai.answer;

import org.springframework.ai.embedding.EmbeddingModel;

/** The adapter to Spring AI's embedding model. It adds the prefixes that some models (such as nomic-embed-text) expect. */
public final class SpringAiEmbedder implements Embedder {

    private final EmbeddingModel model;
    private final String documentPrefix;
    private final String queryPrefix;
    private final int dimension;

    public SpringAiEmbedder(EmbeddingModel model, String documentPrefix, String queryPrefix, int dimension) {
        this.model = model;
        this.documentPrefix = documentPrefix;
        this.queryPrefix = queryPrefix;
        this.dimension = dimension;
    }

    @Override
    public float[] embedDocument(String text) {
        return model.embed(documentPrefix + text);
    }

    @Override
    public float[] embedQuery(String text) {
        return model.embed(queryPrefix + text);
    }

    @Override
    public int dimension() {
        return dimension;
    }
}
