package dev.handsonai.answer;

/** What the gate decided about one search result: kept for the prompt, or dropped, and why. */
public record Decision(Hit hit, boolean kept, String reason) {}
