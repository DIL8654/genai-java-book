package dev.handsonai.agent;

import java.util.ArrayDeque;
import java.util.Deque;

/** A transport that calls a server in the same process. No child process, no threads: the answer is ready when send returns. For tests and demos. */
public final class LoopbackTransport implements McpTransport {

    private final McpServer server;
    private final Deque<String> answers = new ArrayDeque<>();

    public LoopbackTransport(McpServer server) {
        this.server = server;
    }

    @Override
    public void send(String line) {
        String answer = server.handle(line);
        if (answer != null) {
            answers.add(answer);
        }
    }

    @Override
    public String receive(long timeoutMillis) {
        return answers.poll();
    }

    @Override
    public void close() {}
}
