package dev.handsonai.agent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes what must not be written to a log out of a text. This is the lab of chapter 16. The rules, in this order:
 *
 *   1. an e-mail address becomes [email]
 *   2. "Bearer " and a long token becomes "Bearer [secret]"
 *   3. password, passwd, secret, api_key, api-key, apikey or token, then ":" or "=", then a value (up to the next space, comma or semicolon): the value becomes
 *      [secret] and the word and the separator stay (case does not matter for the word)
 *   4. a key that starts with sk- and has at least ten more letters, digits, "_" or "-" becomes [secret]
 *   5. a run of digits that may have spaces, "-" or brackets inside and a "+" in front, with NINE or more digits in all, becomes
 *      [number]. Ticket ids (T-1001), error codes (SSO-102) and dates (2026-12-13) have fewer, so they stay.
 *
 * null gives "". Anything else is left as it is.
 */
public final class Redactor {

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+");
    private static final Pattern BEARER = Pattern.compile("(?i)\\bbearer\\s+[A-Za-z0-9._~+/=-]{10,}");
    private static final Pattern LABELLED = Pattern.compile("(?i)\\b(password|passwd|secret|api[_-]?key|token)(\\s*[:=]\\s*)[^\\s,;]+");
    private static final Pattern KEY = Pattern.compile("\\bsk-[A-Za-z0-9_-]{10,}");
    private static final Pattern NUMBER = Pattern.compile("\\+?\\d[\\d ()-]{6,}\\d");

    private Redactor() {}

    public static String redact(String text) {
        if (text == null) {
            return "";
        }
        String s = EMAIL.matcher(text).replaceAll("[email]");
        s = BEARER.matcher(s).replaceAll("Bearer [secret]");
        s = LABELLED.matcher(s).replaceAll("$1$2[secret]");
        s = KEY.matcher(s).replaceAll("[secret]");
        return numbers(s);
    }

    private static String numbers(String s) {
        Matcher m = NUMBER.matcher(s);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            long digits = m.group().chars().filter(Character::isDigit).count();
            m.appendReplacement(out, Matcher.quoteReplacement(digits >= 9 ? "[number]" : m.group()));
        }
        return m.appendTail(out).toString();
    }
}
