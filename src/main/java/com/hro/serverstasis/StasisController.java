package com.hro.serverstasis;

import net.minecraft.commands.CommandResultCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Server Stasis 1.2.2
 *
 * Round 3 review fixes applied:
 *  A. player activity grace window (lastPlayerActivity)
 *  B. external unfreeze detection moved before leave-time guard
 *  C. server reference released early in stopping()
 *  D. failure logging no longer retains exception objects
 *  E. defensive event bus unregister in stop()
 *
 * Round 4 review fixes applied:
 *  F. safe config reads (cfgBool/cfgInt) - ModConfigSpec.get() throws
 *     IllegalStateException when the config is not loaded yet
 *  G. recordFailure() can no longer throw
 *  H. STARTUP_GRACE_SECONDS / RESPECT_MANUAL_FREEZE /
 *     STATE_CHECK_INTERVAL_SECONDS / DEBUG are now actually wired up
 *  I. saveEverything() exceptions are caught, freeze continues
 *  J. disable()/resume() guard against a null server
 *  K. playerJoined() resets emptySince
 *  L. finishFreeze() guards against a null server
 *
 * Round 5 review fixes applied:
 *  M. releasing a foreign freeze now resets emptySince, otherwise the
 *     world is re-frozen on the very next evaluation
 *  N. playerJoined() releases our own freeze before the isEnabled()
 *     check, so a player can always get back into a frozen world
 *
 * Round 6 review fixes applied:
 *  O. one external-freeze policy for empty and occupied servers
 *     (handleExternalFreeze); EXTERNAL_FROZEN is a distinct state
 *  P. resetCountdown() is the single place that clears the empty timer
 *  Q. startup grace only blocks new auto-freezes, never resume/sync
 *  R. config is read into an immutable snapshot; a failed read keeps the
 *     last good snapshot, or stays disabled when none was ever loaded
 *  S. enable() reports why it did nothing; status()/reconcile() guard
 *     against a missing server; stop() clears all timestamps in finally
 *  T. status() reports currentFrozenSeconds / totalFrozenSeconds
 *
 * Round 7 (1.2.0) maintainability fixes:
 *  U. the state machine talks to a small StasisHost port and an injected
 *     clock/config source, so it can be tested without booting Minecraft
 *  V. stop() only clears the controller; the mod object now unregisters
 *     itself from the event bus (previously the wrong object was unregistered)
 *
 * Version 1.2.1:
 *  W. after a successful auto-freeze, optionally run a configurable console
 *     backup command. A cooldown limits how often successful backups run;
 *     backup failures are logged and never undo the freeze or block retries.
 *  X. activity/leave guards now report ACTIVE until a countdown actually
 *     starts, instead of exposing a misleading COUNTDOWN state.
 *
 * Version 1.2.2 (post-release verification fixes):
 *  Y. command acceptance now comes from Minecraft's CommandResultCallback,
 *     not merely the absence of an exception. Rejected or incomplete commands
 *     are logged, do not increment backups and do not consume the cooldown.
 *  Z. before an optional pre-freeze save, the host probes key save targets for
 *     basic writability/lock problems. Warnings increment saveWarnings and are
 *     observable in status; they never block the freeze or replace backups.
 */
public final class StasisController {

    private static final long SECOND = 1_000_000_000L;
    private static final Logger LOGGER = LoggerFactory.getLogger(StasisController.class);

    private enum State {
        STOPPED,
        DISABLED,
        ACTIVE,
        COUNTDOWN,
        AUTO_FROZEN,
        EXTERNAL_FROZEN,
        RETRY_WAIT
    }

    private final LongSupplier clock;
    private final Supplier<StasisSettings> configSource;

    private StasisHost host;
    private StasisSettings config = StasisSettings.SAFE;
    private boolean configUnavailable;

    /** Production constructor: wall clock and the live NeoForge config spec. */
    public StasisController() {
        this(System::nanoTime, StasisController::readConfig);
    }

