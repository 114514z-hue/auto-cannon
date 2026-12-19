package dev.lorenzoellis.phalanx.combat;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Targeting {
   private static final int MAX_SIGHT_CHECKS = 10;
   private static final double MUZZLE_OFFSET = 0.6;

   public static boolean isTarget(LivingEntity var0) {
      if (var0 == null || !var0.isAlive() || var0.isDeadOrDying()) {
         return false;
      } else if (var0 instanceof Player) {
         return false;
      } else if (ProtectedEntities.isProtected(var0)) {
         return false;
      } else {
         ResourceLocation var1 = BuiltInRegistries.ENTITY_TYPE.getKey(var0.getType());
         if (var1 == null) {
            return false;
         } else {
            List<? extends String> excluded = PhalanxConfig.EXTRA_BLACKLIST.get();
            String var2 = excluded.isEmpty() ? "" : var1.toString();
            for (String var5 : excluded) {
               if (var2.equalsIgnoreCase(var5) || var5.endsWith(":") && var2.startsWith(var5)) {
                  return false;
               }
            }

            String var7 = var1.getNamespace();

            for (Object var9 : (List)PhalanxConfig.NAMESPACES.get()) {
               String var6 = (String)var9;
               if (var7.equalsIgnoreCase(var6)) {
                  return true;
               }
            }

            return PhalanxConfig.NON_VANILLA.get() && !"minecraft".equalsIgnoreCase(var7)
               ? true
               : (Boolean)PhalanxConfig.VANILLA_HOSTILES.get() && var0 instanceof Enemy;
         }
      }
   }

   public static LivingEntity findNearest(ServerLevel level, Vec3 center, double radius) {
      double maxSq = radius * radius;
      AABB area = AABB.ofSize(center, radius*2, radius*2, radius*2);
      List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, area,
         mob -> mob.distanceToSqr(center) <= maxSq && isTarget(mob));
      // Only the nearest ten can receive a visibility test. Keep equal distances
      // in query order and avoid sorting the complete list in crowded worlds.
      if (targets.isEmpty()) return null;
      if (targets.size()==1) {
         LivingEntity only = targets.get(0);
         return hasLineOfSight(level, center, only) ? only : null;
      }
      int cap = Math.min(targets.size(), MAX_SIGHT_CHECKS), size=0;
      LivingEntity[] nearest = new LivingEntity[cap];
      double[] distances = new double[cap];
      for (LivingEntity target : targets) {
         double d=target.distanceToSqr(center);
         if (size==cap && d>=distances[cap-1]) continue;
         int i=Math.min(size,cap-1);
         while(i>0 && distances[i-1]>d) {
            nearest[i]=nearest[i-1];
            distances[i]=distances[i-1];
            --i;
         }
         distances[i]=d;
         nearest[i]=target;
         if(size<cap) size++;
      }
      for (int i=0;i<size;i++)
         if (hasLineOfSight(level,center,nearest[i])) return nearest[i];
      return null;
   }

   public static boolean hasLineOfSight(ServerLevel var0, Vec3 var1, LivingEntity var2) {
      if (!(Boolean)PhalanxConfig.LINE_OF_SIGHT.get()) {
         return true;
      } else if (var2 != null && var2.isAlive()) {
         Vec3 var3 = var2.getEyePosition();
         if (var1.distanceToSqr(var3) <= 1.44) {
            return true;
         } else if (clear(var0, var1, var3)) {
            return true;
         } else {
            Vec3 var4 = var2.position().add(0.0, (double)var2.getBbHeight() * 0.5, 0.0);
            return clear(var0, var1, var4);
         }
      } else {
         return false;
      }
   }

   private static boolean clear(ServerLevel var0, Vec3 var1, Vec3 var2) {
      Vec3 var3 = var2.subtract(var1);
      double var4 = var3.length();
      if (var4 < 1.0E-4) {
         return true;
      } else {
         Vec3 var6 = var1.add(var3.scale(Math.min(0.6 / var4, 0.8)));
         BlockHitResult var7 = var0.clip(new ClipContext(var6, var2, Block.COLLIDER, Fluid.NONE, null));
         return var7.getType() == Type.MISS;
      }
   }

   public static boolean within(LivingEntity var0, BlockPos var1, double var2) {
      return var0.distanceToSqr(Vec3.atCenterOf(var1)) <= var2 * var2;
   }

   private Targeting() {
   }
}
