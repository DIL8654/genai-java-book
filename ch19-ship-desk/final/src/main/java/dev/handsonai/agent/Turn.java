package dev.handsonai.agent;

/** One message in a conversation. */
public record Turn(Role role, String text) {}
