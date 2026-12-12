package dev.handsonai.context;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

/** The adapter to Spring AI: our turns in, Spring AI messages out. */
public final class SpringAiChat implements Chat {

    private final ChatClient client;

    public SpringAiChat(ChatClient client) {
        this.client = client;
    }

    @Override
    public String complete(List<Turn> messages) {
        List<Message> converted = messages.stream()
                .map(t -> switch (t.role()) {
                    case SYSTEM -> (Message) new SystemMessage(t.text());
                    case USER -> new UserMessage(t.text());
                    case ASSISTANT -> new AssistantMessage(t.text());
                })
                .toList();
        return client.prompt().messages(converted).call().content();
    }
}
