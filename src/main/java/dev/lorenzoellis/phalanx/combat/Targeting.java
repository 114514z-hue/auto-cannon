package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Target rules are deliberately blunt: anything whose registry namespace is listed in
 * {@code target_namespaces} is a valid target, and so is any vanilla hostile
 * (an entity implementing {@link Enemy}) when {@code engage_vanilla_hostiles} is on.
 * Players and blacklisted ids are excluded.
 */
public final class Targeting {

    public static boolean isTarget(LivingEntity entity) {
        if (entity == null || !entity.isAlive() || entity.isDeadOrDying()) {
            return false;
        }
        if (entity instanceof Player) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null) {
            return false;
        }
        String full = id.toString();
        for (String blocked : PhalanxConfig.EXTRA_BLACKLIST.get()) {
            if (full.equalsIgnoreCase(blocked) || (blocked.endsWith(":") && full.startsWith(blocked))) {
                return false;
            }
        }
        String namespace = id.getNamespace();
        for (String wanted : PhalanxConfig.NAMESPACES.get()) {
            if (namespace.equalsIgnoreCase(wanted)) {
                return true;
            }
        }
        if (PhalanxConfig.NON_VANILLA.get() && !"minecraft".equalsIgnoreCase(namespace)) {
            return true;
        }
        return PhalanxConfig.VANILLA_HOSTILES.get() && entity instanceof Enemy;
    }

    /**
     * Nearest engageable target. Candidates are walked from closest outward and the first one with a
     * clear shot wins, so a mob behind a wall never masks a mob standing in the open closer to the rim.
     */
    public static LivingEntity findNearest(ServerLevel level, Vec3 origin, double radius) {
        double r2 = radius * radius;
        AABB box = AABB.ofSize(origin, radius * 2.0D, radius * 2.0D, radius * 2.0D);
        List<LivingEntity> candidates =
                level.getEntitiesOfClass(LivingEntity.class, box, Targeting::isTarget);
        if (candidates.isEmpty()) {
            return null;
        }
        List<LivingEntity> sorted = new ArrayList<>(candidates.size());
        for (LivingEntity candidate : candidates) {
            if (candidate.distanceToSqr(origin) <= r2) {
                sorted.add(candidate);
            }
        }
        sorted.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));

        int checks = 0;
        for (LivingEntity candidate : sorted) {
            if (checks++ >= MAX_SIGHT_CHECKS) {
                break;
            }
            if (hasLineOfSight(level, origin, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /** How many of the closest candidates get a ray test per acquisition pass. */
    private static final int MAX_SIGHT_CHECKS = 10;

    /** Start the ray slightly forward so it does not begin inside the turret's own block shape. */
    private static final double MUZZLE_OFFSET = 0.6D;

    /**
     * True when the gun has an unobstructed path to the target. Two probes are used: eye height and
     * mid-body, so a mob standing in a ditch with only its head showing still counts as visible.
     */
    public static boolean hasLineOfSight(ServerLevel level, Vec3 origin, LivingEntity target) {
        if (!PhalanxConfig.LINE_OF_SIGHT.get()) {
            return true;
        }
        if (target == null || !target.isAlive()) {
            return false;
        }
        Vec3 eye = target.getEyePosition();
        if (origin.distanceToSqr(eye) <= (MUZZLE_OFFSET + 0.6D) * (MUZZLE_OFFSET + 0.6D)) {
            return true;
        }
        if (clear(level, origin, eye)) {
            return true;
        }
        Vec3 body = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        return clear(level, origin, body);
    }

    private static boolean clear(ServerLevel level, Vec3 origin, Vec3 aim) {
        Vec3 delta = aim.subtract(origin);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return true;
        }
        Vec3 from = origin.add(delta.scale(Math.min(MUZZLE_OFFSET / length, 0.8D)));
        BlockHitResult hit = level.clip(new ClipContext(from, aim,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        return hit.getType() == HitResult.Type.MISS;
    }

    public static boolean within(LivingEntity entity, BlockPos pos, double radius) {
        return entity.distanceToSqr(Vec3.atCenterOf(pos)) <= radius * radius;
    }

    private Targeting() {
    }
}
