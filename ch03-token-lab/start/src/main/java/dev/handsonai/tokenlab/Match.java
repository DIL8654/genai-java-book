package dev.handsonai.tokenlab;

/** One candidate and how close its meaning is to the query (1 is closest). */
record Match(String text, double score) {}
