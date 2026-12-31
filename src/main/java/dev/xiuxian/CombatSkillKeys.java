package dev.xiuxian;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.fml.loading.FMLPaths;

public final class CombatSkillKeys {
   private static final KeyMapping[] SLOT_KEYS = new KeyMapping[7];
   private static SkillLoadout loadout;

   static void register(RegisterKeyMappingsEvent event) {
      event.register(TOGGLE);
      for (KeyMapping key : SLOT_KEYS) {
         event.register(key);
      }
   }

   static synchronized SkillLoadout loadout() {
      if (loadout == null) {
         Path file = FMLPaths.CONFIGDIR.get().resolve("xiuxian-skill-bar.json");
         loadout = new SkillLoadout(file);
      }

      return loadout;
   }

   static String activeFamily() {
      ManualDefinition manual = ClientSkillState.activeManual();
      return manual == null ? null : manual.family();
   }

   static String skillAt(int slot) {
      String family = activeFamily();
      return TrainingBar.client.getString(TrainingBar.slot(slot));
   }

   static int slotFor(String family, String skillId) {
      for(int i=0;i<count();i++)if(skillAt(i).equals(skillId))return i;
      return -1;
   }

   static int slotFor(ManualDefinition manual, int page) {
      CombatSkills.Skill skill = CombatSkills.page(manual, page);
      return skill == null ? -1 : slotFor(manual.family(), skill.id());
   }

   static Component notEquipped() {
      return Component.translatable("skillbar.xiuxian.not_equipped");
   }

   static Component keyFor(ManualDefinition manual, int page) {
      int slot = slotFor(manual, page);
      return slot < 0 ? notEquipped() : slotKey(slot);
   }

   static Component slotKey(int slot) {
      return SLOT_KEYS[slot].getTranslatedKeyMessage();
   }

   static boolean slotBound(int slot) {
      return SLOT_KEYS[slot].getKey().getValue() != InputConstants.UNKNOWN.getValue();
   }

   static String slotKeyShort(int slot) {
      return slotBound(slot) ? SLOT_KEYS[slot].getTranslatedKeyMessage().getString() : "-";
   }

   static Component legacyKey(String art) {
      return legacyKey(activeFamily(), art);
   }

   static Component legacyKey(String family, String art) {
      int slot = slotFor(family, "legacy:" + art);
      return slot < 0 ? notEquipped() : slotKey(slot);
   }

   static boolean enabled;
   static final KeyMapping TOGGLE=new KeyMapping("key.xiuxian.training_toggle",Type.KEYSYM,86,"key.categories.xiuxian.skill_bar");
   static int count(){return TrainingBar.size(RealmView.realm());}
   static String[] layout(){
      String[] out=new String[7];
      for(int i=0;i<7;i++)out[i]=skillAt(i);
      return out;
   }
   static void send(int action,int i,String id){
      Cultivation.CHANNEL.sendToServer(new TrainingBar.Request(action,i,id));
   }
   private static int charging=-1;
   private static String held="";
   static void tick(){
      var mc=Minecraft.getInstance();
      if(mc.player==null){
         charging=-1;
         enabled=false;
         TrainingBar.client=new net.minecraft.nbt.CompoundTag();
         return;
      }
      if(mc.screen==null && mc.player.isAlive() && TrainingBar.client.contains("Option0"))
         mc.setScreen(new RootChoiceScreen());
      boolean ready=mc.screen==null&&mc.player.isAlive()&&!mc.player.isSpectator();
      while(TOGGLE.consumeClick())if(ready && ClientState.level>0)enabled=!enabled;
      for(int i=0;i<7;i++){
         if(enabled&&ready&&i<count()&&slotBound(i)){
            for(var key:mc.options.keyHotbarSlots)
               if(key.getKey().equals(SLOT_KEYS[i].getKey()))while(key.consumeClick()){}
         }
         while(SLOT_KEYS[i].consumeClick()){
            if(enabled&&ready&&i<count()&&!skillAt(i).isEmpty()){
               if(skillAt(i).matches("manual:dark_water:[01]")||skillAt(i).equals("manual:scarlet_fire:1")||skillAt(i).equals("manual:greenwood:1")){
                  if(charging>=0)continue;
                  charging=i;
                  held=skillAt(i);
               }
               send(3,i,skillAt(i));
            }
         }
      }
      if(charging>=0){
         boolean cancel=!ready||!enabled||charging>=count()||!held.equals(skillAt(charging));
         if(cancel||!SLOT_KEYS[charging].isDown()){
            send(cancel?6:5,charging,held);
            charging=-1;
         }
      }
   }

   private CombatSkillKeys() {
   }

   static {
      for (int i = 0; i < 7; i++) {
         SLOT_KEYS[i] = new KeyMapping("key.xiuxian.training_slot." + (i + 1), Type.KEYSYM, SkillLoadout.DEFAULT_SLOT_KEYS[i], "key.categories.xiuxian.skill_bar");
      }
   }
}
