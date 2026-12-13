package dev.handsonai.agent;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The router reads one customer message and picks one route: the name of a specialist, "plan" (the message needs
 * several specialists in order) or "none" (not our business). It is one model call with a tiny, fixed answer.
 * If the reply cannot be read, or names a route that does not exist, the route is "plan": the general path.
 */
public final class Router {

    public static final String PLAN = "plan";
    public static final String NONE = "none";

    private final Chat chat;
    private final String template;
    private final Map<String, Specialist> team;

    /** @param template the instructions; the text {{routes}} is replaced by one line per specialist */
    public Router(Chat chat, String template, Map<String, Specialist> team) {
        this.chat = chat;
        this.template = template;
        this.team = team;
    }

    /** Asks the model. A failing model throws, and the caller decides what to do. */
    public String route(String question) {
        StringBuilder routes = new StringBuilder();
        for (Specialist s : team.values()) {
            routes.append("- ").append(s.name()).append(": ").append(s.description()).append('\n');
        }
        String system = template.replace("{{routes}}", routes.toString().stripTrailing());
        String reply = chat.complete(List.of(new Turn(Role.SYSTEM, system), new Turn(Role.USER, question)));
        String route = parse(reply, team.keySet());
        return route == null ? PLAN : route;
    }

    /** Reads {"route": "NAME"} and returns NAME if it is a specialist, "plan" or "none". Otherwise null. */
    static String parse(String reply, Set<String> specialists) {
        if (reply == null) {
            return null;
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            return null;
        }
        Object value;
        try {
            value = MiniJson.parse(reply.substring(start, end + 1));
        } catch (RuntimeException e) {
            return null;
        }
        if (value instanceof Map<?, ?> map && map.get("route") instanceof String name) {
            String n = name.strip().toLowerCase();
            if (specialists.contains(n) || n.equals(PLAN) || n.equals(NONE)) {
                return n;
            }
        }
        return null;
    }
}
