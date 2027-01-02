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
final class KatanaEpic {
    static volatile Object zankaiAnimation;
    static final String CONVERGENCE="biped/skill/astral_convergence";
    static final String NAME="zankai", ID=VoidMod.MOD_ID+":"+NAME;
    static final String INNATE="biped/skill/zankai";
    private static final String EF="yesman.epicfight.";
    private static final Logger LOG=LogUtils.getLogger();
    private KatanaEpic(){}
    static void install(IEventBus bus){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{
            var event=Class.forName(EF+"api.forgeevent.SkillBuildEvent").asSubclass(Event.class);
            bus.addListener(EventPriority.LOWEST,false,event,KatanaEpic::registerSkill);
            MinecraftForge.EVENT_BUS.addListener(KatanaEpic::checkBinding);
            MinecraftForge.EVENT_BUS.addListener(KatanaEpic::refreshBinding);
        }catch(ReflectiveOperationException|LinkageError ex){LOG.error("Katana skill registration unavailable",ex);}
    }
    static void registerAnimations(Object builder) throws ReflectiveOperationException{
        float[][] steps=new float[7][6];
        for(int i=0;i<6;i++){
            float t=.13f+.16f*i;
            steps[i]=new float[]{i==0?0:t,t+.01f,t+.05f,t+.14f,t+.15f,t+.16f};
        }
        steps[6]=new float[]{1.09f,1.22f,1.32f,1.46f,1.64f,Float.MAX_VALUE};
        for(int i=0;i<7;i++){
            attack(builder,"biped/combat/astral_"+i,true,new float[][]{{0,.06f,.13f,.24f,.34f,Float.MAX_VALUE}},new float[]{1f});
        }
        attack(builder,CONVERGENCE,false,new float[][]{
            {0,.09f,.18f,.28f,.33f,.34f},
            {.34f,.38f,.46f,.55f,.61f,.62f},
            {.62f,.72f,.88f,1.02f,1.17f,Float.MAX_VALUE}
        },new float[]{.8f,1f,2f});
        attack(builder,INNATE,false,steps,new float[]{.35f,.35f,.35f,.35f,.35f,.35f,1.55f});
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
                    addPhase.invoke(hit,key.getField("DAMAGE_MODIFIER").get(null),modifier.getMethod("multiplier",float.class).invoke(null,strength[i]));
                    Array.set(phases,i,hit);
                }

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
                if(INNATE.equals(path))zankaiAnimation=anim;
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
        Object events=Array.newInstance(event,windows.length);
        for(int i=0;i<windows.length;i++){
            final int phase=i;
            Object callback=java.lang.reflect.Proxy.newProxyInstance(e0.getClassLoader(),new Class<?>[]{e0},(proxy,method,args)->{
                if(method.getName().equals("fire")){
                    try{
                        if(original.invoke(args[0]) instanceof ServerPlayer p){
                            if(CONVERGENCE.equals(path)&&Finality.mode(p)>0)Finality.innate(p,phase);
                            else if(ChronoCombat.held(p))ChronoCombat.cut(p,phase,INNATE.equals(path));
                        }
                    }catch(ReflectiveOperationException|RuntimeException ex){LOG.error("Katana swing effect failed",ex);}
                    return null;
                }
                if(method.getName().equals("toString"))return "Katana swing";
                if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
                if(method.getName().equals("equals"))return proxy==args[0];
                return null;
            });
            Object selected=callback;
            Object timed=Class.forName(base+"$InTimeEvent").getMethod("create",float.class,eventInterface,side)
                .invoke(null,windows[i][2],selected,side.getField("SERVER").get(null));
            Array.set(events,i,timed);
        }
        anim.getClass().getMethod("addEvents",event.arrayType()).invoke(anim,events);
    }
    private static void registerSkill(Event event){
        buildSkill(event,NAME,INNATE);
        buildSkill(event,"astral_convergence",CONVERGENCE);
    }
    private static void buildSkill(Event event,String skillName,String path){
        try{
            var manager=Class.forName(EF+"api.animation.AnimationManager");
            var accessor=Class.forName(manager.getName()+"$AnimationAccessor");
            Object animation=Objects.requireNonNull(manager.getMethod("byKey",String.class).invoke(null,VoidMod.MOD_ID+":"+path),path);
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
                .invoke(worker,skillName,factory,builder);
            LOG.info("Registered {} as a native weapon innate",skillName);
        }catch(Exception|LinkageError ex){LOG.error("Could not register {}",skillName,ex);}
    }
    // Cache the API lookup and inspect only held Katana, once per second.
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
        final Object katana=type("world.capabilities.item.CapabilityItem$WeaponCategories").getField("UCHIGATANA").get(null);
        final Method bound=capability.getMethod("getInnateSkill",patchType,ItemStack.class);
        final Method equip=capability.getMethod("changeWeaponInnateSkill",patchType,ItemStack.class);
        final Method getSlot=patchType.getMethod("getSkill",type("skill.SkillSlot"));
        final Object innate=type("skill.SkillSlots").getField("WEAPON_INNATE").get(null);
        final Method getSkill=container.getMethod("getSkill");
        final Method disabled=container.getMethod("isDisabled");
        final Method stack=container.getMethod("getStack");
        final Method syncStack=type("skill.Skill").getMethod("setStackSynchronize",container,int.class);
        final Method resource=container.getMethod("getResource");
        final Method full=container.getMethod("isFull");
        final Method consumption=type("skill.Skill").getMethod("setConsumptionSynchronize",container,float.class);
        Binding() throws ReflectiveOperationException {}
        boolean correct(Object cap,Object player,ItemStack stack,Object expected) throws ReflectiveOperationException {
            return expected!=null && cap!=null && category.invoke(cap)==katana && bound.invoke(cap,player,stack)==expected;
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
            ItemStack stack=new ItemStack(VoidMod.JIKU.get());
            Object expected=b.registered.invoke(null,ID);
            Object cap=b.capabilityOf.invoke(null,stack);
            if(!b.correct(cap,null,stack,expected)){
                LOG.error("{} binding failed: registered={}, category={}. Inspect Katana weapon type datapack errors.",ID,expected,b.category.invoke(cap));
                bindingErrorLogged=true;
            }else LOG.info("{} correctly bound to katana (UCHIGATANA)",ID);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            LOG.error("Could not verify {}",ID,ex);
            bindingErrorLogged=true;
        }
    }
    static int twinGauge(ServerPlayer p){
        try{
            Binding b=binding();
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(patch==null)return -1;
            Object slot=b.getSlot.invoke(patch,b.innate);
            if(slot==null||b.getSkill.invoke(slot)!=b.registered.invoke(null,VoidMod.MOD_ID+":astral_convergence")
                    ||(boolean)b.disabled.invoke(slot))return -1;
            return (int)b.stack.invoke(slot)>0?8:Math.min(8,(int)(float)b.resource.invoke(slot));
        }catch(ReflectiveOperationException|RuntimeException ex){return -1;}
    }
    static void chargeFinality(ServerPlayer p){
        if(!ModList.get().isLoaded("epicfight"))return;
        try{
            Binding b=binding();
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(patch==null)return;
            Object slot=b.getSlot.invoke(patch,b.innate);
            Object skill=b.registered.invoke(null,VoidMod.MOD_ID+":astral_convergence");
            if(skill!=null&&slot!=null&&b.getSkill.invoke(slot)==skill&&!(boolean)b.full.invoke(slot))
                b.consumption.invoke(skill,slot,(float)b.resource.invoke(slot)+1f);
        }catch(ReflectiveOperationException ex){
            if(!bindingErrorLogged)LOG.error("Convergence gauge unavailable",ex);
            bindingErrorLogged=true;
        }
    }
    private static void refreshBinding(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
            || p.tickCount%5!=0)return;
        if(Finality.mode(p)>0){
            try{
                Binding b=binding();
                Object patch=b.patch.invoke(null,p,b.serverPatch);
                Object skill=b.registered.invoke(null,VoidMod.MOD_ID+":astral_convergence");
                if(patch==null||skill==null)return;
                Object slot=b.getSlot.invoke(patch,b.innate);
                if(slot==null||b.getSkill.invoke(slot)!=skill||(boolean)b.disabled.invoke(slot)){
                    var held=p.getMainHandItem();
                    Object cap=b.capabilityOf.invoke(null,held);
                    if(cap!=null&&b.bound.invoke(cap,patch,held)==skill)b.equip.invoke(cap,patch,held);
                }
            }catch(ReflectiveOperationException ex){
                if(!bindingErrorLogged)LOG.error("Convergence binding failed",ex);
                bindingErrorLogged=true;
            }
            return;
        }
        if(!ChronoCombat.held(p))return;
        try{
            Binding b=binding();
            Object expected=b.registered.invoke(null,ID);
            Object patch=b.patch.invoke(null,p,b.serverPatch);
            if(expected==null||patch==null)return;
            ItemStack held=p.getMainHandItem();
            Object cap=b.capabilityOf.invoke(null,held);
            if(!b.correct(cap,patch,held,expected)){
                // An existing stack can retain the old capability after a datapack reload.
                // Preserve durability, enchantments and NBT, and only replace with a verified katana.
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
                slot=b.getSlot.invoke(patch,b.innate);
            }
            if(slot!=null && b.getSkill.invoke(slot)==expected){
                int available=Temporal.charges(p)==5?1:0;
                if((float)b.resource.invoke(slot)>0 && available==0)b.consumption.invoke(expected,slot,0f);
                if((int)b.stack.invoke(slot)!=available)b.syncStack.invoke(expected,slot,available);
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            if(!bindingErrorLogged){
                LOG.error("Could not synchronize {}",ID,ex);
                bindingErrorLogged=true;
            }
        }
    }
}
