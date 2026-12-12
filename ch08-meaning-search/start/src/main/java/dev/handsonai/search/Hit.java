package dev.handsonai.search;

/** A search result: the piece, and how close it is to the question (cosine similarity, higher is closer). */
public record Hit(Chunk chunk, double score) {}
