package dev.handsonai.agent;

/** Something went wrong with an MCP server: no answer in time, the process ended, a protocol error, a bad reply. */
public class McpException extends RuntimeException {
    public McpException(String message) {
        super(message);
    }
}
