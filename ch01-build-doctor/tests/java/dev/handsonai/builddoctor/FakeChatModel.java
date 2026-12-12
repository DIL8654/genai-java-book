package dev.handsonai.builddoctor;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * A stand-in for a real model. It replays fixed text and records what it was sent,
 * so tests are free, fast and give the same result every time.
 */
final class FakeChatModel implements ChatModel {

    private final List<String> reply;
    final List<Prompt> sent = new ArrayList<>();

    FakeChatModel(String... reply) {
        this.reply = List.of(reply);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        sent.add(prompt);
        return response(String.join("", reply));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        sent.add(prompt);
        return Flux.fromIterable(reply).map(FakeChatModel::response);
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
