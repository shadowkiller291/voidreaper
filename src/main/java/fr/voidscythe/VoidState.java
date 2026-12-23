package fr.voidscythe;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Sauvegarde du monde : propriétaire de l'unique faux + son niveau et son XP (gagnés en tuant des mobs). */
public class VoidState extends SavedData {
    public UUID owner;
    public boolean pending; // la faux doit être rendue à son propriétaire
    public int level = 1;
    public long xp = 0;

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Pending", pending);
        tag.putInt("Level", level);
        tag.putLong("Xp", xp);
        return tag;
    }

    public static VoidState load(CompoundTag tag) {
        VoidState s = new VoidState();
        if (tag.hasUUID("Owner")) s.owner = tag.getUUID("Owner");
        s.pending = tag.getBoolean("Pending");
        s.level = Math.max(1, tag.getInt("Level"));
        s.xp = tag.getLong("Xp");
        return s;
    }

    public static VoidState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(VoidState::load, VoidState::new, "voidscythe");
    }
}
