package dev.handsonai.triage;

/** A valid Triage, and how many model calls it took (1 or 2). */
public record TriageOutcome(Triage triage, int attempts) {}
