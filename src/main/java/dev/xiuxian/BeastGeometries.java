package dev.xiuxian;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class BeastGeometries {
   static final Map<BeastKind, BeastGeometries.Model> MODELS = new EnumMap<>(BeastKind.class);

   static BeastGeometries.Model get(BeastKind kind) {
      return MODELS.get(kind);
   }

   private BeastGeometries() {
   }

   static {
      MODELS.put(
         BeastKind.ASH_HOUND,
         new BeastGeometries.Model(
            List.of(
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.2F, 0.8F, 7.4F, 6.4F, 14.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 7431517, List.of(new BeastGeometries.Box(0.0F, 0.8F, -6.0F, 8.2F, 7.0F, 6.6F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.0F, 6.7F, 6.8F, 5.7F, 4.6F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 10918543, List.of(new BeastGeometries.Box(0.0F, 3.5F, -0.5F, 4.4F, 1.0F, 8.8F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 15887149, List.of(new BeastGeometries.Box(0.0F, -3.8F, -2.5F, 1.5F, 2.2F, 3.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 15887149, List.of(new BeastGeometries.Box(0.0F, -4.0F, 1.2F, 1.9F, 2.4F, 3.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 15887149, List.of(new BeastGeometries.Box(0.0F, -3.7F, 4.8F, 1.3F, 1.9F, 2.2F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 15887149, List.of(new BeastGeometries.Box(0.0F, -5.4F, 0.2F, 0.6F, 1.1F, 1.8F))),
               new BeastGeometries.Part("body", 0.0F, 15.0F, 0.0F, 1512469, List.of(new BeastGeometries.Box(0.0F, 3.8F, -6.0F, 4.8F, 0.8F, 4.0F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 7431517, List.of(new BeastGeometries.Box(0.0F, -0.5F, -0.9F, 6.3F, 5.4F, 5.9F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.9F, -4.4F, 3.5F, 2.7F, 3.8F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 1512469, List.of(new BeastGeometries.Box(0.0F, 0.6F, -6.4F, 1.5F, 1.3F, 1.2F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 3880242, List.of(new BeastGeometries.Box(0.0F, 2.6F, -3.8F, 3.0F, 1.1F, 3.1F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 3880242, List.of(new BeastGeometries.Box(2.7F, -4.1F, -0.5F, 1.4F, 3.7F, 1.7F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 3880242, List.of(new BeastGeometries.Box(-2.7F, -4.1F, -0.5F, 1.4F, 3.7F, 1.7F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 15887149, List.of(new BeastGeometries.Box(3.0F, -6.3F, 0.0F, 0.8F, 1.3F, 0.9F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 15887149, List.of(new BeastGeometries.Box(-3.0F, -6.3F, 0.0F, 0.8F, 1.3F, 0.9F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 16769162, List.of(new BeastGeometries.Box(2.15F, -1.1F, -3.85F, 1.0F, 0.8F, 0.5F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 16769162, List.of(new BeastGeometries.Box(-2.15F, -1.1F, -3.85F, 1.0F, 0.8F, 0.5F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 14272931, List.of(new BeastGeometries.Box(1.35F, 2.3F, -6.1F, 0.7F, 2.1F, 0.7F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 14272931, List.of(new BeastGeometries.Box(-1.35F, 2.3F, -6.1F, 0.7F, 2.1F, 0.7F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 14272931, List.of(new BeastGeometries.Box(2.05F, 2.3F, -5.5F, 0.5F, 1.2F, 0.6F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 14272931, List.of(new BeastGeometries.Box(-2.05F, 2.3F, -5.5F, 0.5F, 1.2F, 0.6F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 15887149, List.of(new BeastGeometries.Box(0.0F, -2.9F, 1.4F, 4.6F, 2.3F, 2.9F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 16765035, List.of(new BeastGeometries.Box(0.0F, -4.3F, 1.2F, 2.2F, 1.1F, 2.0F))),
               new BeastGeometries.Part("head", 0.0F, 14.5F, -8.6F, 7431517, List.of(new BeastGeometries.Box(0.0F, -2.3F, -0.1F, 4.8F, 1.6F, 4.0F))),
               new BeastGeometries.Part("leg_fl", -3.4F, 20.2F, -4.5F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.4F, 6.0F, 3.1F))),
               new BeastGeometries.Part("leg_fl", -3.4F, 20.2F, -4.5F, 7431517, List.of(new BeastGeometries.Box(0.0F, 3.1F, -0.6F, 2.5F, 1.9F, 3.8F))),
               new BeastGeometries.Part("leg_fr", 3.4F, 20.2F, -4.5F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.4F, 6.0F, 3.1F))),
               new BeastGeometries.Part("leg_fr", 3.4F, 20.2F, -4.5F, 7431517, List.of(new BeastGeometries.Box(0.0F, 3.1F, -0.6F, 2.5F, 1.9F, 3.8F))),
               new BeastGeometries.Part("leg_bl", -3.4F, 20.2F, 5.6F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.5F, 6.0F, 3.4F))),
               new BeastGeometries.Part("leg_bl", -3.4F, 20.2F, 5.6F, 7431517, List.of(new BeastGeometries.Box(0.0F, 3.1F, 0.3F, 2.6F, 1.9F, 4.1F))),
               new BeastGeometries.Part("leg_br", 3.4F, 20.2F, 5.6F, 3880242, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.5F, 6.0F, 3.4F))),
               new BeastGeometries.Part("leg_br", 3.4F, 20.2F, 5.6F, 7431517, List.of(new BeastGeometries.Box(0.0F, 3.1F, 0.3F, 2.6F, 1.9F, 4.1F))),
               new BeastGeometries.Part("tail", 0.0F, 15.2F, 8.0F, 3880242, List.of(new BeastGeometries.Box(0.0F, -1.4F, 2.2F, 2.4F, 2.4F, 4.8F))),
               new BeastGeometries.Part("tail", 0.0F, 15.2F, 8.0F, 3880242, List.of(new BeastGeometries.Box(0.0F, -3.9F, 4.9F, 1.9F, 1.9F, 3.4F))),
               new BeastGeometries.Part("tail", 0.0F, 15.2F, 8.0F, 15887149, List.of(new BeastGeometries.Box(0.0F, -5.9F, 6.4F, 1.2F, 1.2F, 2.3F))),
               new BeastGeometries.Part("tail", 0.0F, 15.2F, 8.0F, 16765035, List.of(new BeastGeometries.Box(0.0F, -7.5F, 7.4F, 0.7F, 0.7F, 1.1F)))
            )
         )
      );
      MODELS.put(
         BeastKind.BONE_SERPENT,
         new BeastGeometries.Model(
            List.of(
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 10392188, List.of(new BeastGeometries.Box(0.0F, 0.0F, -0.5F, 6.0F, 5.0F, 11.0F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 10392188, List.of(new BeastGeometries.Box(0.0F, 0.4F, -6.5F, 6.8F, 5.4F, 5.0F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 10392188, List.of(new BeastGeometries.Box(0.0F, 1.1F, 6.3F, 5.2F, 4.5F, 5.2F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 6182217, List.of(new BeastGeometries.Box(0.0F, 2.8F, -0.5F, 4.4F, 0.8F, 10.0F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(0.0F, -3.4F, -4.1F, 1.4F, 2.3F, 2.7F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(0.0F, -4.0F, -1.2F, 1.7F, 2.7F, 3.0F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(0.0F, -3.2F, 1.9F, 1.3F, 2.1F, 2.3F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(3.2F, -0.7F, -3.0F, 1.0F, 2.8F, 1.2F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(-3.2F, -0.7F, -3.0F, 1.0F, 2.8F, 1.2F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(3.0F, -0.3F, 2.2F, 0.9F, 2.5F, 1.1F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 15261122, List.of(new BeastGeometries.Box(-3.0F, -0.3F, 2.2F, 0.9F, 2.5F, 1.1F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 6182217, List.of(new BeastGeometries.Box(2.8F, 3.0F, -0.5F, 1.2F, 0.8F, 8.6F))),
               new BeastGeometries.Part("body", 0.0F, 16.0F, 0.0F, 6182217, List.of(new BeastGeometries.Box(-2.8F, 3.0F, -0.5F, 1.2F, 0.8F, 8.6F))),
               new BeastGeometries.Part("neck", 0.0F, 14.0F, -7.7F, 10392188, List.of(new BeastGeometries.Box(0.0F, -0.2F, -0.1F, 4.8F, 4.5F, 4.4F))),
               new BeastGeometries.Part("neck", 0.0F, 14.0F, -7.7F, 15261122, List.of(new BeastGeometries.Box(0.0F, -3.5F, -0.5F, 1.2F, 2.0F, 2.2F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 15261122, List.of(new BeastGeometries.Box(0.0F, 0.1F, -0.2F, 5.9F, 4.7F, 5.8F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 10392188, List.of(new BeastGeometries.Box(0.0F, 1.2F, -4.0F, 3.5F, 2.8F, 3.4F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 6182217, List.of(new BeastGeometries.Box(0.0F, 2.9F, -3.6F, 3.2F, 1.1F, 3.7F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 16769162, List.of(new BeastGeometries.Box(1.95F, -0.8F, -3.3F, 0.85F, 0.7F, 0.4F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 16769162, List.of(new BeastGeometries.Box(-1.95F, -0.8F, -3.3F, 0.85F, 0.7F, 0.4F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 14272931, List.of(new BeastGeometries.Box(1.2F, 2.5F, -4.9F, 0.7F, 2.2F, 0.7F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 14272931, List.of(new BeastGeometries.Box(-1.2F, 2.5F, -4.9F, 0.7F, 2.2F, 0.7F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 15261122, List.of(new BeastGeometries.Box(2.1F, -2.7F, 1.6F, 1.2F, 3.2F, 2.2F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 15261122, List.of(new BeastGeometries.Box(-2.1F, -2.7F, 1.6F, 1.2F, 3.2F, 2.2F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 6182217, List.of(new BeastGeometries.Box(2.6F, -5.2F, 2.6F, 0.8F, 2.4F, 1.2F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 6182217, List.of(new BeastGeometries.Box(-2.6F, -5.2F, 2.6F, 0.8F, 2.4F, 1.2F))),
               new BeastGeometries.Part("head", 0.0F, 11.5F, -10.8F, 16183257, List.of(new BeastGeometries.Box(0.0F, -2.5F, 2.6F, 1.0F, 1.7F, 2.0F))),
               new BeastGeometries.Part("tail1", 0.0F, 17.5F, 8.0F, 10392188, List.of(new BeastGeometries.Box(0.0F, 0.0F, 2.3F, 4.2F, 4.0F, 5.8F))),
               new BeastGeometries.Part("tail1", 0.0F, 17.5F, 8.0F, 15261122, List.of(new BeastGeometries.Box(0.0F, -3.0F, 2.0F, 1.2F, 1.8F, 2.1F))),
               new BeastGeometries.Part("tail2", 0.5F, 18.0F, 12.5F, 10392188, List.of(new BeastGeometries.Box(0.0F, 0.0F, 2.3F, 3.2F, 3.2F, 5.0F))),
               new BeastGeometries.Part("tail2", 0.5F, 18.0F, 12.5F, 15261122, List.of(new BeastGeometries.Box(0.0F, -2.5F, 2.1F, 0.9F, 1.4F, 1.7F))),
               new BeastGeometries.Part("tail3", 1.0F, 18.7F, 17.0F, 15261122, List.of(new BeastGeometries.Box(0.0F, 0.0F, 1.6F, 2.2F, 2.2F, 4.0F))),
               new BeastGeometries.Part("tail3", 1.0F, 18.7F, 17.0F, 16183257, List.of(new BeastGeometries.Box(0.0F, 0.0F, 4.5F, 1.2F, 1.2F, 1.9F)))
            )
         )
      );
      MODELS.put(
         BeastKind.CINDER_BOAR,
         new BeastGeometries.Model(
            List.of(
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 5581346, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.2F, 9.0F, 7.4F, 14.6F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 9062704, List.of(new BeastGeometries.Box(0.0F, -2.6F, -5.4F, 10.0F, 3.2F, 5.2F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 2169627, List.of(new BeastGeometries.Box(0.0F, -4.7F, -4.2F, 7.6F, 2.2F, 4.8F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 2169627, List.of(new BeastGeometries.Box(0.0F, -5.2F, 0.8F, 8.4F, 2.5F, 5.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 2169627, List.of(new BeastGeometries.Box(0.0F, -4.7F, 5.8F, 7.0F, 2.1F, 4.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 16738850, List.of(new BeastGeometries.Box(0.0F, -6.0F, 0.2F, 1.2F, 0.5F, 4.2F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 16738850, List.of(new BeastGeometries.Box(1.9F, -5.6F, 3.7F, 0.8F, 0.6F, 2.6F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 16738850, List.of(new BeastGeometries.Box(-1.6F, -5.0F, -3.9F, 0.7F, 0.6F, 3.0F))),
               new BeastGeometries.Part("body", 0.0F, 15.2F, 0.0F, 9062704, List.of(new BeastGeometries.Box(0.0F, 3.5F, -1.0F, 5.2F, 1.2F, 8.4F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 9062704, List.of(new BeastGeometries.Box(0.0F, 0.0F, -0.6F, 8.0F, 6.8F, 6.8F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 5581346, List.of(new BeastGeometries.Box(0.0F, 1.2F, -4.8F, 5.3F, 4.0F, 4.5F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 2169627, List.of(new BeastGeometries.Box(0.0F, 1.4F, -7.1F, 2.6F, 2.2F, 1.0F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 5581346, List.of(new BeastGeometries.Box(0.0F, 3.3F, -4.4F, 4.7F, 1.4F, 4.0F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 5581346, List.of(new BeastGeometries.Box(4.1F, -3.3F, -0.1F, 1.6F, 2.5F, 2.1F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 5581346, List.of(new BeastGeometries.Box(-4.1F, -3.3F, -0.1F, 1.6F, 2.5F, 2.1F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(2.55F, 2.4F, -5.0F, 1.2F, 2.6F, 1.2F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(-2.55F, 2.4F, -5.0F, 1.2F, 2.6F, 1.2F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(2.95F, 0.6F, -5.5F, 1.0F, 2.4F, 1.0F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(-2.95F, 0.6F, -5.5F, 1.0F, 2.4F, 1.0F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(3.25F, -1.2F, -5.8F, 0.8F, 2.0F, 0.8F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 15194034, List.of(new BeastGeometries.Box(-3.25F, -1.2F, -5.8F, 0.8F, 2.0F, 0.8F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 16769162, List.of(new BeastGeometries.Box(3.05F, -1.0F, -3.95F, 0.95F, 0.8F, 0.45F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 16769162, List.of(new BeastGeometries.Box(-3.05F, -1.0F, -3.95F, 0.95F, 0.8F, 0.45F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 16738850, List.of(new BeastGeometries.Box(0.0F, -3.4F, -3.0F, 0.9F, 0.6F, 2.0F))),
               new BeastGeometries.Part("head", 0.0F, 15.0F, -9.2F, 9062704, List.of(new BeastGeometries.Box(0.0F, -3.5F, 1.0F, 4.8F, 1.4F, 3.8F))),
               new BeastGeometries.Part("leg_fl", -4.2F, 20.6F, -5.0F, 5581346, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.4F, 6.0F, 3.1F))),
               new BeastGeometries.Part("leg_fl", -4.2F, 20.6F, -5.0F, 2169627, List.of(new BeastGeometries.Box(0.0F, 2.8F, -0.6F, 2.5F, 1.9F, 3.8F))),
               new BeastGeometries.Part("leg_fr", 4.2F, 20.6F, -5.0F, 5581346, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.4F, 6.0F, 3.1F))),
               new BeastGeometries.Part("leg_fr", 4.2F, 20.6F, -5.0F, 2169627, List.of(new BeastGeometries.Box(0.0F, 2.8F, -0.6F, 2.5F, 1.9F, 3.8F))),
               new BeastGeometries.Part("leg_bl", -4.2F, 20.6F, 5.4F, 5581346, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.5F, 6.0F, 3.4F))),
               new BeastGeometries.Part("leg_bl", -4.2F, 20.6F, 5.4F, 2169627, List.of(new BeastGeometries.Box(0.0F, 2.8F, 0.3F, 2.6F, 1.9F, 4.1F))),
               new BeastGeometries.Part("leg_br", 4.2F, 20.6F, 5.4F, 5581346, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.0F, 2.5F, 6.0F, 3.4F))),
               new BeastGeometries.Part("leg_br", 4.2F, 20.6F, 5.4F, 2169627, List.of(new BeastGeometries.Box(0.0F, 2.8F, 0.3F, 2.6F, 1.9F, 4.1F))),
               new BeastGeometries.Part("tail", 0.0F, 14.0F, 8.2F, 5581346, List.of(new BeastGeometries.Box(0.0F, -0.8F, 2.1F, 1.8F, 1.8F, 4.0F))),
               new BeastGeometries.Part("tail", 0.0F, 14.0F, 8.2F, 16738850, List.of(new BeastGeometries.Box(0.0F, -2.7F, 4.2F, 2.3F, 2.2F, 2.2F)))
            )
         )
      );
      MODELS.put(
         BeastKind.MIRE_TOAD,
         new BeastGeometries.Model(
            List.of(
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 2967336, List.of(new BeastGeometries.Box(0.0F, 0.0F, 0.3F, 11.0F, 6.0F, 12.0F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 5404218, List.of(new BeastGeometries.Box(0.0F, -2.7F, 0.6F, 9.4F, 4.2F, 9.8F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 10793835, List.of(new BeastGeometries.Box(0.0F, 2.5F, 0.3F, 8.8F, 2.2F, 10.0F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(3.1F, -4.7F, -2.2F, 1.4F, 1.4F, 1.4F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(-3.1F, -4.7F, -2.2F, 1.4F, 1.4F, 1.4F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(-2.0F, -5.2F, 2.5F, 1.6F, 1.6F, 1.6F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(2.5F, -4.8F, 3.0F, 1.3F, 1.3F, 1.3F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(0.2F, -5.4F, 0.2F, 1.2F, 1.2F, 1.2F))),
               new BeastGeometries.Part("body", 0.0F, 18.0F, 0.0F, 12832118, List.of(new BeastGeometries.Box(0.0F, -4.9F, -3.4F, 1.1F, 1.1F, 1.1F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 5404218, List.of(new BeastGeometries.Box(0.0F, 0.1F, -0.3F, 10.0F, 5.7F, 6.0F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 10793835, List.of(new BeastGeometries.Box(0.0F, 3.1F, -2.5F, 9.2F, 2.3F, 4.0F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 1976858, List.of(new BeastGeometries.Box(0.0F, 2.0F, -3.35F, 8.8F, 1.0F, 0.9F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 2967336, List.of(new BeastGeometries.Box(0.0F, 3.7F, -0.8F, 6.0F, 1.8F, 3.6F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 2967336, List.of(new BeastGeometries.Box(3.55F, -3.5F, -1.1F, 3.0F, 3.0F, 3.0F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 2967336, List.of(new BeastGeometries.Box(-3.55F, -3.5F, -1.1F, 3.0F, 3.0F, 3.0F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 15847241, List.of(new BeastGeometries.Box(3.55F, -3.9F, -2.25F, 2.2F, 2.2F, 1.5F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 15847241, List.of(new BeastGeometries.Box(-3.55F, -3.9F, -2.25F, 2.2F, 2.2F, 1.5F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 1053452, List.of(new BeastGeometries.Box(3.55F, -3.9F, -3.03F, 1.0F, 1.0F, 0.25F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 1053452, List.of(new BeastGeometries.Box(-3.55F, -3.9F, -3.03F, 1.0F, 1.0F, 0.25F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 1976858, List.of(new BeastGeometries.Box(1.3F, -0.25F, -3.75F, 0.6F, 0.5F, 0.35F))),
               new BeastGeometries.Part("head", 0.0F, 17.5F, -6.2F, 1976858, List.of(new BeastGeometries.Box(-1.3F, -0.25F, -3.75F, 0.6F, 0.5F, 0.35F))),
               new BeastGeometries.Part("leg_fl", -4.5F, 20.6F, -4.2F, 2967336, List.of(new BeastGeometries.Box(-0.2F, 0.8F, -0.4F, 2.2F, 3.4F, 2.6F))),
               new BeastGeometries.Part("leg_fl", -4.5F, 20.6F, -4.2F, 5404218, List.of(new BeastGeometries.Box(-0.75F, 2.3F, -0.9F, 2.2F, 2.0F, 3.5F))),
               new BeastGeometries.Part("leg_fl", -4.5F, 20.6F, -4.2F, 7180866, List.of(new BeastGeometries.Box(-0.95F, 3.05F, -2.6F, 4.2F, 0.9F, 3.0F))),
               new BeastGeometries.Part("leg_fl", -4.5F, 20.6F, -4.2F, 2967336, List.of(new BeastGeometries.Box(-0.95F, 3.12F, -4.25F, 3.6F, 0.65F, 1.2F))),
               new BeastGeometries.Part("leg_fr", 4.5F, 20.6F, -4.2F, 2967336, List.of(new BeastGeometries.Box(0.2F, 0.8F, -0.4F, 2.2F, 3.4F, 2.6F))),
               new BeastGeometries.Part("leg_fr", 4.5F, 20.6F, -4.2F, 5404218, List.of(new BeastGeometries.Box(0.75F, 2.3F, -0.9F, 2.2F, 2.0F, 3.5F))),
               new BeastGeometries.Part("leg_fr", 4.5F, 20.6F, -4.2F, 7180866, List.of(new BeastGeometries.Box(0.95F, 3.05F, -2.6F, 4.2F, 0.9F, 3.0F))),
               new BeastGeometries.Part("leg_fr", 4.5F, 20.6F, -4.2F, 2967336, List.of(new BeastGeometries.Box(0.95F, 3.12F, -4.25F, 3.6F, 0.65F, 1.2F))),
               new BeastGeometries.Part("leg_bl", -5.1F, 20.2F, 4.4F, 2967336, List.of(new BeastGeometries.Box(-0.35F, 0.5F, -0.2F, 3.0F, 5.0F, 4.5F))),
               new BeastGeometries.Part("leg_bl", -5.1F, 20.2F, 4.4F, 5404218, List.of(new BeastGeometries.Box(-0.75F, 2.8F, 1.2F, 2.4F, 2.0F, 3.1F))),
               new BeastGeometries.Part("leg_bl", -5.1F, 20.2F, 4.4F, 7180866, List.of(new BeastGeometries.Box(-0.75F, 3.45F, 2.7F, 4.4F, 0.9F, 3.4F))),
               new BeastGeometries.Part("leg_bl", -5.1F, 20.2F, 4.4F, 2967336, List.of(new BeastGeometries.Box(-0.75F, 3.52F, 4.6F, 3.8F, 0.65F, 1.2F))),
               new BeastGeometries.Part("leg_br", 5.1F, 20.2F, 4.4F, 2967336, List.of(new BeastGeometries.Box(0.35F, 0.5F, -0.2F, 3.0F, 5.0F, 4.5F))),
               new BeastGeometries.Part("leg_br", 5.1F, 20.2F, 4.4F, 5404218, List.of(new BeastGeometries.Box(0.75F, 2.8F, 1.2F, 2.4F, 2.0F, 3.1F))),
               new BeastGeometries.Part("leg_br", 5.1F, 20.2F, 4.4F, 7180866, List.of(new BeastGeometries.Box(0.75F, 3.45F, 2.7F, 4.4F, 0.9F, 3.4F))),
               new BeastGeometries.Part("leg_br", 5.1F, 20.2F, 4.4F, 2967336, List.of(new BeastGeometries.Box(0.75F, 3.52F, 4.6F, 3.8F, 0.65F, 1.2F)))
            )
         )
      );
   }

   static record Box(float x, float y, float z, float w, float h, float d) {
   }

   static record Model(List<BeastGeometries.Part> parts) {
   }

   static record Part(String name, float px, float py, float pz, int color, List<BeastGeometries.Box> boxes) {
   }
}
