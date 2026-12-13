package dev.handsonai.agent;

/**
 * One member of the team: a name, a line that tells the router and the planner what it is for, and its own small set of
 * tools. A specialist is not a new kind of thing. It is the agent loop of chapter 11 with fewer tools and a narrower job.
 */
public record Specialist(String name, String description, ToolBox tools) {}
