package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ChronoClient {
    private static ChronoPacket state;
    private static int predicted;
    private static long begin,updated;
    private static boolean held(){
        var mc=Minecraft.getInstance();
        return mc.player!=null && mc.player.isAlive() && mc.player.getMainHandItem().getItem() instanceof KatanaItem;
    }
    static void accept(ChronoPacket packet){
        if(!held()){state=null;return;}
        updated=Minecraft.getInstance().level.getGameTime();
        if(state==null || state.mode()!=packet.mode() || state.bits()!=packet.bits()){
            begin=updated-packet.elapsed();
            predicted=0;
        }
        predicted=Math.max(predicted,packet.index());
        state=packet;
    }
    private static boolean casting(){return held() && state!=null && state.mode()>=-1;}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END)return;
        if(!held()){state=null;return;}
        if(casting() && Minecraft.getInstance().screen!=null){
            ModNetwork.CHANNEL.sendToServer(new ClickPacket(6));state=null;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e){
        if(!casting() || Minecraft.getInstance().screen!=null || e.getButton()<0 || e.getButton()>1)return;
        if(e.getAction()==1){
            e.setCanceled(true);
            if(state.mode()>=0)predicted++;
            ModNetwork.CHANNEL.sendToServer(new ClickPacket(4+e.getButton()));
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void interaction(InputEvent.InteractionKeyMappingTriggered e){
        if(casting() && (e.isAttack() || e.isUseItem())){e.setCanceled(true);e.setSwingHand(false);}
    }
    @SubscribeEvent public static void render(RenderGuiOverlayEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(event.getOverlay()!=VanillaGuiOverlay.HOTBAR.type() || !held() || mc.screen!=null || mc.options.hideGui || state==null)return;
        var g=event.getGuiGraphics();var f=mc.font;
        int x=g.guiWidth()/2,y=g.guiHeight()/2+22,m=state.mode();
        if(m<0){
            int top=m==-1?y:8;
            int left=m==-1?x-94:6;
            g.fill(left-2,top-3,left+185,top+54,0x99061222);
            g.drawString(f,m==-1?"☾  "+state.prefix()+"_    [V] ×":"☾ Jikū Zangetsu  [V]",left,top,0x83efff);
            for(int i=0;i<4;i++){
                long t=Math.max(0,state.cd()[i]-(mc.level.getGameTime()-updated));
                String value=t>0?((t+19)/20)+"s":ChronoRules.CODE[i];
                g.drawString(f,ChronoRules.NAMES[i],left,top+11+10*i,0xb4cce5);
                g.drawString(f,value,left+111,top+11+10*i,t>0?0xff927d:0x84faff);
            }
            return;
        }
        int n=Math.min(predicted,ChronoRules.COUNT[m]);
        float t=mc.level.getGameTime()-begin+mc.getFrameTime();
        g.fill(x-110,y-4,x+110,y+48,0xce061222);
        g.drawCenteredString(f,ChronoRules.NAMES[m]+"  "+n+"/"+ChronoRules.COUNT[m]+"   × "+state.errors()+"/5",x,y,0xe4faff);
        int w=(int)(ChronoRules.window(m)*5);
        g.fill(x-62-w,y+13,x-61+w,y+32,0x9951bbcd);
        for(int i=n;i<ChronoRules.COUNT[m];i++){
            int dx=(int)((ChronoRules.due(m,i)-t)*5);
            if(dx>158)break;
            if(dx< -38)continue;
            boolean right=((state.bits()>>>i)&1)!=0;
            g.drawCenteredString(f,right?"D":"G",x-62+dx,y+18,right?0xffbd70:0x5afaff);
        }
        g.drawCenteredString(f,"▲",x-62,y+32,0xffffff);
        g.drawString(f,"[V] ×",x+64,y+35,0x99aabc);
    }
}
