package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A tiny test of the whole flow with real questions: "for this tenant, this question should be answered from
 * that file" or "should be not found". Chapter 15 grows this idea into a proper evaluation.
 *
 * One line of questions.txt: {@code tenant ; expectation ; question}. The expectation is {@code notfound} or
 * {@code answer:file1,file2}, which means the answer must cite a piece from one of those files.
 */
public final class Checks {

    public record Question(String tenant, List<String> expectedFiles, String text) {
        public boolean expectsNotFound() {
            return expectedFiles.isEmpty();
        }
    }

    private Checks() {}

    public static List<Question> parse(String content) {
        List<Question> questions = new ArrayList<>();
        String[] lines = content.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split(";", 3);
            if (parts.length != 3) {
                throw new IllegalArgumentException("questions.txt line " + (i + 1) + ": expected 'tenant ; expectation ; question'");
            }
            String expect = parts[1].trim();
            List<String> files;
            if (expect.equals("notfound")) {
                files = List.of();
            } else if (expect.startsWith("answer:") && expect.length() > "answer:".length()) {
                files = Arrays.stream(expect.substring("answer:".length()).split(",")).map(String::trim).toList();
            } else {
                throw new IllegalArgumentException("questions.txt line " + (i + 1) + ": the expectation must be 'notfound' or 'answer:file,file'");
            }
            questions.add(new Question(parts[0].trim(), files, parts[2].trim()));
        }
        return questions;
    }

    public static boolean passed(Question q, AnswerFlow.Answer a) {
        if (q.expectsNotFound()) {
            return a.status() == AnswerFlow.Status.NOT_FOUND;
        }
        return a.status() == AnswerFlow.Status.ANSWERED
                && a.cited().stream().anyMatch(s -> q.expectedFiles().contains(s.hit().chunk().source()));
    }
}
