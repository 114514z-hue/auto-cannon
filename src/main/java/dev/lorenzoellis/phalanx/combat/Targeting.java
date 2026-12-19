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
            String var2 = var1.toString();

            for (Object var4 : (List)PhalanxConfig.EXTRA_BLACKLIST.get()) {
               String var5 = (String)var4;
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

   public static LivingEntity findNearest(ServerLevel var0, Vec3 var1, double var2) {
      double var4 = var2 * var2;
      AABB var6 = AABB.ofSize(var1, var2 * 2.0, var2 * 2.0, var2 * 2.0);
      List<LivingEntity> var7 = var0.getEntitiesOfClass(LivingEntity.class, var6, Targeting::isTarget);
      if (var7.isEmpty()) {
         return null;
      } else {
         ArrayList<LivingEntity> var8 = new ArrayList<>(var7.size());

         for (LivingEntity var10 : var7) {
            if (var10.distanceToSqr(var1) <= var4) {
               var8.add(var10);
            }
         }

         var8.sort(Comparator.comparingDouble(var1x -> var1x.distanceToSqr(var1)));
         int var12 = 0;

         for (LivingEntity var11 : var8) {
            if (var12++ >= 10) {
               break;
            }

            if (hasLineOfSight(var0, var1, var11)) {
               return var11;
            }
         }

         return null;
      }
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

