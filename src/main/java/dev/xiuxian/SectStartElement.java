package dev.xiuxian;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.LegacySinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.Projection;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class SectStartElement extends LegacySinglePoolElement {
   public static final Codec<SectStartElement> CODEC = RecordCodecBuilder.create(
      i -> i.group(templateCodec(), processorsCodec(), projectionCodec()).apply(i, SectStartElement::new)
   );

   public SectStartElement(Either<ResourceLocation, StructureTemplate> template, Holder<StructureProcessorList> processors, Projection projection) {
      super(template, processors, projection);
   }

   @Override
   public int getGroundLevelDelta() {
      return 15;
   }

   @Override
   public StructurePoolElementType<?> getType() {
      return SectContent.START.get();
   }
}
