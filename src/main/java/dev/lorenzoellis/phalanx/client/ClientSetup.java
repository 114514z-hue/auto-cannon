package dev.lorenzoellis.phalanx.client;

import dev.lorenzoellis.phalanx.registry.ModBlockEntities;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "phalanx",
   bus = Bus.MOD,
   value = {Dist.CLIENT}
)
public final class ClientSetup {
   @SubscribeEvent
   public static void onRegisterRenderers(RegisterRenderers event) {
      event.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.PHALANX.get(), PhalanxRenderer::new);
   }

   private ClientSetup() {
   }
}
