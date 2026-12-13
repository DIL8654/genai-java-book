package dev.handsonai.agent;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * THE LAB OF CHAPTER 18. The name under which an answer is kept. Two calls get the same key only if they would
 * get the same answer for the same customer. A wrong key is worse than no cache: too loose, and one customer is
 * given another's answer; too strict, and the cache never hits.
 *
 * <p>The key is the SHA-256 of one text, written as 64 lowercase hex digits. The text is built like this (every line ends with "\n"):
 * <ol>
 *   <li>the line {@code v1} (so that a new format can never match an old key),</li>
 *   <li>the tenant, exactly as given (case counts),</li>
 *   <li>one line for each message, in order: the role in lower case ({@code system}, {@code user}, {@code assistant}),
 *       a colon, then the message text with every run of white space (spaces, tabs, new lines) changed to ONE space
 *       and the ends trimmed. Case counts: a ticket id or a name can change the answer.</li>
 * </ol>
 * Use UTF-8. A null tenant or null message list is an {@link IllegalArgumentException}.
 */
public final class CacheKey {

    private CacheKey() {}

    public static String of(String tenant, List<Turn> messages) {
        if (tenant == null || messages == null) {
            throw new IllegalArgumentException("the tenant and the messages are needed to make a key");
        }
        StringBuilder text = new StringBuilder("v1\n").append(tenant).append('\n');
        for (Turn t : messages) {
            text.append(t.role().name().toLowerCase(java.util.Locale.ROOT)).append(':')
                    .append(t.text() == null ? "" : t.text().trim().replaceAll("\\s+", " ")).append('\n');
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
