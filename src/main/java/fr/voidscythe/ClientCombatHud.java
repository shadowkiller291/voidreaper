package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientCombatHud {
    private static final String[] VOID={"Z Ronde","X Fente","C Singularité","V Éclipse"};
    private static final String[] SPEAR={"Z Lancer","X Frappe","C Saut","V Tempête","⇧Z Œil","⇧X Percussion","⇧C Courroux","⇧V Bénédiction"};
    private static final int[] LOCK={1,50,125,200};
    private static CombatHudPacket data;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long received;
    private ClientCombatHud(){}
    static void accept(CombatHudPacket msg){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        data=msg;world=mc.level;received=world.getGameTime();
    }
    @SubscribeEvent public static void render(RenderGuiOverlayEvent.Post event){
        if(event.getOverlay()!=VanillaGuiOverlay.HOTBAR.type())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level!=world){data=null;world=null;return;}
        if(data==null||mc.player==null||mc.screen!=null||mc.options.hideGui||mc.player.isSpectator())return;
        var item=mc.player.getMainHandItem().getItem();
        if(data.spear()?!(item instanceof GungnirItem):!(item instanceof VoidScytheItem))return;
        long age=world.getGameTime()-received;
        if(age<0||age>30)return;
        String[] names=data.spear()?SPEAR:VOID;
        int n=names.length;
        int width=145,x=7,y=event.getWindow().getGuiScaledHeight()-58-(n*11+23);
        // Keep the entire HUD on-screen and away from the hotbar.
        if(y<8||event.getWindow().getGuiScaledWidth()<270)return;
        int accent=data.spear()?0xFFFFCF65:0xFFD8B5FF;
        var g=event.getGuiGraphics();
        g.fill(x,y,x+width,y+21+n*11,0x990B0B12);
        g.fill(x,y,x+width,y+1,accent);
        String label=data.spear()?"Serment":"Écho";
        String charge=data.stacks()<0?"—":data.stacks()+"/"+data.max()+"  "+data.resource()+"/"+data.capacity();
        g.drawString(mc.font,label+"  "+charge,x+5,y+5,accent,false);
        for(int i=0;i<n;i++){
            int remain=(int)Math.max(0,data.cooldowns()[i]-age);
            boolean locked=!data.spear()&&data.level()<LOCK[i];
            String right=locked?"Niv. "+LOCK[i]:remain>0?((remain+19)/20)+" s":"Prêt";
            int lineY=y+19+i*11;
            g.drawString(mc.font,names[i],x+5,lineY,locked?0xFF888894:0xFFE8E8EE,false);
            g.drawString(mc.font,right,x+width-5-mc.font.width(right),lineY,locked?0xFF888894:remain>0?0xFFFFB36A:0xFF91E8A6,false);
        }
    }
}
