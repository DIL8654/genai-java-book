package dev.handsonai.builddoctor;

import org.springframework.ai.chat.client.ChatClient;
import reactor.core.publisher.Flux;

/**
 * Turns a raw build log into an explanation, streamed piece by piece.
 * Depends only on ChatClient, so tests can pass a fake model and the app
 * can pass any real provider.
 */
public final class Diagnoser {

    private final ChatClient chat;
    private final int maxLines;

    public Diagnoser(ChatClient chat) {
        this(chat, 200);
    }

    public Diagnoser(ChatClient chat, int maxLines) {
        this.chat = chat;
        this.maxLines = maxLines;
    }

    public Flux<String> explain(String rawLog) {
        // 1. Prepare the data: keep the end of the log, then hide secrets.
        String log = SecretMasker.hide(LogTrimmer.keepLast(rawLog, maxLines));

        // TODO (lab step 3): send the instructions and the log, and stream the answer.
        // See chapter 1, section 1.10, or ../final for the finished code.
        return Flux.error(new UnsupportedOperationException("TODO: lab step 3, log has " + log.length() + " chars"));
    }
}
