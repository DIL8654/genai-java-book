package dev.handsonai.builddoctor;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** Usage: ./gradlew bootRun --args="path/to/build.log" */
@SpringBootApplication
public class BuildDoctorApplication {

    public static void main(String[] args) {
        SpringApplication.run(BuildDoctorApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            if (args.length != 1 || !Files.exists(Path.of(args[0]))) {
                System.err.println("Usage: ./gradlew bootRun --args=\"<path-to-build-log>\"");
                return;
            }
            // Spring AI builds the client from application.properties.
            // Swap the endpoint and model there, and the rest of the code stays the same.
            Diagnoser doctor = new Diagnoser(builder.build());
            String log = Files.readString(Path.of(args[0]));

            System.out.println("Build Doctor\n");
            doctor.explain(log)
                    .doOnNext(System.out::print) // print each piece as soon as it arrives
                    .blockLast();
            System.out.println();
        };
    }
}
