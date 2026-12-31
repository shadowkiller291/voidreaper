package fr.voidscythe;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.ModList;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.TickEvent;
import java.util.Objects;
import java.util.function.Function;
import org.slf4j.Logger;

/** Independent custom native innate, animation phases and blade collision. */
final class BerserkerEpic {
    static final String NAME="tranchant_impitoyable", ID=VoidMod.MOD_ID+":"+NAME;
    static final String INNATE="biped/skill/berserker_innate";
    private static final String EF="yesman.epicfight.";
    private static final Logger LOG=LogUtils.getLogger();
    private BerserkerEpic(){}
    static void install(IEventBus bus){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{
            var event=Class.forName(EF+"api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST,false,event,BerserkerEpic::registerSkill);
            MinecraftForge.EVENT_BUS.addListener(BerserkerEpic::checkBinding);
            MinecraftForge.EVENT_BUS.addListener(BerserkerEpic::refreshBinding);
        }catch(ReflectiveOperationException|LinkageError ex){LOG.error("Berserker skill registration unavailable",ex);}
    }
    static void registerAnimations(Object builder) throws ReflectiveOperationException{
        pose(builder,"biped/living/berserker_hold",false);
        pose(builder,"biped/living/berserker_walk",true);
        pose(builder,"biped/living/berserker_run",true);
        pose(builder,"biped/skill/berserker_guard",false);
        String[] moves={"auto_1","auto_2","auto_3","auto_4","dash","air"};
        float[][] timing={{0,.14f,.22f,.42f,.67f,Float.MAX_VALUE},{0,.10f,.19f,.38f,.59f,Float.MAX_VALUE},
            {0,.16f,.25f,.48f,.76f,Float.MAX_VALUE},{0,.32f,.45f,.59f,.92f,Float.MAX_VALUE},
            {0,.13f,.24f,.40f,.66f,Float.MAX_VALUE},{0,.27f,.43f,.56f,.80f,Float.MAX_VALUE}};
        float[] damage={1.0f,.90f,1.12f,1.30f,1.12f,1.20f};
        for(int i=0;i<moves.length;i++)attack(builder,"biped/combat/berserker_"+moves[i],true,new float[][]{timing[i]},new float[]{damage[i]});
        attack(builder,INNATE,false,new float[][]{
            {0,.13f,.24f,.39f,.44f,.48f},
            {.48f,.58f,.70f,.86f,.91f,.96f},
            {.96f,1.11f,1.24f,1.41f,1.78f,Float.MAX_VALUE}},BerserkerRules.INNATE);
        for(int i=0;i<3;i++)action(builder,"biped/skill/berserker_cast_"+i,i!=0);
        action(builder,"biped/skill/berserker_guard_hold",false);
        action(builder,"biped/skill/berserker_counter",true);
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
                    addPhase.invoke(hit,key.getField("MAX_STRIKES_MODIFIER").get(null),modifier.getMethod("setter",float.class).invoke(null,6f));
                    addPhase.invoke(hit,key.getField("DAMAGE_MODIFIER").get(null),modifier.getMethod("multiplier",float.class).invoke(null,path.equals(INNATE)&&i==2?0f:strength[i]));
                    Array.set(phases,i,hit);
                }
                ScytheBlade.attach(phases,tool,BerserkerBlade.BOXES);
                Object anim=ctor.newInstance(.09f,a,rig,phases);
                type.getMethod("setResourceLocation",String.class,String.class).invoke(anim,VoidMod.MOD_ID,path);
                var property=Class.forName(EF+"api.animation.property.AnimationProperty");
                var attackProp=Class.forName(property.getName()+"$AttackAnimationProperty");
                var add=type.getMethod("addPropertyUnsafe",property,Object.class);
                if(basic)add.invoke(anim,attackProp.getField("BASIS_ATTACK_SPEED").get(null),1.35f);
                if(!basic){
                    add.invoke(anim,attackProp.getField("ATTACK_SPEED_FACTOR").get(null),0f);
                }
                bindSwing(anim,path,windows,!basic||path.endsWith("auto_4"));
                return anim;
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(path,ex);}
        };
        builder.getClass().getMethod("nextAccessor",String.class,Function.class).invoke(builder,path,factory);
    }
    private static void bindSwing(Object anim,String path,float[][] windows,boolean heavy) throws ReflectiveOperationException{
        String base=EF+"api.animation.property.AnimationEvent";
        Class<?> event=Class.forName(base), e0=Class.forName(base+"$E0");
        Class<?> eventInterface=Class.forName(base+"$Event"), side=Class.forName(base+"$Side");
        var original=Class.forName(EF+"world.capabilities.entitypatch.LivingEntityPatch").getMethod("getOriginal");
        Object callback=java.lang.reflect.Proxy.newProxyInstance(e0.getClassLoader(),new Class<?>[]{e0},(proxy,method,args)->{
            if(method.getName().equals("fire")){
                try{
                    if(original.invoke(args[0]) instanceof ServerPlayer p&&BerserkerSkills.held(p))
                        BerserkerFx.arc(p,heavy,path.endsWith("auto_4")||path.endsWith("air"));
                }catch(ReflectiveOperationException|RuntimeException ex){LOG.error("Berserker swing effect failed",ex);}
                return null;
            }
            if(method.getName().equals("toString"))return "Berserker swing";
            if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
            if(method.getName().equals("equals"))return proxy==args[0];
            return null;
        });
        Object events=Array.newInstance(event,windows.length);
        for(int i=0;i<windows.length;i++){
            Object selected=callback;
            if(path.equals(INNATE)&&i==2) selected=java.lang.reflect.Proxy.newProxyInstance(e0.getClassLoader(),new Class<?>[]{e0},(proxy,method,args)->{
                if(method.getName().equals("fire")){if(original.invoke(args[0]) instanceof ServerPlayer p&&BerserkerSkills.held(p)&&p.isAlive())smash(p);return null;}
                return method.invoke(callback,args);
            });
            Object timed=Class.forName(base+"$InTimeEvent").getMethod("create",float.class,eventInterface,side)
                .invoke(null,windows[i][2],selected,side.getField("SERVER").get(null));
            Array.set(events,i,timed);
        }
        anim.getClass().getMethod("addEvents",event.arrayType()).invoke(anim,events);
    }
    private static void smash(ServerPlayer p){
        var look=p.getLookAngle();
        var forward=new net.minecraft.world.phys.Vec3(look.x,0,look.z).normalize();
        var center=p.position().add(forward.scale(2.0));
        var lv=p.serverLevel();
        float damage=(float)p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)*2f;
        for(var target:CombatTargets.around(p,center,8,true)){
            if(Math.abs(target.getY()-center.y)>2.5)continue;
            if(target.hurt(p.damageSources().playerAttack(p),damage))
                target.knockback(1.1,center.x-target.getX(),center.z-target.getZ());
        }
        lv.playSound(null,p.blockPosition(),net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,net.minecraft.sounds.SoundSource.PLAYERS,1f,.65f);
        BerserkerFx.impact(lv,center,true);
        for(int ring=1;ring<=4;ring++){
            final int step=ring;
            Scheduler.later(ring*2,()->{
                if(p.serverLevel()!=lv)return;
                for(int i=0;i<24;i++){
                    double a=i*Math.PI/12,r=step*2.0;
                    BerserkerFx.sparks(lv,center.add(Math.cos(a)*r,.15,Math.sin(a)*r),1,.03);
                }
            });
        }
    }
    private static void action(Object builder,String path,boolean stop) throws ReflectiveOperationException{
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
                add.invoke(anim,action.getField("STOP_MOVEMENT").get(null),stop);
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
            LOG.info("Registered {} as a native axe innate",ID);
        }catch(Exception|LinkageError ex){LOG.error("Could not register {}",ID,ex);}
    }
    // Cache the API lookup and inspect only held Berserker, once per second.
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
        final Object axe=type("world.capabilities.item.CapabilityItem$WeaponCategories").getField("AXE").get(null);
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
            return expected!=null && cap!=null && category.invoke(cap)==axe && bound.invoke(cap,player,stack)==expected;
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
            ItemStack stack=new ItemStack(VoidMod.BERSERKER.get());
            Object expected=b.registered.invoke(null,ID);
            Object cap=b.capabilityOf.invoke(null,stack);
            if(!b.correct(cap,null,stack,expected)){
                LOG.error("{} binding failed: registered={}, category={}. Inspect Berserker weapon type datapack errors.",ID,expected,b.category.invoke(cap));
                bindingErrorLogged=true;
            }else LOG.info("{} correctly bound to berserker (AXE)",ID);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            LOG.error("Could not verify {}",ID,ex);
            bindingErrorLogged=true;
        }
    }
    private static void refreshBinding(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
            || p.tickCount%20!=0 || !BerserkerSkills.held(p))return;
        try{
            Binding b=binding();
            Object expected=b.registered.invoke(null,ID);
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(expected==null||patch==null)return;
            ItemStack held=p.getMainHandItem();
            Object cap=b.capabilityOf.invoke(null,held);
            if(!b.correct(cap,patch,held,expected)){
                // An existing stack can retain the old capability after a datapack reload.
                // Preserve durability, enchantments and NBT, and only replace with a verified axe.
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
                LOG.info("Berserker innate slot resynchronized via its native axe capability");
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            if(!bindingErrorLogged){
                LOG.error("Could not synchronize {}",ID,ex);
                bindingErrorLogged=true;
            }
        }
    }
}
