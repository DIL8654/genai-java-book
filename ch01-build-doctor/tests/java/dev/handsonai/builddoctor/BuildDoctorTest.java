package dev.handsonai.builddoctor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.MessageType;

class BuildDoctorTest {

    @Test
    void keepsShortLogsUnchanged() {
        assertThat(LogTrimmer.keepLast("a\r\nb\r\n", 5)).isEqualTo("a\nb");
    }

    @Test
    void keepsTheLastLinesAndSaysWhatWasRemoved() {
        String log = IntStream.rangeClosed(1, 10).mapToObj(i -> "line " + i).collect(Collectors.joining("\n"));

        assertThat(LogTrimmer.keepLast(log, 3))
                .isEqualTo("[... 7 earlier lines removed ...]\nline 8\nline 9\nline 10");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "password=hunter2                            | password=***",
        "API_KEY: sk-12345                           | API_KEY: ***",
        "Authorization: Bearer eyJhbGciOi.abc        | Authorization: Bearer ***",
        "pushed with ghp_abcdefghijklmnopqrstuvwx1234 | pushed with ***",
        "key AKIAABCDEFGHIJKLMNOP used               | key *** used",
    })
    void hidesCommonSecrets(String input, String expected) {
        assertThat(SecretMasker.hide(input)).isEqualTo(expected);
    }

    @Test
    void leavesNormalTextAlone() {
        String line = "error: cannot find symbol tokenCount";
        assertThat(SecretMasker.hide(line)).isEqualTo(line);
    }

    @Test
    void streamsTheModelsAnswerPieceByPiece() {
        var doctor = new Diagnoser(ChatClient.create(new FakeChatModel("Cause: ", "missing dependency.")));

        List<String> pieces = doctor.explain("error: build failed").collectList().block();

        assertThat(pieces).containsExactly("Cause: ", "missing dependency.");
    }

    @Test
    void sendsInstructionsAndAMaskedTrimmedLog() {
        var model = new FakeChatModel("ok");
        var doctor = new Diagnoser(ChatClient.create(model), 2);

        doctor.explain("first\ntoken=abc123\nerror: failed").blockLast();

        var messages = model.sent.getFirst().getInstructions();
        assertThat(messages.getFirst().getMessageType()).isEqualTo(MessageType.SYSTEM);
        String user = messages.getLast().getText();
        assertThat(user).contains("token=***").doesNotContain("abc123").doesNotContain("first");
    }
}
