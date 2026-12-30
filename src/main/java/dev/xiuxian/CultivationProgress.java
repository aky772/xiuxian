package dev.xiuxian;

public record CultivationProgress(int level, int points) {
   public static final int MAX_LEVEL = 9;

   public CultivationProgress(int level, int points) {
      if (level >= 0 && level <= 9 && points >= 0) {
         if (level == 0) {
            points = 0;
         }

         this.level = level;
         this.points = points;
      } else {
         throw new IllegalArgumentException("Invalid cultivation progress");
      }
   }

   public int required(int base) {
      if (base < 1) {
         throw new IllegalArgumentException("base must be positive");
      } else {
         return this.level == 0 ? 0 : Math.multiplyExact(base, this.level);
      }
   }

   public boolean full(int base) {
      return this.level > 0 && this.points >= this.required(base);
   }

   public CultivationProgress advance(int amount, int base) {
      return this.advance(amount, base, 9);
   }

   public CultivationProgress advance(int amount, int base, int coverage) {
      if (base < 1 || amount < 0 || coverage < 1 || coverage > 9) {
         throw new IllegalArgumentException("Invalid progress input");
      } else if (this.level == 0) {
         return this;
      } else {
         int next = this.level;
         long remaining = (long)this.points + (long)amount;
         int ceiling = Math.max(this.level, coverage);

         while (next < ceiling && remaining >= (long)Math.multiplyExact(base, next)) {
            remaining -= (long)Math.multiplyExact(base, next++);
         }

         return new CultivationProgress(next, (int)Math.min(remaining, (long)Math.multiplyExact(base, next)));
      }
   }

   public double bonus(double perLevel) {
      return (double)this.level * perLevel;
   }
}
