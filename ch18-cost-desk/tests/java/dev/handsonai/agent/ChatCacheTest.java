package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ChatCacheTest {

    @Test
    void anAnswerThatWasPutIsGivenBack() {
        ChatCache c = new ChatCache(10, 1000, () -> 0, null);
        assertThat(c.get("k").isPresent()).isFalse();
        c.put("k", "answer");
        assertThat(c.get("k").get()).isEqualTo("answer");
        assertThat(c.size()).isEqualTo(1);
    }

    @Test
    void anAnswerOlderThanTheTimeToLiveIsNotGiven() {
        AtomicLong now = new AtomicLong(0);
        ChatCache c = new ChatCache(10, 1000, now::get, null);
        c.put("k", "a");
        now.set(999);
        assertThat(c.get("k").isPresent()).isTrue();
        now.set(1000);
        assertThat(c.get("k").isPresent()).isFalse();
        assertThat(c.size()).isEqualTo(0);
    }

    @Test
    void theAnswerUsedLongestAgoGoesFirst() {
        ChatCache c = new ChatCache(2, 1000, () -> 0, null);
        c.put("a", "1");
        c.put("b", "2");
        c.get("a");
        c.put("c", "3");
        assertThat(c.get("b").isPresent()).isFalse();
        assertThat(c.get("a").isPresent()).isTrue();
        assertThat(c.get("c").isPresent()).isTrue();
    }

    @Test
    void aNewAnswerForTheSameKeyReplacesTheOldOne() {
        ChatCache c = new ChatCache(2, 1000, () -> 0, null);
        c.put("a", "1");
        c.put("a", "2");
        assertThat(c.get("a").get()).isEqualTo("2");
        assertThat(c.size()).isEqualTo(1);
    }

    @Test
    void answersLiveFromOneRunToTheNextThroughTheFile() throws Exception {
        Path file = Files.createTempDirectory("cache").resolve("c.jsonl");
        new ChatCache(10, 1000, () -> 5, file).put("k", "line one\nline \"two\"");

        ChatCache again = new ChatCache(10, 1000, () -> 6, file);

        assertThat(again.get("k").get()).isEqualTo("line one\nline \"two\"");
    }

    @Test
    void anExpiredAnswerIsNotLoadedAndABrokenLineIsSkipped() throws Exception {
        Path file = Files.createTempDirectory("cache").resolve("c.jsonl");
        Files.writeString(file, "{\"k\":\"old\",\"t\":0,\"v\":\"x\"}\nnot json\n{\"k\":\"new\",\"t\":900,\"v\":\"y\"}\n");

        ChatCache c = new ChatCache(10, 1000, () -> 1500, file);

        assertThat(c.get("old").isPresent()).isFalse();
        assertThat(c.get("new").get()).isEqualTo("y");
    }

    @Test
    void theLoadedCacheKeepsOnlyTheNewestAnswersThatFit() throws Exception {
        Path file = Files.createTempDirectory("cache").resolve("c.jsonl");
        Files.writeString(file, "{\"k\":\"a\",\"t\":1,\"v\":\"1\"}\n{\"k\":\"b\",\"t\":2,\"v\":\"2\"}\n{\"k\":\"c\",\"t\":3,\"v\":\"3\"}\n");

        ChatCache c = new ChatCache(2, 1000, () -> 10, file);

        assertThat(c.size()).isEqualTo(2);
        assertThat(c.get("a").isPresent()).isFalse();
    }

    @Test
    void aFileThatCannotBeWrittenOnlyWarns() throws Exception {
        Path dir = Files.createTempDirectory("cache");
        ChatCache c = new ChatCache(10, 1000, () -> 0, dir);
        c.put("k", "v");
        assertThat(c.get("k").get()).isEqualTo("v");
    }
}
