package com.hro.serverstasis;

/**
 * Immutable snapshot of the controller settings for one evaluation.
 *
 * <p>A snapshot prevents a reload from mixing old and new values halfway
 * through a tick. {@link #SAFE} deliberately disables all active behaviour
 * and is used until a complete configuration has been read successfully.</p>
 */
record StasisSettings(boolean enabled, int delay, int grace, int retry, boolean save,
                      boolean respect, int interval, boolean debug,
                      boolean backup, String backupCommand, int backupCooldown) {

    static final String DEFAULT_BACKUP_COMMAND = "save-all";
    static final int DEFAULT_BACKUP_COOLDOWN_SECONDS = 1800;

    /** Convenience constructor for callers which do not exercise idle backups. */
    StasisSettings(boolean enabled, int delay, int grace, int retry, boolean save,
                   boolean respect, int interval, boolean debug) {
        this(enabled, delay, grace, retry, save, respect, interval, debug,
            false, DEFAULT_BACKUP_COMMAND, DEFAULT_BACKUP_COOLDOWN_SECONDS);
    }

    static final StasisSettings SAFE =
        new StasisSettings(false, 60, 120, 30, true, true, 10, false,
            false, DEFAULT_BACKUP_COMMAND, DEFAULT_BACKUP_COOLDOWN_SECONDS);
}
