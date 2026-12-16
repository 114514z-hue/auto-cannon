package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Explosive 20 mm warhead: direct damage plus a small shaped charge around the impact point. */
public final class Warhead {

    public static List<LivingEntity> impact(ServerLevel level, Vec3 at, LivingEntity primary) {
        double damage = PhalanxConfig.DAMAGE.get();
        double radius = PhalanxConfig.BLAST_RADIUS.get();
        double ratio = PhalanxConfig.BLAST_RATIO.get();

        List<LivingEntity> killed = new ArrayList<>(4);
        if (primary != null && hurt(level, primary, damage, at)) {
            killed.add(primary);
        }

        if (radius > 0.0D) {
            AABB box = AABB.ofSize(at, radius * 2.0D, radius * 2.0D, radius * 2.0D);
            for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, box, Targeting::isTarget)) {
                if (caught == primary) {
                    continue;
                }
                Vec3 centre = caught.getBoundingBox().getCenter();
                double distance = centre.distanceTo(at);
                if (distance > radius) {
                    continue;
                }
                double falloff = 1.0D - (distance / radius);
                if (hurt(level, caught, damage * ratio * falloff, at)) {
                    killed.add(caught);
                }
            }
        }

        if (PhalanxConfig.DESTROY_BLOCKS.get()) {
            breakTerrain(level, at, radius);
        }

        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.15D, 0.15D, 0.15D, 0.12D);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 3, 0.1D, 0.1D, 0.1D, 0.02D);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 4, 0.2D, 0.2D, 0.2D, 0.03D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL,
                0.45F, 1.6F);
        return killed;
    }

    /** @return true when this hit is what finished the target off. */
    private static boolean hurt(ServerLevel level, LivingEntity target, double amount, Vec3 from) {
        if (amount <= 0.0D || target.isDeadOrDying()) {
            return false;
        }
        boolean wasAlive = target.isAlive();
        boolean accepted = target.hurt(level.damageSources().magic(), (float) amount);
        if (!accepted && PhalanxConfig.IGNORE_INVULNERABLE.get()) {
            // The contact's own hurt() refused the round. Rather than give up, write the damage
            // straight into the health field; that is the only path mods cannot veto.
            boolean killed = forceHurt(level, target, (float) amount);
            return killed || target.isDeadOrDying();
        }
        Vec3 push = target.position().subtract(from);
        if (push.lengthSqr() > 1.0E-6D) {
            push = push.normalize().scale(0.35D);
        } else {
            push = Vec3.ZERO;
        }
        target.push(push.x, 0.18D, push.z);
        return wasAlive && target.isDeadOrDying();
    }

    /**
     * Damage path that bypasses an overridden {@code hurt()} entirely: the health field is written
     * directly and, once it reaches zero, the entity is taken off the world. Horror-mod contacts
     * routinely return false for every damage type they do not like, which used to make them look
     * immune to the gun.
     *
     * @return true when the target was finished off by this call
     */
    private static boolean forceHurt(ServerLevel level, LivingEntity target, float amount) {
        float remaining = target.getHealth() - amount;
        if (remaining > 0.0F) {
            target.setHealth(remaining);
            target.invulnerableTime = 0;
            return false;
        }
        target.setHealth(0.0F);
        target.die(level.damageSources().genericKill());
        if (!target.isDeadOrDying() || target.isAlive()) {
            // Still walking after a forced death: delete it. Nothing in the pack should survive this.
            target.discard();
            return true;
        }
        return true;
    }

    private static void breakTerrain(ServerLevel level, Vec3 at, double radius) {
        BlockPos origin = BlockPos.containing(at);
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) {
                        continue;
                    }
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.getDestroySpeed(level, pos) < 0.0F) {
                        continue;
                    }
                    level.destroyBlock(pos, false);
                }
            }
        }
    }

    private Warhead() {
    }
}
