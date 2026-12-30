package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only automatic effect scaling. Nothing is written to options.txt or sent over the network. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID,value=Dist.CLIENT)
public final class ClientFxBudget {
    private static final VoidFxBudget BUDGET=new VoidFxBudget();
    private static ClientLevel world;
    private ClientFxBudget(){}

    @SubscribeEvent public static void onRender(TickEvent.RenderTickEvent e){
        if(e.phase!=TickEvent.Phase.START)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=world){world=mc.level;BUDGET.reset();}
        if(world==null || mc.isPaused())return;
        BUDGET.frame(System.nanoTime());
    }

    @SubscribeEvent public static void onTick(TickEvent.ClientTickEvent e){
        if(e.phase==TickEvent.Phase.START)BUDGET.tick();
    }

    static boolean spawn(int kind,double x,double y,double z,double radius){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return false;
        Vec3 c=mc.gameRenderer.getMainCamera().getPosition();
        double dx=x-c.x,dy=y-c.y,dz=z-c.z;
        return BUDGET.spawn(kind,dx*dx+dy*dy+dz*dz,radius);
    }

    static boolean draw(int kind,double distanceSquared,double radius){
        return BUDGET.draw(kind,distanceSquared,radius);
    }

    static int tier(){return BUDGET.tier();}
    static int lifetime(int kind){return BUDGET.lifetime(kind);}
}
