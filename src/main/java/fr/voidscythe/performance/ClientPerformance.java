package fr.voidscythe.performance;

import fr.voidscythe.VoidMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/** Explicit consent on the first visit; all network operations run off the render thread. */
@Mod.EventBusSubscriber(modid=VoidMod.MOD_ID, value=Dist.CLIENT)
public final class ClientPerformance {
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static boolean firstTitle = true;
    private static final List<String> REPORT = new ArrayList<>();
    private static Path config() { return FMLPaths.CONFIGDIR.get().resolve("astral-performance"); }
    private static Component label(String text) { return Component.literal(text); }

    @SubscribeEvent
    public static void title(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof TitleScreen)) return;
        Screen parent=e.getScreen();
        e.addListener(Button.builder(label("Astral | Performances"), b ->
            Minecraft.getInstance().setScreen(new ManagerScreen(parent)))
            .bounds(5,5,140,20).build());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !firstTitle) return;
        Minecraft mc=Minecraft.getInstance();
        if(!(mc.screen instanceof TitleScreen parent)||mc.level!=null) return;
        firstTitle=false;
        var mode=PerformanceManager.readMode(config());
        if(mode==null || mode==PerformanceManager.Mode.AUTO) {
            ManagerScreen screen=new ManagerScreen(parent);
            mc.setScreen(screen);
            if(mode==PerformanceManager.Mode.AUTO) screen.start();
        }
    }

    private static final class ManagerScreen extends Screen {
        private final Screen parent;
        private Button auto, manual, off, run, back;
        ManagerScreen(Screen parent) { super(label("Astral Performance Manager")); this.parent=parent; }

        @Override protected void init() {
            int w=Math.min(300,width-20), x=(width-w)/2, third=(w-8)/3;
            auto=addRenderableWidget(Button.builder(label("Auto"),b->choose(PerformanceManager.Mode.AUTO))
                .bounds(x,58,third,20).build());
            manual=addRenderableWidget(Button.builder(label("Manuel"),b->choose(PerformanceManager.Mode.MANUAL))
                .bounds(x+third+4,58,third,20).build());
            off=addRenderableWidget(Button.builder(label("Désactivé"),b->choose(PerformanceManager.Mode.OFF))
                .bounds(x+2*(third+4),58,third,20).build());
            run=addRenderableWidget(Button.builder(label("Installer les mods manquants"),b->start())
                .bounds(x,82,w,20).build());
            back=addRenderableWidget(Button.builder(label("Retour"),b->onClose())
                .bounds(x,height-25,w,20).build());
            refresh();
        }
        private void refresh() {
            if(auto==null)return;
            var mode=PerformanceManager.readMode(config());
            boolean idle=!BUSY.get();
            auto.active=manual.active=back.active=idle;
            off.active=true;
            run.active=idle&&mode!=null&&mode!=PerformanceManager.Mode.OFF;
            auto.setMessage(label(mode==PerformanceManager.Mode.AUTO?"✓ Auto":"Auto"));
            manual.setMessage(label(mode==PerformanceManager.Mode.MANUAL?"✓ Manuel":"Manuel"));
            off.setMessage(label(mode==PerformanceManager.Mode.OFF?"✓ Désactivé":(idle?"Désactivé":"Arrêter")));
        }
        private void choose(PerformanceManager.Mode mode) {
            try {
                PerformanceManager.saveMode(config(),mode);
                if(!BUSY.get()) REPORT.clear();
                REPORT.add(BUSY.get()?"Arrêt demandé après le travail en cours.":"Mode : "+mode);
                if(mode==PerformanceManager.Mode.AUTO) start();
            } catch(Exception e) { REPORT.add("Impossible de sauvegarder le mode."); }
            refresh();
        }
        private void start() {
            Minecraft mc=Minecraft.getInstance();
            var mode=PerformanceManager.readMode(config());
            if(mc.level!=null||mode==null||mode==PerformanceManager.Mode.OFF||!BUSY.compareAndSet(false,true)) return;
            REPORT.clear(); REPORT.add("Recherche des versions compatibles…");
            refresh();
            var loaded=ModList.get().getMods().stream().collect(Collectors.toMap(m->m.getModId(), m->m.getVersion().toString(),(a,b)->a));
            Path mods=FMLPaths.MODSDIR.get(), cfg=config();
            Thread worker=new Thread(() -> {
                try {
                    var result=new PerformanceManager(mods,cfg,loaded).install(line->mc.execute(()->REPORT.add(line)));
                    mc.execute(()->{ REPORT.clear(); REPORT.addAll(result.lines()); });
                } catch(Exception e) { mc.execute(()->REPORT.add("Installation interrompue : "+e.getClass().getSimpleName())); }
                finally { mc.execute(()->{BUSY.set(false);refresh();}); }
            },"Astral-Performance");
            worker.setDaemon(true);
            worker.start();
        }
        @Override public boolean shouldCloseOnEsc() { return !BUSY.get(); }
        @Override public void onClose() {
            if(BUSY.get()) return;
            // Closing the first prompt is an opt-out; do not nag or make network requests.
            if(PerformanceManager.readMode(config())==null) {
                try { PerformanceManager.saveMode(config(),PerformanceManager.Mode.OFF); } catch(Exception ignored) {}
            }
            Minecraft.getInstance().setScreen(parent);
        }
        @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float delta) {
            renderBackground(graphics);
            graphics.drawCenteredString(font,title,width/2,10,0xF5D383);
            graphics.drawCenteredString(font,"Forge 1.20.1 • Versions stables • Modrinth",width/2,24,0xDDDDDD);
            graphics.drawCenteredString(font,"Auto : installe les mods absents et leurs dépendances (Modrinth).",width/2,36,0xAAAAAA);
            graphics.drawCenteredString(font,"Manuel : sur demande. Aucun JAR existant remplacé.",width/2,46,0xAAAAAA);
            super.render(graphics,mouseX,mouseY,delta);
            int y=109, lineHeight=11, max=Math.max(0,(height-52-y)/lineHeight);
            List<String> lines=REPORT.isEmpty()?List.of("Choisissez un mode pour autoriser ou refuser les téléchargements.", "ModernFix • Entity Culling • FerriteCore • Radium", "Particle Core • BadOptimizations • ServerCore • spark", "AllTheLeaks / Noisium / Acedium : manuels uniquement."):REPORT;
            for(int i=Math.max(0,lines.size()-max);i<lines.size();i++) {
                String s=lines.get(i);
                graphics.drawString(font,font.plainSubstrByWidth(s,Math.max(1,width-20)),10,y,
                    s.contains("ignoré")?0xFFCC88:0xDDDDDD,false);
                y+=lineHeight;
            }
            graphics.drawCenteredString(font,"Rapport complet : config/astral-performance/rapport.txt",width/2,height-48,0xAAAAAA);
            graphics.drawCenteredString(font,BUSY.get()?"Installation en cours…":"Redémarrez Minecraft après installation.",width/2,height-37,0xF5D383);
        }
    }
}
