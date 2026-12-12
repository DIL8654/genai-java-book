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

        // 2. Build the request (instructions plus one user message) and
        // 3. stream the answer as it is generated. Temperature and length
        //    limits come from application.properties.
        return chat.prompt()
                .system(Prompts.INSTRUCTIONS)
                .user(Prompts.forLog(log))
                .stream()
                .content();
    }
}
