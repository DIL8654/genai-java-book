package dev.handsonai.ingest;

import java.util.List;

/** A document after loading: its name, a hash of its content, and its sections. */
public record Doc(String source, String contentHash, List<Section> sections) {}
