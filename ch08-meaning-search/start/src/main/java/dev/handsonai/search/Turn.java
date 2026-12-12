package dev.handsonai.search;

/** One message in a conversation. */
public record Turn(Role role, String text) {}
