package dev.lorenzoellis.phalanx.registry;

import dev.lorenzoellis.phalanx.PhalanxMod;
import dev.lorenzoellis.phalanx.block.PhalanxBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, PhalanxMod.MODID);

    public static final RegistryObject<BlockEntityType<PhalanxBlockEntity>> PHALANX =
            BLOCK_ENTITIES.register("phalanx",
                    () -> BlockEntityType.Builder.of(PhalanxBlockEntity::new, ModBlocks.PHALANX.get()).build(null));

    public static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
    }

    private ModBlockEntities() {
    }
}
