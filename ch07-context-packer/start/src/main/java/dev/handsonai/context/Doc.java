package dev.handsonai.context;

/** A piece of reference material, such as a help article. Its text is untrusted. */
public record Doc(String name, String text) {}
