package fr.voidscythe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class AltarScreen extends Screen {
    private final BlockPos pos;
    private AltarScreen(BlockPos pos){super(Component.translatable("block.voidscythe.astral_altar"));this.pos=pos;}
    static void open(BlockPos pos){Minecraft.getInstance().setScreen(new AltarScreen(pos));}
    @Override protected void init(){
        var stack=minecraft.player.getMainHandItem();
        var map=EnchantmentHelper.getEnchantments(stack);
        for(int i=0;i<3;i++){
            int index=i;
            var ench=AstralAltar.enchant(i);
            int next=map.getOrDefault(ench,0)+1;
            boolean ok=next<=ench.getMaxLevel()&&map.keySet().stream().noneMatch(e->e!=ench&&!e.isCompatibleWith(ench));
            var label=Component.empty().append(ench.getFullname(Math.min(next,ench.getMaxLevel()))).append("  ·  ")
                .append(ok?Component.translatable("altar.cost",next*3,next):Component.translatable("altar.invalid"));
            addRenderableWidget(Button.builder(label,b->{
                ModNetwork.CHANNEL.sendToServer(new AltarChoice(pos,index));onClose();
            }).bounds(width/2-128,height/2-15+30*i,256,24).build()).active=ok&&AstralAltar.kind(stack)>=0;
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float t){
        renderBackground(g);
        int a=width/2,b=height/2;
        g.fill(a-139,b-76,a+139,b+78,0xffb48bea);
        g.fillGradient(a-138,b-75,a+138,b+77,0xff251238,0xff0a0817);
        g.drawCenteredString(font,title,a,b-63,0xffdfad);
        var s=minecraft.player.getMainHandItem();
        g.drawCenteredString(font,AstralAltar.kind(s)<0?Component.translatable("altar.hold"):s.getHoverName(),a,b-39,0xdeacff);
        super.render(g,x,y,t);
    }
}
