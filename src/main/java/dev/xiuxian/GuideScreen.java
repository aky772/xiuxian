package dev.xiuxian;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;

public class GuideScreen extends Screen {
   private static final int WIDTH = 420;
   private static final int HEIGHT = 270;
   private static final ResourceLocation PAPER = new ResourceLocation("xiuxian", "textures/gui/guide_book.png");
   private static final int LEFT_TOP = 78;
   private static final int RIGHT_TOP = 46;
   private static final int[] LEFT_PAGES = new int[]{1, 9, 10, 11, 12, 13, 14, 15, 16};
   private static final int[] RIGHT_PAGES = new int[]{17, 21, 25, 27, 30, 36, 41, 47, 51, 55, 59, 67};
   private static final String[] LEFT_LABELS = new String[]{"toc_00", "toc_01", "toc_02", "toc_03", "toc_04", "toc_05", "toc_06", "toc_07", "toc_08"};
   private static final String[] LEFT_PAGE_LABELS = new String[]{"1–8", "9", "10", "11", "12", "13", "14", "15", "16"};
   private static final String[] RIGHT_LABELS = new String[]{
      "toc_10", "toc_11", "toc_12", "toc_13", "toc_14", "toc_15", "toc_16", "toc_17", "toc_18", "toc_19", "toc_20", "toc_21"
   };
   private int page;
   private float scale;
   private float left;
   private float top;
   private final HerbKind[] herbs = HerbKind.values();

   public GuideScreen() {
      super(Component.translatable("guide.xiuxian.contents"));
   }

   private Component name(HerbKind kind) {
      return Component.translatable("block.xiuxian." + kind.id);
   }

   private Component label(String key) {
      return Component.translatable("guide.xiuxian." + key);
   }

   private Component chapter(int index) {
      if (index >= 1 && index <= 8) {
         return this.name(this.herbs[index - 1]);
      } else {
         return this.label(switch (index) {
            case 9 -> "plant_title";
            case 10 -> "furnace_title";
            case 11 -> "brew_title";
            case 12 -> "cultivate_title";
            case 13 -> "resource_title";
            case 14 -> "food_title";
            case 15 -> "pill_title";
            case 16 -> "stone_title";
            case 17 -> "journey_title";
            case 18 -> "roots_title";
            case 19 -> "energy_title";
            case 20 -> "manual_title";
            case 21 -> "sword_start_title";
            case 22 -> "sword_attack_title";
            case 23 -> "sword_defense_title";
            case 24 -> "sword_styles_title";
            case 25, 26 -> "spell_title";
            case 27, 28, 29 -> "beast_title";
            case 30, 31 -> "farming_title";
            case 32, 33, 34, 35 -> "talisman_title";
            case 36, 37, 38, 39, 40 -> "formation_title";
            case 41, 42, 43, 44, 45, 46 -> "sect_title";
            case 47, 48, 49, 50 -> "foundation_title";
            case 51, 52, 53, 54 -> "architecture_title";
            case 55, 56, 57, 58 -> "qinglan_title";
            case 59, 60 -> "xuanyue_title";
            case 61, 62 -> "canglan_title";
            case 63, 64 -> "chixiao_title";
            case 65, 66 -> "wanjian_title";
            case 67, 68, 69, 70 -> "dungeon_boss_title";
            case 71, 72 -> "foundation_arts_title";
            default -> "contents";
         });
      }
   }

   @Override
   protected void init() {
      this.scale = Math.min(1.25F, Math.min(((float)this.width - 12.0F) / 420.0F, ((float)this.height - 12.0F) / 270.0F));
      this.left = ((float)this.width - 420.0F * this.scale) / 2.0F;
      this.top = ((float)this.height - 270.0F * this.scale) / 2.0F;
   }

   private void icon(GuiGraphics g, ItemStack stack, int x, int y, float size) {
      g.pose().pushPose();
      g.pose().translate((float)x, (float)y, 0.0F);
      g.pose().scale(size / 16.0F, size / 16.0F, 1.0F);
      g.renderItem(stack, 0, 0);
      g.pose().popPose();
   }

