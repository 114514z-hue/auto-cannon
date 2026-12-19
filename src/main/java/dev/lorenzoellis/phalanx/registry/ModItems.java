package dev.lorenzoellis.phalanx.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "phalanx");
   public static final RegistryObject<Item> PHALANX = ITEMS.register("phalanx", () -> new BlockItem((Block)ModBlocks.PHALANX.get(), new Properties()));

   public static void register(IEventBus bus) {
      ITEMS.register(bus);
   }

   private ModItems() {
   }
}
