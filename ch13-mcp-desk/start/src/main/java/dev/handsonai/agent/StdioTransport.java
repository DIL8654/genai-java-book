package dev.handsonai.agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * The stdio transport of MCP: the client starts the server as a child process, writes one JSON message per line to its
 * standard input and reads one per line from its standard output. The server's standard error goes to ours, for logs.
 * A reader thread puts the lines in a queue, so that {@link #receive} can give up after a timeout.
 */
public final class StdioTransport implements McpTransport {

    private static final String END = "\u0000end";

    private final Process process;
    private final Writer toServer;
    private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();

    public StdioTransport(List<String> command) {
        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
            this.process = pb.start();
        } catch (IOException e) {
            throw new McpException("could not start the MCP server (" + String.join(" ", command) + "): " + e.getMessage());
        }
        this.toServer = new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8);
        Thread reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    lines.add(line);
                }
            } catch (IOException ignored) {
                // the process ended
            } finally {
                lines.add(END);
            }
        }, "mcp-stdout-reader");
        reader.setDaemon(true);
        reader.start();
    }

    @Override
    public void send(String line) {
        if (line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0) {
            throw new McpException("a message must not contain a new line");
        }
        try {
            toServer.write(line);
            toServer.write('\n');
            toServer.flush();
        } catch (IOException e) {
            throw new McpException("the MCP server process is not reading: " + e.getMessage());
        }
    }

    @Override
    public String receive(long timeoutMillis) {
        try {
            String line = lines.poll(timeoutMillis, TimeUnit.MILLISECONDS);
            if (END.equals(line)) {
                lines.add(END);
                throw new McpException("the MCP server process ended");
            }
            return line;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new McpException("interrupted while waiting for the MCP server");
        }
    }

    @Override
    public void close() {
        try {
            toServer.close();
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroy();
            }
        } catch (IOException | InterruptedException e) {
            process.destroy();
        }
    }
}
