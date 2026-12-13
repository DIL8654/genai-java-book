package dev.handsonai.agent;

/** The thing under test: given a case, run it and say what happened. In the program this is the team. */
public interface EvalSystem {
    Observed run(EvalCase c);
}
