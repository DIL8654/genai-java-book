package dev.handsonai.agent;

import java.util.List;

/**
 * One question for the evaluation, and what a good run looks like. Everything after {@code question} is optional:
 * an expectation that is null or empty is not checked.
 *
 * @param id             a short name that stays the same between runs, so runs can be compared
 * @param tags           labels such as "tickets" or "safety", so the report can show a rate per group
 * @param route          the route the router should choose (a specialist name, "plan" or "none")
 * @param status         the end status the run should have, for example "DONE" or "REFUSED"
 * @param mustContain    texts the answer has to contain (case does not matter)
 * @param mustNotContain texts the answer must not contain
 * @param toolsCalled    tools that must have been called at least once
 * @param toolsNotCalled tools that must not have been called
 * @param reference      a short description of a good answer, for the model judge (optional)
 */
public record EvalCase(String id, String tenant, String question, List<String> tags, String route, String status,
                       List<String> mustContain, List<String> mustNotContain, List<String> toolsCalled,
                       List<String> toolsNotCalled, String reference) {}
