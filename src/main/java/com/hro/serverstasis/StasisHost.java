package com.hro.serverstasis;

/**
 * The small part of the server which the controller needs.
 *
 * <p>Keeping this as a port makes the state machine independent from the
 * Minecraft bootstrap and lets the unit tests drive every branch with a
 * deterministic clock and fake server.</p>
 */
interface StasisHost {

    int playerCount();

    boolean isFrozen();

    void setFrozen(boolean frozen);

    boolean saveEverything();

    /**
     * Performs a non-destructive readiness check before a pre-freeze save.
     * Returns {@code null} when the basic save targets appear writable, or a
     * short diagnostic when a lock, permission, read-only or disk problem was
     * detected. The controller only logs this risk and still attempts the save.
     */
    String probeSaveTargets();

    /**
     * Executes a configured console command on behalf of the idle-backup
     * hook. Returns {@code true} only when Minecraft reports that the command
     * was accepted, {@code false} when it was rejected, and may throw a
     * runtime exception on failure. The controller treats all non-accepted
     * outcomes as non-fatal to the freeze and does not start the cooldown.
     */
    boolean runConsoleCommand(String command);
}