    /** Package-private constructor for deterministic tests. */
    StasisController(LongSupplier clock, Supplier<StasisSettings> configSource) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.configSource = Objects.requireNonNull(configSource, "configSource");
    }

    private static StasisSettings readConfig() {
        return new StasisSettings(
            StasisConfig.ENABLED.get(),
            StasisConfig.EMPTY_DELAY_SECONDS.get(),
            StasisConfig.STARTUP_GRACE_SECONDS.get(),
            StasisConfig.RETRY_DELAY_SECONDS.get(),
            StasisConfig.SAVE_BEFORE_FREEZE.get(),
            StasisConfig.RESPECT_MANUAL_FREEZE.get(),
            StasisConfig.STATE_CHECK_INTERVAL_SECONDS.get(),
            StasisConfig.DEBUG.get(),
            StasisConfig.BACKUP_ON_FREEZE.get(),
            StasisConfig.BACKUP_COMMAND.get(),
            StasisConfig.BACKUP_COOLDOWN_SECONDS.get()
        );
    }

    private void refreshConfig() {
        try {
            config = Objects.requireNonNull(configSource.get(), "settings");
            configUnavailable = false;
        } catch (RuntimeException ex) {
            if (!configUnavailable) {
                configUnavailable = true;
                LOGGER.warn("[ServerStasis] Config read failed ({}); keeping previous settings or safe disabled mode.", ex.getClass().getSimpleName());
            }
        }
    }

    private void resetCountdown() {
        emptySince = 0L;
        countdownActive = false;
    }

    private boolean running;
    private boolean ownsFreeze;
    private boolean countdownActive;
    private boolean retryActive;
    private boolean runtimeDisabled;

    private State state = State.STOPPED;

    private long lastCheck;
    private long startedAt;
    private long emptySince;
    private long frozenSince;
    private long lastFailure;
    private long lastLeaveTime;
    private long lastPlayerActivity;
    private long lastBackup;

    private long freezeCount;
    private long failureCount;
    private long backupCount;
    private long saveWarningCount;
    private long totalFrozenNanos;

    /** Adapter around the real Minecraft server; no game types leak into tests. */
    private static final class MinecraftHost implements StasisHost {

        private final MinecraftServer server;

        private MinecraftHost(MinecraftServer server) {
            this.server = server;
        }

        @Override
        public int playerCount() {
            return server.getPlayerCount();
        }

        @Override
        public boolean isFrozen() {
            return server.tickRateManager().isFrozen();
        }

        @Override
        public void setFrozen(boolean frozen) {
            server.tickRateManager().setFrozen(frozen);
        }

        @Override
        public boolean saveEverything() {
            return server.saveEverything(false, true, false);
        }

        @Override
        public String probeSaveTargets() {
            Path worldDirectory = server.getWorldPath(LevelResource.ROOT);
            Path temporary = null;
            try {
                temporary = Files.createTempFile(worldDirectory, ".serverstasis-save-probe-", ".tmp");
                Files.write(temporary, new byte[] {0});
            } catch (IOException | RuntimeException exception) {
                return "world directory write probe failed (" + describe(exception) + ")";
            } finally {
                if (temporary != null) {
                    try {
                        Files.deleteIfExists(temporary);
                    } catch (IOException ignored) {
                        // Best-effort cleanup only; a probe file must not block freezing.
                    }
                }
            }

            Path levelData = server.getWorldPath(LevelResource.LEVEL_DATA_FILE);
            Path oldLevelData = server.getWorldPath(LevelResource.OLD_LEVEL_DATA_FILE);
            for (Path path : new Path[] {levelData, oldLevelData}) {
                if (path == oldLevelData && !Files.exists(path)) {
                    continue;
                }
                try (FileChannel ignored = FileChannel.open(path, StandardOpenOption.WRITE)) {
                    // Opening for write without truncation verifies sharing/permission access.
                } catch (IOException | RuntimeException exception) {
                    return path.getFileName() + " write probe failed (" + describe(exception) + ")";
                }
            }
            return null;
        }

        @Override
        public boolean runConsoleCommand(String command) {
            AtomicBoolean accepted = new AtomicBoolean(false);
            CommandResultCallback callback = (success, result) -> accepted.set(success);
            CommandSourceStack source = server.createCommandSourceStack().withCallback(callback);
            server.getCommands().performPrefixedCommand(source, command);
            return accepted.get();
        }

        private static String describe(Exception exception) {
            return exception.getClass().getSimpleName() + ": " + exception.getMessage();
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    public void start(MinecraftServer server) {
        startHost(new MinecraftHost(Objects.requireNonNull(server, "server")));
    }

    /** Starts the controller against a host; package-private for unit tests. */
    void startHost(StasisHost host) {
        this.host = Objects.requireNonNull(host, "host");
        this.running = true;
        this.ownsFreeze = false;
        this.countdownActive = false;
        this.retryActive = false;
        this.runtimeDisabled = false;
        config = StasisSettings.SAFE;
        configUnavailable = false;
        refreshConfig();
        this.state = isEnabled() ? State.ACTIVE : State.DISABLED;
        this.lastCheck = clock.getAsLong();
        this.startedAt = this.lastCheck;
        this.emptySince = 0L;
        this.frozenSince = 0L;
        this.lastFailure = 0L;
        this.lastLeaveTime = 0L;
        this.lastPlayerActivity = 0L;
        this.lastBackup = 0L;
        this.freezeCount = 0L;
        this.failureCount = 0L;
        this.backupCount = 0L;
        this.saveWarningCount = 0L;
        this.totalFrozenNanos = 0L;

        LOGGER.info("[ServerStasis] Controller started.");
    }

    public void stopping() {
        if (!running) {
            return;
        }

        try {
            if (ownsFreeze) finishFreeze(clock.getAsLong());
            LOGGER.info("[ServerStasis] Stopping. Freezes={}, failures={}, backups={}, saveWarnings={}.",
                freezeCount, failureCount, backupCount, saveWarningCount);
        } finally {
            clearSession();
        }
    }

    /**
     * Clears controller state. Event-bus unregistration belongs to the mod
     * object which was registered, and is handled in ServerStasis.
     */
    public void stop() {
        clearSession();
    }

    private void clearSession() {
        lastCheck = startedAt = emptySince = frozenSince = 0L;
        lastFailure = lastLeaveTime = lastPlayerActivity = lastBackup = 0L;
        runtimeDisabled = configUnavailable = false;
        config = StasisSettings.SAFE;

        running = false;
        ownsFreeze = false;
        countdownActive = false;
        retryActive = false;
        state = State.STOPPED;
        host = null;
    }

    // ------------------------------------------------------------------
    // Player events
    // ------------------------------------------------------------------

    public void playerJoined() {
        if (!running || host == null) {
            return;
        }

        // Fix A: record player activity for the grace window.
        lastPlayerActivity = clock.getAsLong();

        resetCountdown();
        retryActive = false;

        // Fix N: release our own freeze before the isEnabled() check, so a
        // player can always get back into a world we froze - even when the
        // mod was disabled in the config in the meantime.
        if (ownsFreeze) {
            finishFreeze(clock.getAsLong());
        }

        refreshConfig();
        if (!isEnabled()) {
            state = State.DISABLED;
        } else if (!handleExternalFreeze()) {
            state = State.ACTIVE;
        }
    }

    public void playerLeft() {
        if (!running || host == null) {
            return;
        }

        resetCountdown();
        lastLeaveTime = clock.getAsLong();
    }

    // ------------------------------------------------------------------
    // Tick
    // ------------------------------------------------------------------

    public void tick(MinecraftServer ignored) {
        tick();
    }

    /** One server tick without the Minecraft type; package-private for tests. */
    void tick() {
        if (!running || host == null) {
            return;
        }

        long now = clock.getAsLong();

        // Fix H: honour the configured check interval instead of a hard-coded 1s.
        long interval = config.interval() * SECOND;

        if (elapsed(now, lastCheck) < interval) {
            return;
        }

        lastCheck = now;

        try {
            reconcile(now);
        } catch (RuntimeException exception) {
            recordFailure("Reconcile failed", exception, now);
        }
    }

    private boolean handleExternalFreeze() {
        if (ownsFreeze || !host.isFrozen()) return false;
        resetCountdown();
        state = State.EXTERNAL_FROZEN;
        if (!config.respect()) {
            host.setFrozen(false);
            state = State.ACTIVE;
        }
        return true;
    }

    private void reconcile(long now) {
        if (!running || host == null) return;
        refreshConfig();

        // Fix B: external unfreeze detection must run before any guard
        // that could return early, otherwise ownsFreeze leaks.
        if (ownsFreeze && !host.isFrozen()) {
            finishFreeze(now);
            countdownActive = false;
            retryActive = false;
            LOGGER.warn(
                "[ServerStasis] External unfreeze detected, clearing ownership."
            );
        }

        if (!isEnabled()) {
            if (ownsFreeze) {
                finishFreeze(now);
            }
            resetCountdown();
            retryActive = false;
            state = State.DISABLED;
            return;
        }

        int players = host.playerCount();
        if (config.debug()) {
            LOGGER.info(
                "[ServerStasis] debug: state={}, players={}, frozen={}, ownsFreeze={}",
                state, players, host.isFrozen(), ownsFreeze
            );
        }

        if (handleExternalFreeze()) return;
        if (players > 0) {
            retryActive = false;
            resetCountdown();

            if (ownsFreeze) {
                finishFreeze(now);
            }

            state = State.ACTIVE;
            return;
        }

        if (ownsFreeze) {
            state = State.AUTO_FROZEN;
            return;
        }
        if (elapsed(now, startedAt) < config.grace() * SECOND) {
            resetCountdown();
            state = State.ACTIVE;
            return;
        }

        // Fix A: grace window after recent player activity.
        if (elapsed(now, lastPlayerActivity) < SECOND) {
            resetCountdown();
            state = State.ACTIVE;
            return;
        }

        // Guard against a player who just left but is still in the list. No
        // countdown has started yet, so do not report COUNTDOWN during this
        // one-second safety window.
        if (elapsed(now, lastLeaveTime) < SECOND) {
            resetCountdown();
            state = State.ACTIVE;
            return;
        }

        if (retryActive) {
            long retryDelay = config.retry() * SECOND;

            if (elapsed(now, lastFailure) < retryDelay) {
                state = State.RETRY_WAIT;
                return;
            }

            retryActive = false;
        }

        long emptyDelay = config.delay() * SECOND;

        if (emptySince == 0L) {
            emptySince = now;
        }

        if (elapsed(now, emptySince) < emptyDelay) {
            if (!countdownActive) {
                countdownActive = true;
                LOGGER.info(
                    "[ServerStasis] Server empty, freezing in {} seconds.",
                    config.delay()
                );
            }
            state = State.COUNTDOWN;
            return;
        }

        freezeWorld(now);
    }

    // ------------------------------------------------------------------
    // Freeze / unfreeze
    // ------------------------------------------------------------------

    private void freezeWorld(long now) {

        // Fix I: a throwing save must not abort the freeze either.
        if (config.save()) {
            // Vanilla's saveEverything() boolean can stay true even when a
            // level-data write/rename already failed. Probe the practical save
            // targets first and make any detected risk visible to operators.
            try {
                String problem = host.probeSaveTargets();
                if (problem != null) {
                    saveWarningCount++;
                    LOGGER.warn(
                        "[ServerStasis] Pre-freeze save readiness warning: {}. Save may fail or be incomplete; continuing to freeze. Check disk health, permissions and backups. saveWarnings={}.",
                        problem, saveWarningCount
                    );
                }
            } catch (RuntimeException exception) {
                saveWarningCount++;
                LOGGER.warn(
                    "[ServerStasis] Pre-freeze save readiness probe threw {}: {}. Save may be unreliable; continuing to freeze. saveWarnings={}.",
                    exception.getClass().getSimpleName(), exception.getMessage(), saveWarningCount
                );
            }
            try {
                boolean saved = host.saveEverything();

                if (!saved) {
                    // Round 2 fix: a failed save must not block the freeze.
                    saveWarningCount++;
                    LOGGER.warn(
                        "[ServerStasis] Pre-freeze save reported failure, continuing to freeze. saveWarnings={}. Do not rely on this save as a backup.",
                        saveWarningCount
                    );
                }
            } catch (RuntimeException exception) {
                saveWarningCount++;
                LOGGER.warn(
                    "[ServerStasis] Pre-freeze save threw {}: {}, continuing to freeze. saveWarnings={}. Do not rely on this save as a backup.",
                    exception.getClass().getSimpleName(), exception.getMessage(), saveWarningCount
                );
            }
        }

        host.setFrozen(true);

        ownsFreeze = true;
        frozenSince = now;
        resetCountdown();
        freezeCount++;
        state = State.AUTO_FROZEN;

        LOGGER.info(
            "[ServerStasis] World frozen. Total freezes={}.",
            freezeCount
        );

        runIdleBackup(now);
    }

    /**
     * Runs the configured console command after a successful auto-freeze.
     * The command is optional and disabled by default. The cooldown is based
     * on the last callback-confirmed successful backup, so a rejected or failed
     * command is eligible again at the next freeze. Command rejections/failures
     * are logged without incrementing the controller failure count, changing
     * state, or undoing ownership.
     */
    private void runIdleBackup(long now) {
        if (!config.backup()) {
            return;
        }

        String command = config.backupCommand();
        if (command == null || command.isBlank()) {
            return;
        }

        long cooldown = config.backupCooldown() * SECOND;
        if (elapsed(now, lastBackup) < cooldown) {
            return;
        }

        try {
            boolean accepted = host.runConsoleCommand(command);
            if (!accepted) {
                LOGGER.warn(
                    "[ServerStasis] Idle backup command '{}' was rejected by Minecraft; the world remains frozen. Total backups unchanged={}; cooldown not started.",
                    command, backupCount
                );
                return;
            }
            lastBackup = now;
            backupCount++;
            LOGGER.info(
                "[ServerStasis] Idle backup command '{}' accepted by Minecraft. Total backups={}; cooldown started.",
                command, backupCount
            );
        } catch (RuntimeException exception) {
            LOGGER.warn(
                "[ServerStasis] Idle backup command '{}' failed ({}: {}); the world remains frozen. Total backups unchanged={}; cooldown not started.",
                command, exception.getClass().getSimpleName(), exception.getMessage(), backupCount
            );
        }
    }

    private void finishFreeze(long now) {

        if (!ownsFreeze) {
            return;
        }

        // Fix L: the server reference may already be gone.
        if (host == null) {
            ownsFreeze = false;
            frozenSince = 0L;
            return;
        }

        long duration = frozenSince == 0L ? 0L : elapsed(now, frozenSince);
        if (host.isFrozen()) host.setFrozen(false);
        totalFrozenNanos += duration;
        ownsFreeze = false;
        frozenSince = 0L;
        resetCountdown();
        state = isEnabled() ? State.ACTIVE : State.DISABLED;

        LOGGER.info(
            "[ServerStasis] World resumed after {} seconds.",
            duration / SECOND
        );
    }

    // ------------------------------------------------------------------
    // Failure handling
    // ------------------------------------------------------------------

    private void recordFailure(String message, RuntimeException exception, long now) {

        // Fix G: the failure path itself must never throw.
        try {
            retryActive = true;
            lastFailure = now;
            failureCount++;

            // Round 2 fix: never overwrite an already frozen state.
            if (state != State.AUTO_FROZEN && state != State.EXTERNAL_FROZEN) {
                state = State.RETRY_WAIT;
            }

            // Fix D: do not retain the exception object in the log call.
            String detail = "";

            if (exception != null) {
                detail = " (" + exception.getClass().getSimpleName()
                    + ": " + exception.getMessage() + ")";
            }

            LOGGER.error(
                "[ServerStasis] {}{}. Retry in {} seconds.",
                message,
                detail,
                config.retry()
            );
        } catch (RuntimeException ignored) {
            // Nothing sensible left to do here.
        }
    }

    // ------------------------------------------------------------------
    // Commands
    // ------------------------------------------------------------------

    public String status() {
        if (!running || host == null) return "[ServerStasis] Not running.";
        long current = ownsFreeze && frozenSince != 0L ? elapsed(clock.getAsLong(), frozenSince) : 0L;
        long total = (totalFrozenNanos + current) / SECOND;
        return "[ServerStasis] state=" + state
            + ", configUnavailable=" + configUnavailable
            + ", enabled=" + isEnabled()
            + ", frozen=" + host.isFrozen()
            + ", ownsFreeze=" + ownsFreeze
            + ", players=" + host.playerCount()
            + ", freezes=" + freezeCount
            + ", failures=" + failureCount
            + ", backups=" + backupCount
            + ", saveWarnings=" + saveWarningCount
            + ", currentFrozenSeconds=" + current / SECOND
            + ", totalFrozenSeconds=" + total
            + ", frozenSeconds=" + total;
    }

    public String enable() {
        if (!running || host == null) return "[ServerStasis] Not running.";
        refreshConfig();
        if (!config.enabled()) return configUnavailable ? "[ServerStasis] Config unavailable; disabled." : "[ServerStasis] Disabled by config.";
        if (!runtimeDisabled && state != State.DISABLED) return "[ServerStasis] Already enabled.";
        runtimeDisabled = false;
        resetCountdown();
        retryActive = false;
        state = host.isFrozen() ? (ownsFreeze ? State.AUTO_FROZEN : State.EXTERNAL_FROZEN) : State.ACTIVE;
        return "[ServerStasis] Enabled.";
    }

    public String disable() {
        // Fix J: guard against a null server.
        if (!running || host == null) {
            return "[ServerStasis] Not running.";
        }

        runtimeDisabled = true;
        resetCountdown();
        retryActive = false;

        if (ownsFreeze) {
            finishFreeze(clock.getAsLong());
        }

        state = State.DISABLED;
        return "[ServerStasis] Disabled.";
    }

    public String resume() {
        // Fix J: guard against a null server.
        if (!running || host == null) {
            return "[ServerStasis] Not running.";
        }

        if (ownsFreeze) {
            finishFreeze(clock.getAsLong());
            return "[ServerStasis] World resumed.";
        }

        return "[ServerStasis] Nothing to resume.";
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private boolean isEnabled() {
        return !runtimeDisabled && config.enabled();
    }

    private static long elapsed(long now, long since) {
        // A zero timestamp means "never happened", i.e. infinitely long ago.
        if (since == 0L) {
            return Long.MAX_VALUE;
        }
        return now - since;
    }
}
