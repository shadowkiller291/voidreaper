package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class TwinClient {
    private static TwinStatus hud;
    private static int captured,updated;
    private static boolean active;
    static void accept(TwinStatus s){
        var p=Minecraft.getInstance().player;
        if(!TwinCombat.active(p))return;
        hud=s;updated=p.tickCount;
    }
    private static Component tr(String id,Object...args){return Component.translatable("twin."+id,args);}
    private static void send(int button,boolean down){
        ModNetwork.CHANNEL.sendToServer(new TwinPress(button,down,hud==null||hud.route()==0?0:hud.serial()));
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();
        boolean playing=mc.screen==null&&mc.isWindowActive()&&TwinCombat.active(mc.player);
        if(!playing){
            if(active&&mc.getConnection()!=null&&mc.player!=null)send(0,false);
            hud=null;captured=0;
        }
        active=playing;
    }
    private static boolean interact(Minecraft mc,int button){
        if(!(mc.hitResult instanceof BlockHitResult h)||h.getType()!=HitResult.Type.BLOCK)return false;
        var pos=h.getBlockPos();var state=mc.level.getBlockState(pos);
        return mc.player.isShiftKeyDown()||button==2&&(state.is(AstralAltar.TABLE.get())||state.getMenuProvider(mc.level,pos)!=null);
    }
    private static boolean change(int b,int action){
        if(b==0)return false;
        if(action==0){
            if((captured&b)==0)return false;
            captured&=~b;send(b,false);return true;
        }
        if(action!=1)return (captured&b)!=0;
        var mc=Minecraft.getInstance();
        if(mc.screen!=null||!TwinCombat.active(mc.player)||interact(mc,b))return false;
        if((captured&b)==0){captured|=b;send(b,true);}
        return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e){
        var o=Minecraft.getInstance().options;
        if(change(o.keyAttack.matchesMouse(e.getButton())?1:o.keyUse.matchesMouse(e.getButton())?2:0,e.getAction()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void key(InputEvent.Key e){
        var o=Minecraft.getInstance().options;
        change(o.keyAttack.matches(e.getKey(),e.getScanCode())?1:o.keyUse.matches(e.getKey(),e.getScanCode())?2:0,e.getAction());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void suppress(InputEvent.InteractionKeyMappingTriggered e){
        if((e.isUseItem()&&(captured&2)!=0)||(e.isAttack()&&(captured&1)!=0)){
            e.setCanceled(true);e.setSwingHand(false);
        }
    }
    private static void ring(GuiGraphics g,int x,int y,int r,int rgb){
        for(int i=0;i<96;i++){
            double a=i*Math.PI/48;
            int u=x+(int)Math.round(Math.cos(a)*r),v=y+(int)Math.round(Math.sin(a)*r);
            g.fill(u,v,u+2,v+2,rgb);
        }
    }
    @SubscribeEvent public static void render(RenderGuiOverlayEvent.Post e){
        var mc=Minecraft.getInstance();var s=hud;
        if(e.getOverlay()!=VanillaGuiOverlay.HOTBAR.type()||!active||s==null||mc.options.hideGui||mc.player==null||mc.screen!=null)return;
        int age=mc.player.tickCount-updated;
        if(age<0||age>30)return;
        var g=e.getGuiGraphics();var f=mc.font;
        int x=g.guiWidth()/2,y=g.guiHeight()/2+40;
        int gold=0xffffdc87,blue=0xff93ebff,purple=0xffd4aeff;
        g.fill(x-108,5,x+108,37,0xc4100b24);
        g.drawCenteredString(f,Component.translatable("finality.stance."+s.stance()).append("   ").append(tr("meter",s.count(),s.stance()==2?5:8,s.waves(),s.energy())),x,8,s.energy()==100?gold:purple);
        g.fill(x-100,19,x+100,21,0xff46355b);
        g.fill(x-100,19,x-100+s.energy()*2,21,s.energy()==100?gold:purple);
        g.drawCenteredString(f,s.innate()<0?tr("link"):tr("cool",s.innate(),s.dodge(),s.parry()),x,25,blue);
        if(s.route()>0){
            int note=TwinRules.NOTES[s.route()].charAt(s.index())-'0';
            String a=mc.options.keyAttack.getTranslatedKeyMessage().getString(),b=mc.options.keyUse.getTranslatedKeyMessage().getString();
            String key=note==1?a:note==2?b:note==3?a+" + "+b:tr("choose").getString();
            int left=s.remaining()-Math.min(age,2);
            ring(g,x,y,18,0xff9465ea);
            ring(g,x,y,Math.max(4,18+left),left<=3&&left>=-3?gold:blue);
            g.drawCenteredString(f,(note==1?"⚔":note==2?"◎":note==3?"✦":"?"),x,y-4,gold);
            int top=y+20;
            g.fill(x-96,top,x+96,top+14,0xe0120b21);
            g.drawCenteredString(f,key+"  "+(s.index()+1)+"/"+TwinRules.NOTES[s.route()].length(),x,top+3,0xffffffff);
        }else if(s.charge()>=5){
            int t=Math.min(40,s.charge()+Math.min(age,2));
            g.fill(x-63,y,x+63,y+7,0xdd27183c);
            g.fill(x-60,y+2,x+60,y+5,0xff9175c4);
            g.fill(x-9,y+1,x+10,y+6,gold);
            g.fill(x-61+t*3,y-2,x-59+t*3,y+9,0xffffffff);
            g.drawCenteredString(f,tr("release"),x,y+11,gold);
        }else if(s.grade()!=0){
            g.drawCenteredString(f,tr(s.grade()==2?"perfect":s.grade()==1?"good":"miss"),x,y,s.grade()==2?gold:s.grade()==1?blue:purple);
        }
    }
}
