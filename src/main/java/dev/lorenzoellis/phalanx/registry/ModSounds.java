package dev.lorenzoellis.phalanx.registry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
   public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "phalanx");
   public static final RegistryObject<SoundEvent> FIRE = SOUNDS.register(
      "block.phalanx.fire", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("phalanx", "block.phalanx.fire"))
   );
   public static final RegistryObject<SoundEvent> RUMBLE = layer("rumble");
   public static final RegistryObject<SoundEvent> SHRED = layer("shred");
   public static final RegistryObject<SoundEvent> FEED = layer("feed");
   public static final RegistryObject<SoundEvent> SERVO = layer("servo");
   public static final RegistryObject<SoundEvent> LOCK = layer("lock");

   private static RegistryObject<SoundEvent> layer(String name) {
      String id = "block.phalanx." + name;
      return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("phalanx", id)));
   }

   public static void register(IEventBus bus) {
      SOUNDS.register(bus);
   }

   private ModSounds() {
   }
}
