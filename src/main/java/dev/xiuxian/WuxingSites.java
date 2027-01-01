package dev.xiuxian;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="xiuxian")
public final class WuxingSites extends SavedData {
    static final String[] TYPES = {"metal/sword_tomb","metal/frost_forge","wood/herbal_cottage","wood/ancient_shrine",
        "water/tide_pavilion","water/submerged_palace","fire/flame_altar","fire/fire_forge","earth/desert_tomb","earth/mountain_array"};
    static final String DATA="xiuxian_wuxing_sites";
    record Site(int type, BlockPos pos) {}
    final List<Site> sites=new ArrayList<>();
    final Set<BlockPos> gardens=new HashSet<>();
    final Set<BlockPos> done=new HashSet<>();
    long seed;
    boolean enabled,v3,innerCamp;
    int cursor;

    static WuxingSites get(ServerLevel world) {
        return world.getDataStorage().computeIfAbsent(WuxingSites::load,()->create(world),DATA);
    }
    static WuxingSites create(ServerLevel w) {
        WuxingSites result=new WuxingSites();
        Path root=w.getServer().getWorldPath(LevelResource.ROOT);
        Path flag=root.resolve("wuxing-sites.enable");
        if(!Files.isRegularFile(flag)||w.getWorldBorder().getSize()!=4096) return result;
        try {
            String mode=Files.readString(flag).trim();
            if(!mode.equals("v2")&&!mode.equals("v3"))return result;
            try(InputStream stream=mode.equals("v2")?WuxingSites.class.getResourceAsStream("/wuxing-sites.txt"):
                    Files.newInputStream(root.resolve("wuxing-sites.txt"))) {
                result.innerCamp=Files.isRegularFile(root.resolve("wuxing-inner-camp"));
                result.v3=mode.equals("v3");
                result.plan(new Random().nextLong(),stream);
                result.enabled=true;
                result.setDirty();
                LogUtils.getLogger().info("Wuxing planned {} sites",result.sites.size());
            }
        } catch(Exception ex) {
            LogUtils.getLogger().error("Wuxing site planning disabled",ex);
        }
        return result;
    }

