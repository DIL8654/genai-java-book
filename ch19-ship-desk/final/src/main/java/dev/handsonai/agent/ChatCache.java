package dev.handsonai.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Answers kept for a while. The one used longest ago goes first when the cache is full, and an answer older than the time
 * to live is never given. With a file, the cache lives from one run of the program to the next: the file holds one JSON line
 * for each answer, so IT HOLDS ANSWERS IN CLEAR TEXT. Treat it like the data it holds (private, short-lived, never committed).
 * A write that fails only prints a warning: the cache is an extra, and must never break a run.
 */
public final class ChatCache {

    /** The name of the file in the runs folder. */
    public static final String FILE = "chat-cache.jsonl";

    private record Entry(long storedAt, String value) {}

    private final int maxEntries;
    private final long ttlMillis;
    private final LongSupplier clock;
    private final Path file;
    private final Map<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    /** @param file where answers are kept between runs, or null for memory only */
    public ChatCache(int maxEntries, long ttlMillis, LongSupplier clock, Path file) {
        this.maxEntries = maxEntries;
        this.ttlMillis = ttlMillis;
        this.clock = clock;
        this.file = file;
        load();
    }

    public synchronized Optional<String> get(String key) {
        Entry e = entries.get(key);
        if (e == null) {
            return Optional.empty();
        }
        if (clock.getAsLong() - e.storedAt() >= ttlMillis) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(e.value());
    }

    public synchronized void put(String key, String value) {
        long now = clock.getAsLong();
        entries.put(key, new Entry(now, value));
        while (entries.size() > maxEntries) {
            String eldest = entries.keySet().iterator().next();
            entries.remove(eldest);
        }
        if (file != null) {
            try {
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.writeString(file, "{\"k\":" + JsonRpc.quote(key) + ",\"t\":" + now + ",\"v\":" + JsonRpc.quote(value) + "}\n",
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.err.println("warning: the answer cache could not be written (" + e.getMessage() + ")");
            }
        }
    }

    public synchronized int size() {
        return entries.size();
    }

    private void load() {
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(file)) {
                try {
                    if (MiniJson.parse(line) instanceof Map<?, ?> m && m.get("k") instanceof String k && m.get("v") instanceof String v
                            && m.get("t") instanceof Number t && clock.getAsLong() - t.longValue() < ttlMillis) {
                        entries.put(k, new Entry(t.longValue(), v));
                        while (entries.size() > maxEntries) {
                            entries.remove(entries.keySet().iterator().next());
                        }
                    }
                } catch (RuntimeException e) {
                    // a broken line is skipped: the cache only ever makes things faster
                }
            }
        } catch (IOException e) {
            System.err.println("warning: the answer cache could not be read (" + e.getMessage() + ")");
        }
    }
}
