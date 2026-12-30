package dev.xiuxian;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;

public final class DungeonExtensions {
   static final List<DungeonKind> KINDS = List.of(DungeonKind.CANG_LAN, DungeonKind.CHI_XIAO, DungeonKind.WAN_JIAN);
   public static final Map<DungeonKind, RegistryObject<Block>> PORTALS = new EnumMap<>(DungeonKind.class);
   public static final Map<DungeonKind, Map<QinglanMob.Kind, RegistryObject<EntityType<ElementalDungeonMob>>>> MOBS = new EnumMap<>(DungeonKind.class);
   public static final RegistryObject<EntityType<ElementalDungeonProjectile>> PROJECTILE = Beasts.ENTITIES
      .register(
         "dungeon_element_projectile",
         () -> Builder.of(ElementalDungeonProjectile::new, MobCategory.MISC)
               .sized(0.3F, 0.3F)
               .clientTrackingRange(8)
               .updateInterval(1)
               .build("xiuxian:dungeon_element_projectile")
      );

   static void register(IEventBus bus) {
      bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) -> {
         for (Map<QinglanMob.Kind, RegistryObject<EntityType<ElementalDungeonMob>>> map : MOBS.values()) {
            for (RegistryObject<EntityType<ElementalDungeonMob>> type : map.values()) {
               e.put(type.get(), QinglanMob.attributes().build());
            }
         }
      });
      ElementalGateway.register(bus);
   }

   private DungeonExtensions() {
   }

   static {
      for (DungeonKind dungeon : KINDS) {
         for (XuanYueContent.Role role : XuanYueContent.Role.values()) {
            String suffix = switch (role) {
               case PORTAL -> "portal";
               case EXIT -> "exit";
               case RUNE -> "rune";
               case HUB -> "hub_stone";
               case VAULT -> "vault_switch";
            };
            String id = dungeon.id + "_" + suffix;
            RegistryObject<Block> block = Xiuxian.BLOCKS.register(id, () -> new XuanYueContent.GlyphBlock(role, dungeon));
            Xiuxian.ITEMS.register(id, () -> new BlockItem(block.get(), new Properties().rarity(Rarity.RARE)));
            if (role == XuanYueContent.Role.PORTAL) {
               PORTALS.put(dungeon, block);
            }
         }

         EnumMap<QinglanMob.Kind, RegistryObject<EntityType<ElementalDungeonMob>>> map = new EnumMap<>(QinglanMob.Kind.class);

         for (QinglanMob.Kind kind : QinglanMob.Kind.values()) {
            String id = dungeon.id + "_" + kind.name().toLowerCase(Locale.ROOT);
            map.put(
               kind,
               Beasts.ENTITIES
                  .register(
                     id,
                     () -> Builder.<ElementalDungeonMob>of((type, l) -> new ElementalDungeonMob(type, l, kind, dungeon), MobCategory.MONSTER)
                           .sized(0.8F, 1.95F)
                           .clientTrackingRange(8)
                           .build("xiuxian:" + id)
                  )
            );
         }

         MOBS.put(dungeon, map);
      }
   }
}
