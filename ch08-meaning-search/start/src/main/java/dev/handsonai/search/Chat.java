package dev.handsonai.search;

import java.util.List;

/** The only thing the program needs from a chat model: messages in, text out. */
public interface Chat {
    String complete(List<Turn> messages);
}
