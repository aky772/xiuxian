package dev.xiuxian;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.util.RandomSource;
import net.minecraftforge.event.level.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.network.chat.Component;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class WuxingCourts {
    static final String[] NAMES={"太白剑宗","万木谷","沧澜阁","赤霄门","厚土宗"};
    static final Block[] ROOFS={Blocks.DEEPSLATE_TILES,Blocks.MOSSY_STONE_BRICKS,Blocks.DARK_PRISMARINE,Blocks.RED_NETHER_BRICKS,Blocks.CUT_RED_SANDSTONE};
    static final Block[] PILLARS={Blocks.QUARTZ_PILLAR,Blocks.JUNGLE_LOG,Blocks.WARPED_STEM,Blocks.CRIMSON_STEM,Blocks.SMOOTH_SANDSTONE};
    static final int[][] FIXED={
        {0,80,0,43,42,16},{-148,82,0,106,3,7},
        {425,82,-470,56,56,30},{425,82,-470,3,125,4},
        {1472,67,665,38,32,28},{1544,62,665,39,28,27},
        {-373,102,-276,19,32,49},{790,95,-522,38,32,23},
        {1500,94,-1660,49,49,160},{1500,94,-1599,6,22,8},
        {1300,91,1260,112,112,55},{-1480,75,1660,190,190,190}
    };
    static boolean inside(BlockPos p,int x,int y,int z,int a,int b,int top){
        return Math.abs(p.getX()-x)<=a&&Math.abs(p.getZ()-z)<=b&&p.getY()>=y-5&&p.getY()<=y+top;
    }
    static boolean protectedAt(ServerLevel w,BlockPos p){
        if(w.dimension()!=Level.OVERWORLD)return false;
        var data=WuxingSites.get(w);
        if(!data.v3)return false;
        if(data.innerCamp && (inside(p,1244,89,-1036,38,32,26)||inside(p,-373,102,-276,24,32,78)))return true;
        for(int[] a:FIXED)if(!(data.innerCamp&&a[0]==790)&&inside(p,a[0],a[1],a[2],a[3],a[4],a[5]))return true;
        for(var site:data.sites)if(site.type()>=10){
            var c=site.pos();
            if(inside(p,c.getX(),c.getY()-10,c.getZ(),22,22,36))return true;
        }
        return false;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mine(BlockEvent.BreakEvent e){
        if(!e.getPlayer().isCreative()&&e.getLevel() instanceof ServerLevel w&&protectedAt(w,e.getPos())){
            e.setCanceled(true);
            e.getPlayer().displayClientMessage(Component.literal("此处建筑受守护，无法破坏"),true);
        }
    }
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate e){
        if(e.getLevel() instanceof ServerLevel w)e.getAffectedBlocks().removeIf(p->protectedAt(w,p));
    }
    @SubscribeEvent public static void piston(PistonEvent.Pre e){
        if(e.getLevel() instanceof ServerLevel w){
            var r=e.getStructureHelper();
            if(protectedAt(w,e.getPos().relative(e.getDirection()))||r!=null&&r.resolve()&&
                (r.getToPush().stream().anyMatch(p->protectedAt(w,p))||r.getToDestroy().stream().anyMatch(p->protectedAt(w,p))))e.setCanceled(true);
        }
    }
    final ServerLevel w;
    final BlockPos c;
    final int kind;
    WuxingCourts(ServerLevel world,WuxingSites.Site site){w=world;c=site.pos();kind=site.type()-10;}
    void box(int a,int b,int d,int x,int y,int z,Block block){
        var state=block.defaultBlockState();
        for(BlockPos p:BlockPos.betweenClosed(c.offset(a,b,d),c.offset(x,y,z)))
            if(w.getBlockState(p)!=state)w.setBlock(p,state,2);
    }
    void hall(int x,int z,int a,int b){
        box(x-a,0,z-b,x+a,0,z+b,Blocks.SPRUCE_PLANKS);
        for(int sign:new int[]{-1,1}){
            box(x+sign*a,1,z-b,x+sign*a,5,z+b,Blocks.WHITE_TERRACOTTA);
            box(x+sign*a,2,z-b+1,x+sign*a,3,z+b-1,Blocks.YELLOW_STAINED_GLASS);
            for(int t:new int[]{-1,1})box(x+sign*a,1,z+t*b,x+sign*a,6,z+t*b,PILLARS[kind]);
            box(x+sign*2,1,z+b,x+sign*2,5,z+b,PILLARS[kind]);
        }
        box(x-a+1,1,z-b,x+a-1,5,z-b,Blocks.WHITE_TERRACOTTA);
        for(int i=-a-2;i<=a+2;i++)for(int j=-b-2;j<=b+2;j++){
            int y=6+Math.min(a+2-Math.abs(i),b+2-Math.abs(j))+(Math.abs(i)+Math.abs(j)>=a+b+3?1:0);
            box(x+i,y-1,z+j,x+i,y,z+j,ROOFS[kind]);
        }
        box(x,5,z,x,5,z,Blocks.SHROOMLIGHT);
        box(x-a+1,1,z-b+1,x+a-1,2,z-b+1,Blocks.BOOKSHELF);
    }
    void garden(){
        for(int x:new int[]{-16,-14,-12,12,14,16}){
            var p=c.offset(x,0,12);
            if(!w.getBlockState(p).is(Blocks.STONE_BRICKS)||!w.isEmptyBlock(p.above())||!w.isEmptyBlock(p.above(2)))continue;
            w.setBlock(p,SectContent.SOIL.get().defaultBlockState(),3);
            w.setBlock(p.above(),FoundationContent.PLANT.get().defaultBlockState().setValue(FoundationContent.FruitPlant.AGE,3),3);
        }
    }
    boolean place(){
        var tpl=w.getStructureManager().get(new ResourceLocation("xiuxian","sect_village/plains/town_centers/plains_fountain_01")).orElse(null);
        if(tpl==null)return false;
        for(BlockPos p:BlockPos.betweenClosed(c.offset(-22,-14,-22),c.offset(22,35,22)))
            if(w.getBlockState(p).hasBlockEntity())return false;
        for(int i=-22;i<=22;i++)for(int j=-22;j<=22;j++){
            var p=c.offset(i,0,j);
            int top=w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ())-c.getY();
            if(top>0)box(i,1,j,i,top,j,Blocks.AIR);
            int low=0;
            while(low> -12&&!w.getBlockState(p.above(low)).isSolidRender(w,p.above(low)))low--;
            box(i,low,j,i,0,j,Math.abs(i)%10<2||Math.abs(j)%10<2?Blocks.SMOOTH_STONE:Blocks.STONE_BRICKS);
            if(Math.max(Math.abs(i),Math.abs(j))==22&&Math.abs(i)>3&&Math.abs(j)>3){
                box(i,1,j,i,3,j,Blocks.WHITE_TERRACOTTA);box(i,4,j,i,4,j,ROOFS[kind]);
            }
        }
        hall(0,-15,9,4);
        for(int sign:new int[]{1,-1}){
            hall(sign*14,1,4,6);
            box(sign*4,1,20,sign*4,6,20,PILLARS[kind]);
            box(sign*4,5,19,sign*4,5,19,Blocks.SHROOMLIGHT);
            box(sign*15,1,14,sign*15,3,14,PILLARS[kind]);
            box(sign*15,4,14,sign*15,4,14,Blocks.SEA_LANTERN);
        }
        box(-7,7,19,7,7,21,ROOFS[kind]);box(-5,8,20,5,8,20,ROOFS[kind]);
        for(int i=-3;i<=3;i++)for(int j=21;j<=22;j++)box(i,0,j,i,0,j,Blocks.SMOOTH_STONE);
        BlockPos start=c.offset(-4,-14,-10);
        var context=SectContext.create(w.getSeed(),w.dimension().location().toString(),new ChunkPos(start));
        SectData.get(w).touch(context,NAMES[kind],new String[]{"metal_origin","greenwood","dark_water","scarlet_fire","thick_earth"}[kind]);
        StructurePlaceSettings settings=new StructurePlaceSettings().setIgnoreEntities(true)
            .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR).addProcessor(SectVillageProcessor.INSTANCE);
        if(!tpl.placeInWorld(w,start,start,settings,RandomSource.create(context.seed()),2))return false;
        for(BlockPos p:BlockPos.betweenClosed(start,start.offset(8,21,28)))
            if(w.getBlockState(p).is(Blocks.JIGSAW))w.setBlock(p,p.getY()<=c.getY()?Blocks.STONE_BRICKS.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        return true;
    }
}
