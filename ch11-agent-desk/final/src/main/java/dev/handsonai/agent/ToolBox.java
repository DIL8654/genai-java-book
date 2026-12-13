package dev.handsonai.agent;

import java.util.List;

/** The tools one agent may use, and the text that describes them to the model. */
public final class ToolBox {

    private final List<Tool> tools;

    public ToolBox(List<Tool> tools) {
        this.tools = List.copyOf(tools);
    }

    /** The tool with this name, or null. */
    public Tool find(String name) {
        for (Tool t : tools) {
            if (t.name().equals(name)) {
                return t;
            }
        }
        return null;
    }

    public List<String> names() {
        return tools.stream().map(Tool::name).toList();
    }

    /** One line per tool, for the system prompt. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (Tool t : tools) {
            sb.append("- ").append(t.name()).append("(").append(String.join(", ", t.params())).append("): ")
                    .append(t.description());
            if (t.needsApproval()) {
                sb.append(" A person must approve it first.");
            }
            sb.append('\n');
        }
        return sb.toString().stripTrailing();
    }
}
