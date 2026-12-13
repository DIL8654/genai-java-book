package dev.handsonai.agent;

/**
 * What a tool may know that the model did NOT choose. The tenant comes from the signed-in customer, never from the
 * model's arguments, so a model that is tricked cannot ask for another tenant's data.
 */
public record ToolContext(String tenant, String runId) {}
