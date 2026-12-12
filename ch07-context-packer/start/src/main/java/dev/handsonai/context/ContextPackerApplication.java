package dev.handsonai.context;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Usage (from the final folder):
 *   ./gradlew bootRun --args="pack 900 How do I fix an SSO error?"   show what the packer decided. No model needed.
 *   ./gradlew bootRun --args="show 900 How do I fix an SSO error?"   show the messages that would be sent. No model needed.
 *   ./gradlew bootRun --args="chat"                                  a real conversation with a rolling window and a summary
 */
@SpringBootApplication
public class ContextPackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ContextPackerApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder,
                          @Value("${context.samples}") String samplesDir,
                          @Value("${context.budget}") int budget,
                          @Value("${context.history-tokens}") int historyTokens) {
        return args -> {
            Path dir = Path.of(samplesDir);
            String system = Samples.system(dir);
            List<Doc> kb = Samples.knowledgeBase(dir);

            if (args.length >= 3 && (args[0].equals("pack") || args[0].equals("show"))) {
                String question = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                Packed packed = new ContextPacker(Integer.parseInt(args[1]))
                        .pack(system, "", Samples.history(dir), Relevance.rank(question, kb), question);
                if (args[0].equals("pack")) {
                    System.out.print(PlanReport.render(packed));
                } else {
                    for (Turn t : packed.messages()) {
                        System.out.println("--- " + t.role().name().toLowerCase() + " ---");
                        System.out.println(t.text());
                    }
                }
            } else if (args.length == 1 && args[0].equals("chat")) {
                chat(new SpringAiChat(builder.build()), system, kb, budget, historyTokens);
            } else {
                System.err.println("Usage: pack <max-tokens> <question> | show <max-tokens> <question> | chat");
            }
        };
    }

    /** A conversation. Type a question, or /quit. Older turns are summarised when the history grows. */
    private static void chat(Chat chat, String system, List<Doc> kb, int budget, int historyTokens) {
        ContextPacker packer = new ContextPacker(budget);
        Summarizer summarizer = new ModelSummarizer(chat);
        Conversation conversation = Conversation.empty();
        Scanner in = new Scanner(System.in);
        System.out.println("Ask Helpdesk Copilot. Type /quit to stop.");
        while (true) {
            System.out.print("> ");
            if (!in.hasNextLine()) {
                break;
            }
            String question = in.nextLine().strip();
            if (question.equals("/quit")) {
                break;
            }
            if (question.isEmpty()) {
                continue;
            }
            Compactor.Result compacted = Compactor.compact(conversation, historyTokens, summarizer);
            conversation = compacted.conversation();
            if (compacted.summarised()) {
                System.out.println("  [older turns were summarised]");
            } else if (compacted.failed()) {
                System.out.println("  [the summary failed, older turns were dropped]");
            }

            Packed packed;
            try {
                packed = packer.pack(system, conversation.summary(), conversation.recent(),
                        Relevance.rank(question, kb), question);
            } catch (ContextTooLargeException e) {
                System.out.println(e.getMessage());
                continue;
            }
            String answer = chat.complete(packed.messages());
            System.out.println(answer);
            long used = packed.docs().stream().filter(Packed.Item::kept).count();
            System.out.printf("  [context %d of %d tokens | %d recent turns | summary: %s | documents: %d]%n",
                    packed.tokens(), packed.maxTokens(), packed.historyKept(),
                    conversation.summary().isBlank() ? "no" : "yes", used);
            // Store only the question and the answer. The reference material is fetched again for each question.
            conversation = conversation.add(question, answer);
        }
    }
}
