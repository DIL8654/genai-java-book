package dev.handsonai.agent;

/** One thing a guard noticed: the name of the rule that fired, and a short piece of text that shows why. */
public record Finding(String rule, String detail) {}
