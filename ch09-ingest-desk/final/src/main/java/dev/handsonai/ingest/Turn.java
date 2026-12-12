package dev.handsonai.ingest;

/** One message in a conversation. */
public record Turn(Role role, String text) {}
