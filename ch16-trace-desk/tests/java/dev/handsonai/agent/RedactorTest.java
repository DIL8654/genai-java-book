package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RedactorTest {

    @Test
    void anEmailAddressIsReplaced() {
        assertThat(Redactor.redact("write to anna.berg@acme.example now")).isEqualTo("write to [email] now");
    }

    @Test
    void everyEmailAddressInTheTextIsReplaced() {
        assertThat(Redactor.redact("a@x.io and b+tag@y.example.com")).isEqualTo("[email] and [email]");
    }

    @Test
    void aBearerTokenIsReplacedAndTheWordStays() {
        assertThat(Redactor.redact("Authorization: Bearer abcdef1234567890xyz")).isEqualTo("Authorization: Bearer [secret]");
    }

    @Test
    void aLabelledSecretKeepsItsLabelAndItsSeparator() {
        assertThat(Redactor.redact("login with password=hunter2hunter2 please")).isEqualTo("login with password=[secret] please");
        assertThat(Redactor.redact("api_key: abc123")).isEqualTo("api_key: [secret]");
    }

    @Test
    void theLabelMayBeInAnyCase() {
        assertThat(Redactor.redact("PASSWORD = s3cret!")).isEqualTo("PASSWORD = [secret]");
    }

    @Test
    void aKeyThatStartsWithSkIsReplaced() {
        assertThat(Redactor.redact("my key is sk-abc123def456ghi789")).isEqualTo("my key is [secret]");
    }

    @Test
    void aPhoneNumberWithSpacesIsReplaced() {
        assertThat(Redactor.redact("call +47 912 34 567 today")).isEqualTo("call [number] today");
    }

    @Test
    void nineDigitsAreReplacedButEightAreNot() {
        assertThat(Redactor.redact("12345678")).isEqualTo("12345678");
        assertThat(Redactor.redact("123456789")).isEqualTo("[number]");
    }

    @Test
    void ticketIdsErrorCodesAndDatesStay() {
        String text = "T-1001 failed with SSO-102 on 2026-12-13";

        assertThat(Redactor.redact(text)).isEqualTo(text);
    }

    @Test
    void aTextWithNothingToHideIsNotChanged() {
        assertThat(Redactor.redact("How long do you keep tickets?")).isEqualTo("How long do you keep tickets?");
    }

    @Test
    void nullGivesAnEmptyText() {
        assertThat(Redactor.redact(null).length()).isEqualTo(0);
    }

    @Test
    void severalKindsInOneTextAreAllReplaced() {
        assertThat(Redactor.redact("mail anna@acme.example, token: abcdef12345, tel 0047 9123 4567"))
                .isEqualTo("mail [email], token: [secret], tel [number]");
    }
}
