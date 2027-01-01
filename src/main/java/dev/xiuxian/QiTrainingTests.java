package dev.xiuxian;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.*;

@GameTestHolder("qi_test")
@PrefixGameTestTemplate(false)
public class QiTrainingTests {
    @GameTest(template="empty")
    public static void bands(GameTestHelper h) {
        var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"HeartTest")) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource source) {return false;}
        };
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(2000);
        p.setHealth(2000);
        h.assertTrue(p.getHealth()==2000 && HealthBands.tier(p.getHealth())==7,"purple health");
        p.hurt(p.damageSources().genericKill(),1000);
        h.assertTrue(p.getHealth()==1000 && HealthBands.tier(p.getHealth())==6,"blue health "+p.getHealth());
        int i=0;
        for(int limit : new int[]{20,50,100,200,500,1000,2000}) {
            i++;
            h.assertTrue(HealthBands.tier(limit)==i && HealthBands.hearts(limit)==10,"full tier "+i);
            if(i<7) h.assertTrue(HealthBands.tier(limit+.1f)==i+1,"threshold "+i);
        }
        p.setHealth(20);
        p.setAbsorptionAmount(4);
        h.assertTrue(HealthBands.tier(p.getHealth())==1 && HealthBands.hearts(p.getAbsorptionAmount())==2,"absorption");
        for(var herb : RareHerbs.values()) {
            var block=herb.block.get();
            h.assertTrue(block.asItem() instanceof net.minecraft.world.item.BlockItem &&
                block.defaultBlockState().getValue(QiHerb.AGE)==0,herb.id);
        }
        h.succeed();
    }

    @GameTest(template="empty")
    public static void handbook(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"BookTest"));
        var login=new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p);
        GuideBook.firstJoin(login);
        GuideBook.firstJoin(login);
        h.assertTrue(vazkii.patchouli.common.book.BookRegistry.INSTANCE.books.containsKey(GuideBook.ID),"Patchouli registry");
        var stack=GuideBook.create();
        h.assertTrue(!stack.isEmpty()&&stack.getCount()==1&&stack.hasTag()&&
            "xiuxian:mortal".equals(stack.getTag().getString("patchouli:book")),"patchouli book");
        h.assertTrue(p.getInventory().countItem(stack.getItem())==1&&!GuideBook.needsBook(p),"only once");
        h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.WRITTEN_BOOK)==0,"no vanilla guides");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void spike(GameTestHelper h){
        var p=caster(h,"metal_origin");
        var e=foe(h,4);
        String key="manual:metal_origin:0";
        h.assertTrue(CombatSkills.cast(p,key)&&!CombatSkills.cast(p,key),"first and lockout");
        MetalArts.advance(p);
        float hp=e.getHealth();
        h.assertTrue(hp<20,"spike hit");
        h.runAfterDelay(4,()->{
            h.assertTrue(CombatSkills.cast(p,key),"second");
            MetalArts.advance(p);
            h.assertTrue(e.getHealth()<hp,"second damage");
        });
        h.runAfterDelay(9,()->h.assertTrue(!CombatSkills.cast(p,key),"spent"));
        h.runAfterDelay(15,()->{
            h.assertTrue(CombatSkills.cast(p,key),"refill");
            MetalArts.clear(p);
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void metalGuard(GameTestHelper h){
        var p=caster(h,"metal_origin");
        var e=foe(h,2);
        h.assertTrue(CombatSkills.cast(p,"manual:metal_origin:1"),"guard");
        var effect=p.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
        h.assertTrue(effect!=null&&effect.getAmplifier()==0&&effect.getDuration()==60,"resistance");
        var event=new net.minecraftforge.event.entity.living.LivingDamageEvent(p,p.damageSources().mobAttack(e),1);
        for(int i=0;i<100&&e.getHealth()==20;i++)MetalArts.reflect(event);
        h.assertTrue(e.getHealth()>=16&&e.getHealth()<20,"thorns");
        h.runAfterDelay(60,()->{
            float hp=e.getHealth();
            for(int i=0;i<100;i++)MetalArts.reflect(event);
            h.assertTrue(e.getHealth()==hp,"expiry");
            MetalArts.clear(p);
            h.succeed();
        });
    }

    @GameTest(template="empty")
    public static void water(GameTestHelper h){
        var p=caster(h,"dark_water");
        var animal=h.spawn(net.minecraft.world.entity.EntityType.COW,ORIGIN.south(2));
        animal.setNoAi(true);animal.setNoGravity(true);
        var monster=foe(h,4);
        h.assertTrue(WaterArts.find(p,WaterArts.hand(p,1))==monster,"hostile first");
        h.assertTrue(WaterArts.priority(animal)<WaterArts.priority(p),"animal before player");
        h.assertTrue(CombatSkills.cast(p,"manual:dark_water:0"),"orb");
        h.runAfterDelay(19,()->{
            WaterArts.advance(p);
            h.assertTrue(monster.getHealth()==20,"wait one second");
        });
        h.runAfterDelay(20,()->{
            WaterArts.advance(p);WaterArts.advance(p);
            h.assertTrue(monster.getHealth()<20&&animal.getHealth()==10,"bolt");
            WaterArts.release(p,0,false);
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void vortex(GameTestHelper h){
        var p=caster(h,"dark_water");
        var target=foe(h,4);
        h.setBlock(ORIGIN.south(3).below(),net.minecraft.world.level.block.Blocks.STONE);
        p.setXRot(28);
        h.assertTrue(CombatSkills.cast(p,"manual:dark_water:1"),"pool start");
        h.runAfterDelay(10,()->{
            WaterArts.advance(p);
            h.assertTrue(target.getHealth()<20&&target.getDeltaMovement().z<0,"pull");
            WaterArts.clear(p);
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void stacks(GameTestHelper h){
        var p=caster(h,"thick_earth");
        h.setBlock(ORIGIN.south(4).above(),net.minecraft.world.level.block.Blocks.STONE);
        h.assertTrue(NatureArts.height(4,21)==4&&NatureArts.height(5,40)==3,"combo timeout");
        h.assertTrue(NatureArts.charges(300,99)==0&&NatureArts.charges(300,100)==1
            &&NatureArts.charges(300,200)==2&&NatureArts.charges(300,300)==3,"recharge");
        for(int i=0;i<3;i++){
            int index=i;
            h.runAfterDelay(1+i*11,()->{
                h.assertTrue(CombatSkills.cast(p,"manual:thick_earth:1"),"cast "+index);
                var tag=CultivationFoundation.data(p);
                h.assertTrue(tag.getInt("SpearHeight")==3+index&&NatureArts.charges(tag.getLong("SpearFull"),p.level().getGameTime())==2-index,"combo");
            });
        }
        h.runAfterDelay(35,()->{
            h.assertTrue(!CombatSkills.cast(p,"manual:thick_earth:1"),"spent");
            h.succeed();
        });
    }

    private static final net.minecraft.core.BlockPos ORIGIN=new net.minecraft.core.BlockPos(2,2,1);
    private static net.minecraft.server.level.ServerPlayer caster(GameTestHelper h,String book){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),book));
        Cultivation.initiate(p);
        SpiritRoots.choose(p,0);
        CultivationFoundation.learn(p,book);
        CultivationFoundation.restoreMana(p,100);
        p.setPos(h.absolutePos(ORIGIN).getCenter().add(0,-.5,0));
        p.setYRot(0);p.setXRot(0);
        return p;
    }
    private static net.minecraft.world.entity.monster.Zombie foe(GameTestHelper h,int range){
        var e=h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,ORIGIN.south(range));
        e.setNoAi(true);e.setNoGravity(true);
        e.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
        return e;
    }
    @GameTest(template="empty")
    public static void twig(GameTestHelper h){
        var p=caster(h,"greenwood");
        var e=foe(h,5);
        h.assertTrue(CombatSkills.cast(p,"manual:greenwood:0"),"twig");
        NatureArts.advance(p);NatureArts.advance(p);
        h.assertTrue(e.getHealth()==20,"twig flight");
        NatureArts.advance(p);
        var slow=e.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        h.assertTrue(e.getHealth()<20&&slow!=null&&slow.getDuration()==16,"slow");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void seed(GameTestHelper h){
        var p=caster(h,"greenwood");
        var e=foe(h,7);
        h.assertTrue(CombatSkills.cast(p,"manual:greenwood:1"),"tap");
        NatureArts.release(p,false);
        NatureArts.advance(p);
        h.assertTrue(e.getHealth()==20,"seed range");
        NatureArts.advance(p);
        h.assertTrue(e.getHealth()<20,"seed bloom");
        NatureArts.clear(p);
        h.succeed();
    }
    @GameTest(template="empty")
    public static void plant(GameTestHelper h){
        var p=caster(h,"greenwood");
        var e=foe(h,5);
        h.assertTrue(CombatSkills.cast(p,"manual:greenwood:1"),"hold");
        h.runAfterDelay(10,()->{
            NatureArts.advance(p);
            NatureArts.advance(p);
            h.assertTrue(e.getHealth()==20,"stationary seed");
            e.setPos(p.position().add(0,0,2));
            NatureArts.advance(p);
            h.assertTrue(e.getHealth()<20,"proximity");
            NatureArts.clear(p);
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void quake(GameTestHelper h){
        var p=caster(h,"thick_earth");
        var e=foe(h,2);
        h.setBlock(ORIGIN.below(),net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(!CombatSkills.cast(p,"manual:thick_earth:0"),"airborne");
        h.setBlock(ORIGIN.below(),net.minecraft.world.level.block.Blocks.STONE);
        h.assertTrue(CombatSkills.cast(p,"manual:thick_earth:0"),"ground");
        h.runAfterDelay(9,()->{
            NatureArts.advance(p);
            h.assertTrue(e.getHealth()==20,"charge");
        });
        h.runAfterDelay(10,()->{
            NatureArts.advance(p);
            h.assertTrue(e.getHealth()<20&&e.getDeltaMovement().y>.54,"launch");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void spear(GameTestHelper h){
        var p=caster(h,"thick_earth");
        var near=foe(h,3);
        var far=foe(h,2);
        h.setBlock(ORIGIN.south(6).above(),net.minecraft.world.level.block.Blocks.STONE);
        h.assertTrue(!CombatSkills.cast(p,"manual:thick_earth:1"),"range");
        h.setBlock(ORIGIN.south(4).above(),net.minecraft.world.level.block.Blocks.STONE);
        h.assertTrue(CombatSkills.cast(p,"manual:thick_earth:1"),"side");
        h.assertTrue(near.getHealth()<20&&far.getHealth()==20,"closest only");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void fireball(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"BallTest"));
        Cultivation.initiate(p);
        SpiritRoots.choose(p,0);
        CultivationFoundation.learn(p,"scarlet_fire");
        CultivationFoundation.restoreMana(p,100);
        var start=new net.minecraft.core.BlockPos(1,2,1);
        p.setPos(h.absolutePos(start).getCenter());
        p.setYRot(0); p.setXRot(0);
        var target=h.spawn(net.minecraft.world.entity.EntityType.IRON_GOLEM,start.south(5));
        double mana=CultivationFoundation.mana(p);
        h.assertTrue(CombatSkills.cast(p,"manual:scarlet_fire:0"),"slot cast");
        h.assertTrue(!CombatSkills.cast(p,"manual:scarlet_fire:0"),"cooldown");
        FireArts.advance(p);
        h.assertTrue(target.getHealth()==100&&CultivationFoundation.mana(p)==mana-8,"flight time");
        FireArts.advance(p);
        h.assertTrue(target.getHealth()<100&&target.isOnFire(),"ball impact");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void fire(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"FireTest"));
        Cultivation.initiate(p);
        SpiritRoots.choose(p,0);
        CultivationFoundation.learn(p,"scarlet_fire");
        CultivationFoundation.restoreMana(p,100);
        var m=ManualDefinition.find("scarlet_fire");
        h.assertTrue(FireArts.count(4)==1&&FireArts.count(5)==2&&FireArts.count(40)==9&&FireArts.count(60)==9,"charge levels");
        var start=new net.minecraft.core.BlockPos(1,2,1);
        p.setPos(h.absolutePos(start).getCenter());
        p.setYRot(0); p.setXRot(0);
        var target=h.spawn(net.minecraft.world.entity.EntityType.IRON_GOLEM,start.south(5));
        target.setNoAi(true);
        target.setNoGravity(true);
        var wall=start.south(2).above(2);
        h.setBlock(wall,net.minecraft.world.level.block.Blocks.STONE);
        var a=p.getEyePosition();
        var c=FireArts.trace(p,a,a.add(0,0,10));
        h.assertTrue(c.blocked()&&c.entity()==null,"wall stops fire");
        h.setBlock(wall,net.minecraft.world.level.block.Blocks.AIR);
        h.assertTrue(FireArts.trace(p,a,a.add(0,0,10)).entity()==target,"target collision");
        double mana=CultivationFoundation.mana(p);
        h.assertTrue(SpellManuals.castBook(p,1,m),"start charging");
        FireArts.release(p,true);
        h.assertTrue(CultivationFoundation.mana(p)==mana,"cancel");
        h.assertTrue(SpellManuals.castBook(p,1,m),"restart");
        h.runAfterDelay(5,()->{
            FireArts.release(p,false);
            float hp=target.getHealth();
            h.assertTrue(hp<100&&CultivationFoundation.mana(p)==mana-22,"first shot");
            target.clearFire();
            target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            h.runAfterDelay(4,()->{
                FireArts.advance(p);
                h.assertTrue(target.getHealth()==hp,"no early pulse");
            });
            h.runAfterDelay(5,()->{
                FireArts.advance(p);
                h.assertTrue(target.getHealth()<hp&&CultivationFoundation.mana(p)==mana-22,"second pulse");
                h.succeed();
            });
        });
    }

    @GameTest(template="empty")
    public static void tabs(GameTestHelper h){CreativeTabGameTests.tabOrderAndContents(h);}
    @GameTest(template="empty")
    public static void materials(GameTestHelper h){
        for(int n=1;n<=5;n++){
            var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"RootTest"+n));
            Cultivation.initiate(p);
            SpiritRoots.choose(p,0);
            var data=CultivationFoundation.data(p);
            String r="金木水火土".substring(0,n);
            SpiritRoots.set(data,"1"+r);
            data.putBoolean("HerbGate3",true);
            CultivationFoundation.save(p,data);
            Cultivation.save(p,new CultivationProgress(6,Cultivation.progressBase()*6));
            GateMenu gate=new GateMenu(1,p.getInventory(),6,r);
            int need=new int[]{0,10,5,3,2,1}[n];
            h.assertTrue(gate.count==need&&gate.herbs==n,"cost"+n);
            p.getInventory().setItem(9,new ItemStack(gate.expected(1),need+1));
            gate.quickMoveStack(p,n+1);
            h.assertTrue(gate.materials.getItem(1).getCount()==need && p.getInventory().getItem(9).getCount()==1,"shift limit");
            gate.removed(p);
            h.assertTrue(p.getInventory().countItem(gate.expected(1))==need+1,"refund");
            p.getInventory().clearContent();
            gate=new GateMenu(2,p.getInventory(),6,r);
            for(int i=1;i<=n;i++)gate.materials.setItem(i,new ItemStack(gate.expected(i),need));
            h.assertTrue(!gate.clickMenuButton(p,0)&&gate.materials.getItem(1).getCount()==need,"pill missing");
            gate.materials.setItem(0,new ItemStack(CultivationResources.PILL.get()));
            gate.materials.getItem(1).shrink(1);
            h.assertTrue(!gate.clickMenuButton(p,0)&&!gate.materials.getItem(0).isEmpty(),"short");
            gate.materials.setItem(1,new ItemStack(gate.expected(1),need));
            h.assertTrue(gate.clickMenuButton(p,0)&&!gate.clickMenuButton(p,0)&&gate.materials.isEmpty(),"consume once");
        }
        for(var m:ManualDefinition.ALL)h.assertTrue(m.coverage()==9 && !m.id().contains("fragment"),"complete");
        var elements=new java.util.HashSet<String>();
        for(var type:Beasts.TYPES.values())elements.add(MobAffinity.of(type.get()));
        h.assertTrue(elements.containsAll(java.util.List.of("金","木","水","火","土","")),"beast types");
        h.assertTrue(MobAffinity.of(Beasts.TYPES.get(BeastKind.WOLF).get()).isEmpty(),"neutral wolf");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void skills(GameTestHelper h){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"SkillCheck"));
        Cultivation.initiate(p);
        SpiritRoots.choose(p,0);
        var t=CultivationFoundation.data(p);
        SpiritRoots.set(t,"3火");
        CultivationFoundation.save(p,t);
        h.assertTrue(Math.abs(SpiritRoots.damage(p,"金")-.77)<.0001 && Math.abs(SpiritRoots.damage(p,"火")-1.21)<.0001,"fire");
        h.assertTrue(CultivationFoundation.learn(p,"dark_water"),"unrestricted water");
        var water=CombatSkills.byId("manual:dark_water:0");
        var other=CombatSkills.byId("manual:dark_water:1");
        TrainingBar.equip(p,2,other.id());
        h.assertTrue(CultivationFoundation.data(p).getString("Bar2").isEmpty(),"slot limit");
        for(int i=0;i<80;i++)QiTraining.gain(p,"水0",8,4);
        h.assertTrue(CultivationFoundation.learn(p,"basic_sword"),"switch");
        h.assertTrue(TrainingBar.allowed(p,water)&&!TrainingBar.allowed(p,other),"mastery");
        h.assertTrue(CultivationFoundation.data(p).getString("Bar0").equals(water.id()) && CultivationFoundation.data(p).getString("Bar1").isEmpty(),"retain");
        CultivationFoundation.restoreMana(p,100);
        h.assertTrue(!TrainingBar.cast(p,other),"unlearned cast");
        h.assertTrue(TrainingBar.cast(p,water),"cross book cast");
        h.assertTrue(CultivationFoundation.mana(p)==100,"free before first bolt");
        h.runAfterDelay(20,()->{
            WaterArts.advance(p);
            h.assertTrue(CultivationFoundation.mana(p)==92,"cost");
            WaterArts.clear(p);
            h.assertTrue(CultivationFoundation.learn(p,"piercing_sword"),"dash");
            h.assertTrue(CultivationFoundation.learn(p,"basic_sword"),"return");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            h.assertTrue(TrainingBar.cast(p,CombatSkills.byId("manual:basic_sword:0")),"stab");
            h.assertTrue(!TrainingBar.cast(p,CombatSkills.byId("manual:basic_sword:0")),"cooldown");
            for(String family:TrainingBar.BOOKS) h.assertTrue(CultivationFoundation.learn(p,family),"all books");
            h.assertTrue(CombatSkills.ALL.stream().filter(TrainingBar::basic).count()==13,"13 skills");
            for(int i=0;i<5;i++)h.assertTrue(TrainingBar.size(i)==new int[]{2,4,5,6,7}[i],"slots");
            h.assertTrue(ManualDefinition.find("wind")==null && ManualDefinition.find("ice_water")==null,"retired");
            h.succeed();
        });
    }
    @GameTest(template="empty")
    public static void formulaLearning(GameTestHelper h){
        var p=caster(h,"basic_sword");
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        for(int i=0;i<5;i++){
            var page=i==4?FoundationContent.FORMULA.get():Alchemy.item(FormulaPage.IDS.get(i)+"_formula");
            p.setItemInHand(hand,new ItemStack(page));
            page.use(p.level(),p,hand);
            h.assertTrue(FormulaPage.knows(p,i)&&p.getMainHandItem().isEmpty(),"learn "+i);
            p.setItemInHand(hand,new ItemStack(page));
            page.use(p.level(),p,hand);
            h.assertTrue(p.getMainHandItem().getCount()==1,"duplicate");
        }
        var copy=caster(h,"basic_sword");
        CultivationFoundation.clone(p,copy);
        h.assertTrue(FormulaPage.mask(copy)==31,"persistent formulas");
        for(var kind:BeastKind.values())h.assertTrue((Souls.forKind(kind)==net.minecraft.world.item.Items.AIR)==(kind.health<28),kind.id);
        h.assertTrue(Souls.ALL.size()==11,"eleven souls");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void meridians(GameTestHelper h){
        var p=caster(h,"basic_sword");
        h.assertTrue(MeridianMenu.earned(9,0)==15&&MeridianMenu.earned(9,1)==20&&MeridianMenu.earned(9,9)==40,"points");
        var menu=new MeridianMenu(1,p.getInventory(),null);
        h.assertTrue(menu.clickMenuButton(p,0)&&!menu.clickMenuButton(p,0)&&ArtDamage.bonus(p,false)==1,"spending");
        h.assertTrue(!menu.clickMenuButton(p,5),"sect only");
        var tag=InnerArts.data(p);tag.putUUID("SectId",UUID.randomUUID());CultivationFoundation.save(p,tag);
        h.assertTrue(!menu.clickMenuButton(p,5),"status cannot claim");
        var first=new MeridianMenu(2,p.getInventory(),true);
        first.removed(p);
        h.assertTrue(!first.clickMenuButton(p,5)&&!new MeridianMenu(3,p.getInventory(),null).clickMenuButton(p,6),"missed");
        var other=caster(h,"basic_sword");
        var t=InnerArts.data(other);t.putUUID("SectId",UUID.randomUUID());CultivationFoundation.save(other,t);
        var gift=new MeridianMenu(4,other.getInventory(),true);
        h.assertTrue(gift.clickMenuButton(other,5)&&!gift.clickMenuButton(other,6)&&other.getInventory().countItem(InnerArts.SWORD.get())==1,"only one");
        h.assertTrue(ArtDamage.factor(false,100,0,0,0)==1&&Math.abs(ArtDamage.factor(true,100,10,0,.69)-1.07)<.00001&&ArtDamage.factor(true,100,10,0,.71)==1,"critical");
        h.assertTrue(Math.abs(ArtDamage.factor(false,100,10,5,0)-1.155)<.00001,"elemental");
        var z=foe(h,2);
        for(var slot:net.minecraft.world.entity.EquipmentSlot.values())z.setItemSlot(slot,ItemStack.EMPTY);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20);
        float hp=z.getHealth();
        ArtDamage.spell(p,z,10,"火");
        h.assertTrue(Math.abs(hp-z.getHealth()-8)<.001,"half armor "+(hp-z.getHealth()));
        h.succeed();
    }
    @GameTest(template="empty")
    public static void stoneConservation(GameTestHelper h){
        var p=caster(h,"basic_sword");
        var pos=p.blockPosition().east();
        h.getLevel().setBlockAndUpdate(pos,Formations.PLATE.get().defaultBlockState());
        var plate=(FormationEntity)h.getLevel().getBlockEntity(pos);
        plate.assignOwner(p.getUUID());
        for(var stone:java.util.List.of(CultivationResources.STONE.get(),CultivationResources.STONE_2.get())){
            for(int amount:new int[]{1,7,63,64}){
                p.getInventory().clearContent();
                p.getInventory().setItem(9,new ItemStack(stone,amount));
                var menu=new FormationMenu(1,p.getInventory(),plate,new net.minecraft.world.inventory.SimpleContainerData(5));
                menu.quickMoveStack(p,2);
                h.assertTrue(plate.getItem(1).getCount()==amount&&p.getInventory().countItem(stone)==0,"deposit "+amount);
                menu.removed(p);
                var second=new FormationMenu(2,p.getInventory(),plate,new net.minecraft.world.inventory.SimpleContainerData(5));
                second.quickMoveStack(p,1);
                h.assertTrue(plate.getItem(1).isEmpty()&&p.getInventory().countItem(stone)==amount,"withdraw");
                p.getInventory().clearContent();
                second.setCarried(new ItemStack(stone,amount));
                second.clicked(1,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
                second.clicked(1,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
                h.assertTrue(second.getCarried().getCount()==amount&&plate.getItem(1).isEmpty(),"click");
            }
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void records(GameTestHelper h){
        for(var k:DungeonKind.values()){
            var level=h.getLevel();
            var boss=DungeonBosses.TYPES.get(k).get().create(level);
            var table=level.getServer().getLootData().getLootTable(boss.getLootTable());
            var params=new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,boss)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,boss.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE,level.damageSources().genericKill())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
            h.assertTrue(table.getRandomItems(params).stream().filter(s->s.is(Xiuxian.PIAOMIAO.get())).mapToInt(ItemStack::getCount).sum()==1,k.id);
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void foundationFurnace(GameTestHelper h){
        var p=caster(h,"basic_sword");
        Cultivation.save(p,new CultivationProgress(9,Cultivation.progressBase()*9));
        var pos=p.blockPosition().east();
        h.getLevel().setBlockAndUpdate(pos,Alchemy.FURNACE.get().defaultBlockState());
        var e=(AlchemyEntity)h.getLevel().getBlockEntity(pos);
        e.setItem(1,new ItemStack(FoundationContent.FRUIT.get(),2));
        e.setItem(3,new ItemStack(CultivationResources.STONE_2.get(),2));
        e.setItem(4,new ItemStack(net.minecraft.world.item.Items.COAL));
        e.setItem(6,new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.WOOD).get(),4));
        e.setItem(7,new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.STONE).get(),4));
        h.assertTrue(!e.start(p,4),"unlearned formula");
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,new ItemStack(FoundationContent.FORMULA.get()));
        FoundationContent.FORMULA.get().use(p.level(),p,hand);
        h.assertTrue(e.start(p,4)&&e.chance==.70&&e.totalTicks==300,"foundation brew");
        for(int i=0;i<299;i++)AlchemyEntity.tick(h.getLevel(),pos,e.getBlockState(),e);
        h.assertTrue(e.pending.is(FoundationContent.PILL.get())&&e.getItem(5).isEmpty(),"early output");
        AlchemyEntity.tick(h.getLevel(),pos,e.getBlockState(),e);
        h.assertTrue(e.pending.isEmpty()&&!e.getItem(5).isEmpty(),"output at tick 300");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void qiGates(GameTestHelper h) {
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"QiCheck"));
        CultivationFoundation.ensure(p);
        Cultivation.initiate(p);
        h.assertTrue(SpiritRoots.pending(p),"options");
        SpiritRoots.choose(p,1);
        var saved=SpiritRoots.roots(p);
        SpiritRoots.choose(p,0);
        h.assertTrue(saved.equals(SpiritRoots.roots(p)) && !SpiritRoots.pending(p),"locked");
        CultivationFoundation.learn(p,"basic_sword");
        var gradeData=CultivationFoundation.data(p);
        gradeData.putInt("Grade",0);
        CultivationFoundation.save(p,gradeData);
        for(int g=0;g<3;g++)h.assertTrue(SpiritRoots.upgrade(p,g),"upgrade");
        h.assertTrue(!SpiritRoots.upgrade(p,2)&&saved.equals(SpiritRoots.roots(p)),"grade cap");
        h.assertTrue(Cultivation.progressBase()==267,"base");
        h.assertTrue(QiTraining.factor(49)==1 && QiTraining.factor(50)==1.1 && QiTraining.factor(80)==1.2 && QiTraining.factor(100)==1.3,"tiers");
        for(int i=0;i<200;i++) QiTraining.gain(p,"test",1,1);
        h.assertTrue(QiTraining.multiplier(p,"test")==1.1,"quarter casts");
        int before=Cultivation.progress(p).points();
        QiTraining.quest(p);
        h.assertTrue(Cultivation.progress(p).level()==2 && Cultivation.progress(p).points()==before+300-267,"quest");
        for(int level:new int[]{3,6}) {
            Cultivation.addProgress(p,Integer.MAX_VALUE);
            h.assertTrue(QiTraining.gate(p)&&Cultivation.progress(p).level()==level,"gate"+level);
            GateMenu gate=new GateMenu(1,p.getInventory(),level,saved);
            h.assertTrue(!gate.ready(),"empty");
            gate.materials.setItem(0,new ItemStack(CultivationResources.PILL.get()));
            if(level==6){
                gate.materials.setItem(1,new ItemStack(Xiuxian.HERB_ITEMS.get(HerbKind.QI).get(),gate.count));
                h.assertTrue(!gate.ready(),"wrong herb");
                for(int i=1;i<=gate.herbs;i++)gate.materials.setItem(i,new ItemStack(gate.expected(i),gate.count));
            }
            h.assertTrue(gate.ready() && gate.clickMenuButton(p,0) && gate.materials.isEmpty() && Cultivation.progress(p).level()==level+1,"breakthrough");
        }
        Cultivation.addProgress(p,Integer.MAX_VALUE);
        h.assertTrue(!FoundationBreakthrough.attempt(p,0),"pill required");
        var last=new GateMenu(3,p.getInventory(),9,saved);
        last.materials.setItem(0,new ItemStack(FoundationContent.PILL.get()));
        h.assertTrue(!last.clickMenuButton(p,0),"missing souls");
        for(int i=1;i<=last.herbs;i++)last.materials.setItem(i,new ItemStack(last.expected(i),last.count));
        h.assertTrue(last.clickMenuButton(p,0)&&FoundationBreakthrough.founded(p)&&last.materials.isEmpty()&&!last.clickMenuButton(p,0),"foundation");
        h.succeed();
    }
}
