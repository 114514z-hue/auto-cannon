package dev.lorenzoellis.phalanx.combat;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public final class ProtectedEntities {
   public static final Set<String> PROTECTED_IDS = Set.of(
      "inside_the_system:cool_player_303", "inside_the_system:angry_cool_player_303", "inside_the_system:ayanami_aiko", "inside_the_system:aiko_companion"
   );

   private ProtectedEntities() {
   }

   public static boolean isProtected(Entity var0) {
      if (var0 == null) {
         return false;
      } else {
         ResourceLocation var1 = BuiltInRegistries.ENTITY_TYPE.getKey(var0.getType());
         return var1 != null && PROTECTED_IDS.contains(var1.toString());
      }
   }
}
