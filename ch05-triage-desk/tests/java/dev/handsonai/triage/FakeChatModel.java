package dev.handsonai.triage;

import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * A stand-in for a real model. It gives one fixed reply per call, in order
 * (the last reply repeats), and records every prompt it was sent.
 */
final class FakeChatModel implements ChatModel {

    private final List<String> replies;
    final List<Prompt> sent = new ArrayList<>();

    FakeChatModel(String... replies) {
        this.replies = List.of(replies);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        int index = Math.min(sent.size(), replies.size() - 1);
        sent.add(prompt);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(replies.get(index)))));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }
}
