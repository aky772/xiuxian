package dev.xiuxian;

public enum BeastKind {
   RABBIT("spirit_hare", "灵角兔", 12, 3, 0.55F, 0.7F, 12830373),
   WOLF("azure_fang_wolf", "青牙狼", 20, 4, 0.8F, 1.0F, 5401445),
   BOAR("rockhide_boar", "岩甲野猪", 30, 8, 1.1F, 1.1F, 8483938),
   VIPER("marsh_viper", "泽毒蝰", 24, 4, 0.7F, 0.55F, 5535566),
   SPIDER("frostback_spider", "霜背蛛", 32, 6, 1.25F, 0.75F, 7837356),
   EAGLE("windfeather_eagle", "风翎鹰", 52, 13, 0.9F, 0.9F, 8559500),
   LIZARD("thundercrest_lizard", "雷纹蜥", 42, 8, 1.0F, 0.8F, 6577539),
   KING("rockhide_beast_king", "岩甲兽王", 58, 12, 1.65F, 1.7F, 6182991),
   PYTHON("jade_scale_python", "碧鳞蟒", 76, 14, 1.5F, 1.1F, 3307114),
   ASH_HOUND("ash_hound", "灰烬猎犬", 28, 6, 0.85F, 1.0F, 6908265),
   BONE_SERPENT("bone_serpent", "骨鳞蟒", 38, 8, 1.15F, 0.8F, 11842740),
   CINDER_BOAR("cinder_boar", "赤焰獠猪", 46, 9, 1.15F, 1.15F, 11947589),
   MIRE_TOAD("mire_toad", "瘴泽蟾", 30, 5, 0.9F, 0.7F, 5677049),
   PEACH("peach_spirit","桃花妖",50,6,0.8F,1.6F,0xff9bc0);

   public final String id;
   public final String name;
   public final int health;
   public final int damage;
   public final int color;
   public final float width;
   public final float height;

   private BeastKind(String id, String name, int health, int damage, float width, float height, int color) {
      this.id = id;
      this.name = name;
      this.health = health;
      this.damage = damage;
      this.width = width;
      this.height = height;
      this.color = color;
   }
}
