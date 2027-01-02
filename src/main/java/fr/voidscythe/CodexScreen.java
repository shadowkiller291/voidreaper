package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.lwjgl.glfw.GLFW;

final class CodexScreen extends Screen {
    private int chapter,page;
    private final long opened=net.minecraft.Util.getMillis();
    private long turned=-1000;
    private void rustle(){
        turned=net.minecraft.Util.getMillis();
        if(minecraft.player!=null)minecraft.player.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,.55f,1f);
    }
    private static final int INK=0xff33233e, GOLD=0xffffd990;
    private static Component tr(String id){return Component.translatable("codex."+id);}
    private CodexScreen(){super(tr("title"));}
    static void open(){Minecraft.getInstance().setScreen(new CodexScreen());}
    private int x(){return (width-304)/2;}
    private int y(){return (height-220)/2;}
    private int last(){return chapter==0?4:chapter>=5?12:chapter==4?6:5;}
    private void turn(int delta){
        rustle();
        if(page+delta>last()){chapter=(chapter+1)%7;page=0;}
        else if(page+delta<0){chapter=(chapter+6)%7;page=last();}
        else page+=delta;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_LEFT || key==GLFW.GLFW_KEY_RIGHT){turn(key==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean mouseScrolled(double mx,double my,double delta){turn(delta>0?-1:1);return true;}
    @Override public boolean mouseClicked(double mx,double my,int button){
        int u=(int)mx-x(),v=(int)my-y();
        if(button!=0)return false;
        if(u>=280&&u<304&&v>=0&&v<24){onClose();return true;}
        if(u>=6&&u<110&&v>=32&&v<193){rustle();chapter=(v-32)/23;page=0;return true;}
        if(v>=190&&v<217&&u>=119&&u<298){turn(u<208?-1:1);return true;}
        if(chapter>0&&v>=32&&v<55&&u>=120&&u<296){rustle();page=Math.min(last(),(u-120)*(last()+1)/176);return true;}
        return false;
    }
    private ItemStack icon(int i){return new ItemStack(i==0?VoidMod.GUIDE.get():LegendaryForge.weapons.get(i-1).get());}
    private ItemStack part(int n){return new ItemStack(LegendaryForge.parts.get((chapter-1)*4+n).get());}
    private void paragraph(GuiGraphics g,Component text,int top){
        var lines=font.split(text,162);
        float scale=Math.min(1f,(187-top)/(float)Math.max(1,lines.size()*10));
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x()+127,y()+top,0);
        pose.scale(scale,scale,1);
        int j=0;
        for(var line:lines){g.drawString(font,line,0,j,INK,false);j+=10;}
        pose.popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);
        long now=net.minecraft.Util.getMillis();
        float t=(now-opened)/780f;
        var pose=g.pose();
        if(t<.5f){
            pose.pushPose();pose.translate(width/2f,height/2f,0);
            CodexMagic.cover(g,5+7*t,(.5f-t)*1.8f);
            pose.popPose();return;
        }
        pose.pushPose();
        if(t<1){
            float f=1-(2-2*t)*(2-2*t);
            pose.translate(width/2f,height/2f,0);
            pose.scale(.24f+.76f*f,.6f+.4f*f,1);
            pose.translate(-width/2f,-height/2f,0);
        }
        contents(g,mx,my);
        pose.popPose();
        float flip=(now-turned)/240f;
        if(flip>=0 && flip<1){
            pose.pushPose();pose.translate(x()+116,y()+27,330);
            pose.mulPose(com.mojang.math.Axis.YP.rotation(-flip*1.57f));
            g.fillGradient(0,0,184,161,0xfffff3d4,0xffd2ae76);
            g.fill(175,4,177,157,0xffb98a46);
            pose.popPose();
        }
    }
    private void contents(GuiGraphics g,int mx,int my){
        int l=x(),t=y(),c=l+208;
        g.fill(l-2,t-2,l+306,t+222,0xffb88745);
        g.fillGradient(l,t,l+304,t+220,0xff261739,0xff100c20);
        g.fillGradient(l+116,t+27,l+300,t+216,0xfffff1cb,0xffdfc494);
        g.drawCenteredString(font,"Astral Paradox",l+57,t+14,GOLD);
        g.drawCenteredString(font,chapter==0?tr("title"):icon(chapter).getHoverName(),c,t+10,GOLD);
        g.drawString(font,"×",l+288,t+9,GOLD);
        for(int i=0;i<7;i++){
            int y=t+32+i*23;
            if(chapter==i)g.fill(l+4,y,l+111,y+22,0xff513667);
            g.renderItem(icon(i),l+8,y+3);
            g.drawString(font,tr("nav"+i),l+28,y+7,chapter==i?GOLD:0xffe7d8fa);
        }
        g.drawCenteredString(font,tr("scroll"),l+57,t+198,0xffd0bfee);
        g.fill(l+123,t+189,l+293,t+190,0xffad8659);
        g.drawCenteredString(font,"<       "+(page+1)+" / "+(last()+1)+"       >",c,t+198,0xff54325f);
        if(chapter==0){
            g.drawString(font,tr("head"+page),l+127,t+42,INK,false);
            paragraph(g,tr("intro"+page),64);return;
        }
        ItemStack tip=ItemStack.EMPTY;
        for(int i=0;i<=last();i++){
            int a=l+120+i*176/(last()+1),b=l+120+(i+1)*176/(last()+1);
            g.fill(a,t+32,b-1,t+54,i==page?0xffaa7950:0xffd6b780);
            var stack=i<4?part(i):i==4?icon(chapter):new ItemStack(switch(i){case 5->Items.ENCHANTED_BOOK;case 8->Items.FEATHER;case 9->Items.FIRE_CHARGE;case 10->Items.AMETHYST_SHARD;case 11->Items.ENDER_EYE;case 12->Items.NETHER_STAR;default->Items.CLOCK;});
            if(last()>9){var ps=g.pose();ps.pushPose();ps.translate((a+b)/2f-6,t+37,0);ps.scale(.75f,.75f,1);g.renderItem(stack,0,0);ps.popPose();}else g.renderItem(stack,(a+b)/2-8,t+35);
            if(mx>=a&&mx<b&&my>=t+32&&my<t+54)tip=stack;
        }
        if(page>=4)paragraph(g,tr("weapon"+chapter+"."+page),64);
        else {
            var output=part(page);
            g.drawCenteredString(font,output.getHoverName().getString(),c,t+62,0xff48295a);
            var key=LegendaryForge.parts.get((chapter-1)*4+page).getId();
            var recipe=minecraft.level.getRecipeManager().byKey(key).orElse(null);
            if(recipe instanceof ShapedRecipe shaped){
                for(int j=0;j<9;j++){
                    int col=j%3,row=j/3,x=l+143+col*20,y=t+80+row*20;
                    g.fill(x,y,x+19,y+19,0xff9f805f);
                    if(col>=shaped.getWidth()||row>=shaped.getHeight())continue;
                    var items=shaped.getIngredients().get(row*shaped.getWidth()+col).getItems();
                    if(items.length==0)continue;
                    g.renderItem(items[0],x+1,y+1);
                    if(mx>=x&&mx<x+19&&my>=y&&my<y+19)tip=items[0];
                }
                g.drawString(font,"→",l+214,t+105,INK,false);
                g.renderItem(output,l+244,t+101);
                paragraph(g,tr(page==3?(chapter==4?"egg":"ritual"):"recipe"),148);
            }else paragraph(g,tr("missing"),90);
        }
        if(!tip.isEmpty())g.renderTooltip(font,tip.getHoverName(),mx,my);
    }
}
