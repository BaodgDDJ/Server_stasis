package com.hro.serverstasis;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server Stasis 1.2.1
 *
 * NOTE: SPEC must stay the LAST field assigned in the static block.
 * Java runs static initialisers in declaration order, so moving
 * SPEC = BUILDER.build() above the define(...) calls would leave the
 * other fields null and cause a NullPointerException at runtime.
 */
public final class StasisConfig {

    private static final ModConfigSpec.Builder BUILDER =
        new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED =
        BUILDER
            .comment("Master switch for Server Stasis.")
            .define("enabled", true);

    public static final ModConfigSpec.IntValue EMPTY_DELAY_SECONDS =
        BUILDER
            .comment(
                "Seconds the server must stay empty before the world is frozen.",
                "0 freezes immediately (the countdown log is skipped)."
            )
            .defineInRange("emptyDelaySeconds", 60, 0, 86400);

    public static final ModConfigSpec.IntValue STARTUP_GRACE_SECONDS =
        BUILDER
            .comment(
                "Seconds after server start during which freezing is skipped.",
                "Keep this above 0 so the world finishes loading first."
            )
            .defineInRange("startupGraceSeconds", 120, 0, 86400);

    public static final ModConfigSpec.IntValue RETRY_DELAY_SECONDS =
        BUILDER
            .comment("Seconds to wait before retrying after a failure.")
            .defineInRange("retryDelaySeconds", 30, 1, 3600);

    public static final ModConfigSpec.BooleanValue SAVE_BEFORE_FREEZE =
        BUILDER
            .comment("Save the world before freezing.")
            .define("saveBeforeFreeze", true);

    public static final ModConfigSpec.BooleanValue RESPECT_MANUAL_FREEZE =
        BUILDER
            .comment(
                "If true, a freeze issued by an admin (/tick freeze) is left alone."
            )
            .define("respectManualFreeze", true);

    public static final ModConfigSpec.IntValue STATE_CHECK_INTERVAL_SECONDS =
        BUILDER
            .comment("How often the controller re-evaluates state, in seconds.")
            .defineInRange("stateCheckIntervalSeconds", 10, 5, 3600);

    public static final ModConfigSpec.BooleanValue DEBUG =
        BUILDER
            .comment("Verbose logging.")
            .define("debug", false);

    public static final ModConfigSpec.BooleanValue BACKUP_ON_FREEZE =
        BUILDER
            .comment(
                "Run an idle backup command after the world has been auto-frozen.",
                "The command is executed on the server console, for example 'save-all' or a backup mod command.",
                "Leave backupCommand empty to disable. Default is off."
            )
            .define("backupOnFreeze", false);

    public static final ModConfigSpec.ConfigValue<String> BACKUP_COMMAND =
        BUILDER
            .comment(
                "Console command used for the idle backup (without a leading slash).",
                "Only used when backupOnFreeze is true. Blank disables the hook."
            )
            .define("backupCommand", StasisSettings.DEFAULT_BACKUP_COMMAND);

    public static final ModConfigSpec.IntValue BACKUP_COOLDOWN_SECONDS =
        BUILDER
            .comment(
                "Minimum seconds between two successful idle backups.",
                "0 allows a backup after every successful auto-freeze."
            )
            .defineInRange("backupCooldownSeconds", StasisSettings.DEFAULT_BACKUP_COOLDOWN_SECONDS, 0, 86400);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private StasisConfig() {
    }
}
