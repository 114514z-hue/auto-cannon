package dev.lorenzoellis.phalanx.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
   public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "phalanx");
   public static final RegistryObject<CreativeModeTab> MAIN = TABS.register(
      "main",
      () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.phalanx"))
            .icon(() -> new ItemStack((ItemLike)ModBlocks.PHALANX.get()))
            .displayItems((params, output) -> output.accept((ItemLike)ModBlocks.PHALANX.get()))
            .build()
   );

   public static void register(IEventBus bus) {
      TABS.register(bus);
   }

   private ModCreativeTabs() {
   }
}
