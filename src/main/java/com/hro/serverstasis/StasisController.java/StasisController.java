package com.hro.serverstasis;

import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;

public final class StasisController {
    private static final long SECOND = 1_000_000_000L;

    private enum State { STOPPED, DISABLED, ACTIVE, COUNTDOWN, AUTO_FROZEN, EXTERNAL_FROZEN, RETRY_WAIT }
    private record Settings(boolean enabled, int delay, int grace, int retry, boolean save, boolean respect, int interval, boolean debug) {}

    private static final Settings SAFE = new Settings(false, 60, 120, 30, true, true, 10, false);
    private Settings config = SAFE;
    private boolean configUnavailable;
    private MinecraftServer server;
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
    private long freezeCount;
    private long failureCount;
    private long totalFrozenNanos;

    public void start(MinecraftServer server) {
        this.server = server;
        running = true;
        ownsFreeze = false;
        countdownActive = false;
        retryActive = false;
        runtimeDisabled = false;
        config = SAFE;
        refreshConfig();
        state = isEnabled() ? State.ACTIVE : State.DISABLED;
        lastCheck = System.nanoTime();
        startedAt = lastCheck;
        emptySince = 0L;
        frozenSince = 0L;
        lastFailure = 0L;
        lastLeaveTime = 0L;
        lastPlayerActivity = 0L;
        freezeCount = 0L;
        failureCount = 0L;
        totalFrozenNanos = 0L;
        ServerStasis.LOGGER.info("[ServerStasis] Controller started.");
    }

    public void stopping() {
        if (!running) return;
        try {
            if (ownsFreeze) finishFreeze(System.nanoTime());
            ServerStasis.LOGGER.info("[ServerStasis] Stopping. Freezes={}, failures={}.", freezeCount, failureCount);
        } finally {
            clearSession();
        }
    }

    public void stop() {
        try {
            NeoForge.EVENT_BUS.unregister(this);
        } finally {
            clearSession();
        }
    }

    private void clearSession() {
        lastCheck = startedAt = emptySince = frozenSince = 0L;
        lastFailure = lastLeaveTime = lastPlayerActivity = 0L;
        runtimeDisabled = configUnavailable = false;
        config = SAFE;
        running = false;
        ownsFreeze = false;
        countdownActive = false;
        retryActive = false;
        state = State.STOPPED;
        server = null;
    }

    public void playerJoined() {
        if (!running || server == null) return;
        lastPlayerActivity = System.nanoTime();
        resetCountdown();
        retryActive = false;
        if (ownsFreeze) finishFreeze(System.nanoTime());
        refreshConfig();
        if (!isEnabled()) {
            state = State.DISABLED;
        } else if (!handleExternalFreeze()) {
            state = State.ACTIVE;
        }
    }

    public void playerLeft() {
        if (!running || server == null) return;
        resetCountdown();
        lastLeaveTime = System.nanoTime();
    }

    public void tick(MinecraftServer server) {
        if (!running || this.server == null) return;
        long now = System.nanoTime();
        long interval = config.interval() * SECOND;
        if (elapsed(now, lastCheck) < interval) return;
        lastCheck = now;
        try {
            reconcile(now);
        } catch (RuntimeException exception) {
            recordFailure("Reconcile failed", exception, now);
        }
    }

    private void refreshConfig() {
        try {
            config = new Settings(StasisConfig.ENABLED.get(), StasisConfig.EMPTY_DELAY_SECONDS.get(), StasisConfig.STARTUP_GRACE_SECONDS.get(), StasisConfig.RETRY_DELAY_SECONDS.get(), StasisConfig.SAVE_BEFORE_FREEZE.get(), StasisConfig.RESPECT_MANUAL_FREEZE.get(), StasisConfig.STATE_CHECK_INTERVAL_SECONDS.get(), StasisConfig.DEBUG.get());
            configUnavailable = false;
        } catch (RuntimeException ex) {
            if (!configUnavailable) {
                configUnavailable = true;
                ServerStasis.LOGGER.warn("[ServerStasis] Config read failed ({}); keeping previous settings or safe disabled mode.", ex.getClass().getSimpleName());
            }
        }
    }

    private void resetCountdown() {
        emptySince = 0L;
        countdownActive = false;
    }

    private boolean handleExternalFreeze() {
        if (ownsFreeze || !server.tickRateManager().isFrozen()) return false;
        resetCountdown();
        state = State.EXTERNAL_FROZEN;
        if (!config.respect()) {
            server.tickRateManager().setFrozen(false);
            state = State.ACTIVE;
        }
        return true;
    }

