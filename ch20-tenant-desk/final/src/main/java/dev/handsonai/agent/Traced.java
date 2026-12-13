package dev.handsonai.agent;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Runs a team run inside a root span and hands the finished trace to a sink, also when the run throws. */
public final class Traced {

    private Traced() {}

    public static TeamResult run(Tracer tracer, String tenant, String question, Supplier<TeamResult> body, Consumer<Trace> sink) {
        String route = null;
        String status = "ERROR";
        try {
            TeamResult r = tracer.run("run", tenant, body);
            route = r.route();
            status = r.status().name();
            return r;
        } finally {
            sink.accept(tracer.finish(tenant, question, route, status));
        }
    }
}
