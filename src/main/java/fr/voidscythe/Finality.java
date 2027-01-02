package fr.voidscythe;

import java.util.*;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID)
public final class Finality {
    static boolean twin(net.minecraft.world.item.ItemStack stack){
        return stack.is(VoidMod.BLADE.get())||stack.is(VoidMod.GUN.get());
    }
    static int mode(Player p){
        return p.getMainHandItem().is(VoidMod.BLADE.get()) && p.getOffhandItem().is(VoidMod.GUN.get())?3:0;
    }
    @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent e){
        if(!twin(e.getItemStack()))return;
        String weapon=e.getItemStack().is(VoidMod.BLADE.get())?"edge":"pulse";
        e.getToolTip().add(1,Component.translatable("finality."+weapon+".meaning").withStyle(net.minecraft.ChatFormatting.AQUA));
        e.getToolTip().add(2,Component.translatable("finality.set").withStyle(net.minecraft.ChatFormatting.GOLD));
        e.getToolTip().add(Component.translatable("finality.twins").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE,net.minecraft.ChatFormatting.ITALIC));
        e.getToolTip().add(Component.translatable("finality.pair").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
    private static final Map<ServerPlayer,State> states=new WeakHashMap<>();
    private static class State {
        int step,descent,wave,energy,stance,mode;
        long until,perfect,rearm,nextPose;
        long lock,last,fracture,evade,dodge,air,landing,burst;
    }
    private static long now(ServerPlayer p){return p.level().getGameTime();}
    static void guard(ServerPlayer p,boolean down){
        State s=states.get(p);
        long t=now(p);
        if(!down){
            if(s!=null && s.until>t){
                s.until=0;
                if(mode(p)==3 && t>=s.lock)motion(p,s,35,4);
            }
            return;
        }
        if(mode(p)!=3||p.isSpectator()||p.isPassenger()||!p.isAlive())return;
        if(s==null){s=new State();states.put(p,s);}
        if(t<s.lock)return;
        s.mode=3;
        if(t>=s.until){
            s.perfect=t>=s.rearm?t+5:0;
            s.rearm=t+20;
            s.nextPose=t;
        }
        s.until=t+10;
        if(t>=s.nextPose){
            cue(p,32,12);
            s.nextPose=t+12;
        }
    }
    private static boolean facing(ServerPlayer p,net.minecraft.world.damagesource.DamageSource d){
        State s=states.get(p);
        if(s==null||s.until<=now(p)||mode(p)!=3||p.isSpectator()||p.isPassenger()
            ||d.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
            ||d.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
            ||d.getEntity()==null||d.getSourcePosition()==null)return false;
        Vec3 dir=d.getSourcePosition().subtract(p.position()).multiply(1,0,1).normalize();
        return dir.dot(Vec3.directionFromRotation(0,p.getYRot()))>.35;
    }
    @SubscribeEvent public static void mitigate(net.minecraftforge.event.entity.living.LivingHurtEvent e){
        if(e.getEntity() instanceof ServerPlayer p && facing(p,e.getSource())){
            e.setAmount(e.getAmount()*.25f);
            p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.65f,1.3f);
        }
    }
    private static void parry(ServerPlayer p,State s,LivingAttackEvent e){
        if(s==null||s.perfect<=now(p)||e.getAmount()<=0||!facing(p,e.getSource())
            ||!(e.getSource().getDirectEntity() instanceof LivingEntity foe)
            ||foe!=e.getSource().getEntity()||!CombatTargets.direct(p,foe)
            ||p.distanceToSqr(foe)>16||!p.hasLineOfSight(foe))return;
        e.setCanceled(true);
        s.until=s.perfect=0;
        motion(p,s,33,5);
        s.lock=now(p)+19;
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,1,1.8f);
        halo(p,.85);
        later(p,s,5,()->motion(p,s,34,14));
        later(p,s,9,()->slash(p,s,1,26,true));
        later(p,s,14,()->shoot(p,s,false));
    }
    @SubscribeEvent public static void hurt(LivingAttackEvent e){
        if(e.getSource().getDirectEntity() instanceof ServerPlayer source && twin(source.getMainHandItem()) && mode(source)==0){
            e.setCanceled(true);return;
        }
        if(e.getEntity() instanceof ServerPlayer p){
            State s=states.get(p);
            parry(p,s,e);
            if(s!=null&&mode(p)==s.mode&&(now(p)<s.fracture||now(p)<s.evade)
                &&!e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))e.setCanceled(true);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        State s=states.get(p);
        if(s==null)return;
        long t=now(p);
        if(!p.isAlive()||p.isSpectator()||p.isRemoved()){states.remove(p);return;}
        if(mode(p)!=s.mode){states.remove(p);return;}
        if(t<s.landing)p.fallDistance=0;
        if(t<s.air&&!p.onGround()&&p.getDeltaMovement().y<0){
            p.setDeltaMovement(p.getDeltaMovement().multiply(1,0,1));p.hurtMarked=true;
        }
        if(s.fracture>0&&t>=s.fracture){s.fracture=0;s.descent=0;}
        if(s.until>t && p.isPassenger())s.until=0;
        if(t%10==0&&s.mode==3)
            p.displayClientMessage(Component.translatable("finality.hud",Component.translatable("finality.stance."+(s.fracture>0?2:s.stance)),s.descent,s.fracture>0?5:8,s.wave,s.energy),true);
    }
    private static void later(ServerPlayer p,State s,int ticks,Runnable task){
        var lv=p.serverLevel();int m=s.mode;
        Scheduler.later(ticks,()->{
            if(p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&p.serverLevel()==lv&&states.get(p)==s&&s.mode==m&&mode(p)==m)task.run();
        });
    }
    private static void motion(ServerPlayer p,State s,int id,int ticks){
        s.lock=now(p)+ticks;
        s.until=s.perfect=0;
        cue(p,id,ticks);
    }
    private static void cue(ServerPlayer p,int id,int ticks){
        ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->p),new MotionCue(id,ticks));
        if(!FinalityMotion.play(p,id)){
            p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
            if(p.tickCount%40<8)p.displayClientMessage(Component.translatable("finality.combat"),true);
        }
    }
    private static void move(ServerPlayer p,State s,double forward,double y){
        Vec3 d=p.getLookAngle().multiply(1,0,1).normalize();
        p.setDeltaMovement(d.scale(forward).add(0,y,0));p.hurtMarked=true;
        s.landing=now(p)+38;
    }
    static void cast(ServerPlayer p,int key){
        if(!p.isAlive()||p.isPassenger()||p.isSpectator()||key<0||key>9)return;
        int m=mode(p);
        if(m!=3){p.displayClientMessage(Component.translatable("finality.pair"),true);return;}
        State s=states.computeIfAbsent(p,q->new State());
        long t=now(p);
        if(t<s.lock||t<s.until)return;
        if(m!=s.mode){s.mode=m;s.step=s.wave=s.descent=s.energy=s.stance=0;s.fracture=s.burst=0;}
        if(key>=8){
            boolean gun=key==9;
            if(t-s.last>23)s.step=0;
            int n=s.step++%5;s.last=t;
            boolean air=!p.onGround();
            int id=gun?15+n:n+(air?5:0);
            motion(p,s,id,7);
            if(air&&t<s.landing)s.air=t+6;
            if(gun)later(p,s,2,()->shoot(p,s,false));
            else later(p,s,3,()->slash(p,s,n,21,true));
            if(!gun&&(n==2||n==4))later(p,s,5,()->shoot(p,s,false));
            return;
        }
        if(key==0){
            if(t<s.dodge)return;
            s.dodge=t+26;s.evade=t+6;
            motion(p,s,20,7);move(p,s,-.88,.18);return;
        }
        if(key==1){
            if(p.onGround()){
                motion(p,s,21,9);move(p,s,.34,.82);s.air=t+22;
                later(p,s,4,()->slash(p,s,3,26,true));
            }else{
                motion(p,s,22,10);s.air=0;move(p,s,.44,-1.35);
                later(p,s,5,()->slash(p,s,4,34,true));
            }
        }else if(key==2&&s.descent==8&&s.fracture==0){
            s.descent=0;int stance=s.stance;s.stance^=1;
            motion(p,s,23+stance,18);
            boolean[] scored={false};
            for(int i=0;i<(stance==0?4:2);i++){
                int n=i;
                later(p,s,3+i*(stance==0?4:8),()->{
                    if(slash(p,s,n,stance==0?16:34,false)&&!scored[0]){
                        scored[0]=true;s.wave=Math.min(2,s.wave+1);
                        if(stance==1)s.energy=Math.min(100,s.energy+15);
                    }
                });
            }
        }else if(key==6&&s.wave==2&&s.fracture==0){
            motion(p,s,25,10);s.wave=0;s.descent=5;s.fracture=t+100;
            ChronoCombat.freeze(p,100);halo(p,2);
        }else if(key==5){
            motion(p,s,26,19);
            for(int j=0;j<3;j++){int n=j;later(p,s,4+j*5,()->slash(p,s,n,13,true));}
        }else if(key==4){
            motion(p,s,27,17);later(p,s,8,()->shoot(p,s,true));
        }else if((key==3||key==7)&&s.energy>=100&&s.fracture==0){
            s.energy=0;s.burst=t+48;
            motion(p,s,key==3?28:29,40);
            move(p,s,.12,.58);s.air=t+34;s.landing=t+70;
            for(int i=0;i<10;i++){
                int n=i;
                later(p,s,1+i*4,()->{
                    halo(p,1+n*.19);
                    if(key==7||n%2==0)shoot(p,s,true);
                    else slash(p,s,n,25,false);
                });
            }
            later(p,s,40,()->{motion(p,s,key==3?31:36,13);s.air=0;move(p,s,.4,-1.2);});
            later(p,s,45,()->finish(p,s));
        }else p.displayClientMessage(Component.translatable("finality.need"),true);
    }
    private static void hit(ServerPlayer p,State s){
        if(now(p)<s.burst)return;
        KatanaEpic.chargeFinality(p);
        if(s.mode!=3)return;
        s.energy=Math.min(100,s.energy+5);
        if(s.fracture>now(p)){
            if(--s.descent<=0){
                s.fracture=0;s.descent=0;
                motion(p,s,30,15);later(p,s,7,()->finish(p,s));
            }
        }else s.descent=Math.min(8,s.descent+1);
    }
    private static boolean slash(ServerPlayer p,State s,int n,float power,boolean charge){
        Vec3 dir=p.getLookAngle(),center=p.getEyePosition().add(dir.scale(1.9)).add(0,-.45,0);
        Vec3 span=Vec3.directionFromRotation(0,p.getYRot()+90).scale(.94).add(0,Math.sin(n*2.35)*.86,0);
        CutPacket.send(p,center.subtract(span),center.add(span),n==4);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.6f,1.3f);
        int count=0;
        for(var foe:CombatTargets.around(p,p.position(),4,true)){
            if(foe.getBoundingBox().getCenter().subtract(p.position()).normalize().dot(dir)<.12)continue;
            if(strike(p,foe,power)&&++count==6)break;
        }
        if(count>0&&charge)hit(p,s);
        return count>0;
    }
    private static boolean strike(ServerPlayer p,LivingEntity foe,float power){
        int old=foe.invulnerableTime;
        foe.invulnerableTime=0;
        boolean hurt=foe.hurt(p.damageSources().playerAttack(p),power);
        foe.invulnerableTime=Math.max(old,foe.invulnerableTime);
        if(hurt)foe.setSecondsOnFire(2);
        return hurt;
    }
    private static void shoot(ServerPlayer p,State s,boolean pierce){
        var lv=p.serverLevel();Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        lv.playSound(null,p.blockPosition(),SoundEvents.FIREWORK_ROCKET_BLAST,SoundSource.PLAYERS,.38f,1.8f);
        Set<UUID> seen=new HashSet<>();
        class Bolt implements Runnable {
            int age;
            public void run(){
                Vec3 a=eye.add(dir.scale(age*3)),b=a.add(dir.scale(3));
                var block=lv.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                b=block.getLocation();
                var targets=lv.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.3),v->CombatTargets.direct(p,v));
                targets.sort(Comparator.comparingDouble(v->v.distanceToSqr(a)));
                boolean stop=false;
                for(var foe:targets){
                    var box=foe.getBoundingBox().inflate(.24);
                    if(!box.contains(a)&&box.clip(a,b).isEmpty())continue;
                    if(!seen.add(foe.getUUID()))continue;
                    if(strike(p,foe,pierce?28:15)&&seen.size()==1)hit(p,s);
                    if(!pierce){b=box.clip(a,b).orElse(a);stop=true;break;}
                }
                for(int i=0;i<6;i++){
                    var q=a.lerp(b,i/6.);
                    lv.sendParticles(pierce?ParticleTypes.END_ROD:ParticleTypes.SMALL_FLAME,q.x,q.y,q.z,1,0,0,0,0);
                }
                if(!stop&&block.getType()==HitResult.Type.MISS&&++age<(pierce?16:10))later(p,s,1,this);
            }
        }
        new Bolt().run();
    }
    private static void halo(ServerPlayer p,double r){
        var side=Vec3.directionFromRotation(0,p.getYRot()+90);
        for(int i=0;i<32;i++){
            double a=i*Math.PI/16;
            Vec3 q=p.getEyePosition().subtract(p.getLookAngle()).add(side.scale(r*Math.cos(a))).add(0,r*Math.sin(a),0);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,q.x,q.y,q.z,1,0,0,0,0);
        }
    }
    static void innate(ServerPlayer p,int phase){
        if(mode(p)!=3)return;
        if(phase==0)ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->p),new MotionCue(38,23));
        State s=states.computeIfAbsent(p,q->new State());
        s.until=s.perfect=0;
        s.mode=mode(p);
        s.lock=now(p)+new int[]{21,15,6}[phase];
        ChronoCombat.cut(p,phase==2?6:phase+1,false);
        halo(p,1+phase*.6);
        {
            long saved=s.burst;
            s.burst=Math.max(saved,now(p)+18);
            shoot(p,s,phase==2);
        }
        p.serverLevel().playSound(null,p.blockPosition(),phase==2?SoundEvents.GENERIC_EXPLODE:SoundEvents.PLAYER_ATTACK_SWEEP,
            SoundSource.PLAYERS,.65f,1.5f-phase*.25f);
    }
    private static void finish(ServerPlayer p,State s){
        halo(p,3);
        ChronoCombat.cut(p,6,false);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.GENERIC_EXPLODE,SoundSource.PLAYERS,1,.75f);
        for(var foe:CombatTargets.around(p,p.position(),7,true))strike(p,foe,80);
    }
}
