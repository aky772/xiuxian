package dev.xiuxian;

public record CultivationGain(int points, double remainder) {
   public static CultivationGain accumulate(double remainder, double rate) {
      if (Double.isFinite(remainder) && !(remainder < 0.0) && !(remainder >= 1.0) && Double.isFinite(rate) && !(rate < 0.0)) {
         double total = remainder + rate;
         int points = Math.toIntExact((long)Math.floor(total));
         return new CultivationGain(points, total - (double)points);
      } else {
         throw new IllegalArgumentException("Invalid cultivation rate or remainder");
      }
   }
}
