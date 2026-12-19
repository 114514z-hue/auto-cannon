package dev.lorenzoellis.phalanx.config;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;
import net.minecraftforge.common.ForgeConfigSpec.DoubleValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

public final class PhalanxConfig {
   public static final ForgeConfigSpec SPEC;
   public static final BooleanValue ENABLED;
   public static final IntValue ENGAGE_RADIUS;
   public static final IntValue FIRE_RATE_RPM;
   public static final DoubleValue DAMAGE;
   public static final DoubleValue BLAST_RADIUS;
   public static final DoubleValue BLAST_RATIO;
   public static final BooleanValue DESTROY_BLOCKS;
   public static final DoubleValue SOUND_VOLUME;
   public static final BooleanValue REQUIRE_REDSTONE;
   public static final BooleanValue IGNORE_INVULNERABLE;
   public static final BooleanValue VANILLA_HOSTILES;
   public static final BooleanValue LINE_OF_SIGHT;
   public static final BooleanValue NON_VANILLA;
   public static final DoubleValue WALL_TOLERANCE;
   public static final BooleanValue KILL_FEED;
   public static final IntValue KILL_FEED_INTERVAL;
   public static final ConfigValue<List<? extends String>> NAMESPACES;
   public static final ConfigValue<List<? extends String>> EXTRA_BLACKLIST;
   public static final BooleanValue TRACERS, MUZZLE_SMOKE, SHELL_CASINGS, IMPACT_EFFECTS;
   public static final IntValue TRACER_BRIGHT_EVERY, TRACER_POOL_SIZE, SHELL_CASING_EVERY, VISUAL_SYNC_INTERVAL;
   public static final DoubleValue TRACER_DISTANCE, MUZZLE_FLASH_SCALE, SMOKE_RATE, MODEL_LOD_DISTANCE;
   public static final BooleanValue LOOP_FIRE, SERVO_SOUND, LOCK_ON_SOUND;
   public static final IntValue MAX_SOUND_INSTANCES;

   private PhalanxConfig() {
   }

