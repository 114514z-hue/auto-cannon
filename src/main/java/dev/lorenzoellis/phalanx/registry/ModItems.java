package dev.lorenzoellis.phalanx.registry;

import dev.lorenzoellis.phalanx.PhalanxMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PhalanxMod.MODID);

    public static final RegistryObject<Item> PHALANX = ITEMS.register("phalanx",
            () -> new BlockItem(ModBlocks.PHALANX.get(), new Item.Properties()));

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    private ModItems() {
    }
}
