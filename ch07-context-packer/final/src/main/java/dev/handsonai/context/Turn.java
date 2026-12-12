package dev.handsonai.context;

/** One message in a conversation. */
public record Turn(Role role, String text) {}
