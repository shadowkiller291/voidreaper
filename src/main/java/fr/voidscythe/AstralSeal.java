package fr.voidscythe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** One zero-count particle packet carries the radius, sprite and optional owner.
 * Use the shared per-level allowance even for a crowd of simultaneous casts. */
enum AstralSeal {
    ECLIPSE, SUN, IRON, FAULT;

    void ground(ServerLevel level, Vec3 pos, double radius) {
        send(level, pos, radius, 0);
    }

    void aura(ServerPlayer player, double radius) {
        send(player.serverLevel(), player.position(), radius, player.getId());
    }

    private void send(ServerLevel level, Vec3 pos, double radius, int owner) {
        VoidVisuals.emit(level, VoidParticles.SEAL.get(), pos.x, pos.y + .08, pos.z,
                0, radius, ordinal(), owner, 1);
    }
}
