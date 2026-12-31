package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.function.Function;
import org.slf4j.Logger;

/** Independent spear innate and techniques for Epic Fight 20.15. Regular attacks reference installed WoM. */
final class GungnirEpic {
    static final String NAME="serment_des_runes";
    static final String ID=VoidMod.MOD_ID+":"+NAME;
    static final String INNATE="biped/skill/gungnir_serment";
    static final String COUNTER="biped/skill/gungnir_counter";
    static final String NAPOLEON_FINISH="biped/combat/gungnir_napoleon_finish";
    private static final String EF="yesman.epicfight.";
    private static final Logger LOG=LogUtils.getLogger();
    private GungnirEpic(){}

    static void install(IEventBus bus){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{
            var event=Class.forName(EF+"api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST,false,event,GungnirEpic::registerSkill);
            MinecraftForge.EVENT_BUS.addListener(GungnirEpic::checkBinding);
            MinecraftForge.EVENT_BUS.addListener(GungnirEpic::refreshBinding);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,GungnirEpic::creditKill);
        }catch(ReflectiveOperationException|LinkageError ex){LOG.error("Gungnir skill registration unavailable",ex);}
    }
    // Epic Fight permits exactly one AnimationBuilder per namespace. Called from the existing builder,
    // but no scythe animations or damage definitions are touched.
    static void registerAnimations(Object builder) throws ReflectiveOperationException{
        pose(builder,"biped/living/gungnir_hold",false);
        pose(builder,"biped/living/gungnir_walk",true);
        pose(builder,"biped/living/gungnir_run",true);
        pose(builder,"biped/skill/gungnir_guard",false);
        // Original reactive thrust. No innate fracture callback or damage-based charge.
        attack(builder,COUNTER,false,new float[][]{{0,.17f,.25f,.40f,.69f,Float.MAX_VALUE}},new float[]{1f});
        // Original finisher, retaining the registered combo slot and damage multiplier.
        attack(builder,NAPOLEON_FINISH,true,new float[][]{{0,.34f,.43f,.60f,.96f,Float.MAX_VALUE}},new float[]{1.85f});
        attack(builder,"biped/combat/gungnir_dash",true,new float[][]{{0,.10f,.16f,.34f,.48f,Float.MAX_VALUE}},new float[]{1f});
        attack(builder,"biped/combat/gungnir_air",true,new float[][]{{0,.14f,.20f,.39f,.49f,Float.MAX_VALUE}},new float[]{1f});
        // Native animation supplies the exact contact time. The server cone resolves damage once.
        attack(builder,INNATE,false,new float[][]{
            {0,.28f,.36f,.41f,.76f,Float.MAX_VALUE}
        },new float[]{0f});
        for(int i=0;i<8;i++)action(builder,i);
    }
    private static void pose(Object builder,String path,boolean moving) throws ReflectiveOperationException{
        var type=Class.forName(EF+"api.animation.types."+(moving?"MovementAnimation":"StaticAnimation"));
        var ctor=type.getConstructor(float.class,boolean.class,
            Class.forName(EF+"api.animation.AnimationManager$AnimationAccessor"),
            Class.forName(EF+"api.asset.AssetAccessor"));
        Object rig=Class.forName(EF+"gameasset.Armatures").getField("BIPED").get(null);
        Function<Object,Object> factory=a->{
            try{return ctor.newInstance(.14f,true,a,rig);}
            catch(ReflectiveOperationException ex){throw new IllegalStateException(path,ex);}
        };
        builder.getClass().getMethod("nextAccessor",String.class,Function.class).invoke(builder,path,factory);
    }
    private static void attack(Object builder,String path,boolean basic,float[][] windows,float[] strength) throws ReflectiveOperationException{
        Class<?> accessor=Class.forName(EF+"api.animation.AnimationManager$AnimationAccessor");
        Class<?> asset=Class.forName(EF+"api.asset.AssetAccessor");
        Class<?> phase=Class.forName(EF+"api.animation.types.AttackAnimation$Phase");
        Class<?> type=Class.forName(EF+"api.animation.types."+(basic?"BasicAttackAnimation":"AttackAnimation"));
        var ctor=type.getConstructor(float.class,accessor,asset,phase.arrayType());
        boolean counter=path.equals(COUNTER);
        boolean damaging=basic||counter;
        var make=phase.getConstructor(float.class,float.class,float.class,float.class,float.class,float.class,
            Class.forName(EF+"api.animation.Joint"),Class.forName(EF+"api.collider.Collider"));
        Object rig=Class.forName(EF+"gameasset.Armatures").getField("BIPED").get(null);
        Function<Object,Object> factory=a->{
            try{
                Object skeleton=asset.getMethod("get").invoke(rig);
                Object tool=skeleton.getClass().getField("toolR").get(skeleton);
                Object phases=Array.newInstance(phase,windows.length);
                Class<?> key=Class.forName(EF+"api.animation.property.AnimationProperty$AttackPhaseProperty");
                Class<?> modifier=Class.forName(EF+"api.utils.math.ValueModifier");
                var addPhase=phase.getMethod("addProperty",key,Object.class);
                for(int i=0;i<windows.length;i++){
                    float[] w=windows[i];
                    Object hit=make.newInstance(w[0],w[1],w[2],w[3],w[4],w[5],tool,null);
                    addPhase.invoke(hit,key.getField("MAX_STRIKES_MODIFIER").get(null),modifier.getMethod("setter",float.class).invoke(null,damaging?1024f:0f));
                    addPhase.invoke(hit,key.getField("DAMAGE_MODIFIER").get(null),modifier.getMethod("multiplier",float.class).invoke(null,strength[i]));
                    Array.set(phases,i,hit);
                }
                if(damaging)SpearBlade.attach(phases,tool);
                Object anim=ctor.newInstance(.09f,a,rig,phases);
                boolean napoleonFinish=path.equals(NAPOLEON_FINISH);
                type.getMethod("setResourceLocation",String.class,String.class).invoke(anim,VoidMod.MOD_ID,path);
                var property=Class.forName(EF+"api.animation.property.AnimationProperty");
                var attackProp=Class.forName(property.getName()+"$AttackAnimationProperty");
                var add=type.getMethod("addPropertyUnsafe",property,Object.class);
                if(basic)add.invoke(anim,attackProp.getField("BASIS_ATTACK_SPEED").get(null),napoleonFinish?1.0f:2.0f);
                if(!basic){
                    add.invoke(anim,attackProp.getField("ATTACK_SPEED_FACTOR").get(null),0f);
                    if(!counter)bindFractureContact(anim);
                }
                return anim;
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(path,ex);}
        };
        builder.getClass().getMethod("nextAccessor",String.class,Function.class).invoke(builder,path,factory);
    }
    // Server-only timed Epic Fight event. No polling, no client damage packets.
    private static void bindFractureContact(Object animation) throws ReflectiveOperationException{
        String base=EF+"api.animation.property.AnimationEvent";
        Class<?> event=Class.forName(base), e0=Class.forName(base+"$E0");
        Class<?> eventInterface=Class.forName(base+"$Event"), side=Class.forName(base+"$Side");
        var original=Class.forName(EF+"world.capabilities.entitypatch.LivingEntityPatch").getMethod("getOriginal");
        Object callback=java.lang.reflect.Proxy.newProxyInstance(e0.getClassLoader(),new Class<?>[]{e0},(proxy,method,args)->{
            if(method.getName().equals("fire")){
                try{
                    Object owner=original.invoke(args[0]);
                    if(owner instanceof ServerPlayer player)GungnirSkills.resolveInnate(player);
                }catch(ReflectiveOperationException|RuntimeException ex){LOG.error("Gungnir fracture contact failed",ex);}
                return null;
            }
            if(method.getName().equals("toString"))return "Gungnir fracture contact";
            if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
            if(method.getName().equals("equals"))return proxy==args[0];
            return null;
        });
        Object timed=Class.forName(base+"$InTimeEvent").getMethod("create",float.class,eventInterface,side)
            .invoke(null,.36f,callback,side.getField("SERVER").get(null));
        Object events=Array.newInstance(event,1);Array.set(events,0,timed);
        animation.getClass().getMethod("addEvents",event.arrayType()).invoke(animation,events);
    }
    private static void action(Object builder,int i) throws ReflectiveOperationException{
        String path="biped/skill/gungnir_cast_"+i;
        var type=Class.forName(EF+"api.animation.types.ActionAnimation");
        var ctor=type.getConstructor(float.class,Class.forName(EF+"api.animation.AnimationManager$AnimationAccessor"),Class.forName(EF+"api.asset.AssetAccessor"));
        Object rig=Class.forName(EF+"gameasset.Armatures").getField("BIPED").get(null);
        Function<Object,Object> f=a->{
            try{
                Object anim=ctor.newInstance(.07f,a,rig);
                type.getMethod("setResourceLocation",String.class,String.class).invoke(anim,VoidMod.MOD_ID,path);
                var prop=Class.forName(EF+"api.animation.property.AnimationProperty");
                var action=Class.forName(prop.getName()+"$ActionAnimationProperty");
                var add=type.getMethod("addPropertyUnsafe",prop,Object.class);
                add.invoke(anim,action.getField("STOP_MOVEMENT").get(null),i!=0&&i!=2);
                add.invoke(anim,action.getField("REMOVE_DELTA_MOVEMENT").get(null),false);
                return anim;
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(path,ex);}
        };
        builder.getClass().getMethod("nextAccessor",String.class,Function.class).invoke(builder,path,f);
    }
    private static void registerSkill(Event event){
        try{
            var manager=Class.forName(EF+"api.animation.AnimationManager");
            var accessor=Class.forName(manager.getName()+"$AnimationAccessor");
            Object animation=Objects.requireNonNull(manager.getMethod("byKey",String.class).invoke(null,VoidMod.MOD_ID+":"+INNATE),INNATE);
            var type=Class.forName(EF+"skill.weaponinnate.SimpleWeaponInnateSkill");
            Object builder=type.getMethod("createSimpleWeaponInnateBuilder").invoke(null);
            var bt=builder.getClass();
            bt.getMethod("setAnimations",accessor).invoke(builder,animation);
            var constructor=type.getConstructor(bt);
            Function<Object,Object> factory=b->{
                try{return type.getMethod("newProperty").invoke(constructor.newInstance(b));}
                catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
            };
            var worker=event.getClass().getMethod("createRegistryWorker",String.class).invoke(event,VoidMod.MOD_ID);
            worker.getClass().getMethod("build",String.class,Function.class,Class.forName(EF+"skill.SkillBuilder"))
                .invoke(worker,NAME,factory,builder);
            LOG.info("Registered {} with one aggregate 100-strike contact",ID);
        }catch(Exception|LinkageError ex){LOG.error("Could not register {}",ID,ex);}
    }
    // Cache the API lookup and inspect only held Gungnir, once per second.
    // The datapack remains the source of truth: never apply an artificial skill to a sword.
    private static Binding binding;
    private static boolean bindingErrorLogged;
    private static final class Binding {
        private static Class<?> type(String path) throws ClassNotFoundException {
            return Class.forName(EF+path);
        }
        final Class<?> capability=type("world.capabilities.item.CapabilityItem");
        final Class<?> patchType=type("world.capabilities.entitypatch.player.PlayerPatch");
        final Class<?> serverPatch=type("world.capabilities.entitypatch.player.ServerPlayerPatch");
        final Class<?> container=type("skill.SkillContainer");
        final Class<?> caps=type("world.capabilities.EpicFightCapabilities");
        final Method registered=type("api.data.reloader.SkillManager").getMethod("getSkill",String.class);
        final Method capabilityOf=caps.getMethod("getItemStackCapability",ItemStack.class);
        final Method patch=caps.getMethod("getEntityPatch",Entity.class,Class.class);
        final Method category=capability.getMethod("getWeaponCategory");
        final Object spear=type("world.capabilities.item.CapabilityItem$WeaponCategories").getField("SPEAR").get(null);
        final Method bound=capability.getMethod("getInnateSkill",patchType,ItemStack.class);
        final Method equip=capability.getMethod("changeWeaponInnateSkill",patchType,ItemStack.class);
        final Method getSlot=patchType.getMethod("getSkill",type("skill.SkillSlot"));
        final Object innate=type("skill.SkillSlots").getField("WEAPON_INNATE").get(null);
        final Method getSkill=container.getMethod("getSkill");
        final Method disabled=container.getMethod("isDisabled");
        final Method resource=container.getMethod("getResource");
        final Method full=container.getMethod("isFull");
        final Method consumption=type("skill.Skill").getMethod("setConsumptionSynchronize",container,float.class);
        Binding() throws ReflectiveOperationException {}
        boolean correct(Object cap,Object player,ItemStack stack,Object expected) throws ReflectiveOperationException {
            return expected!=null && cap!=null && category.invoke(cap)==spear && bound.invoke(cap,player,stack)==expected;
        }
    }
    private static Binding binding() throws ReflectiveOperationException {
        if(binding==null)binding=new Binding();
        return binding;
    }
    private static void checkBinding(ServerStartedEvent event){
        bindingErrorLogged=false;
        try{
            Binding b=binding();
            ItemStack stack=new ItemStack(VoidMod.GUNGNIR.get());
            Object expected=b.registered.invoke(null,ID);
            Object cap=b.capabilityOf.invoke(null,stack);
            if(!b.correct(cap,null,stack,expected)){
                LOG.error("{} binding failed: registered={}, category={}. Inspect Gungnir weapon type datapack errors.",ID,expected,b.category.invoke(cap));
                bindingErrorLogged=true;
            }else LOG.info("{} correctly bound to gungnir (SPEAR)",ID);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            LOG.error("Could not verify {}",ID,ex);
            bindingErrorLogged=true;
        }
    }
    private static void refreshBinding(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
            || p.tickCount%20!=0 || !GungnirSkills.held(p))return;
        try{
            Binding b=binding();
            Object expected=b.registered.invoke(null,ID);
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(expected==null||patch==null)return;
            ItemStack held=p.getMainHandItem();
            Object cap=b.capabilityOf.invoke(null,held);
            if(!b.correct(cap,patch,held,expected)){
                // An existing stack can retain the old capability after a datapack reload.
                // Preserve durability, enchantments and NBT, and only replace with a verified lance.
                if(p.isUsingItem())return;
                ItemStack refreshed=held.copy();
                Object freshCap=b.capabilityOf.invoke(null,refreshed);
                if(!b.correct(freshCap,patch,refreshed,expected)||!ItemStack.matches(held,refreshed)
                    ||p.getMainHandItem()!=held)return;
                p.setItemInHand(InteractionHand.MAIN_HAND,refreshed);
                held=refreshed;
                cap=freshCap;
            }
            Object slot=b.getSlot.invoke(patch,b.innate);
            if(slot!=null && (b.getSkill.invoke(slot)!=expected || (boolean)b.disabled.invoke(slot))){
                b.equip.invoke(cap,patch,held);
                LOG.info("Gungnir innate slot resynchronized via its native spear capability");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            if(!bindingErrorLogged){
                LOG.error("Could not synchronize {}",ID,ex);
                bindingErrorLogged=true;
            }
        }
    }
    private static boolean chargeErrorLogged;
    /** A successful, uncancelled mob death is the sole source of new Serment charge.
     * Direct player damage includes the lance's native swings and custom techniques.
     * No PvP, offhand kills, unrelated projectiles, or damage amounts are credited. */
    private static void creditKill(LivingDeathEvent event){
        if(!(event.getEntity() instanceof Mob)
            || !(event.getSource().getEntity() instanceof ServerPlayer p)
            || event.getSource().getDirectEntity()!=p || !GungnirSkills.held(p))return;
        try{
            Binding b=binding();
            Object expected=b.registered.invoke(null,ID);
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(expected==null||patch==null)return;
            ItemStack held=p.getMainHandItem();
            Object cap=b.capabilityOf.invoke(null,held);
            if(!b.correct(cap,patch,held,expected))return;
            Object slot=b.getSlot.invoke(patch,b.innate);
            if(slot!=null && (b.getSkill.invoke(slot)!=expected || (boolean)b.disabled.invoke(slot))){
                b.equip.invoke(cap,patch,held);
                slot=b.getSlot.invoke(patch,b.innate);
            }
            if(slot==null||b.getSkill.invoke(slot)!=expected||(boolean)b.disabled.invoke(slot)||(boolean)b.full.invoke(slot))return;
            float next=GungnirRules.killCharge((float)b.resource.invoke(slot));
            b.consumption.invoke(expected,slot,next);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            if(!chargeErrorLogged){LOG.error("Could not credit a Gungnir elimination",ex);chargeErrorLogged=true;}
        }
    }
    static boolean innateHit(Object source){
        if(!ModList.get().isLoaded("epicfight"))return false;
        try{
            Class<?> type=Class.forName(EF+"world.damagesource.EpicFightDamageSource");
            if(!type.isInstance(source))return false;
            Object a=type.getMethod("getAnimation").invoke(source);
            Object expected=Class.forName(EF+"api.animation.AnimationManager").getMethod("byKey",String.class).invoke(null,VoidMod.MOD_ID+":"+INNATE);
            return a!=null&&a.equals(expected);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){return false;}
    }
    static boolean play(ServerPlayer player,int i){return EchoDuVide.playTechnique(player,"gungnir_cast_"+i);}
}
