package dev.handsonai.agent;

/**
 * One line of the launch check.
 *
 * @param name   short name of the thing checked
 * @param must   true when a failure stops the launch, false when it is only a gap to close soon
 * @param ok     true when the thing is as it should be
 * @param advice what to do when it is not ok (a setting to change)
 */
public record LaunchItem(String name, boolean must, boolean ok, String advice) {}
