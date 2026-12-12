package dev.handsonai.costmeter;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;

/** The adapter to Spring AI. It reads the token counts that the provider reports in the response. */
public final class SpringAiCompletion implements Completion {

    private final ChatClient chat;

    public SpringAiCompletion(ChatClient chat) {
        this.chat = chat;
    }

    @Override
    public Result complete(String system, String user) {
        ChatResponse response = chat.prompt().system(system).user(user).call().chatResponse();
        String text = response.getResult().getOutput().getText();
        var usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
        Number in = usage == null ? null : usage.getPromptTokens();
        Number out = usage == null ? null : usage.getCompletionTokens();
        // Some servers report zero when they report nothing. Treat zero input as "not reported".
        boolean reported = in != null && out != null && in.longValue() > 0;
        return new Result(text, reported ? in.longValue() : null, reported ? out.longValue() : null);
    }
}
