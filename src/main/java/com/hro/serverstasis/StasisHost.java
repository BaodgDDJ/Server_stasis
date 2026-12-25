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
     * Executes a configured console command on behalf of the idle-backup
     * hook. Implementations may throw a runtime exception on failure; the
     * controller treats such a failure as non-fatal to the freeze.
     */
    void runConsoleCommand(String command);
}
