# Auto Cannon

**A fully automatic close-in weapon system turret mod for Minecraft 1.20.1 Forge.**

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-3C8527?style=flat-square)
![Forge 47.4+](https://img.shields.io/badge/Forge-47.4%2B-E04E14?style=flat-square)
![Version 1.3.1](https://img.shields.io/badge/version-1.3.1-2563EB?style=flat-square)
![License CC BY-NC-SA 4.0](https://img.shields.io/badge/license-CC%20BY--NC--SA%204.0-6B7280?style=flat-square)

![Auto Cannon preview](docs/preview.png)

Auto Cannon adds a block-shaped automated defense turret inspired by modern naval close-in weapon systems. Once placed, the turret automatically acquires targets, slews its mount, and fires without player input, ammo items, or redstone signal unless configured otherwise. It is designed as a configurable base-defense weapon for modded survival and horror modpacks.

- **Display Name:** Auto Cannon
- **Mod ID:** `phalanx` (kept for compatibility with existing saves and configs)
- **Block ID:** `phalanx:phalanx`
- **Author:** Lorenzo Oliver Ellis
- **License:** [CC BY-NC-SA 4.0](LICENSE)

## Features

- **Automatic engagement** inside a 128-block spherical envelope, tunable from 16 to 512 blocks.
- **1200 RPM cyclic fire rate** by default: one round per tick with infinite feed, no spin-up, no overheat, and no reload pause.
- **Hitscan ballistics** that stop at solid blocks, so the turret cannot shoot through walls or terrain.
- **Explosive warheads:** 40 direct damage plus a 2.5-block blast radius with distance falloff.
- **Configurable target rules:** namespace lists, all-modded-entity mode, vanilla hostile mobs, blacklist entries, and invulnerability bypass.
- **Line-of-sight checks:** hidden or burrowed targets are skipped, and blocked targets are dropped instead of shot through the ground.
- **Server-driven turret servos:** 9 degrees per tick yaw and 7 degrees per tick elevation, with range-scaled aim tolerance.
- **Custom hand-built renderer:** animated yaw, elevation, six-barrel spin, recoil, and muzzle flash with no GeckoLib or external model library.
- **Kill feed summaries:** grouped kill notifications sent to nearby players instead of one chat line per round.
- **Drop-in configuration:** all behavior is tuned through `config/phalanx-common.toml` without rebuilding the mod.

## Requirements and Compatibility

| Requirement | Version / Notes |
| --- | --- |
| Minecraft | 1.20.1 |
| Forge | 47.4.x or newer (built against Forge 47.4.23) |
| Java | 17 |
| Installation side | Client and server (server-authoritative combat plus custom client renderer) |
| Mod loader | Forge only (not Fabric / NeoForge) |

The mod is compiled for Minecraft 1.20.1 Forge and declares a Minecraft dependency range of `[1.20.1,1.21)`.

## Installation

1. Install Minecraft 1.20.1 with Forge 47.4.x or newer.
2. Download `auto-cannon-1.3.1.jar` from the [Releases](../../releases) page.
3. Place the JAR in your instance's `mods/` folder.
4. Launch the game. On first start, the mod creates `config/phalanx-common.toml`.
5. Find the **Auto Cannon** creative tab or craft the block in survival.

## Crafting

The turret is crafted in a crafting table using iron blocks, a dispenser, and a redstone block:

```text
I D I
I R I
I I I
```

- `I` = Iron Block (7 required)
- `D` = Dispenser (1 required)
- `R` = Redstone Block (1 required)

The block has hardness 6.0, blast resistance 12.0, requires an iron pickaxe or better to drop, and can be recovered with a pickaxe.

## How It Works

### Target Acquisition

Every 4 ticks, the block entity searches for living entities inside the configured engagement radius. Candidates are sorted from nearest to farthest, and up to the 10 closest candidates are checked for line of sight. The first visible valid target is cached by entity ID; on the remaining ticks, the turret simply validates that the cached entity still exists, is alive, and remains inside range.

While a target is held, line of sight is rechecked every tick. If the target moves behind cover, the lock is cleared and the turret returns to its resting elevation instead of firing into terrain.

### Targeting Rules

A living entity is considered a valid target only when all of the following checks agree:

1. The entity is alive and not a player.
2. Its full entity ID is not matched by `extra_blacklist` (exact match, case-insensitive, or a namespace prefix ending with `:`).
3. At least one of these conditions is true:
   - Its namespace is listed in `target_namespaces`.
   - `engage_all_non_vanilla` is enabled and its namespace is not `minecraft`.
   - `engage_vanilla_hostiles` is enabled and the entity implements the vanilla `Enemy` interface.
4. Line-of-sight checks pass when `require_line_of_sight` is enabled.

Because `engage_all_non_vanilla` is enabled by default, modded passive creatures and NPCs are also targeted unless they are added to `extra_blacklist` or the option is disabled.

### Aiming and Firing

The turret pivot sits at the center of the block, 0.8 blocks above its base. The mount turns at up to 9 degrees per tick and elevates at up to 7 degrees per tick, clamped between -10 and 85 degrees. When no target is present, it returns to a 10-degree rest elevation.

Aim tolerance scales with distance so that longer shots require tighter alignment: the allowed angular error is `atan2(0.75, distance)`, clamped between 0.8 and 2.5 degrees. When aligned, the turret accumulates fire ticks according to `fire_rate_rpm`; at the default 1200 RPM, this produces one shot per tick. Projectiles are spawned at a muzzle offset of 0.92 blocks from the pivot, aimed at the target's bounding-box center, with a small 0.25-degree spread.

Each shot plays a custom gunfire sound, emits flame particles, increments the barrel spin animation, applies recoil, and triggers a two-plane muzzle flash.

### Hit Resolution and Warhead

Each round performs an immediate hitscan trace:

1. A block raycast finds the first solid collision surface, ignoring fluids.
2. Valid living targets are tested against their bounding boxes expanded by 0.4 blocks.
3. If the nearest hit is an entity, the warhead detonates on it. If not, the round sparks on the block surface or at maximum range.
4. `corner_tolerance` (default 1.0 block) allows hits on entities pressed flush against walls or corners, where the ray touches the block face slightly before the entity hitbox.

On impact, the warhead applies:

- Direct damage to the struck entity.
- Splash damage to other valid targets within `blast_radius`, scaled by `blast_ratio` and a linear distance falloff.
- A small upward and outward knockback impulse when damage is accepted.
- Optional terrain destruction inside the blast sphere when `destroy_blocks` is enabled (drops are disabled).

If a target rejects `hurt()` and `ignore_invulnerable` is enabled, the mod writes the remaining health directly and kills or discards the entity when its health reaches zero. This prevents horror-mod entities with custom damage immunities from ignoring the turret.

### Visuals and Audio

The block itself occupies a 1x1 footprint with a custom collision shape. Its block entity is drawn by a hand-written renderer at 1.75x scale, producing a silhouette about 1.6 blocks wide and tall. The model includes:

- Octagonal pedestal with eight bolts
- Stepped radar dome with glass sensor panels, top antenna, and crossbar
- Six-barrel rotary cannon with barrel shrouds and a gun shield
- Twin side ammunition drums with three-stage collars and feed elbows
- Side cooling grates and a yellow-black hazard stripe
- Crossed two-plane muzzle flash that rotates with the barrel cluster

All surfaces use a single 64x64 texture atlas. The mod does not depend on GeckoLib or any third-party model library.

### Kill Feed

When a round finishes off one or more targets, the turret records their display names. Notifications are grouped by entity name so sustained fire produces one readable summary instead of a wall of chat messages. The summary is sent to players within engage radius plus 32 blocks.

## Configuration

Configuration is stored in `config/phalanx-common.toml`. The file is generated on first launch.

### `[general]`

| Option | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Master switch. When disabled, the turret clears its target and stops firing. |
| `require_redstone` | `false` | When enabled, the turret only fires while receiving a redstone signal. |

### `[targeting]`

| Option | Default | Range / Notes |
| --- | --- | --- |
| `engage_radius` | `128` | 16 to 512 blocks. Spherical engagement envelope. |
| `target_namespaces` | `["the_wonderland"]` | Entity namespace list treated as hostile. |
| `extra_blacklist` | `[]` | Full entity IDs or namespace prefixes that are never attacked. Example: `["the_wonderland:wanderer_gift"]`. |
| `ignore_invulnerable` | `true` | If `hurt()` rejects damage, write health directly and kill the target. |
| `engage_vanilla_hostiles` | `true` | Also attack vanilla mobs implementing the `Enemy` interface. |
| `engage_all_non_vanilla` | `true` | Attack every living entity whose namespace is not `minecraft`. |
| `require_line_of_sight` | `true` | Require a clear block ray before acquiring or holding a target. |

### `[weapon]`

| Option | Default | Range / Notes |
| --- | --- | --- |
| `fire_rate_rpm` | `1200` | 60 to 6000 rounds per minute. 1200 is one round per tick. |
| `damage` | `40.0` | 1.0 to 1000.0 direct hit damage in health points (40 = 20 hearts). |
| `blast_radius` | `2.5` | 0.0 to 8.0 blocks. Explosive splash radius. |
| `blast_ratio` | `0.6` | 0.0 to 5.0 multiplier for splash damage before distance falloff. |
| `destroy_blocks` | `false` | Allow warheads to break terrain. Disabled by default. |
| `sound_volume` | `0.35` | 0.0 to 2.0 gunfire volume. |
| `corner_tolerance` | `1.0` | 0.0 to 4.0 blocks of corner hit tolerance against blocking terrain. |

### `[killfeed]`

| Option | Default | Range / Notes |
| --- | --- | --- |
| `enabled` | `true` | Post grouped kill summaries to nearby players' chat. |
| `interval_seconds` | `3` | 0 to 60 seconds between summaries. `0` sends every kill immediately. |

## Building from Source

Build requirements: JDK 17 and an internet connection for the first ForgeGradle dependency download.

```bash
git clone https://github.com/114514z-hue/auto-cannon.git
cd auto-cannon
./gradlew build
```

On Windows, use `gradlew.bat build`. The first build downloads ForgeGradle, Minecraft 1.20.1, and mappings (several hundred megabytes). The finished mod JAR is written to:

```text
build/libs/auto-cannon-1.3.1.jar
```

## Project Structure

```text
dev.lorenzoellis.phalanx
├── PhalanxMod                  Mod entry point; registers blocks, items, block entities, sounds, creative tab, and config
├── config/PhalanxConfig        ForgeConfigSpec definition and all tunable values
├── registry/
│   ├── ModBlocks               Registers the Auto Cannon block and its properties
│   ├── ModItems                Registers the block item
│   ├── ModBlockEntities        Registers the Auto Cannon block entity type
│   ├── ModSounds               Registers the custom gunfire sound event
│   └── ModCreativeTabs         Adds the Auto Cannon creative tab
├── block/
│   ├── PhalanxBlock            Block shape, collision, render shape, and server/client ticker binding
│   └── PhalanxBlockEntity      Target lock, servo aiming, firing loop, kill feed, NBT and network sync
├── combat/
│   ├── Targeting               Target predicate, nearest-target search, and line-of-sight checks
│   ├── Hitscan                 Block and entity ray resolution with corner tolerance
│   └── Warhead                 Direct damage, splash damage, invulnerability bypass, and terrain destruction
└── client/
    ├── PhalanxRenderer         Hand-built 1.75x block entity geometry and animation
    └── ClientSetup             Registers the block entity renderer
```

## Known Limitations

- Rounds are hitscan only; there is no physical projectile entity, tracer entity, or interceptable flight phase.
- Target acquisition only sees loaded entities in loaded chunks; the turret does not force chunks to load.
- The block entity sends block updates while tracking or firing. Many active turrets in a small area can increase network traffic.
- `engage_all_non_vanilla` also covers passive modded creatures and modded NPCs. Use `extra_blacklist` or disable the option when compatibility with specific mods is needed.
- Enabling `destroy_blocks` at 1200 RPM can rapidly destroy terrain and cause significant lag.
- The mod is built for Minecraft 1.20.1 Forge and has not been verified across every modpack or entity mod; behavior may need adjustment for specific packs.

## License

This project is released under the [Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International License](LICENSE) (CC BY-NC-SA 4.0).

You may share and adapt the material for non-commercial purposes, provided you give appropriate credit to **Lorenzo Oliver Ellis** and distribute derivative works under the same license.