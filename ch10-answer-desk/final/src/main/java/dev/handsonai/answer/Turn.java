package dev.handsonai.answer;

/** One message in a conversation. */
public record Turn(Role role, String text) {}
