package dev.handsonai.answer;

/** A chunk together with its embedding vector, ready to be stored. */
public record Piece(Chunk chunk, float[] vector) {}
