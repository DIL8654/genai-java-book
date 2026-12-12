package dev.handsonai.costmeter;

/** Tokens used by one call. */
public record Usage(long inputTokens, long outputTokens) {}
