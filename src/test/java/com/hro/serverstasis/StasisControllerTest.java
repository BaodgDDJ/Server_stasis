package com.hro.serverstasis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Deterministic state-machine tests. They run on a normal JVM: the controller
 * uses a fake host, a fake clock and a mutable config source, so no Minecraft
 * server or native library is needed.
 */
class StasisControllerTest {

    private FakeClock clock;
    private FakeHost host;
    private MutableConfig config;
    private StasisController controller;

    @BeforeEach
    void setUp() {
        clock = new FakeClock();
        host = new FakeHost();
        config = new MutableConfig(active(10, 0));
    }

    /** Enabled, 10s empty delay, no startup grace, checks every tick. */
    private static StasisSettings active(int delaySeconds, int graceSeconds) {
        return new StasisSettings(true, delaySeconds, graceSeconds, 30, true, true, 0, false);
    }

    /** Enabled test settings with a zero delay and explicit idle-backup policy. */
    private static StasisSettings idleBackup(boolean enabled, String command, int cooldownSeconds) {
        return new StasisSettings(true, 0, 0, 30, false, true, 0, false,
            enabled, command, cooldownSeconds);
    }

    private void launch(StasisSettings initial) {
        config.value = initial;
        controller = new StasisController(clock, config);
        controller.startHost(host);
    }

    private void tick() {
        controller.tick();
    }

    private String status() {
        return controller.status();
    }

    private void assertState(String expected) {
        String snapshot = status();
        assertTrue(snapshot.contains("state=" + expected + ","), snapshot);
    }

    private void assertStatus(String... fragments) {
        String snapshot = status();
        for (String fragment : fragments) {
            assertTrue(snapshot.contains(fragment), () -> "Missing '" + fragment + "' in: " + snapshot);
        }
    }

