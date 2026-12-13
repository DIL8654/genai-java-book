package dev.handsonai.agent;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The command {@code release-check <baseline.json> <candidate.json>}. It reads two evaluation reports, prints the
 * comparison of chapter 15 and then the decision of the {@link ReleaseGate}. It needs no model and no database, so a
 * build server can run it.
 */
public final class ReleaseCheck {

    private ReleaseCheck() {}

    /** @return 0 for go, 1 for no-go, 2 when a file could not be read (the exit codes a build server looks at) */
    public static int run(String baselineFile, String candidateFile, ReleaseSettings settings, PrintStream out) {
        EvalReport baseline;
        EvalReport candidate;
        try {
            baseline = EvalReport.fromJson(Files.readString(Path.of(baselineFile)));
            candidate = EvalReport.fromJson(Files.readString(Path.of(candidateFile)));
        } catch (IllegalArgumentException | IOException e) {
            out.print("error: " + e.getMessage() + "\n");
            return 2;
        }
        out.print(EvalCompare.render(EvalCompare.compare(baseline, candidate)));
        ReleaseGate.Decision d = ReleaseGate.decide(baseline, candidate, settings);
        for (String reason : d.reasons()) {
            out.print("no-go: " + reason + "\n");
        }
        out.print(d.go() ? "RELEASE: GO\n" : "RELEASE: NO-GO (" + d.reasons().size() + " reason(s))\n");
        return d.go() ? 0 : 1;
    }
}
