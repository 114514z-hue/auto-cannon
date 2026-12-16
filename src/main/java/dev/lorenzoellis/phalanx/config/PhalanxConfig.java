package dev.lorenzoellis.phalanx.config;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Everything the turret does is driven from this file so the behaviour can be retuned
 * without a rebuild. Defaults are tuned for horror-mod base defence, not for balance.
 */
public final class PhalanxConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.IntValue ENGAGE_RADIUS;
    public static final ForgeConfigSpec.IntValue FIRE_RATE_RPM;
    public static final ForgeConfigSpec.DoubleValue DAMAGE;
    public static final ForgeConfigSpec.DoubleValue BLAST_RADIUS;
    public static final ForgeConfigSpec.DoubleValue BLAST_RATIO;
    public static final ForgeConfigSpec.BooleanValue DESTROY_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_REDSTONE;
    public static final ForgeConfigSpec.BooleanValue IGNORE_INVULNERABLE;
    public static final ForgeConfigSpec.BooleanValue VANILLA_HOSTILES;
    public static final ForgeConfigSpec.BooleanValue LINE_OF_SIGHT;
    public static final ForgeConfigSpec.BooleanValue NON_VANILLA;
    public static final ForgeConfigSpec.DoubleValue WALL_TOLERANCE;
    public static final ForgeConfigSpec.BooleanValue KILL_FEED;
    public static final ForgeConfigSpec.IntValue KILL_FEED_INTERVAL;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NAMESPACES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA_BLACKLIST;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Master switch. When false the turret does nothing at all.").push("general");
        ENABLED = b.define("enabled", true);
        REQUIRE_REDSTONE = b.comment("When true the turret only fires while receiving a redstone signal.")
                .define("require_redstone", false);
        b.pop();

        b.comment("Target acquisition.").push("targeting");
        ENGAGE_RADIUS = b.comment("Engagement radius in blocks.")
                .defineInRange("engage_radius", 128, 16, 512);
        NAMESPACES = b.comment("Entity namespaces considered hostile. Only entities whose type id starts with one of these is fired on.",
                        "Defaults to the horror mod only. Add more namespaces here when more mods join the pack.")
                .defineListAllowEmpty("target_namespaces", List.of("the_wonderland"),
                        o -> o instanceof String s && !s.isBlank());
        EXTRA_BLACKLIST = b.comment("Full entity ids that must never be engaged, e.g. \"the_wonderland:wanderer_gift\".")
                .defineListAllowEmpty("extra_blacklist", List.of(),
                        o -> o instanceof String s && !s.isBlank());
        IGNORE_INVULNERABLE = b.comment("If a target rejects damage (hurt() returns false), kill it outright instead of giving up.")
                .define("ignore_invulnerable", true);
        VANILLA_HOSTILES = b.comment("Also engage vanilla hostile mobs, i.e. anything implementing the Enemy interface",
                        "(zombies, skeletons, creepers, endermen, piglins, the wither, ...).",
                        "Passive and neutral vanilla creatures are never engaged.")
                .define("engage_vanilla_hostiles", true);
        NON_VANILLA = b.comment("Engage every living entity whose type id is NOT in the minecraft namespace,",
                        "i.e. anything added by a mod. This is the rule that matters: no whitelist maintenance,",
                        "a new horror mod works the moment it is installed.",
                        "Warning: modded passive animals and modded NPCs are covered by this too. Use",
                        "extra_blacklist to spare specific ids, or set this to false and manage target_namespaces by hand.")
                .define("engage_all_non_vanilla", true);
        LINE_OF_SIGHT = b.comment("Only engage targets the gun can actually see: a target hidden behind terrain",
                        "(inside a cave, under a floor, behind a wall) is ignored, and a target that burrows or breaks line",
                        "of sight mid-burst is dropped instead of being shot at through the ground.",
                        "Turn this off to go back to the old 'shoot anything in radius' behaviour.")
                .define("require_line_of_sight", true);
        b.pop();

        b.comment("Weapon behaviour.").push("weapon");
        FIRE_RATE_RPM = b.comment("Rounds per minute. 1200 is one round every tick. No spin-up, no overheat, no pause.")
                .defineInRange("fire_rate_rpm", 1200, 60, 6000);
        DAMAGE = b.comment("Direct hit damage per round, in half hearts.")
                .defineInRange("damage", 40.0D, 1.0D, 1000.0D);
        BLAST_RADIUS = b.comment("Radius of the explosive charge that detonates on every impact.")
                .defineInRange("blast_radius", 2.5D, 0.0D, 8.0D);
        BLAST_RATIO = b.comment("Fraction of the round damage applied to entities caught in the blast, before distance falloff.")
                .defineInRange("blast_ratio", 0.6D, 0.0D, 5.0D);
        DESTROY_BLOCKS = b.comment("Let the warheads break terrain. Off by default: at 20 rounds per second this shreds the base.")
                .define("destroy_blocks", false);
        SOUND_VOLUME = b.comment("Gun report volume, 1.0 is the vanilla default. Kept low so sustained fire is not painful.")
                .defineInRange("sound_volume", 0.35D, 0.0D, 2.0D);
        WALL_TOLERANCE = b.comment("Hit tolerance at corners, in blocks. A contact squeezed into a corner sits flush",
                        "against the wall, so the ray meets the block face a hair before the hitbox. Anything whose",
                        "hitbox starts within this distance of the terrain the round would bury itself in still counts",
                        "as a hit. 1.0 lets the gun shave the lip of a corner; set 0 for strict ray-versus-block order.")
                .defineInRange("corner_tolerance", 1.0D, 0.0D, 4.0D);
        b.pop();

        b.comment("Kill notifications posted to chat when the turret finishes something off.").push("killfeed");
        KILL_FEED = b.comment("Post a chat line summarising what the turret killed. Without this there is no way",
                        "to tell which horror-mod entity the gun just shredded at the edge of the base.")
                .define("enabled", true);
        KILL_FEED_INTERVAL = b.comment("Seconds between summaries. Kills inside the window are grouped per",
                        "entity name, so a 20-rounds-per-second burst produces one line, not twenty.",
                        "0 posts every kill immediately (chat will scroll fast).")
                .defineInRange("interval_seconds", 3, 0, 60);
        b.pop();

        SPEC = b.build();
    }

    private PhalanxConfig() {
    }
}
