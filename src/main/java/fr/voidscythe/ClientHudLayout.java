package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;

/** Local client configuration only. No I/O in the hotbar rendering loop after load. */
final class ClientHudLayout {
    private static final String[] KEYS={"scythe","gungnir","berserker"};
    private static final HudPlacement.Position[] POS=new HudPlacement.Position[3];
    private static boolean loaded,dirty;
    private static Path file(){return FMLPaths.CONFIGDIR.get().resolve("astralparadox-hud.properties");}
    private static void load(){
        if(loaded)return;
        loaded=true;
        Path f=file();
        if(!Files.isRegularFile(f))return;
        Properties p=new Properties();
        try(var in=Files.newInputStream(f)){
            p.load(in);
            for(int i=0;i<KEYS.length;i++){
                try{
                    double x=Double.parseDouble(p.getProperty(KEYS[i]+".x","NaN"));
                    double y=Double.parseDouble(p.getProperty(KEYS[i]+".y","NaN"));
                    if(Double.isFinite(x)&&Double.isFinite(y))POS[i]=new HudPlacement.Position(x,y);
                }catch(NumberFormatException ignored){}
            }
        }catch(IOException|IllegalArgumentException ex){LogUtils.getLogger().warn("Could not load Astral Paradox HUD layout",ex);}
    }
    static HudPlacement.Position get(boolean spear){return get(spear?1:0);}
    static HudPlacement.Position get(int kind){load();return POS[kind];}
    static void set(boolean spear,HudPlacement.Position pos){set(spear?1:0,pos);}
    static void set(int kind,HudPlacement.Position pos){load();POS[kind]=pos;dirty=true;}
    static void reset(){set(false,null);set(true,null);set(2,null);save();}
    static void save(){
        if(!dirty)return;
        Path f=file(),tmp=f.resolveSibling(f.getFileName()+".tmp");
        Properties p=new Properties();
        for(int i=0;i<KEYS.length;i++)if(POS[i]!=null){
            p.setProperty(KEYS[i]+".x",Double.toString(POS[i].x()));
            p.setProperty(KEYS[i]+".y",Double.toString(POS[i].y()));
        }
        try{
            Files.createDirectories(f.getParent());
            try(var out=Files.newOutputStream(tmp)){p.store(out,"Astral Paradox cooldown HUD positions");}
            try{Files.move(tmp,f,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING);}
            dirty=false;
        }catch(IOException ex){LogUtils.getLogger().warn("Could not save Astral Paradox HUD layout",ex);}
    }
    private ClientHudLayout(){}
}