    private void reconcile(long now) {
        if (!running || server == null) return;
        refreshConfig();

        if (ownsFreeze && !server.tickRateManager().isFrozen()) {
            finishFreeze(now);
            countdownActive = false;
            retryActive = false;
            ServerStasis.LOGGER.warn("[ServerStasis] External unfreeze detected, clearing ownership.");
        }

        if (!isEnabled()) {
            if (ownsFreeze) finishFreeze(now);
            resetCountdown();
            retryActive = false;
            state = State.DISABLED;
            return;
        }

        int players = server.getPlayerCount();
        if (config.debug()) {
            ServerStasis.LOGGER.info("[ServerStasis] debug: state={}, players={}, frozen={}, ownsFreeze={}", state, players, server.tickRateManager().isFrozen(), ownsFreeze);
        }

        if (handleExternalFreeze()) return;

        if (players > 0) {
            retryActive = false;
            resetCountdown();
            if (ownsFreeze) finishFreeze(now);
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

        if (elapsed(now, lastPlayerActivity) < SECOND) return;
        if (elapsed(now, lastLeaveTime) < SECOND) {
            state = State.COUNTDOWN;
            return;
        }

        if (retryActive) {
            if (elapsed(now, lastFailure) < config.retry() * SECOND) {
                state = State.RETRY_WAIT;
                return;
            }
            retryActive = false;
        }

        long emptyDelay = config.delay() * SECOND;
        if (emptySince == 0L) emptySince = now;

        if (elapsed(now, emptySince) < emptyDelay) {
            if (!countdownActive) {
                countdownActive = true;
                ServerStasis.LOGGER.info("[ServerStasis] Server empty, freezing in {} seconds.", config.delay());
            }
            state = State.COUNTDOWN;
            return;
        }

        freezeWorld(now);
    }

    private void freezeWorld(long now) {
        if (config.save()) {
            try {
                boolean saved = server.saveEverything(false, true, false);
                if (!saved) ServerStasis.LOGGER.warn("[ServerStasis] Pre-freeze save reported failure, continuing to freeze.");
            } catch (RuntimeException exception) {
                ServerStasis.LOGGER.warn("[ServerStasis] Pre-freeze save threw {}: {}, continuing to freeze.", exception.getClass().getSimpleName(), exception.getMessage());
            }
        }

        server.tickRateManager().setFrozen(true);
        ownsFreeze = true;
        frozenSince = now;
        resetCountdown();
        freezeCount++;
        state = State.AUTO_FROZEN;
        ServerStasis.LOGGER.info("[ServerStasis] World frozen. Total freezes={}.", freezeCount);
    }

    private void finishFreeze(long now) {
        if (!ownsFreeze) return;
        if (server == null) {
            ownsFreeze = false;
            frozenSince = 0L;
            return;
        }

        long duration = frozenSince == 0L ? 0L : elapsed(now, frozenSince);
        if (server.tickRateManager().isFrozen()) server.tickRateManager().setFrozen(false);
        totalFrozenNanos += duration;
        ownsFreeze = false;
        frozenSince = 0L;
        resetCountdown();
        state = isEnabled() ? State.ACTIVE : State.DISABLED;
        ServerStasis.LOGGER.info("[ServerStasis] World resumed after {} seconds.", duration / SECOND);
    }

    private void recordFailure(String message, RuntimeException exception, long now) {
        try {
            retryActive = true;
            lastFailure = now;
            failureCount++;
            if (state != State.AUTO_FROZEN && state != State.EXTERNAL_FROZEN) state = State.RETRY_WAIT;
            String detail = exception == null ? "" : " (" + exception.getClass().getSimpleName() + ": " + exception.getMessage() + ")";
            ServerStasis.LOGGER.error("[ServerStasis] {}{}. Retry in {} seconds.", message, detail, config.retry());
        } catch (RuntimeException ignored) {}
    }

    public String status() {
        if (!running || server == null) return "[ServerStasis] Not running.";
        long current = ownsFreeze && frozenSince != 0L ? elapsed(System.nanoTime(), frozenSince) : 0L;
        long total = (totalFrozenNanos + current) / SECOND;
        return "[ServerStasis] state=" + state
            + ", configUnavailable=" + configUnavailable
            + ", enabled=" + isEnabled()
            + ", frozen=" + server.tickRateManager().isFrozen()
            + ", ownsFreeze=" + ownsFreeze
            + ", players=" + server.getPlayerCount()
            + ", freezes=" + freezeCount
            + ", failures=" + failureCount
            + ", currentFrozenSeconds=" + current / SECOND
            + ", totalFrozenSeconds=" + total
            + ", frozenSeconds=" + total;
    }

    public String enable() {
        if (!running || server == null) return "[ServerStasis] Not running.";
        refreshConfig();
        if (!config.enabled()) return configUnavailable ? "[ServerStasis] Config unavailable; disabled." : "[ServerStasis] Disabled by config.";
        if (!runtimeDisabled && state != State.DISABLED) return "[ServerStasis] Already enabled.";
        runtimeDisabled = false;
        resetCountdown();
        retryActive = false;
        state = server.tickRateManager().isFrozen() ? (ownsFreeze ? State.AUTO_FROZEN : State.EXTERNAL_FROZEN) : State.ACTIVE;
        return "[ServerStasis] Enabled.";
    }

    public String disable() {
        if (!running || server == null) return "[ServerStasis] Not running.";
        runtimeDisabled = true;
        resetCountdown();
        retryActive = false;
        if (ownsFreeze) finishFreeze(System.nanoTime());
        state = State.DISABLED;
        return "[ServerStasis] Disabled.";
    }

    public String resume() {
        if (!running || server == null) return "[ServerStasis] Not running.";
        if (ownsFreeze) {
            finishFreeze(System.nanoTime());
            return "[ServerStasis] World resumed.";
        }
        return "[ServerStasis] Nothing to resume.";
    }

    private boolean isEnabled() {
        return !runtimeDisabled && config.enabled();
    }

    private static long elapsed(long now, long since) {
        if (since == 0L) return Long.MAX_VALUE;
        return now - since;
    }
}
