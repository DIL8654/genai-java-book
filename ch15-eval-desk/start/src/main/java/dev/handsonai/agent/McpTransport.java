package dev.handsonai.agent;

/**
 * How lines get to and from an MCP server. Over stdio it is the standard input and output of a child process.
 * Tests use a loopback that calls a server in the same process.
 */
public interface McpTransport extends AutoCloseable {

    /** Sends one message (one line, no new line inside). */
    void send(String line);

    /** Waits at most this long for the next line. Returns null on timeout. Throws McpException if the server is gone. */
    String receive(long timeoutMillis);

    @Override
    void close();
}
