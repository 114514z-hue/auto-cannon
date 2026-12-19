package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Warhead {
   public static List<LivingEntity> impact(ServerLevel level, Vec3 at, LivingEntity primary) {
      double damage = (Double)PhalanxConfig.DAMAGE.get();
      double radius = (Double)PhalanxConfig.BLAST_RADIUS.get();
      double ratio = (Double)PhalanxConfig.BLAST_RATIO.get();
      List<LivingEntity> killed = new ArrayList<>(4);
      if (primary != null && hurt(level, primary, damage, at)) {
         killed.add(primary);
      }

      if (radius > 0.0) {
         AABB box = AABB.ofSize(at, radius * 2.0, radius * 2.0, radius * 2.0);

         for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, box, Targeting::isTarget)) {
            if (caught != primary) {
               Vec3 centre = caught.getBoundingBox().getCenter();
               double distance = centre.distanceTo(at);
               if (!(distance > radius)) {
                  double falloff = 1.0 - distance / radius;
                  if (hurt(level, caught, damage * ratio * falloff, at)) {
                     killed.add(caught);
                  }
               }
            }
         }
      }

      if ((Boolean)PhalanxConfig.DESTROY_BLOCKS.get()) {
         breakTerrain(level, at, radius);
      }

      return killed;
   }

   private static boolean hurt(ServerLevel level, LivingEntity target, double amount, Vec3 from) {
      if (!(amount <= 0.0) && !target.isDeadOrDying()) {
         boolean wasAlive = target.isAlive();
         boolean accepted = target.hurt(level.damageSources().magic(), (float)amount);
         if (!accepted && (Boolean)PhalanxConfig.IGNORE_INVULNERABLE.get()) {
            boolean killed = forceHurt(level, target, (float)amount);
            return killed || target.isDeadOrDying();
         } else {
            Vec3 push = target.position().subtract(from);
            if (push.lengthSqr() > 1.0E-6) {
               push = push.normalize().scale(0.35);
            } else {
               push = Vec3.ZERO;
            }

            target.push(push.x, 0.18, push.z);
            return wasAlive && target.isDeadOrDying();
         }
      } else {
         return false;
      }
   }

   private static boolean forceHurt(ServerLevel level, LivingEntity target, float amount) {
      float remaining = target.getHealth() - amount;
      if (remaining > 0.0F) {
         target.setHealth(remaining);
         target.invulnerableTime = 0;
         return false;
      } else {
         target.setHealth(0.0F);
         target.die(level.damageSources().genericKill());
         if (target.isDeadOrDying() && !target.isAlive()) {
            return true;
         } else {
            target.discard();
            return true;
         }
      }
   }

   private static void breakTerrain(ServerLevel level, Vec3 at, double radius) {
      BlockPos origin = BlockPos.containing(at);
      int r = (int)Math.ceil(radius);

      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -r; dy <= r; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               if (!((double)(dx * dx + dy * dy + dz * dz) > radius * radius)) {
                  BlockPos pos = origin.offset(dx, dy, dz);
                  BlockState state = level.getBlockState(pos);
                  if (!state.isAir() && !(state.getDestroySpeed(level, pos) < 0.0F)) {
                     level.destroyBlock(pos, false);
                  }
               }
            }
         }
      }
   }

   private Warhead() {
   }
}
