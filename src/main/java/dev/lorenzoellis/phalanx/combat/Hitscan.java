package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Immediate ray test: returns the first entity or block the round meets.
 *
 * <p>Entities pressed into a corner are the hard case. Their hitbox sits flush against the wall, so
 * the ray that aims at their centre touches the block face a fraction of a block earlier than the
 * hitbox. Comparing raw distances therefore loses them, and the round appears to spark on the wall
 * while the contact walks away untouched. {@code corner_tolerance} restores those hits: an entity
 * whose hitbox begins within that many blocks of the blocking surface still takes the round.
 *
 * @author Lorenzo Oliver Ellis
 */
public final class Hitscan {

    public record Outcome(Entity entity, Vec3 point) {
    }

    public static Outcome trace(Level level, Vec3 from, Vec3 direction, double maxDistance) {
        Vec3 end = from.add(direction.scale(maxDistance));

        BlockHitResult block = level.clip(new ClipContext(from, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        double blockDistance = blocked ? from.distanceTo(block.getLocation()) : maxDistance;
        double tolerance = PhalanxConfig.WALL_TOLERANCE.get();

        Entity best = null;
        Vec3 bestPoint = null;
        double bestDistance = Double.MAX_VALUE;

        AABB scan = new AABB(from, end).inflate(2.0D);
        for (Entity candidate : level.getEntities(null, scan)) {
            if (!(candidate instanceof LivingEntity living)) {
                continue;
            }
            if (!Targeting.isTarget(living)) {
                continue;
            }
            Optional<Vec3> hit = candidate.getBoundingBox().inflate(0.4D).clip(from, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = from.distanceTo(hit.get());
            if (distance > blockDistance + tolerance) {
                continue;
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
                bestPoint = hit.get();
            }
        }

        if (best != null) {
            return new Outcome(best, bestPoint);
        }
        return new Outcome(null, blocked ? block.getLocation() : end);
    }

    private Hitscan() {
    }
}
