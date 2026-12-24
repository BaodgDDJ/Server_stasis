package com.hro.serverstasis;

/**
 * Immutable snapshot of the controller settings for one evaluation.
 *
 * <p>A snapshot prevents a reload from mixing old and new values halfway
 * through a tick. {@link #SAFE} deliberately disables all active behaviour
 * and is used until a complete configuration has been read successfully.</p>
 */
record StasisSettings(boolean enabled, int delay, int grace, int retry, boolean save,
                      boolean respect, int interval, boolean debug) {

    static final StasisSettings SAFE =
        new StasisSettings(false, 60, 120, 30, true, true, 10, false);
}
