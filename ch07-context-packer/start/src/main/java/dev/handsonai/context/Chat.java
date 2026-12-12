package dev.handsonai.context;

import java.util.List;

/** The only thing the program needs from a model: messages in, text out. */
public interface Chat {
    String complete(List<Turn> messages);
}
