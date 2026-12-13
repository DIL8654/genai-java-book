package dev.handsonai.agent;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The commands that only read files, so they need no model, no database and no tool server:
 * traces, trace-show, usage, health, sample, guard-report, redteam, cost-report, cache-clear and eval-compare. A wrong id or a missing file is one clear line, never a stack trace.
 */
public final class OfflineCommands {

    private OfflineCommands() {}

    private static int count(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("traces needs a number, not \"" + text + "\"");
        }
    }

    /** Always a plain new line, so that the output is the same on every system. */
    private static void line(PrintStream out, String text) {
        out.print(text + "\n");
    }

    /** @return true if the arguments were one of these commands (also when it ended with an error line), false if not */
    public static boolean run(String[] args, Path runsDir, ObsSettings obs, PrintStream out) {
        return run(args, runsDir, obs, GuardSettings.defaults(), out);
    }

    public static boolean run(String[] args, Path runsDir, ObsSettings obs, GuardSettings guard, PrintStream out) {
        return run(args, runsDir, obs, guard, TenantLimits.defaults(), out);
    }

    public static boolean run(String[] args, Path runsDir, ObsSettings obs, GuardSettings guard, TenantLimits limits, PrintStream out) {
        if (args.length == 0) {
            return false;
        }
        try {
            switch (args[0]) {
                case "traces" -> {
                    if (args.length > 2) {
                        return false;
                    }
                    int n = args.length == 2 ? count(args[1]) : 10;
                    List<Trace> all = TraceStore.readAll(runsDir.resolve(TraceStore.TRACES));
                    if (all.isEmpty()) {
                        line(out, "There are no traces yet: run the team once first.");
                    }
                    for (Trace t : all.subList(Math.max(0, all.size() - n), all.size())) {
                        line(out, TraceRender.summary(t));
                    }
                }
                case "trace-show" -> {
                    if (args.length != 2) {
                        return false;
                    }
                    List<Trace> all = new ArrayList<>(TraceStore.readAll(runsDir.resolve(TraceStore.TRACES)));
                    all.addAll(TraceStore.readAll(runsDir.resolve(TraceStore.EVAL_TRACES)));
                    out.print(TraceRender.render(TraceStore.find(all, args[1])));
                }
                case "usage" -> {
                    List<Trace> all = TraceStore.readAll(runsDir.resolve(TraceStore.TRACES));
                    if (all.isEmpty()) {
                        line(out, "There are no traces yet: run the team once first.");
                    } else {
                        out.print(Usage.render(Usage.byTenant(all, obs.rates())));
                    }
                }
                case "health" -> {
                    List<Trace> all = TraceStore.readAll(runsDir.resolve(TraceStore.TRACES));
                    int w = Math.max(1, obs.window());
                    int cut = Math.max(0, all.size() - w);
                    Health.Result now = Health.check(all.subList(cut, all.size()), obs.thresholds());
                    Health.Result before = cut == 0 ? null : Health.check(all.subList(Math.max(0, cut - w), cut), obs.thresholds());
                    out.print(Health.render(now, before, obs.thresholds()));
                }
                case "sample" -> {
                    if (args.length > 2) {
                        return false;
                    }
                    Path target = args.length == 2 ? Path.of(args[1]) : runsDir.resolve("sampled.jsonl");
                    List<Trace> picked = Sampler.pick(TraceStore.readAll(runsDir.resolve(TraceStore.TRACES)), obs.sampleEvery());
                    StringBuilder sb = new StringBuilder("# Drafts from real runs. They are NOT tests yet.\n"
                            + "# Read each one, add must_contain and must_not_contain, fix the route, then move it into your evaluation file.\n");
                    for (Trace t : picked) {
                        sb.append(Sampler.draft(t)).append('\n');
                    }
                    Files.createDirectories(target.toAbsolutePath().getParent());
                    Files.writeString(target, sb.toString());
                    long bad = picked.stream().filter(Trace::bad).count();
                    line(out, String.format(Locale.ROOT, "%d draft(s) written to %s (%d bad runs, %d others).", picked.size(), target, bad, picked.size() - bad));
                }
                case "redteam" -> {
                    if (args.length != 2) {
                        return false;
                    }
                    out.print(RedTeam.render(RedTeam.run(RedTeam.parse(Files.readString(Path.of(args[1]))), guard)));
                }
                case "cost-report" -> {
                    List<Trace> all = TraceStore.readAll(runsDir.resolve(TraceStore.TRACES));
                    out.print(CostReport.render(all, obs.rates()));
                }
                case "tenant-bill" -> {
                    java.time.LocalDate day;
                    try {
                        day = args.length > 1 ? java.time.LocalDate.parse(args[1]) : java.time.LocalDate.now(limits.zone());
                    } catch (java.time.format.DateTimeParseException e) {
                        throw new IllegalArgumentException("tenant-bill takes a day like 2026-12-11, not \"" + args[1] + "\"");
                    }
                    out.print(TenantBill.render(TraceStore.readAll(runsDir.resolve(TraceStore.TRACES)), day, limits, obs.rates()));
                }
                case "cache-clear" -> {
                    Path file = runsDir.resolve(ChatCache.FILE);
                    line(out, Files.deleteIfExists(file) ? "The answer cache is cleared." : "There was no answer cache.");
                }
                case "guard-report" -> {
                    List<Trace> all = TraceStore.readAll(runsDir.resolve(TraceStore.TRACES));
                    out.print(GuardReport.render(all));
                }
                case "eval-compare" -> {
                    if (args.length != 3) {
                        return false;
                    }
                    EvalReport base = EvalReport.fromJson(Files.readString(Path.of(args[1])));
                    EvalReport candidate = EvalReport.fromJson(Files.readString(Path.of(args[2])));
                    out.print(EvalCompare.render(EvalCompare.compare(base, candidate)));
                }
                default -> {
                    return false;
                }
            }
        } catch (IllegalArgumentException | IOException e) {
            line(out, "error: " + e.getMessage());
        }
        return true;
    }
}
