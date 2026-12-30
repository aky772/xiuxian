package dev.xiuxian;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class FxParticles {
   public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, "xiuxian");
   public static final RegistryObject<SimpleParticleType> METAL = type("metal");
   public static final RegistryObject<SimpleParticleType> WOOD = type("wood");
   public static final RegistryObject<SimpleParticleType> WATER = type("water");
   public static final RegistryObject<SimpleParticleType> FIRE = type("fire");
   public static final RegistryObject<SimpleParticleType> EARTH = type("earth");
   public static final RegistryObject<SimpleParticleType> ICE = type("ice");
   public static final RegistryObject<SimpleParticleType> THUNDER = type("thunder");
   public static final RegistryObject<SimpleParticleType> WIND = type("wind");
   public static final RegistryObject<SimpleParticleType> SWORD_SLASH = type("sword_slash");

   private FxParticles() {
   }

   private static RegistryObject<SimpleParticleType> type(String name) {
      return TYPES.register(name, () -> new SimpleParticleType(false));
   }

   static SimpleParticleType element(String element) {
      return switch (element) {
         case "金" -> (SimpleParticleType)METAL.get();
         case "木" -> (SimpleParticleType)WOOD.get();
         case "水" -> (SimpleParticleType)WATER.get();
         case "火" -> (SimpleParticleType)FIRE.get();
         case "土" -> (SimpleParticleType)EARTH.get();
         case "冰" -> (SimpleParticleType)ICE.get();
         case "雷" -> (SimpleParticleType)THUNDER.get();
         default -> (SimpleParticleType)WIND.get();
      };
   }
}
