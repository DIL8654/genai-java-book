package dev.handsonai.agent;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/**
 * The settings of chapter 17.
 *
 * @param mode           "block" (stop what breaks a rule), "warn" (let it through, but record it) or "off"
 * @param maxArgChars    the longest value the model may pass to a tool
 * @param maxWrites      the most tools that change something (need approval) in ONE run
 * @param allowedHosts   hosts an answer may link to; a subdomain of an allowed host is allowed too
 * @param tenants        every customer name we know, so that an answer for one cannot name another
 */
public record GuardSettings(String mode, int maxArgChars, int maxWrites, List<String> allowedHosts, List<String> tenants) {

    public boolean on() {
        return !mode.equals("off");
    }

    public boolean blocks() {
        return mode.equals("block");
    }

    public static GuardSettings from(Function<String, String> get) {
        String mode = text(get, "guard.mode", "block").toLowerCase();
        if (!List.of("block", "warn", "off").contains(mode)) {
            throw new IllegalArgumentException("guard.mode must be block, warn or off, not \"" + mode + "\"");
        }
        return new GuardSettings(mode, number(get, "guard.max-arg-chars", 500), number(get, "guard.max-writes-per-run", 1),
                list(get, "guard.allowed-hosts", ""), list(get, "guard.tenants", "acme,globex"));
    }

    public static GuardSettings defaults() {
        return from(k -> null);
    }

    private static String text(Function<String, String> get, String key, String fallback) {
        String v = get.apply(key);
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    private static int number(Function<String, String> get, String key, int fallback) {
        String v = get.apply(key);
        if (v == null || v.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number, not \"" + v + "\"");
        }
    }

    private static List<String> list(Function<String, String> get, String key, String fallback) {
        return Arrays.stream(text(get, key, fallback).split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
