package dev.handsonai.gateway;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;

/**
 * The adapter between our gateway and Spring AI. It does two jobs: turn our {@link Turn}s into
 * Spring AI messages, and turn Spring's errors into our {@link ModelCallException}.
 */
final class SpringAiPort implements ModelPort {

    private final ChatClient client;

    SpringAiPort(ChatClient client) {
        this.client = client;
    }

    @Override
    public String call(List<Turn> conversation) {
        try {
            return client.prompt().messages(toMessages(conversation)).call().content();
        } catch (RuntimeException e) {
            throw translate(e);
        }
    }

    @Override
    public Flux<String> stream(List<Turn> conversation) {
        return client.prompt().messages(toMessages(conversation)).stream().content()
                .onErrorMap(RuntimeException.class, SpringAiPort::translate);
    }

    private static List<Message> toMessages(List<Turn> conversation) {
        return conversation.stream()
                .map(t -> switch (t.role()) {
                    case SYSTEM -> (Message) new SystemMessage(t.text());
                    case USER -> new UserMessage(t.text());
                    case ASSISTANT -> new AssistantMessage(t.text());
                })
                .toList();
    }

    /** Find an HTTP status anywhere in the chain of causes. If there is none, keep the original error. */
    private static RuntimeException translate(RuntimeException e) {
        for (Throwable c = e; c != null; c = c.getCause()) {
            if (c instanceof RestClientResponseException r) {
                return new ModelCallException(r.getStatusCode().value(), r.getMessage(), e);
            }
            if (c instanceof WebClientResponseException w) {
                return new ModelCallException(w.getStatusCode().value(), w.getMessage(), e);
            }
        }
        return e;
    }
}
