package fr.voidscythe;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID, value = Dist.CLIENT)
public final class ClientForgeEvents {
    private static boolean axeGuard;
    private static boolean twinGuard;
    private static int twinHeartbeat;
    private static int guardHeartbeat;
    private ClientForgeEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if(Minecraft.getInstance().player==null){axeGuard=false;guardHeartbeat=0;return;}
        Minecraft mc=Minecraft.getInstance();
        boolean twins=mc.screen==null && Finality.mode(mc.player)==3 && ClientModEvents.TWIN_GUARD.isDown();
        if(twins!=twinGuard || (twins && ++twinHeartbeat>=4)){
            ModNetwork.CHANNEL.sendToServer(new SkillPacket(twins?10:11));
            twinGuard=twins;twinHeartbeat=0;
        }
        boolean guard=mc.screen==null && mc.player.getMainHandItem().getItem() instanceof BerserkerItem && mc.options.keyUse.isDown();
        if(guard!=axeGuard || (guard&&++guardHeartbeat>=7)){
            ModNetwork.CHANNEL.sendToServer(new ClickPacket(guard?2:3));guardHeartbeat=0;axeGuard=guard;
        }
        for (int i = 0; i < ClientModEvents.KEYS.length; i++) {
            while (ClientModEvents.KEYS[i].consumeClick()) {
                boolean spear=Minecraft.getInstance().player.getMainHandItem().getItem() instanceof GungnirItem;
                int skill=i+((spear || Finality.mode(mc.player)>0) && Minecraft.getInstance().player.isShiftKeyDown()?4:0);
                ModNetwork.CHANNEL.sendToServer(new SkillPacket(skill));
            }
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void trigger(net.minecraftforge.client.event.InputEvent.MouseButton.Pre e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null||e.getAction()!=1||e.getButton()<0||e.getButton()>1)return;
        int mode=Finality.mode(mc.player);
        if(!Finality.twin(mc.player.getMainHandItem())||mc.player.isSpectator())return;
        if(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit &&
            hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && (mc.player.isShiftKeyDown() ||
                (e.getButton()==1 && (mc.level.getBlockState(hit.getBlockPos()).is(AstralAltar.TABLE.get()) || mc.level.getBlockState(hit.getBlockPos()).getMenuProvider(mc.level,hit.getBlockPos())!=null))))return;
        if(mode==0 && mc.hitResult!=null && mc.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return;
        e.setCanceled(true);
        ModNetwork.CHANNEL.sendToServer(new SkillPacket(8+e.getButton()));
    }
}
