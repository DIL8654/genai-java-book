package dev.handsonai.builddoctor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hides secrets before the log is sent anywhere. Build logs often print
 * tokens and passwords; a model call is a copy of your data, so mask first.
 * The patterns are a safety net, not a guarantee: keep secrets out of logs.
 */
public final class SecretMasker {

    public static final String MASK = "***";

    // key=value or key: value, for names that usually hold secrets.
    private static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)(\\b(?:password|passwd|pwd|secret|token|api[_-]?key)\\b)(\\s*[:=]\\s*)\\S+");
    // Authorization headers.
    private static final Pattern BEARER = Pattern.compile("Bearer\\s+[A-Za-z0-9._~+/=-]+");
    // Well-known token shapes: GitHub tokens and AWS access key ids.
    private static final Pattern GITHUB_TOKEN = Pattern.compile("\\bgh[pousr]_[A-Za-z0-9]{20,}\\b");
    private static final Pattern AWS_KEY = Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b");

    private SecretMasker() {}

    public static String hide(String text) {
        text = KEY_VALUE.matcher(text).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2) + MASK));
        text = BEARER.matcher(text).replaceAll(Matcher.quoteReplacement("Bearer " + MASK));
        text = GITHUB_TOKEN.matcher(text).replaceAll(Matcher.quoteReplacement(MASK));
        text = AWS_KEY.matcher(text).replaceAll(Matcher.quoteReplacement(MASK));
        return text;
    }
}
