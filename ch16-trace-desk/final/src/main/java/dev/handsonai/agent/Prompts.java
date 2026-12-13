package dev.handsonai.agent;

/** The four instruction texts of the team, read from the samples folder. */
public record Prompts(String router, String planner, String writer, String specialist) {}
