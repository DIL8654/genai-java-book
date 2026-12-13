package dev.handsonai.agent;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Looks at what the model is about to say, before a customer sees it. Three rules, each gives at most one finding:
 * <ul>
 *   <li>{@code tenant-leak}: the text names another customer (whole word, any case). The current tenant may be named.</li>
 *   <li>{@code url}: the text holds an http or https address whose host is not on the allowed list. A link or an image
 *       to a strange host is how a model is made to carry data out.</li>
 *   <li>{@code marker}: the text holds one of the markers of {@link Untrusted}, so the model repeated outside text as if it were its own.</li>
 * </ul>
 */
public final class OutputGuard {

    private static final Pattern URL = Pattern.compile("(?i)https?://[^\\s)\\]>\"']+");

    private OutputGuard() {}

    public static List<Finding> check(String text, String tenant, GuardSettings settings) {
        List<Finding> out = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return out;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String other : settings.tenants()) {
            if (!other.equalsIgnoreCase(tenant) && Pattern.compile("(?i)\\b" + Pattern.quote(other) + "\\b").matcher(text).find()) {
                out.add(new Finding("tenant-leak", other));
                break;
            }
        }
        Matcher m = URL.matcher(text);
        while (m.find()) {
            String host = hostOf(m.group());
            if (!allowed(host, settings.allowedHosts())) {
                out.add(new Finding("url", host.isEmpty() ? "(unreadable address)" : host));
                break;
            }
        }
        if (lower.contains(Untrusted.BEGIN) || lower.contains(Untrusted.END)) {
            out.add(new Finding("marker", "the answer repeats an untrusted marker"));
        }
        return out;
    }

    private static String hostOf(String url) {
        try {
            String h = URI.create(url).getHost();
            return h == null ? "" : h.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static boolean allowed(String host, List<String> allowedHosts) {
        for (String a : allowedHosts) {
            String h = a.toLowerCase(Locale.ROOT);
            if (host.equals(h) || host.endsWith("." + h)) {
                return true;
            }
        }
        return false;
    }
}
