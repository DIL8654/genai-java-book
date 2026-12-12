package dev.handsonai.gateway;

import java.util.List;
import reactor.core.publisher.Flux;

/** What the gateway needs from a model: send a conversation, get text back, whole or streamed. */
interface ModelPort {

    String call(List<Turn> conversation);

    Flux<String> stream(List<Turn> conversation);
}
