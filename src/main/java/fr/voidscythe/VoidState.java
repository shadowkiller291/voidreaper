package fr.voidscythe;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Sauvegarde du monde : propriétaire de l'unique exemplaire de la faux. */
public class VoidState extends SavedData {
    public UUID owner;
    public boolean pending; // la faux doit être rendue à son propriétaire

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Pending", pending);
        return tag;
    }

    public static VoidState load(CompoundTag tag) {
        VoidState s = new VoidState();
        if (tag.hasUUID("Owner")) s.owner = tag.getUUID("Owner");
        s.pending = tag.getBoolean("Pending");
        return s;
    }

    public static VoidState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(VoidState::load, VoidState::new, "voidscythe");
    }
}
