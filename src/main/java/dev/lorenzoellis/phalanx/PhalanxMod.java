package dev.lorenzoellis.phalanx;

import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import dev.lorenzoellis.phalanx.registry.ModBlockEntities;
import dev.lorenzoellis.phalanx.registry.ModBlocks;
import dev.lorenzoellis.phalanx.registry.ModCreativeTabs;
import dev.lorenzoellis.phalanx.registry.ModItems;
import dev.lorenzoellis.phalanx.registry.ModSounds;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("phalanx")
public final class PhalanxMod {
   public static final String MODID = "phalanx";
   public static final Logger LOGGER = LoggerFactory.getLogger("Auto Cannon");

   public PhalanxMod() {
      IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
      ModBlocks.register(bus);
      ModItems.register(bus);
      ModBlockEntities.register(bus);
      ModSounds.register(bus);
      ModCreativeTabs.register(bus);
      dev.lorenzoellis.phalanx.network.VisualNetwork.register();
      ModLoadingContext.get().registerConfig(Type.COMMON, PhalanxConfig.SPEC, "phalanx-common.toml");
   }
}
