package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Hitscan {
   public static Hitscan.Outcome trace(Level level, Vec3 from, Vec3 direction, double maxDistance) {
      Vec3 end = from.add(direction.scale(maxDistance));
      BlockHitResult block = level.clip(new ClipContext(from, end, Block.COLLIDER, Fluid.NONE, null));
      boolean blocked = block.getType() != Type.MISS;
      double blockDistance = blocked ? from.distanceTo(block.getLocation()) : maxDistance;
      double tolerance = (Double)PhalanxConfig.WALL_TOLERANCE.get();
      Entity best = null;
      Vec3 bestPoint = null;
      double bestDistance = Double.MAX_VALUE;
      AABB scan = new AABB(from, end).inflate(2.0);

      for (Entity candidate : level.getEntities(null, scan)) {
         if (candidate instanceof LivingEntity) {
            LivingEntity living = (LivingEntity)candidate;
            if (Targeting.isTarget(living)) {
               Optional<Vec3> hit = candidate.getBoundingBox().inflate(0.4).clip(from, end);
               if (!hit.isEmpty()) {
                  double distance = from.distanceTo(hit.get());
                  if (!(distance > blockDistance + tolerance) && distance < bestDistance) {
                     bestDistance = distance;
                     best = candidate;
                     bestPoint = hit.get();
                  }
               }
            }
         }
      }

      return best != null ? new Hitscan.Outcome(best, bestPoint) : new Hitscan.Outcome(null, blocked ? block.getLocation() : end);
   }

   private Hitscan() {
   }

   public static record Outcome(Entity entity, Vec3 point) {
   }
}
