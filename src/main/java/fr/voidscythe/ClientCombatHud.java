package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.Commands;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientCombatHud {
    private static final String[] AXE={"Z Assaut","X Dévastateur","C Cri de rage","Innate Tranchant"};
    private static final String[] VOID={"Z Ronde","X Fente","C Singularité","V Éclipse"};
    private static final String[] SPEAR={"Z Lancer","X Frappe","C Saut","V Tempête","⇧Z Œil","⇧X Percussion","⇧C Courroux","⇧V Bénédiction"};
    private static final int[] LOCK={1,50,125,200};
    private static CombatHudPacket data;
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long received;
    private static boolean openEditor;
    private ClientCombatHud(){}
    @SubscribeEvent public static void registerCommand(RegisterClientCommandsEvent event){
        event.getDispatcher().register(Commands.literal("gui").executes(context->{openEditor=true;return 1;}));
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!openEditor)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null){openEditor=false;return;}
        // Wait until chat has closed, so its closure cannot dismiss the editor.
        if(mc.screen!=null)return;
        openEditor=false;
        mc.setScreen(new HudEditorScreen(mc.player.getMainHandItem().getItem() instanceof BerserkerItem?2:mc.player.getMainHandItem().getItem() instanceof GungnirItem?1:0));
    }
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
        if(data.axe()?!(item instanceof BerserkerItem):data.spear()?!(item instanceof GungnirItem):!(item instanceof VoidScytheItem))return;
        long age=world.getGameTime()-received;
        if(age<0||age>30)return;
        int sw=event.getWindow().getGuiScaledWidth(),sh=event.getWindow().getGuiScaledHeight();
        var box=HudPlacement.bounds(ClientHudLayout.get(data.kind()),sw,sh,data.spear());
        if(sw<box.width()||sh<box.height())return;
        drawPanel(event.getGuiGraphics(),data,age,box);
    }
    static void drawPanel(GuiGraphics g,CombatHudPacket data,long age,HudPlacement.Bounds box){
        Minecraft mc=Minecraft.getInstance();
        String[] names=data.axe()?AXE:data.spear()?SPEAR:VOID;
        int n=names.length;
        int width=box.width(),x=box.x(),y=box.y();
        int accent=data.axe()?0xFFFF4153:data.spear()?0xFFFFCF65:0xFFD8B5FF;
        g.fill(x,y,x+width,y+21+n*11,0x990B0B12);
        g.fill(x,y,x+width,y+1,accent);
        String label=data.axe()?"Berserker":data.spear()?"Serment":"Écho";
        String charge=data.axe()?"Garde "+data.cooldowns()[3]+"%":data.stacks()<0?"—":(data.spear()||data.axe())?(data.stacks()>=data.max()?"Prêt":data.resource()+"/"+data.capacity()):data.stacks()+"/"+data.max()+"  "+data.resource()+"/"+data.capacity();
        g.drawString(mc.font,label+"  "+charge,x+5,y+5,accent,false);
        for(int i=0;i<n;i++){
            int remain=(int)Math.max(0,data.cooldowns()[i]-age);
            boolean locked=data.axe()?i==3&&data.level()<BerserkerRules.UNLOCK:!data.spear()&&data.level()<LOCK[i];
            String right=locked?"Niv. "+(data.axe()?BerserkerRules.UNLOCK:LOCK[i]):data.axe()&&i==3?(data.stacks()>0?"Prêt":data.stacks()<0?"—":data.resource()+"/"+data.capacity()):remain>0?((remain+19)/20)+" s":"Prêt";
            int lineY=y+19+i*11;
            g.drawString(mc.font,names[i],x+5,lineY,locked?0xFF888894:0xFFE8E8EE,false);
            g.drawString(mc.font,right,x+width-5-mc.font.width(right),lineY,locked?0xFF888894:remain>0?0xFFFFB36A:0xFF91E8A6,false);
        }
    }
}
