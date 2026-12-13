package dev.handsonai.agent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

/** A transport for tests: every line the client sends is given to a function, which returns the lines the "server" answers with. */
final class FakeTransport implements McpTransport {

    final List<String> sent = new ArrayList<>();
    private final Deque<String> inbox = new ArrayDeque<>();
    private final Function<String, List<String>> server;

    FakeTransport(Function<String, List<String>> server) {
        this.server = server;
    }

    /** A server that never answers. */
    static FakeTransport silent() {
        return new FakeTransport(line -> List.of());
    }

    static String idOf(String line) {
        return JsonRpc.parse(line).id();
    }

    static String methodOf(String line) {
        return JsonRpc.parse(line).method();
    }

    @Override
    public void send(String line) {
        sent.add(line);
        inbox.addAll(server.apply(line));
    }

    @Override
    public String receive(long timeoutMillis) {
        return inbox.poll();
    }

    @Override
    public void close() {}
}