    void plan(long key,InputStream stream) throws IOException {
        seed=key;
        Random rng=new Random(seed);
        List<List<BlockPos>> pools=new ArrayList<>();
        for(int i=0;i<TYPES.length+(v3?5:0);i++)pools.add(new ArrayList<>());
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8))){
            for(String line;(line=reader.readLine())!=null;){
                String[] parts=line.split(" ");
                BlockPos p=new BlockPos(Integer.parseInt(parts[1]),Integer.parseInt(parts[2]),Integer.parseInt(parts[3]));
                if(p.getX() < -2039 || p.getX()>2039 || p.getZ() < -2039 || p.getZ()>2039 || p.getY()<10 || p.getY()>250)
                    throw new IOException("Invalid site "+line);
                pools.get(Integer.parseInt(parts[0])).add(p);
            }
        }
        if(v3)for(int i=10;i<15;i++){
            var pool=pools.get(i);
            if(pool.isEmpty())throw new IOException("Missing court "+i);
            sites.add(new Site(i,pool.get(rng.nextInt(pool.size()))));
        }
        for(int k=0;k<TYPES.length;k++){
            List<BlockPos> pool=pools.get(k);
            Collections.shuffle(pool,rng);
            int needed=2+rng.nextInt(2);
            for(int gap:new int[]{300,230,160,100,65}){
                for(BlockPos p:pool){
                    if(needed==0)break;
                    if(sites.stream().anyMatch(a->horizontal(a.pos,p)<gap*gap))continue;
                    sites.add(new Site(k,p));
                    needed--;
                }
            }
            if(needed>0)throw new IOException("Too few sites for "+TYPES[k]);
        }
    }
    static double horizontal(BlockPos a,BlockPos b){
        return Math.pow(a.getX()-b.getX(),2)+Math.pow(a.getZ()-b.getZ(),2);
    }
    @Override public CompoundTag save(CompoundTag tag){
        tag.putBoolean("innerCamp",innerCamp);tag.putBoolean("v3",v3);tag.putLong("seed",seed);
        ListTag list=new ListTag();
        for(Site site:sites){
            CompoundTag entry=new CompoundTag();
            entry.putInt("type",site.type);
            entry.putLong("pos",site.pos.asLong());
            entry.putBoolean("garden",gardens.contains(site.pos));
            entry.putBoolean("built",done.contains(site.pos));
            list.add(entry);
        }
        tag.put("sites",list);
        return tag;
    }
    static WuxingSites load(CompoundTag tag){
        WuxingSites result=new WuxingSites();
        result.enabled=true;
        result.innerCamp=tag.getBoolean("innerCamp");result.v3=tag.getBoolean("v3");result.seed=tag.getLong("seed");
        for(Tag t:tag.getList("sites",Tag.TAG_COMPOUND)){
            CompoundTag entry=(CompoundTag)t;
            BlockPos p=BlockPos.of(entry.getLong("pos"));
            result.sites.add(new Site(entry.getInt("type"),p));
            if(entry.getBoolean("garden"))result.gardens.add(p);
            if(entry.getBoolean("built"))result.done.add(p);
        }
        return result;
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel w)
                || w.dimension()!=Level.OVERWORLD || w.getGameTime()%20!=0 || w.players().isEmpty())return;
        WuxingSites data=get(w);
        if(data.enabled && data.v3 && data.gardens.size()<5)for(var site:data.sites){
            var c=site.pos;
            if(site.type>=10 && data.done.contains(c) && !data.gardens.contains(c)
                    && w.hasChunksAt(c.offset(-17,0,12),c.offset(17,2,12))){
                new WuxingCourts(w,site).garden();
                data.gardens.add(c);data.setDirty();
            }
        }
        if(!data.enabled || data.done.size()==data.sites.size())return;
        for(int i=0;i<data.sites.size();i++){
            Site site=data.sites.get(data.cursor++ % data.sites.size());
            BlockPos p=site.pos;
            if(data.done.contains(p)||w.players().stream().noneMatch(player->horizontal(player.blockPosition(),p)<128*128))continue;
            int r=site.type>=10?24:8;
            if(!w.hasChunksAt(p.offset(-r,-16,-r),p.offset(r,16,r)))continue;
            if(w.players().stream().anyMatch(player->horizontal(player.blockPosition(),p)<(r+6)*(r+6)))continue;
            if(data.build(w,site))return;
        }
    }

    boolean build(ServerLevel w,Site site){
        BlockPos p=site.pos;
        if(done.contains(p))return false;
        if(site.type>=10){
            var court=new WuxingCourts(w,site);
            if(!court.place())return false;
            court.garden();gardens.add(p);
            done.add(p);setDirty();return true;
        }
        StructureTemplate template=w.getStructureManager().get(new ResourceLocation("xiuxian",TYPES[site.type])).orElse(null);
        if(template==null||!template.getSize().equals(new Vec3i(13,14,13)))return false;
        boolean ocean=site.type==5;
        for(BlockPos q:BlockPos.betweenClosed(p.offset(-6,-6,-6),p.offset(6,13,6))){
            var state=w.getBlockState(q);
            if(state.hasBlockEntity()||state.is(Blocks.LAVA))return false;
            if(q.getY()<=p.getY())continue;
            if(state.isAir()||state.is(BlockTags.LEAVES)||state.is(BlockTags.LOGS)||state.is(Blocks.BAMBOO)
                ||state.is(Blocks.GRASS)||state.is(Blocks.FERN)||state.is(BlockTags.FLOWERS)
                ||state.is(Blocks.DEAD_BUSH)||state.is(Blocks.CACTUS)||ocean&&state.is(Blocks.WATER))continue;
            return false;
        }
        Block ground=switch(site.type/2){
            case 1->Blocks.MOSSY_COBBLESTONE;
            case 2->ocean?Blocks.PRISMARINE:Blocks.COBBLESTONE;
            case 3->Blocks.BLACKSTONE;
            case 4->Blocks.SANDSTONE;
            default->Blocks.ANDESITE;
        };
        for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
            BlockPos base=p.offset(x,0,z);
            for(int j=1;j<=13&&!ocean;j++){
                BlockPos q=base.above(j);
                if(!w.isEmptyBlock(q))w.setBlock(q,Blocks.AIR.defaultBlockState(),2);
            }
            for(int j=0;j<=6;j++){
                BlockPos q=base.below(j);
                if(w.getBlockState(q).isSolidRender(w,q))break;
                w.setBlock(q,ground.defaultBlockState(),2);
            }
        }
        BlockPos start=p.offset(-6,0,-6);
        if(!template.placeInWorld(w,start,start,new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true),
            RandomSource.create(seed^p.asLong()),2))return false;
        done.add(p);
        setDirty();
        return true;
    }
}
