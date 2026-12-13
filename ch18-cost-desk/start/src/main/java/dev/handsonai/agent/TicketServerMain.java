package dev.handsonai.agent;

import java.io.BufferedReader;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * The ticket tools as a stand-alone MCP server, one process for one customer.
 *   java -cp ... dev.handsonai.agent.TicketServerMain SAMPLES_DIR TENANT
 * Standard output carries ONLY protocol messages. Anything else printed there would break the client, so logs go to
 * standard error. This class has no Spring in it, so nothing prints a banner.
 */
public final class TicketServerMain {

    private TicketServerMain() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            System.err.println("usage: TicketServerMain SAMPLES_DIR TENANT");
            System.exit(2);
        }
        TicketBook book = TicketBook.load(Path.of(args[0]).resolve("tickets.json"));
        McpServer server = new McpServer("fjordline-tickets",
                new ToolBox(List.of(Tools.lookupTicket(book), Tools.createTicket(book))), new ToolContext(args[1], "mcp"));
        System.err.println("fjordline-tickets MCP server ready for tenant " + args[1]);
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        server.serve(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)), out);
    }
}