   static {
      Builder b = new Builder();
      b.comment("Master switch. When false the turret does nothing at all.").push("general");
      ENABLED = b.define("enabled", true);
      REQUIRE_REDSTONE = b.comment("When true the turret only fires while receiving a redstone signal.").define("require_redstone", false);
      b.pop();
      b.comment("Target acquisition.").push("targeting");
      ENGAGE_RADIUS = b.comment("Engagement radius in blocks.").defineInRange("engage_radius", 128, 16, 512);
      NAMESPACES = b.comment(
            new String[]{
               "Entity namespaces considered hostile. Only entities whose type id starts with one of these is fired on.",
               "Defaults to the horror mod only. Add more namespaces here when more mods join the pack."
            }
         )
         .defineListAllowEmpty("target_namespaces", List.of("the_wonderland"), o -> {
            if (o instanceof String s && !s.isBlank()) {
               return true;
            }

            return false;
         });
      EXTRA_BLACKLIST = b.comment("Full entity ids that must never be engaged, e.g. \"the_wonderland:wanderer_gift\".")
         .defineListAllowEmpty("extra_blacklist", List.of(), o -> {
            if (o instanceof String s && !s.isBlank()) {
               return true;
            }

            return false;
         });
      IGNORE_INVULNERABLE = b.comment("If a target rejects damage (hurt() returns false), kill it outright instead of giving up.")
         .define("ignore_invulnerable", true);
      VANILLA_HOSTILES = b.comment(
            new String[]{
               "Also engage vanilla hostile mobs, i.e. anything implementing the Enemy interface",
               "(zombies, skeletons, creepers, endermen, piglins, the wither, ...).",
               "Passive and neutral vanilla creatures are never engaged."
            }
         )
         .define("engage_vanilla_hostiles", true);
      NON_VANILLA = b.comment(
            new String[]{
               "Engage every living entity whose type id is NOT in the minecraft namespace,",
               "i.e. anything added by a mod. This is the rule that matters: no whitelist maintenance,",
               "a new horror mod works the moment it is installed.",
               "Warning: modded passive animals and modded NPCs are covered by this too. Use",
               "extra_blacklist to spare specific ids, or set this to false and manage target_namespaces by hand."
            }
         )
         .define("engage_all_non_vanilla", true);
      LINE_OF_SIGHT = b.comment(
            new String[]{
               "Only engage targets the gun can actually see: a target hidden behind terrain",
               "(inside a cave, under a floor, behind a wall) is ignored, and a target that burrows or breaks line",
               "of sight mid-burst is dropped instead of being shot at through the ground.",
               "Turn this off to go back to the old 'shoot anything in radius' behaviour."
            }
         )
         .define("require_line_of_sight", true);
      b.pop();
      b.comment("Weapon behaviour.").push("weapon");
      FIRE_RATE_RPM = b.comment("Rounds per minute. 1200 is one round every tick. No spin-up, no overheat, no pause.")
         .defineInRange("fire_rate_rpm", 1200, 60, 6000);
      DAMAGE = b.comment("Direct hit damage per round, in half hearts.").defineInRange("damage", 40.0, 1.0, 1000.0);
      BLAST_RADIUS = b.comment("Radius of the explosive charge that detonates on every impact.").defineInRange("blast_radius", 2.5, 0.0, 8.0);
      BLAST_RATIO = b.comment("Fraction of the round damage applied to entities caught in the blast, before distance falloff.")
         .defineInRange("blast_ratio", 0.6, 0.0, 5.0);
      DESTROY_BLOCKS = b.comment("Let the warheads break terrain. Off by default: at 20 rounds per second this shreds the base.")
         .define("destroy_blocks", false);
      SOUND_VOLUME = b.comment("Master volume for firing loops, servo and lock sound.")
         .defineInRange("sound_volume", 0.35, 0.0, 2.0);
      WALL_TOLERANCE = b.comment(
            new String[]{
               "Hit tolerance at corners, in blocks. A contact squeezed into a corner sits flush",
               "against the wall, so the ray meets the block face a hair before the hitbox. Anything whose",
               "hitbox starts within this distance of the terrain the round would bury itself in still counts",
               "as a hit. 1.0 lets the gun shave the lip of a corner; set 0 for strict ray-versus-block order."
            }
         )
         .defineInRange("corner_tolerance", 1.0, 0.0, 4.0);
      b.pop();
      b.comment("Kill notifications posted to chat when the turret finishes something off.").push("killfeed");
      KILL_FEED = b.comment(
            new String[]{
               "Post a chat line summarising what the turret killed. Without this there is no way",
               "to tell which horror-mod entity the gun just shredded at the edge of the base."
            }
         )
         .define("enabled", true);
      KILL_FEED_INTERVAL = b.comment(
            new String[]{
               "Seconds between summaries. Kills inside the window are grouped per",
               "entity name, so a 20-rounds-per-second burst produces one line, not twenty.",
               "0 posts every kill immediately (chat will scroll fast)."
            }
         )
         .defineInRange("interval_seconds", 3, 0, 60);
      b.pop();
      b.comment("Client-side firing visuals. Hitscan remains authoritative.").push("effects");
      TRACERS = b.comment("Draw pooled cosmetic tracer ribbons.").define("tracers_enabled", true);
      TRACER_BRIGHT_EVERY = b.comment("Every Nth shot is bright. 0 makes all tracers faint.").defineInRange("tracer_bright_every", 3, 0, 10);
      TRACER_DISTANCE = b.comment("Maximum visual effect distance in blocks.").defineInRange("tracer_render_distance", 96.0, 16.0, 256.0);
      TRACER_POOL_SIZE = b.comment("Global client tracer ring capacity. Oldest slot is overwritten when full.").defineInRange("tracer_pool_size", 64, 16, 256);
      MUZZLE_FLASH_SCALE = b.comment("Size multiplier for crossed muzzle flash and circular glow.").defineInRange("muzzle_flash_scale", 1.0, 0.25, 3.0);
      MUZZLE_SMOKE = b.comment("Render bounded cosmetic smoke puffs.").define("muzzle_smoke", true);
      SMOKE_RATE = b.comment("Maximum smoke puffs per second per firing turret.").defineInRange("smoke_puffs_per_second", 5.5, 0.0, 20.0);
      SHELL_CASINGS = b.comment("Draw short-lived visual brass casings.").define("shell_casings", true);
      SHELL_CASING_EVERY = b.comment("Eject one cosmetic casing every N rounds. 0 disables ejection.").defineInRange("shell_casing_every", 2, 0, 8);
      IMPACT_EFFECTS = b.comment("Render a brief pooled glow at the hitscan endpoint.").define("impact_effects", true);
      b.pop();
      b.comment("Client and network performance.").push("performance");
      MODEL_LOD_DISTANCE = b.comment("Distance in blocks for simplified turret model.").defineInRange("model_lod_distance", 48.0, 16.0, 160.0);
      VISUAL_SYNC_INTERVAL = b.comment("Minimum ticks between moving turret state updates. State transitions remain immediate.").defineInRange("visual_sync_interval", 4, 1, 20);
      b.pop();
      b.comment("Turret audio.").push("sound");
      LOOP_FIRE = b.comment("Enable continuous firing audio.").define("loop_fire", true);
      SERVO_SOUND = b.comment("Play the servo while moving near a player.").define("servo_sound", true);
      LOCK_ON_SOUND = b.comment("Play a short target acquisition cue.").define("lock_on_sound", true);
      MAX_SOUND_INSTANCES = b.comment("Maximum nearby turrets with live sound. Each uses at most four layers.").defineInRange("max_instances", 4, 1, 16);
      b.pop();
      SPEC = b.build();
   }
}
