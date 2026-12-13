package dev.handsonai.agent;

/** One piece of reference material for the prompt: a short label such as S1, and the text. The text is untrusted. */
public record Passage(String label, String text) {}