   private int paragraph(GuiGraphics g, Component text, int x, int y, int width) {
      for (FormattedCharSequence line : this.font.split(text, width)) {
         g.drawString(this.font, line, x, y, -12109268, false);
         y += 11;
      }

      return y;
   }

   private void heading(GuiGraphics g, Component text, int x, int y) {
      g.drawString(this.font, text, x, y, -9877465, false);
      g.fill(x, y + 13, x + 157, y + 14, -4414603);
   }

   private ItemStack herb(HerbKind kind) {
      return new ItemStack(Xiuxian.HERB_ITEMS.get(kind).get());
   }

   private ItemStack elixir(HerbKind kind) {
      return new ItemStack(Xiuxian.ELIXIRS.get(kind).get());
   }

   private void contents(GuiGraphics g, float mx, float my) {
      this.heading(g, this.label("toc_volume_one"), 29, 27);
      this.heading(g, this.label("toc_volume_two"), 229, 27);
      g.fill(210, 46, 211, 234, -4414603);

      for (int i = 0; i < 8; i++) {
         int x = 32 + i * 21;
         if (mx >= (float)x && mx < (float)x + 20.0F && my >= 47.0F && my < 69.0F) {
            g.fill(x - 2, 46, x + 22, 70, 1081891119);
         }

         this.icon(g, this.herb(this.herbs[i]), x, 48, 20.0F);
      }

      for (int i = 0; i < LEFT_PAGES.length; i++) {
         int y = 78 + i * 16;
         if (mx >= 26.0F && mx <= 196.0F && my >= (float)y && my < (float)y + 16.0F) {
            g.fill(26, y, 196, y + 16, 1081891119);
         }

         g.drawString(this.font, this.label(LEFT_LABELS[i]), 35, y + 3, -12109268, false);
         g.drawString(this.font, Component.literal(LEFT_PAGE_LABELS[i]), 190 - this.font.width(LEFT_PAGE_LABELS[i]), y + 3, -10263709, false);
      }

      for (int i = 0; i < RIGHT_PAGES.length; i++) {
         int y = 46 + i * 14;
         if (mx >= 226.0F && mx <= 390.0F && my >= (float)y && my < (float)y + 14.0F) {
            g.fill(226, y, 390, y + 14, 1081891119);
         }

         g.drawString(this.font, this.label(RIGHT_LABELS[i]), 233, y + 2, -12109268, false);
      }

      this.paragraph(g, this.label("toc_hint_1"), 229, 222, 160);
      this.paragraph(g, this.label("toc_hint_2"), 229, 234, 160);
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
      this.renderBackground(g);
      float mx = ((float)mouseX - this.left) / this.scale;
      float my = ((float)mouseY - this.top) / this.scale;
      g.pose().pushPose();
      g.pose().translate(this.left, this.top, 0.0F);
      g.pose().scale(this.scale, this.scale, 1.0F);
      g.blit(PAPER, 0, 0, 0.0F, 0.0F, 420, 270, 420, 270);
      if (this.page == 0) {
         this.contents(g, mx, my);
      } else if (this.page >= 51) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
         this.icon(g, new ItemStack(ChineseArchitecture.EAVES.get()), 68, 206, 28.0F);
         this.icon(g, new ItemStack(ChineseArchitecture.LAMP.get()), 268, 206, 28.0F);
      } else if (this.page >= 47) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
         this.icon(g, new ItemStack(this.page == 49 ? SwordTrials.GATE_ITEM.get() : FoundationContent.PILL.get()), 68, 206, 28.0F);
         this.icon(g, new ItemStack(this.page == 48 ? FoundationContent.FRUIT.get() : FoundationContent.FORMULA.get()), 268, 206, 28.0F);
      } else if (this.page >= 41) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
         this.icon(
            g,
            new ItemStack(
               (ItemLike)(this.page == 41
                  ? Formations.PLATE_ITEM.get()
                  : (this.page == 42 ? Items.BOOK : (this.page == 44 ? Items.IRON_SWORD : CultivationResources.STONE.get())))
            ),
            68,
            206,
            28.0F
         );
         this.icon(
            g,
            new ItemStack(
               this.page == 43
                  ? SpiritualFarming.KITCHEN_ITEM.get()
                  : (this.page == 46 ? ForgingContent.SWORDS.values().iterator().next().get() : CultivationResources.STONE_2.get())
            ),
            268,
            206,
            28.0F
         );
      } else if (this.page >= 36) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
         if (this.page == 37) {
            this.icon(g, new ItemStack(Formations.PLATE_ITEM.get()), 93, 117, 30.0F);

            for (int[] offset : new int[][]{{93, 57}, {93, 177}, {33, 117}, {153, 117}}) {
               this.icon(g, new ItemStack(Formations.FLAG_ITEM.get()), offset[0], offset[1], 24.0F);
            }

            g.drawString(this.font, "4 / 8", 95, 95, -9877465, false);
            g.drawString(this.font, "4 / 8", 52, 151, -9877465, false);
         } else {
            this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
            Item item = this.page == 36
               ? Formations.HEART.get()
               : Formations.TOKENS.get(this.page == 38 ? FormationKind.GATHERING : (this.page == 39 ? FormationKind.GUARDIAN : FormationKind.ASSAULT)).get();
            this.icon(g, new ItemStack(item), 66, 200, 30.0F);
            this.icon(g, new ItemStack(Formations.PLATE_ITEM.get()), 270, 200, 30.0F);
         }
      } else if (this.page >= 32) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
         ItemStack[] pictures = this.page == 32
            ? new ItemStack[]{
               new ItemStack(Talismans.ORE_ITEM.get()),
               new ItemStack(Talismans.CINNABAR.get()),
               new ItemStack(Talismans.SPIRIT_CINNABAR.get()),
               new ItemStack(Talismans.BRUSH.get())
            }
            : (
               this.page == 33
                  ? new ItemStack[]{
                     new ItemStack(Talismans.TABLE_ITEM.get()),
                     new ItemStack(Talismans.PAPER.get()),
                     TalismanKind.FIRE.output(false),
                     TalismanKind.FIRE.output(true)
                  }
                  : (
                     this.page == 34
                        ? new ItemStack[]{
                           TalismanKind.FIRE.output(false),
                           TalismanKind.ICE.output(false),
                           TalismanKind.THUNDER.output(false),
                           TalismanKind.ARMOR.output(false)
                        }
                        : new ItemStack[]{
                           TalismanKind.SPEED.output(false),
                           TalismanKind.ROCK.output(false),
                           TalismanKind.SIGHT.output(false),
                           TalismanKind.WATER.output(false)
                        }
                  )
            );

         for (int i = 0; i < pictures.length; i++) {
            this.icon(g, pictures[i], i < 2 ? 49 + i * 79 : 249 + (i - 2) * 79, 204, 28.0F);
         }
      } else if (this.page >= 17) {
         this.heading(g, this.chapter(this.page), 29, 27);
         this.paragraph(g, this.label("new_" + this.page + "_left"), 29, 50, 159);
         this.heading(g, this.label("details"), 229, 27);
         this.paragraph(g, this.label("new_" + this.page + "_right"), 229, 50, 159);
      } else if (this.page <= 8) {
         HerbKind kind = this.herbs[this.page - 1];
         this.heading(g, this.name(kind), 29, 27);
         this.paragraph(g, Component.translatable("herb.xiuxian." + kind.id + ".environment"), 32, 50, 152);
         this.icon(g, this.herb(kind), 66, 83, 88.0F);
         g.fill(44, 180, 181, 181, -4414603);

         ItemLike terrain = switch (kind) {
            case FROST -> Blocks.SNOW_BLOCK;
            case STONE -> Blocks.STONE;
            case SUN, TIDE -> Blocks.SAND;
            case MARSH -> Blocks.MUD;
            case MOSS -> Blocks.DEEPSLATE;
            case WOOD -> Blocks.OAK_LOG;
            default -> Blocks.GRASS_BLOCK;
         };
         this.icon(g, new ItemStack(terrain), 49, 195, 30.0F);
         this.icon(g, this.herb(kind), 98, 198, 25.0F);
         this.icon(g, this.elixir(kind), 146, 198, 25.0F);
         this.heading(g, this.label("habitat"), 229, 27);
         int y = this.paragraph(g, Component.translatable("herb.xiuxian." + kind.id + ".habitat"), 229, 49, 159) + 12;
         this.heading(g, this.label("appearance"), 229, y);
         y = this.paragraph(g, Component.translatable("herb.xiuxian." + kind.id + ".appearance"), 229, y + 21, 159) + 12;
         this.heading(g, this.label("uses"), 229, y);
         this.paragraph(g, this.label("common_use"), 229, y + 21, 159);
      } else {
         this.heading(g, this.chapter(this.page), 29, 27);

         Component text = (Component)(switch (this.page) {
            case 9 -> this.label("planting");
            case 10 -> this.label("furnace");
            case 11 -> Component.translatable("guide.xiuxian.brewing", 10);
            default -> Component.translatable(
            "guide.xiuxian.cultivation", Math.round(Cultivation.HERB_CHANCE.get() * 100.0), Math.round(Cultivation.LIQUID_CHANCE.get() * 100.0)
         );
            case 13 -> this.label("manuals");
            case 14 -> this.label("food");
            case 15 -> this.label("pills");
            case 16 -> this.label("stones");
         });
         String body = text.getString();
         int headerEnd = body.indexOf("\n\n");
         this.paragraph(g, Component.literal(headerEnd >= 0 ? body.substring(headerEnd + 2) : body), 29, 50, 159);
         this.heading(g, this.page == 9 ? this.label("atlas") : this.chapter(this.page), 229, 27);
         if (this.page >= 13) {
            ItemLike[] items = switch (this.page) {
               case 13 -> new ItemLike[]{FoundationItems.BLANK.get(), FoundationItems.TESTER.get(), FoundationItems.MANUALS.get("basic_sword").get()};
               case 14 -> new ItemLike[]{
               SpiritualFarming.SOIL_ITEM.get(),
               SpiritualFarming.KITCHEN_ITEM.get(),
               SpiritualFarming.FOODS.get(SpiritFoodKind.BREAD).get(),
               SpiritualFarming.FOODS.get(SpiritFoodKind.DRINK).get()
            };
               case 15 -> new ItemLike[]{
               Alchemy.FURNACE_ITEM.get(), Alchemy.item("qi_gathering_formula"), CultivationResources.PILL.get(), Alchemy.item("pill_residue")
            };
               default -> new ItemLike[]{
               CultivationResources.ORE_ITEM.get(), VeinBlocks.CORE_ITEM.get(), VeinBlocks.DEPLETED_ITEM.get(), VeinBlocks.DEEP_DEPLETED_ITEM.get()
            };
            };

            for (int i = 0; i < items.length; i++) {
               this.icon(g, new ItemStack(items[i]), 239 + i % 2 * 76, 79 + i / 2 * 82, 48.0F);
            }

            if (this.page == 14) {
               g.drawString(this.font, this.label("farming_link"), 238, 225, -9877465, false);
            }
         } else if (this.page == 10) {
            for (int row = 0; row < 3; row++) {
               for (int col = 0; col < 3; col++) {
                  int x = 241 + col * 42;
                  int y = 58 + row * 42;
                  g.fill(x - 1, y - 1, x + 35, y + 35, 812206890);
                  if (col != 1) {
                     this.icon(g, new ItemStack(Blocks.COBBLESTONE), x, y, 34.0F);
                  } else if (row == 0) {
                     this.icon(g, new ItemStack(CultivationResources.STONE.get()), x, y, 34.0F);
                  } else if (row == 2) {
                     this.icon(g, new ItemStack(Blocks.CAMPFIRE), x, y, 34.0F);
                  }
               }
            }

            g.drawString(this.font, "↓", 303, 191, -9877465, false);
            this.icon(g, new ItemStack(Xiuxian.FURNACE_ITEM.get()), 292, 205, 32.0F);
         } else if (this.page == 11) {
            this.icon(g, new ItemStack(Xiuxian.FURNACE_ITEM.get()), 287, 52, 48.0F);
            int i = (int)(System.currentTimeMillis() / 2500L % (long)this.herbs.length);
            this.icon(g, this.herb(this.herbs[i]), 232, 130, 32.0F);
            g.drawString(this.font, "+", 270, 143, -9877465, false);
            this.icon(g, PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER), 281, 130, 32.0F);
            g.drawString(this.font, "→", 319, 143, -9877465, false);
            this.icon(g, this.elixir(this.herbs[i]), 341, 130, 32.0F);
         } else {
            for (int i = 0; i < this.herbs.length; i++) {
               this.icon(g, this.page == 12 ? this.elixir(this.herbs[i]) : this.herb(this.herbs[i]), 239 + i % 4 * 39, 85 + i / 4 * 61, 30.0F);
            }
         }
      }

      if (this.page != 0) {
         g.drawString(this.font, this.label("formation_link"), 29, 237, -9877465, false);
         g.drawString(this.font, this.label("talisman_link"), 239, 237, -9877465, false);
      }

      g.drawString(this.font, this.label("beast_tab"), 140, 251, -860747, false);
      g.drawString(this.font, this.label("spell_tab"), 325, 251, -860747, false);
      g.drawString(this.font, this.label("cultivation_tab"), 85, 251, -860747, false);
      g.drawString(this.font, "‹", 27, 251, -860747, false);
      g.drawCenteredString(this.font, this.label("index"), 210, 251, -860747);
      g.drawString(this.font, this.label("resource_tab"), 275, 251, -860747, false);
      g.drawString(this.font, "›", 386, 251, -860747, false);
      g.drawString(this.font, "×", 394, 6, -860747, false);
      g.pose().popPose();
      super.render(g, mouseX, mouseY, partial);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return super.mouseClicked(mouseX, mouseY, button);
      } else {
         double x = (mouseX - (double)this.left) / (double)this.scale;
         double y = (mouseY - (double)this.top) / (double)this.scale;
         if (x >= 387.0 && x <= 410.0 && y >= 0.0 && y <= 20.0) {
            this.onClose();
            return true;
         } else if (y >= 247.0 && y <= 267.0) {
            if (x < 70.0) {
               this.page = Math.max(0, this.page - 1);
            } else if (x >= 130.0 && x <= 180.0) {
               this.page = 27;
            } else if (x >= 70.0 && x <= 160.0) {
               this.page = 17;
            } else if (x >= 320.0 && x <= 370.0) {
               this.page = 25;
            } else if (x >= 270.0 && x <= 375.0) {
               this.page = 13;
            } else if (x > 375.0) {
               this.page = Math.min(72, this.page + 1);
            } else {
               this.page = 0;
            }

            return true;
         } else if (this.page == 0) {
            if (y >= 47.0 && y < 69.0) {
               int icon = (int)((x - 32.0) / 21.0);
               if (icon >= 0 && icon < 8 && x >= (double)(32 + icon * 21) && x < (double)(52 + icon * 21)) {
                  this.page = 1 + icon;
                  return true;
               }
            }

            if (x >= 26.0 && x <= 196.0 && y >= 78.0 && y < 222.0) {
               this.page = LEFT_PAGES[(int)((y - 78.0) / 16.0)];
               return true;
            } else if (x >= 226.0 && x <= 390.0 && y >= 46.0 && y < 214.0) {
               this.page = RIGHT_PAGES[(int)((y - 46.0) / 14.0)];
               return true;
            } else {
               return super.mouseClicked(mouseX, mouseY, button);
            }
         } else if (x >= 27.0 && x <= 192.0 && y >= 234.0 && y < 247.0) {
            this.page = 36;
            return true;
         } else if (x >= 237.0 && x <= 380.0 && y >= 234.0 && y < 247.0) {
            this.page = 32;
            return true;
         } else if (this.page == 14 && x >= 229.0 && x <= 390.0 && y >= 216.0 && y < 242.0) {
            this.page = 30;
            return true;
         } else {
            return super.mouseClicked(mouseX, mouseY, button);
         }
      }
   }

   @Override
   public boolean keyPressed(int key, int scan, int modifiers) {
      if (key == 262) {
         this.page = Math.min(72, this.page + 1);
         return true;
      } else if (key == 263) {
         this.page = Math.max(0, this.page - 1);
         return true;
      } else {
         return super.keyPressed(key, scan, modifiers);
      }
   }
}
