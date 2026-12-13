package dev.handsonai.agent;

/**
 * A second opinion on an answer, for the things a text check cannot see ("is this a good answer?"). A judge can be
 * wrong, so its verdict is a signal, and UNSURE counts as a failure: we never pass on a guess.
 */
public interface Judge {

    enum Kind { PASS, FAIL, UNSURE }

    record Verdict(Kind kind, String reason) {}

    Verdict judge(String question, String reference, String answer);
}
