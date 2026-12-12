package dev.handsonai.ingest;

/** One logical part of a document, found by a loader: a heading with its text, or one FAQ record. */
public record Section(String title, String text, String product) {}
