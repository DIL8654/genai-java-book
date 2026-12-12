package dev.handsonai.triage;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Usage:
 *   ./gradlew bootRun --args="triage samples/ticket-sso.txt"   typed answer only
 *   ./gradlew bootRun --args="reply  samples/ticket-sso.txt"   typed answer, then a draft reply using tools
 */
@SpringBootApplication
public class TriageDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(TriageDeskApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder, ChatModel model, ToolCallingManager toolManager,
                          @Value("${triage.tool-model}") String toolModel,
                          @Value("${triage.max-steps}") int maxSteps) {
        return args -> {
            if (args.length != 2 || !Files.exists(Path.of(args[1]))
                    || !(args[0].equals("triage") || args[0].equals("reply"))) {
                System.err.println("Usage: ./gradlew bootRun --args=\"<triage|reply> <ticket-file>\"");
                return;
            }
            String ticket = Files.readString(Path.of(args[1]));

            TriageOutcome outcome = new TriageService(builder.build()).triage(ticket);
            System.out.println("Triage (" + outcome.attempts() + " model call"
                    + (outcome.attempts() == 1 ? "" : "s") + "):");
            System.out.println("  " + outcome.triage());

            if (args[0].equals("reply")) {
                TicketTools tools = new TicketTools();
                String draft = new ReplyDrafter(model, toolManager, tools, toolModel, maxSteps)
                        .draft(ticket, outcome.triage());
                System.out.println("\nTools the model called: " + tools.calls());
                System.out.println("\nDraft reply:\n" + draft);
            }
        };
    }
}
