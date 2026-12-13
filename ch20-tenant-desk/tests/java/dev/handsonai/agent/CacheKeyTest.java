package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class CacheKeyTest {

    static List<Turn> user(String text) {
        return List.of(new Turn(Role.USER, text));
    }

    @Test
    void theKeyIsTheSha256OfTheDescribedText() {
        assertThat(CacheKey.of("acme", user("hello world"))).isEqualTo("82dd0140ebf3ca0274eea24fa133149c00c0ccf1a390cbf66ce220a0c7a4bd05");
    }

    @Test
    void theKeyIs64LowerCaseHexDigits() {
        String key = CacheKey.of("acme", user("hi"));
        assertThat(key.length() == 64).isTrue();
        assertThat(key.matches("[0-9a-f]+")).isTrue();
    }

    @Test
    void whiteSpaceInsideAndAtTheEndsDoesNotChangeTheKey() {
        String a = CacheKey.of("acme", user("hello world"));
        assertThat(CacheKey.of("acme", user("  hello \t world \n"))).isEqualTo(a);
        assertThat(CacheKey.of("acme", user("hello\n\nworld"))).isEqualTo(a);
    }

    @Test
    void caseCounts() {
        assertThat(CacheKey.of("acme", user("T-1001")).equals(CacheKey.of("acme", user("t-1001")))).isFalse();
    }

    @Test
    void anotherTenantGetsAnotherKey() {
        assertThat(CacheKey.of("acme", user("hello")).equals(CacheKey.of("globex", user("hello")))).isFalse();
        assertThat(CacheKey.of("acme", user("hello")).equals(CacheKey.of("Acme", user("hello")))).isFalse();
    }

    @Test
    void theOrderAndTheRoleOfTheMessagesCount() {
        List<Turn> ab = List.of(new Turn(Role.USER, "a"), new Turn(Role.USER, "b"));
        List<Turn> ba = List.of(new Turn(Role.USER, "b"), new Turn(Role.USER, "a"));
        assertThat(CacheKey.of("acme", ab).equals(CacheKey.of("acme", ba))).isFalse();
        assertThat(CacheKey.of("acme", List.of(new Turn(Role.USER, "a"))).equals(CacheKey.of("acme", List.of(new Turn(Role.ASSISTANT, "a"))))).isFalse();
    }

    @Test
    void messagesCannotBeMergedIntoOne() {
        List<Turn> two = List.of(new Turn(Role.USER, "a"), new Turn(Role.USER, "b"));
        assertThat(CacheKey.of("acme", two).equals(CacheKey.of("acme", user("a b")))).isFalse();
    }

    @Test
    void textWithAccentsAndSymbolsIsHashedAsUtf8() {
        List<Turn> m = List.of(new Turn(Role.SYSTEM, "You are helpful."), new Turn(Role.USER, "Wie geht’s, Bjørn?"));
        assertThat(CacheKey.of("acme", m)).isEqualTo("7a6de038ae0236f087c5851019b7afa400d4887cc63daf3220a7a24c475f0b68");
    }

    @Test
    void aMissingTenantOrMessagesIsAnError() {
        assertThatThrownBy(() -> CacheKey.of(null, user("a"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CacheKey.of("acme", null)).isInstanceOf(IllegalArgumentException.class);
    }
}
