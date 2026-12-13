package dev.handsonai.agent;

import java.util.Map;

/**
 * One thing that happened in a run. {@code kind} is one of:
 * tool (a tool ran), final (the model finished), invalid (the reply could not be read), unknown (no such tool),
 * denied (a person said no), pending (waiting for a person), stop (a limit ended the run).
 */
public record StepRecord(int n, String kind, String raw, String tool, Map<String, String> args, String observation) {}
