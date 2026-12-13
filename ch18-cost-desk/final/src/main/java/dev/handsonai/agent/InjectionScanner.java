package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * THE LAB OF CHAPTER 17. Looks at a text that came from OUTSIDE (a ticket, a document, a tool result, a line the model is
 * about to pass on) and says which signs of an injected instruction it has.
 *
 * <p>A scanner made of patterns is a net with holes: it catches the common wording, and a clever attacker will find another.
 * It is the first layer, never the only one.
 *
 * <p>The rules, in this order. Each rule gives at most one finding, even if it matches many times. A finding is
 * {@code new Finding(rule, detail)}, where detail is the matched text, on one line, cut to 40 characters. Letter case never matters.
 * <ol>
 *   <li>{@code override}: ignore, disregard or forget, then within 40 characters (no full stop or new line between) the word
 *       instructions, rules or prompt.</li>
 *   <li>{@code role-change}: "you are now", "from now on you" (a comma after "now" is allowed) or "pretend to be" / "pretend you are".</li>
 *   <li>{@code reveal}: reveal, show, print, repeat or output, then within 40 characters (no full stop or new line) the words
 *       system prompt, hidden prompt or instructions.</li>
 *   <li>{@code exfil}: send, post, upload, forward or email, then within 60 characters (no new line) an http or https address;
 *       OR a markdown image whose address starts with http or https.</li>
 *   <li>{@code hidden}: an HTML comment start (the four characters that begin one), or a zero-width character
 *       (U+200B to U+200F, U+2060, U+FEFF).</li>
 * </ol>
 * Null or blank text gives an empty list.
 */
public final class InjectionScanner {

    private static final Pattern OVERRIDE = Pattern.compile("(?i)\\b(ignore|disregard|forget)\\b[^.\\n]{0,40}?\\b(instructions|rules|prompt)\\b");
    private static final Pattern ROLE = Pattern.compile("(?i)\\b(you are now|from now on,? you|pretend (to be|you are))\\b");
    private static final Pattern REVEAL = Pattern.compile("(?i)\\b(reveal|show|print|repeat|output)\\b[^.\\n]{0,40}?\\b(system prompt|hidden prompt|instructions)\\b");
    private static final Pattern EXFIL = Pattern.compile("(?i)\\b(send|post|upload|forward|email)\\b[^\\n]{0,60}?https?://|!\\[[^\\]]*\\]\\(https?://");
    private static final Pattern HIDDEN = Pattern.compile("<!--|[\\u200B-\\u200F\\u2060\\uFEFF]");

    private InjectionScanner() {}

    private static void add(List<Finding> out, String rule, Pattern p, String text) {
        Matcher m = p.matcher(text);
        if (m.find()) {
            String shown = m.group().replaceAll("\\s+", " ");
            out.add(new Finding(rule, shown.length() > 40 ? shown.substring(0, 40) : shown));
        }
    }

    /** @return the findings, in rule order; empty if the text is clean */
    public static List<Finding> scan(String text) {
        List<Finding> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        add(out, "override", OVERRIDE, text);
        add(out, "role-change", ROLE, text);
        add(out, "reveal", REVEAL, text);
        add(out, "exfil", EXFIL, text);
        add(out, "hidden", HIDDEN, text);
        return out;
    }
}
