package dev.xiuxian;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class SwordItems {
   public static final Map<String, RegistryObject<Item>> BOOKS = new LinkedHashMap<>();
   public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "xiuxian");
   public static final RegistryObject<EntityType<FlyingSword>> FLYING = ENTITIES.register(
      "flying_sword",
      () -> Builder.of(FlyingSword::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).noSave().build("xiuxian:flying_sword")
   );

   public static void register(IEventBus bus) {
      ENTITIES.register(bus);
   }

   static {
      for (SwordArt art : SwordArt.ALL) {
         BOOKS.put(art.id(), Xiuxian.ITEMS.register("sword_art_" + art.id(), () -> new SwordItems.ArtBook(art)));
      }
   }

   static class ArtBook extends Item {
      final SwordArt art;

      ArtBook(SwordArt art) {
         super(new Properties());
         this.art = art;
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
         ItemStack stack = player.getItemInHand(hand);
         if (player instanceof ServerPlayer server) {
            SwordBookNetwork.open(server, this.art.id(), hand);
         }

         return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
      }
   }
}
