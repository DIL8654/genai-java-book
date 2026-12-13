package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonRpcTest {

    @Test
    void quoteEscapesQuotesBackslashesAndNewLines() {
        assertThat(JsonRpc.quote("a\"b\\c\nd\te")).isEqualTo("\"a\\\"b\\\\c\\nd\\te\"");
    }

    @Test
    void quoteEscapesOtherControlCharacters() {
        assertThat(JsonRpc.quote("x\u0001y")).isEqualTo("\"x\\u0001y\"");
    }

    @Test
    void aMessageIsOneLineEvenWhenTheTextHasNewLines() {
        String line = JsonRpc.result("1", "{\"text\":" + JsonRpc.quote("one\ntwo\r\nthree") + "}");

        assertThat(line).doesNotContain("\n").doesNotContain("\r");
    }

    @Test
    void aRequestCanBeBuiltAndReadBack() {
        JsonRpc.Message m = JsonRpc.parse(JsonRpc.request(7, "tools/call", "{\"name\":\"x\"}"));

        assertThat(m.isRequest()).isTrue();
        assertThat(m.id()).isEqualTo("7");
        assertThat(m.method()).isEqualTo("tools/call");
        assertThat(m.params().get("name")).isEqualTo("x");
    }

    @Test
    void aNotificationHasNoId() {
        JsonRpc.Message m = JsonRpc.parse(JsonRpc.notification("notifications/initialized"));

        assertThat(m.isNotification()).isTrue();
        assertThat(m.id()).isNull();
    }

    @Test
    void aResponseHasAnIdAndAResultOrAnError() {
        JsonRpc.Message ok = JsonRpc.parse(JsonRpc.result("3", "{\"a\":1}"));
        JsonRpc.Message bad = JsonRpc.parse(JsonRpc.error("3", -32601, "Method not found"));

        assertThat(ok.isResponse()).isTrue();
        assertThat(ok.result()).isNotNull();
        assertThat(bad.isResponse()).isTrue();
        assertThat(bad.error().get("message")).isEqualTo("Method not found");
    }

    @Test
    void aTextIdStaysTextAndANumberStaysANumber() {
        assertThat(JsonRpc.parse("{\"jsonrpc\":\"2.0\",\"id\":\"abc\",\"method\":\"ping\"}").id()).isEqualTo("\"abc\"");
        assertThat(JsonRpc.parse("{\"jsonrpc\":\"2.0\",\"id\":12,\"method\":\"ping\"}").id()).isEqualTo("12");
    }

    @Test
    void stringObjectQuotesKeysAndValues() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("id", "T-1");
        m.put("note", "say \"hi\"");

        assertThat(JsonRpc.stringObject(m)).isEqualTo("{\"id\":\"T-1\",\"note\":\"say \\\"hi\\\"\"}");
        assertThat(JsonRpc.stringObject(Map.of())).isEqualTo("{}");
    }

    @Test
    void textThatIsNotAJsonRpcMessageIsRejected() {
        assertThatThrownBy(() -> JsonRpc.parse("hello")).hasMessageContaining("not JSON");
        assertThatThrownBy(() -> JsonRpc.parse("{\"id\":1}")).hasMessageContaining("not a JSON-RPC 2.0 message");
        assertThatThrownBy(() -> JsonRpc.parse("[1,2]")).hasMessageContaining("not a JSON-RPC 2.0 message");
    }
}
