package dev.xiuxian;

import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

@EventBusSubscriber(
   modid = "xiuxian",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public class ClientSetup {
   static final KeyMapping STATUS = new KeyMapping("key.xiuxian.status", Type.KEYSYM, 75, "key.categories.xiuxian");

   @SubscribeEvent
   public static void talismanColors(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
      for (RegistryObject<Item> item : Talismans.ITEMS.values()) {
         event.register((stack, tint) -> Talismans.enhanced(stack) ? -2378246 : -1, item.get());
      }
   }

   @SubscribeEvent
   public static void keys(RegisterKeyMappingsEvent event) {
      event.register(STATUS);
      CombatSkillKeys.register(event);
   }

   @SubscribeEvent
   public static void overlays(RegisterGuiOverlaysEvent event) {
      event.registerAboveAll("cultivation", CultivationHud::draw);
      event.registerAbove(
         VanillaGuiOverlay.HOTBAR.id(),
         "xiuxian_skill_bar",
         (gui, graphics, partialTick, screenWidth, screenHeight) -> SkillBarHud.render(graphics, screenWidth, screenHeight)
      );
   }

   @SubscribeEvent
   public static void soulLayer(RegisterLayerDefinitions e) {
      e.registerLayerDefinition(AncientSoulModel.LAYER, AncientSoulModel::layer);
      e.registerLayerDefinition(QinglanMobModel.LAYER, QinglanMobModel::layer);
   }

   @SubscribeEvent
   public static void renderers(RegisterRenderers event) {
      for (Entry<DungeonKind, RegistryObject<EntityType<DungeonBoss>>> entry : DungeonBosses.TYPES.entrySet()) {
         event.registerEntityRenderer(entry.getValue().get(), context -> new DungeonBossRenderer(context, entry.getKey()));
      }

      event.registerEntityRenderer(DungeonBosses.PROJECTILE.get(), ThrownItemRenderer::new);

      for (Map<QinglanMob.Kind, RegistryObject<EntityType<ElementalDungeonMob>>> map : DungeonExtensions.MOBS.values()) {
         for (RegistryObject<EntityType<ElementalDungeonMob>> type : map.values()) {
            event.registerEntityRenderer(type.get(), ElementalDungeonRenderer::new);
         }
      }

      event.registerEntityRenderer(DungeonExtensions.PROJECTILE.get(), ThrownItemRenderer::new);

      for (RegistryObject<EntityType<XuanYueMob>> type : XuanYueContent.MOBS.values()) {
         event.registerEntityRenderer(type.get(), QinglanMobRenderer::new);
      }

      event.registerEntityRenderer(SwordImmortalEncounter.BOSS.get(), SwordImmortalRenderer::new);
      event.registerEntityRenderer(SwordImmortalEncounter.SWORD.get(), ThrownItemRenderer::new);

      for (RegistryObject<EntityType<QinglanMob>> type : QinglanEncounters.TYPES.values()) {
         event.registerEntityRenderer(type.get(), QinglanMobRenderer::new);
      }

      event.registerEntityRenderer(QinglanEncounters.PROJECTILE.get(), ThrownItemRenderer::new);
      event.registerEntityRenderer(RuinBosses.SOUL.get(), AncientSoulRenderer::new);
      event.registerEntityRenderer(RuinBosses.PROJECTILE.get(), ThrownItemRenderer::new);
      event.registerEntityRenderer(SwordTrials.OPPONENT.get(), SectHumanoidRenderer::new);
      event.registerEntityRenderer(SectContent.DISCIPLE.get(), SectHumanoidRenderer::new);
      event.registerEntityRenderer(SectContent.CULTIVATOR.get(), SectHumanoidRenderer::new);
      event.registerEntityRenderer(SpiritMerchants.MERCHANT.get(), SectHumanoidRenderer::new);

      for (BeastKind kind : BeastKind.values()) {
         if (kind != BeastKind.ASH_HOUND && kind != BeastKind.BONE_SERPENT && kind != BeastKind.CINDER_BOAR && kind != BeastKind.MIRE_TOAD) {
            event.registerEntityRenderer(Beasts.TYPES.get(kind).get(), context -> new BeastRenderer(context, kind));
         } else {
            event.registerEntityRenderer(Beasts.TYPES.get(kind).get(), context -> new BlenderBeastRenderer(context, kind));
         }
      }

      event.registerEntityRenderer(Talismans.PROJECTILE.get(), ThrownItemRenderer::new);
      event.registerEntityRenderer(Beasts.SILK.get(), ThrownItemRenderer::new);
      event.registerEntityRenderer(SwordItems.FLYING.get(), FlyingSwordRenderer::new);
   }

   @SubscribeEvent
   public static void setup(FMLClientSetupEvent event) {
      event.enqueueWork(() -> {
         ItemBlockRenderTypes.setRenderLayer(FoundationContent.PLANT.get(), RenderType.cutout());
         ItemBlockRenderTypes.setRenderLayer(SwordTrials.GATE.get(), RenderType.translucent());
         ItemBlockRenderTypes.setRenderLayer(ChineseArchitecture.WINDOW.get(), RenderType.cutout());
         MenuScreens.register(Xiuxian.FURNACE_MENU.get(), ClientSetup.FurnaceScreen::new);
         MenuScreens.register(Alchemy.MENU.get(), AlchemyScreen::new);
         MenuScreens.register(ForgingContent.MENU.get(), ForgingScreen::new);
         MenuScreens.register(SpiritualFarming.MENU.get(), SpiritKitchenScreen::new);
         MenuScreens.register(Xiuxian.MERIDIANS.get(),MeridianScreen::new);
         MenuScreens.register(Xiuxian.STAR_MENU.get(),StarScreen::new);
         MenuScreens.register(Xiuxian.GATE_MENU.get(),GateScreen::new);
         MenuScreens.register(Talismans.MENU.get(), TalismanScreen::new);
         MenuScreens.register(Formations.MENU.get(), FormationScreen::new);

         for (RareHerbs herb : RareHerbs.values()) ItemBlockRenderTypes.setRenderLayer(herb.block.get(), RenderType.cutout());
         for (RegistryObject<Block> herb : Xiuxian.HERBS.values()) {
            ItemBlockRenderTypes.setRenderLayer(herb.get(), RenderType.cutout());
         }

         for (RegistryObject<Block> crop : SpiritualFarming.CROPS.values()) {
            ItemBlockRenderTypes.setRenderLayer(crop.get(), RenderType.cutout());
         }
      });
   }

   @EventBusSubscriber(
      modid = "xiuxian",
      value = {Dist.CLIENT}
   )
   public static class Events {
      @net.minecraftforge.eventbus.api.SubscribeEvent
      public static void hearts(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) {
         if (event.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.PLAYER_HEALTH.id())
             && HealthHud.draw(event.getGuiGraphics())) event.setCanceled(true);
      }

      @SubscribeEvent
      public static void tick(ClientTickEvent event) {
         if(event.phase==Phase.START)CombatSkillKeys.tick();
         if (event.phase == Phase.END) {
            Minecraft mc = Minecraft.getInstance();

            while (ClientSetup.STATUS.consumeClick()) {
               if (mc.player != null && mc.screen == null) {
                  mc.setScreen(new ClientSetup.StatusScreen());
               }
            }
         }
      }

      @SubscribeEvent
      public static void logout(LoggingOut event) {
         ClientState.clear(); CultivationHud.reset();
      }
   }

   static class FurnaceScreen extends AbstractContainerScreen<FurnaceMenu> {
      FurnaceScreen(FurnaceMenu menu, Inventory inv, Component title) {
         super(menu, inv, title);
      }

      @Override
      protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
         g.fill(this.leftPos - 1, this.topPos - 1, this.leftPos + 177, this.topPos + 167, -8411510);
         g.fill(this.leftPos, this.topPos, this.leftPos + 176, this.topPos + 166, -3878723);

         for (Slot slot : this.menu.slots) {
            g.fill(this.leftPos + slot.x - 1, this.topPos + slot.y - 1, this.leftPos + slot.x + 17, this.topPos + slot.y + 17, -13349056);
            g.fill(this.leftPos + slot.x, this.topPos + slot.y, this.leftPos + slot.x + 16, this.topPos + slot.y + 16, -7693440);
         }

         g.fill(this.leftPos + 104, this.topPos + 40, this.leftPos + 127, this.topPos + 47, -13349056);
         g.fill(this.leftPos + 104, this.topPos + 40, this.leftPos + 104 + 23 * this.menu.progress() / 200, this.topPos + 47, -5971330);
      }

      @Override
      protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
         g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, -13349056, false);
      }

      @Override
      public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
         this.renderBackground(g);
         super.render(g, mouseX, mouseY, partial);
         this.renderTooltip(g, mouseX, mouseY);
      }
   }

    static class StatusScreen extends JadeScreen {
        StatusScreen() { super(Component.translatable("screen.xiuxian.status")); }
        @Override protected void init() {
            super.init();
            int x=width/2, y=height/2;
            action(Component.translatable("screen.xiuxian.manuals"),x-137,y+80,52,21,()->leave(new ManualScreen()));
            action(Component.literal("内功"),x-81,y+80,52,21,()->CombatSkillKeys.send(7,0,""));
            action(Component.translatable("screen.xiuxian.skill_bar"),x-25,y+80,52,21,()->leave(new SkillBarScreen()));
            action(Component.translatable("realm.xiuxian.path"),x+31,y+80,52,21,()->leave(new RealmScreen(this)));
            action(Component.literal("属性"),x+87,y+80,52,21,()->CombatSkillKeys.send(9,0,""));
            Cultivation.CHANNEL.sendToServer(new CultivationFoundation.Refresh());
        }
        private static String decimal(double n) { return String.format(java.util.Locale.ROOT,"%.1f",n); }
        private void stat(String key,int x,int y,int max,int color,Object... args) {
            ui.label(Component.translatable("screen.xiuxian."+key,args),x,y,max,color,false);
        }
        @Override void drawPanel(GuiGraphics g) {
            int x=width/2, y=height/2, left=x-137;
            var player=minecraft.player;
            var state=ClientState.foundation;

            double ratio=ClientState.required==0?0:Math.min(1,(double)ClientState.points/ClientState.required);
            boolean full=RealmView.layer()==9 && ratio>=1;
            ui.frame(x-151,y-112,302,224);
            ui.diamond(left+4,y-94,4,JadeUi.GOLD);
            ui.diamond(left+4,y-94,2,0x163333);
            ui.label(RealmView.title(),left+15,y-98,110,JadeUi.GOLD,false);
            ui.label(player.getName(),x+37,y-98,66,JadeUi.IVORY,true);
            ui.label(ClientState.sectName.isEmpty()?Component.translatable("sect.xiuxian.wanderer"):Component.literal(ClientState.sectName),x+105,y-98,67,JadeUi.JADE,true);
            ui.rect(left,y-82,274,1,0x40665d);
            RootChart.draw(ui,x+87,y-10);
            ui.cloud(x-7,y-94,-1,0x53766a);

            int w=158;
            stat(ClientState.level==0?"progress_locked":full?"progress_full":"progress",left,y-73,118,JadeUi.JADE,ClientState.points,ClientState.required);
            ui.label(Component.literal(decimal(100*ratio)+"%"),left+w-18,y-73,36,JadeUi.IVORY,true);
            ui.meter(left,y-61,w,ratio,JadeUi.JADE);
            if(state==null) stat("mana_syncing",left,y-50,w,JadeUi.WATER);
            else stat("mana",left,y-50,w,JadeUi.WATER,decimal(state.mana()),(int)state.maximum());
            ui.meter(left,y-38,w,state!=null && state.maximum()>0?state.mana()/state.maximum():0,JadeUi.WATER);
            stat("health",left,y-26,101,0xffb7a7,decimal(player.getHealth())+" / "+decimal(player.getMaxHealth()));
            stat("attack",left+105,y-26,55,JadeUi.IVORY,decimal(ClientState.attackDamage));
            ui.rect(left,y-12,w,1,0x35534f);
            ui.diamond(left+w/2,y-12,2,JadeUi.GOLD);
            var manual=state==null?null:ManualDefinition.find(state.active());
            Component name=manual==null?Component.translatable("manual.xiuxian.tier_"+ClientState.technique):Component.literal(manual.name());
            stat("technique",left,y-6,w,JadeUi.IVORY,name);
            var practice=SpellManuals.client;
            if(manual!=null && practice!=null)
                ui.label(Component.translatable(practice.required()==0?"spell.xiuxian.rank_full":"spell.xiuxian.rank",
                    practice.rank(),(int)practice.points(),practice.required()),left,y+7,w,JadeUi.GOLD,false);
            if(ClientState.level>0 && !full) stat(RealmView.realm()==2?"core_active":ClientState.rate>0?"breathing":"breathing_paused",left,y+20,w,JadeUi.MUTED,
                String.format(java.util.Locale.ROOT,"%.2f",ClientState.rate));
            stat("formation",left,y+33,w,JadeUi.WATER,String.format(java.util.Locale.ROOT,"%.3f",ClientState.formation));
            var food=player.getEffect(CultivationResources.NOURISHMENT.get());
            if(food!=null) stat("food_time",left,y+46,w,JadeUi.JADE,food.getDuration()/20);
            ui.rect(left,y+58,274,1,0x35534f);
            if(FoundationBreakthrough.client.weakness()>0)
                ui.label(Component.translatable("foundation.xiuxian.weak_time",(FoundationBreakthrough.client.weakness()+19)/20),left,y+61,274,JadeUi.GOLD,false);
            else if(ClientState.rest>0) ui.label(Component.translatable("realm.xiuxian.rest",ClientState.rest),left,y+61,274,JadeUi.GOLD,false);
            else if(full) ui.label(Component.translatable(RealmView.realm()==2?"realm.xiuxian.cap":RealmView.realm()==1?"foundation.xiuxian.full":"foundation.xiuxian.break"),left,y+61,274,JadeUi.GOLD,false);
            else if(state!=null && state.blocked()) stat("manual_gate",left,y+61,274,JadeUi.GOLD);
        }
        @Override void drawHover(GuiGraphics g,int mx,int my) {
            String roots=RootChart.current();
            if(!roots.isEmpty() && Math.abs(mx-width/2-87)<=50 && Math.abs(my-height/2+10)<=67)
                RootLore.show(g,font,width,mx,my,roots,ClientState.foundation.grade());
        }
        @Override public boolean keyPressed(int key,int scan,int mods) {
            if(STATUS.matches(key,scan)){onClose();return true;}
            return super.keyPressed(key,scan,mods);
        }
    }
}
