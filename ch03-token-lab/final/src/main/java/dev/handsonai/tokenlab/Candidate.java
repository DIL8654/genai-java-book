package dev.handsonai.tokenlab;

/** A piece of text and its vector, the list of numbers a model made for it. */
record Candidate(String text, float[] vector) {}
