package fr.voidscythe;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag the preview independently for each weapon; the game keeps running. */
final class HudEditorScreen extends Screen {
    private int kind;
    private boolean dragging;
    private double dx,dy;
    HudEditorScreen(int kind){super(Component.literal("Astral Paradox — HUD"));this.kind=kind;}
    @Override protected void init(){
        int cx=width/2;
        addRenderableWidget(Button.builder(Component.literal("Faux"),b->{kind=0;dragging=false;}).bounds(cx-124,23,80,20).build());
        addRenderableWidget(Button.builder(Component.literal("Gungnir"),b->{kind=1;dragging=false;}).bounds(cx-40,23,80,20).build());
        addRenderableWidget(Button.builder(Component.literal("Berserker"),b->{kind=2;dragging=false;}).bounds(cx+44,23,80,20).build());
        addRenderableWidget(Button.builder(Component.literal("Réinitialiser"),b->{dragging=false;ClientHudLayout.reset();}).bounds(cx-102,height-24,100,20).build());
        addRenderableWidget(Button.builder(Component.literal("Terminé"),b->onClose()).bounds(cx+2,height-24,100,20).build());
    }
    private HudPlacement.Bounds box(){return HudPlacement.bounds(ClientHudLayout.get(kind),width,height,kind==1);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        var b=box();
        CombatHudPacket preview=kind==2?new CombatHudPacket(2,50,0,1,235,600,new int[]{60,0,120,76}):kind==1
            ?new CombatHudPacket(true,200,0,1,427,1000,new int[]{60,0,20,0,120,0,80,0})
            :new CombatHudPacket(false,200,3,10,12,20,new int[]{60,0,120,0});
        ClientCombatHud.drawPanel(g,preview,0,b);
        g.renderOutline(b.x()-1,b.y()-1,b.width()+2,b.height()+2,0xFFE7D8FF);
        g.drawCenteredString(font,title,width/2,8,0xFFFFFFFF);
        g.drawCenteredString(font,(kind==2?"Berserker":kind==1?"Gungnir":"Faux")+" — glisse le panneau (aperçu)",width/2,46,0xFFD8B5FF);
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(super.mouseClicked(x,y,button))return true;
        var b=box();
        if(button==0&&b.contains(x,y)){
            dragging=true;dx=x-b.x();dy=y-b.y();return true;
        }
        return false;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dragX,double dragY){
        if(dragging&&button==0){
            ClientHudLayout.set(kind,HudPlacement.position(x-dx,y-dy,width,height,kind==1));
            return true;
        }
        return super.mouseDragged(x,y,button,dragX,dragY);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(dragging&&button==0){dragging=false;ClientHudLayout.save();return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public void removed(){ClientHudLayout.save();super.removed();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){ClientHudLayout.save();super.onClose();}
}
