package dev.handsonai.agent;

import java.util.List;

/** A tool as a server describes it in tools/list. All of it is text from outside: name, description and argument names. */
public record RemoteToolInfo(String name, String description, List<String> params) {}
