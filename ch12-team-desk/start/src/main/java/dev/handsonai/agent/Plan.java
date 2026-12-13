package dev.handsonai.agent;

import java.util.List;

/** A plan is data: a list of steps, each given to one specialist. Code can read it, check it, show it and save it. */
public record Plan(List<Step> steps) {

    /** @param specialist the name of the specialist that does this step; @param task what it must do, in one sentence */
    public record Step(String specialist, String task) {}
}
