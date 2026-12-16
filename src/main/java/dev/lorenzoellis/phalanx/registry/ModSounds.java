package dev.lorenzoellis.phalanx.registry;

import dev.lorenzoellis.phalanx.PhalanxMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PhalanxMod.MODID);

    public static final RegistryObject<SoundEvent> FIRE = SOUNDS.register("block.phalanx.fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(PhalanxMod.MODID, "block.phalanx.fire")));

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    private ModSounds() {
    }
}
