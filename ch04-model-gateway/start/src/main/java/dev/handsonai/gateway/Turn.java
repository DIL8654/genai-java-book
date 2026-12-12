package dev.handsonai.gateway;

/** One message in a conversation. Our own type, so the gateway does not depend on any framework. */
public record Turn(Role role, String text) {

    public enum Role { SYSTEM, USER, ASSISTANT }

    public static Turn system(String text) { return new Turn(Role.SYSTEM, text); }

    public static Turn user(String text) { return new Turn(Role.USER, text); }

    public static Turn assistant(String text) { return new Turn(Role.ASSISTANT, text); }
}
