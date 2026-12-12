package dev.handsonai.context;

import java.util.List;

/** Turns older turns into a few lines. The real one asks a model. Tests use a fake. */
public interface Summarizer {
    String summarize(String previousSummary, List<Turn> older);
}
