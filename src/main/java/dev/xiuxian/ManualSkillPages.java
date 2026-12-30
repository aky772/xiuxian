package dev.xiuxian;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

public final class ManualSkillPages {
   public static List<ManualSkillPages.Page> catalogue(ManualDefinition manual) {
      ArrayList<ManualSkillPages.Page> out = new ArrayList<>();

      for (int i = 0; i < 2; i++) {
         out.add(new ManualSkillPages.Page(i, SpellManuals.name(manual, i), false, i == 0 ? 1 : 6));
      }

      for (FoundationSkills.Definition def : FoundationSkills.family(manual.family())) {
         out.add(new ManualSkillPages.Page(def.page(), def.name(), true, def.layer()));
      }

      return List.copyOf(out);
   }

   public static List<ManualSkillPages.Page> visible(ManualDefinition manual) {
      return catalogue(manual).stream().filter(p -> manual.foundation() || !p.foundation()).toList();
   }

   public static ManualSkillPages.Page find(ManualDefinition manual, int index) {
      return manual == null ? null : catalogue(manual).stream().filter(p -> p.index() == index).findFirst().orElse(null);
   }

   public static int mask(ManualDefinition manual) {
      int result = 0;

      for (ManualSkillPages.Page page : catalogue(manual)) {
         result |= 1 << page.index();
      }

      return result;
   }

   public static boolean eligible(ServerPlayer p, ManualDefinition manual, int index) {
      ManualSkillPages.Page page = find(manual, index);
      if (page == null) {
         return false;
      } else {
         return page.foundation()
            ? manual.foundation() && FoundationBreakthrough.founded(p) && RealmProgression.layer(p) >= page.layer()
            : manual.coverage() >= page.layer() && Cultivation.progress(p).level() >= page.layer();
      }
   }

   private ManualSkillPages() {
   }

   public static record Page(int index, String name, boolean foundation, int layer) {
   }
}