    @Test
    void zeroDelayAndZeroGraceFreezeOnFirstEvaluationWithoutSavingWhenDisabled() {
        launch(new StasisSettings(true, 0, 0, 30, false, true, 0, false));

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "the host should be frozen");
        assertEquals(0, host.saveCalls, "saveBeforeFreeze=false must skip the save");
        assertStatus("frozen=true", "ownsFreeze=true", "freezes=1", "failures=0",
            "currentFrozenSeconds=0", "totalFrozenSeconds=0");
    }

    @Test
    void gracePeriodThenCountdownThenFreeze() {
        launch(active(10, 10));
        clock.advanceSeconds(5);
        tick();
        assertState("ACTIVE");
        assertFalse(host.frozen, "startup grace must prevent freezing");

        clock.advanceSeconds(5); // exactly at the end of startup grace
        tick();
        assertState("COUNTDOWN");
        assertFalse(host.frozen);

        clock.advanceSeconds(5);
        tick();
        assertState("COUNTDOWN");
        assertFalse(host.frozen);

        clock.advanceSeconds(5);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertEquals(1, host.saveCalls, "the default save-before-freeze policy should run once");
    }

    @Test
    void checkIntervalIsHonoured() {
        launch(new StasisSettings(true, 0, 0, 30, false, true, 5, false));

        clock.advanceSeconds(4);
        tick();
        assertState("ACTIVE");
        assertFalse(host.frozen, "no evaluation is due before stateCheckIntervalSeconds");

        clock.advanceSeconds(1);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
    }

    @Test
    void playerJoinReleasesOwnedFreezeAndPausedTimeIsCountedExactlyOnce() {
        launch(active(10, 0));
        tick(); // start countdown at t0
        clock.advanceSeconds(10);
        tick(); // freeze at t10
        assertState("AUTO_FROZEN");

        clock.advanceSeconds(3);
        assertStatus("currentFrozenSeconds=3", "totalFrozenSeconds=3", "frozenSeconds=3");

        host.players = 1;
        controller.playerJoined();
        assertState("ACTIVE");
        assertFalse(host.frozen);
        assertStatus("ownsFreeze=false", "currentFrozenSeconds=0", "totalFrozenSeconds=3",
            "frozenSeconds=3");

        clock.advanceSeconds(2);
        assertStatus("currentFrozenSeconds=0", "totalFrozenSeconds=3", "frozenSeconds=3",
            "freezes=1");

        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(1); // leave grace window
        tick(); // countdown starts now
        assertState("COUNTDOWN");
        clock.advanceSeconds(10);
        tick(); // second freeze
        assertState("AUTO_FROZEN");
        assertStatus("freezes=2", "currentFrozenSeconds=0", "totalFrozenSeconds=3");

        clock.advanceSeconds(4);
        assertStatus("currentFrozenSeconds=4", "totalFrozenSeconds=7", "frozenSeconds=7");

        host.players = 1;
        controller.playerJoined();
        assertStatus("currentFrozenSeconds=0", "totalFrozenSeconds=7", "frozenSeconds=7",
            "ownsFreeze=false", "frozen=false");
    }

    @Test
    void respectManualFreezeKeepsForeignFreezeAndExcludesItFromStatistics() {
        launch(active(10, 0));
        host.frozen = true; // /tick freeze issued by an administrator

        tick();
        assertState("EXTERNAL_FROZEN");
        assertStatus("ownsFreeze=false", "frozen=true", "freezes=0",
            "currentFrozenSeconds=0", "totalFrozenSeconds=0");

        clock.advanceSeconds(5);
        tick();
        assertState("EXTERNAL_FROZEN");
        assertTrue(host.frozen, "respectManualFreeze=true must not release it");
        assertStatus("ownsFreeze=false", "freezes=0", "totalFrozenSeconds=0");

        host.frozen = false; // administrator unfreezes manually
        tick();
        assertState("COUNTDOWN");
        assertStatus("ownsFreeze=false", "frozen=false", "freezes=0");
        clock.advanceSeconds(10);
        tick();
        assertState("AUTO_FROZEN");
        assertStatus("freezes=1", "ownsFreeze=true");
    }

    @Test
    void respectManualFreezeFalseReleasesForeignFreezeAndStartsAFreshCountdown() {
        launch(new StasisSettings(true, 10, 0, 30, true, false, 0, false));
        host.frozen = true;
        host.players = 0;

        tick();
        assertState("ACTIVE");
        assertFalse(host.frozen, "the controller should release a foreign freeze");
        assertStatus("ownsFreeze=false", "freezes=0", "failures=0");

        tick(); // must not immediately freeze again after releasing the foreign freeze
        assertState("COUNTDOWN");
        assertFalse(host.frozen);

        clock.advanceSeconds(10);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("ownsFreeze=true", "freezes=1");
    }

    @Test
    void respectManualFreezeFalseAlsoReleasesForeignFreezeWhilePlayersAreOnline() {
        launch(new StasisSettings(true, 10, 0, 30, true, false, 0, false));
        host.players = 2;
        host.frozen = true;

        tick();

        assertState("ACTIVE");
        assertFalse(host.frozen);
        assertStatus("ownsFreeze=false", "players=2", "freezes=0");
    }

    @Test
    void playerJoinStillReleasesOurFreezeAfterConfigIsDisabled() {
        launch(active(0, 0));
        tick();
        assertState("AUTO_FROZEN");

        config.value = new StasisSettings(false, 0, 0, 30, true, true, 0, false);
        host.players = 1;
        controller.playerJoined();

        assertState("DISABLED");
        assertFalse(host.frozen, "a player must be able to join a world we froze");
        assertStatus("enabled=false", "ownsFreeze=false", "freezes=1");
    }

    @Test
    void disableAndEnableStartACompleteNewCountdown() {
        launch(active(10, 0));
        tick();
        assertState("COUNTDOWN");
        clock.advanceSeconds(5);
        tick();
        assertState("COUNTDOWN");

        assertEquals("[ServerStasis] Disabled.", controller.disable());
        assertState("DISABLED");
        clock.advanceSeconds(20);
        tick();
        assertState("DISABLED");
        assertFalse(host.frozen);

        assertEquals("[ServerStasis] Enabled.", controller.enable());
        assertState("ACTIVE");
        tick();
        assertState("COUNTDOWN");
        clock.advanceSeconds(9);
        tick();
        assertState("COUNTDOWN");
        assertFalse(host.frozen, "old countdown progress must not survive disable/enable");
        clock.advanceSeconds(1);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
    }

    @Test
    void repeatedEnableDoesNotResetARunningCountdown() {
        launch(active(10, 0));
        tick();
        clock.advanceSeconds(5);
        tick();
        assertState("COUNTDOWN");

        assertEquals("[ServerStasis] Already enabled.", controller.enable());
        assertState("COUNTDOWN");
        clock.advanceSeconds(5);
        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "enable() while already enabled must not restart the timer");
    }

    @Test
    void enableExplainsWhyItDidNothing() {
        launch(new StasisSettings(false, 10, 0, 30, true, true, 0, false));
        assertState("DISABLED");
        assertEquals("[ServerStasis] Disabled by config.", controller.enable());

        config.failure = new IllegalStateException("config not loaded");
        assertEquals("[ServerStasis] Config unavailable; disabled.", controller.enable());
        assertStatus("configUnavailable=true", "enabled=false");

        config.failure = null;
        config.value = active(10, 0);
        assertEquals("[ServerStasis] Enabled.", controller.enable());
        assertState("ACTIVE");

        config.failure = new IllegalStateException("config not loaded");
        assertEquals("[ServerStasis] Already enabled.", controller.enable());
        assertState("ACTIVE");
        assertStatus("configUnavailable=true", "enabled=true");
    }

    @Test
    void firstConfigReadFailureUsesSafeDisabledModeUntilRecovery() {
        config.failure = new IllegalStateException("config not loaded");
        launch(config.value); // launch keeps config.failure set

        assertState("DISABLED");
        assertStatus("configUnavailable=true", "enabled=false");
        assertEquals("[ServerStasis] Config unavailable; disabled.", controller.enable());
        tick();
        assertFalse(host.frozen);
        assertStatus("freezes=0", "failures=0");

        config.failure = null;
        config.value = active(0, 0);
        assertEquals("[ServerStasis] Enabled.", controller.enable());
        assertState("ACTIVE");
        assertStatus("configUnavailable=false", "enabled=true");
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "after recovery the controller should work again");
    }

    @Test
    void failedReloadKeepsTheWholeLastGoodSnapshot() {
        launch(active(10, 0));
        tick();
        assertState("COUNTDOWN");
        clock.advanceSeconds(10);
        tick();
        assertState("AUTO_FROZEN");

        config.failure = new IllegalArgumentException("broken TOML snapshot");
        clock.advanceSeconds(3);
        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "a failed reload must keep the previous settings");
        assertStatus("configUnavailable=true", "enabled=true", "ownsFreeze=true",
            "currentFrozenSeconds=3", "totalFrozenSeconds=3");

        config.failure = null;
        config.value = active(10, 0);
        clock.advanceSeconds(1);
        tick();
        assertState("AUTO_FROZEN");
        assertStatus("configUnavailable=false", "enabled=true", "currentFrozenSeconds=4",
            "totalFrozenSeconds=4");
    }

    @Test
    void saveFailureReportedByServerStillFreezes() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false));
        host.saveResult = false;

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1", "failures=0", "saveWarnings=1");
        assertEquals(1, host.saveCalls);
    }

    @Test
    void saveExceptionStillFreezes() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false));
        host.saveFailure = new IllegalStateException("disk unavailable");

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1", "failures=0", "saveWarnings=1");
    }

    @Test
    void saveTargetProbeWarningIsObservableButDoesNotBlockFreezeOrTheActualSaveAttempt() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false));
        host.saveProbeIssue = "level.dat write probe failed (FileSystemException: locked)";

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "a save readiness warning must not block freezing");
        assertEquals(1, host.saveProbeCalls);
        assertEquals(1, host.saveCalls, "the actual save is still attempted after a warning");
        assertStatus("freezes=1", "failures=0", "saveWarnings=1", "backups=0");
    }

    @Test
    void saveTargetProbeExceptionIsNonFatalAndCountsAsAWarning() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false));
        host.saveProbeFailure = new IllegalStateException("probe unavailable");

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertEquals(1, host.saveProbeCalls);
        assertEquals(1, host.saveCalls);
        assertStatus("freezes=1", "failures=0", "saveWarnings=1");
    }

    @Test
    void freezeFailureEntersRetryWaitThenRecoversAfterBackoff() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false));
        host.freezeFailure = new IllegalStateException("cannot freeze yet");

        tick();
        assertState("RETRY_WAIT");
        assertFalse(host.frozen);
        assertStatus("freezes=0", "failures=1", "ownsFreeze=false");

        clock.advanceSeconds(29);
        tick();
        assertState("RETRY_WAIT");
        assertStatus("freezes=0", "failures=1");

        host.freezeFailure = null;
        clock.advanceSeconds(1);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1", "failures=1", "ownsFreeze=true");
    }

    @Test
    void recentJoinAndLeaveDoNotCauseAnInstantFreezeAtZeroDelay() {
        launch(active(0, 0));
        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();

        tick();
        assertFalse(host.frozen, "player activity grace window must hold");
        assertStatus("freezes=0");

        clock.advanceMillis(500);
        tick();
        assertFalse(host.frozen);
        assertStatus("freezes=0");

        clock.advanceMillis(600);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1");
    }

    @Test
    void recentLeaveIsGuardedSeparatelyFromOlderJoinActivity() {
        launch(active(0, 0));
        host.players = 1;
        controller.playerJoined(); // activity t0
        clock.advanceSeconds(5);
        host.players = 0;
        controller.playerLeft(); // leave t5

        tick();
        assertState("ACTIVE");
        assertFalse(host.frozen);

        clock.advanceMillis(500);
        tick();
        assertState("ACTIVE");
        assertFalse(host.frozen);

        clock.advanceMillis(600);
        tick();
        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
    }

    @Test
    void externalUnfreezeClearsOwnershipButKeepsCompletedFrozenTime() {
        launch(active(10, 0));
        tick();
        clock.advanceSeconds(10);
        tick();
        assertState("AUTO_FROZEN");
        clock.advanceSeconds(4);

        host.frozen = false; // e.g. /tick unfreeze by an administrator
        tick();

        assertState("COUNTDOWN");
        assertStatus("ownsFreeze=false", "frozen=false", "freezes=1", "failures=0",
            "currentFrozenSeconds=0", "totalFrozenSeconds=4", "frozenSeconds=4");

        clock.advanceSeconds(10);
        tick();
        assertState("AUTO_FROZEN");
        assertStatus("ownsFreeze=true", "freezes=2", "totalFrozenSeconds=4");
    }

    @Test
    void increasingStartupGraceWhileFrozenDoesNotDiscardOwnership() {
        launch(active(0, 0));
        tick();
        assertState("AUTO_FROZEN");

        config.value = active(0, 3600);
        clock.advanceSeconds(5);
        tick();

        assertState("AUTO_FROZEN");
        assertStatus("ownsFreeze=true", "frozen=true", "freezes=1");

        host.players = 1;
        controller.playerJoined();
        assertState("ACTIVE");
        assertFalse(host.frozen, "player join must still release our own freeze during grace");
        assertStatus("ownsFreeze=false", "frozen=false");
    }

    @Test
    void commandsAndTicksAreSafeBeforeStartAndAfterStop() {
        controller = new StasisController(clock, config);
        assertEquals("[ServerStasis] Not running.", status());
        assertEquals("[ServerStasis] Not running.", controller.enable());
        assertEquals("[ServerStasis] Not running.", controller.disable());
        assertEquals("[ServerStasis] Not running.", controller.resume());
        tick(); // no exception

        launch(active(0, 0));
        tick();
        assertState("AUTO_FROZEN");
        clock.advanceSeconds(4);

        controller.stopping();
        assertFalse(host.frozen, "stopping should release an owned freeze");
        assertEquals("[ServerStasis] Not running.", status());
        tick();
        assertEquals("[ServerStasis] Not running.", status());
        controller.stopping(); // idempotent
        controller.stop();
        assertEquals("[ServerStasis] Not running.", status());
    }

    @Test
    void stoppingCleansUpEvenIfReleasingTheFreezeThrows() {
        launch(active(0, 0));
        tick();
        assertState("AUTO_FROZEN");
        host.unfreezeFailure = new IllegalStateException("tick manager unavailable");

        assertThrows(IllegalStateException.class, controller::stopping);

        assertEquals("[ServerStasis] Not running.", status());
        tick(); // must not touch the host after cleanup
        assertEquals("[ServerStasis] Not running.", controller.enable());
        controller.stop();
        assertEquals("[ServerStasis] Not running.", status());
    }

    @Test
    void disableDoesNotReleaseAnExternalFreeze() {
        launch(active(10, 0));
        host.frozen = true;
        tick();
        assertState("EXTERNAL_FROZEN");

        assertEquals("[ServerStasis] Disabled.", controller.disable());
        assertTrue(host.frozen, "disabling our logic must leave an administrator's freeze alone");
        assertStatus("state=DISABLED", "ownsFreeze=false", "enabled=false");

        assertEquals("[ServerStasis] Enabled.", controller.enable());
        assertState("EXTERNAL_FROZEN");
        assertStatus("ownsFreeze=false", "frozen=true");
    }

    @Test
    void idleBackupIsOptInAndDoesNotRunForOrdinaryFreeze() {
        launch(active(0, 0));

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1", "backups=0");
        assertTrue(host.commands.isEmpty(), "backupOnFreeze defaults to false");
    }

    @Test
    void idleBackupRunsAfterTheWorldIsFrozenAndIsReportedInStatus() {
        launch(idleBackup(true, "backup create", 1800));

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertEquals(List.of("backup create"), host.commands);
        assertTrue(host.frozenWhenCommandRan, "the backup command must see the frozen world");
        assertStatus("freezes=1", "failures=0", "backups=1", "ownsFreeze=true",
            "saveWarnings=0", "currentFrozenSeconds=0", "totalFrozenSeconds=0", "frozenSeconds=0");
    }

    @Test
    void idleBackupCooldownSkipsEarlyFreezeAndAllowsTheExactBoundary() {
        launch(idleBackup(true, "save-all", 60));

        tick(); // first freeze + backup at t0
        assertEquals(1, host.commands.size());
        assertStatus("freezes=1", "backups=1");

        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(1);
        tick(); // second freeze at t1, still inside the 60s cooldown
        assertTrue(host.frozen);
        assertStatus("freezes=2", "backups=1", "failures=0");
        assertEquals(1, host.commands.size(), "a frozen state alone must not trigger another backup");

        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(59); // t60: exactly 60s after the last successful backup
        tick();
        assertTrue(host.frozen);
        assertStatus("freezes=3", "backups=2", "failures=0");
        assertEquals(List.of("save-all", "save-all"), host.commands);
    }

    @Test
    void zeroBackupCooldownAllowsBackupAfterEverySuccessfulFreeze() {
        launch(idleBackup(true, "save-all", 0));

        tick();
        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(1);
        tick();

        assertStatus("freezes=2", "backups=2", "failures=0");
        assertEquals(2, host.commands.size());
    }

    @Test
    void blankOrNullBackupCommandIsSafelySkipped() {
        for (String command : new String[] { null, "", "   \t" }) {
            clock = new FakeClock();
            host = new FakeHost();
            launch(idleBackup(true, command, 0));

            tick();

            assertState("AUTO_FROZEN");
            assertTrue(host.frozen);
            assertStatus("freezes=1", "backups=0", "failures=0");
            assertTrue(host.commands.isEmpty(), () -> "blank command should be skipped: " + command);
        }
    }

    @Test
    void backupFailureKeepsFreezeIntactIsNotCountedAndRetriesAtNextFreeze() {
        launch(idleBackup(true, "backup create", 3600));
        host.commandFailure = new IllegalStateException("backup tool unavailable");

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen, "a backup failure must never release the freeze");
        assertStatus("freezes=1", "failures=0", "backups=0", "ownsFreeze=true");
        assertEquals(List.of("backup create"), host.commands);

        tick(); // still frozen: no retry loop while the world stays frozen
        assertEquals(1, host.commands.size());

        host.commandFailure = null;
        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(1); // far inside the configured cooldown, but the prior attempt failed
        tick();

        assertState("AUTO_FROZEN");
        assertStatus("freezes=2", "failures=0", "backups=1");
        assertEquals(List.of("backup create", "backup create"), host.commands);
    }

    @Test
    void rejectedBackupCommandIsNotCountedAndDoesNotStartTheCooldown() {
        launch(idleBackup(true, "backup start", 3600));
        host.commandAccepted = false;

        tick();

        assertState("AUTO_FROZEN");
        assertTrue(host.frozen);
        assertStatus("freezes=1", "failures=0", "backups=0", "ownsFreeze=true");
        assertEquals(List.of("backup start"), host.commands);

        tick(); // still frozen: rejected command is not retried in a loop
        assertEquals(1, host.commands.size());

        host.commandAccepted = true;
        host.players = 1;
        controller.playerJoined();
        host.players = 0;
        controller.playerLeft();
        clock.advanceSeconds(1); // far inside 3600s: proves rejection did not start the cooldown
        tick();

        assertState("AUTO_FROZEN");
        assertStatus("freezes=2", "failures=0", "backups=1");
        assertEquals(List.of("backup start", "backup start"), host.commands);
    }

    @Test
    void backupRunsAfterPreFreezeSaveAndFreezeTransition() {
        launch(new StasisSettings(true, 0, 0, 30, true, true, 0, false, true, "save-all", 1800));

        tick();

        assertState("AUTO_FROZEN");
        assertEquals(1, host.saveCalls);
        assertEquals(List.of("save-all"), host.commands);
        assertTrue(host.frozenWhenCommandRan);
        assertStatus("freezes=1", "backups=1");
    }

    private static final class FakeClock implements LongSupplier {
        private static final long NANOS_PER_SECOND = 1_000_000_000L;
        private long now = 10_000 * NANOS_PER_SECOND;

        @Override
        public long getAsLong() {
            return now;
        }

        void advanceSeconds(long seconds) {
            now += seconds * NANOS_PER_SECOND;
        }

        void advanceMillis(long millis) {
            now += millis * 1_000_000L;
        }
    }

    private static final class FakeHost implements StasisHost {
        private int players;
        private boolean frozen;
        private boolean saveResult = true;
        private int saveCalls;
        private RuntimeException saveFailure;
        private RuntimeException freezeFailure;
        private RuntimeException unfreezeFailure;
        private RuntimeException commandFailure;
        private boolean commandAccepted = true;
        private final List<String> commands = new ArrayList<>();
        private boolean frozenWhenCommandRan;
        private String saveProbeIssue;
        private RuntimeException saveProbeFailure;
        private int saveProbeCalls;

        @Override
        public int playerCount() {
            return players;
        }

        @Override
        public boolean isFrozen() {
            return frozen;
        }

        @Override
        public void setFrozen(boolean value) {
            if (value && freezeFailure != null) {
                throw freezeFailure;
            }
            if (!value && unfreezeFailure != null) {
                throw unfreezeFailure;
            }
            frozen = value;
        }

        @Override
        public boolean saveEverything() {
            saveCalls++;
            if (saveFailure != null) {
                throw saveFailure;
            }
            return saveResult;
        }

        @Override
        public String probeSaveTargets() {
            saveProbeCalls++;
            if (saveProbeFailure != null) {
                throw saveProbeFailure;
            }
            return saveProbeIssue;
        }

        @Override
        public boolean runConsoleCommand(String command) {
            commands.add(command);
            frozenWhenCommandRan = frozen;
            if (commandFailure != null) {
                throw commandFailure;
            }
            return commandAccepted;
        }
    }

    private static final class MutableConfig implements Supplier<StasisSettings> {
        private StasisSettings value;
        private RuntimeException failure;

        private MutableConfig(StasisSettings initial) {
            this.value = initial;
        }

        @Override
        public StasisSettings get() {
            if (failure != null) {
                throw failure;
            }
            return value;
        }
    }
}
