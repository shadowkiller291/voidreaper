package fr.voidscythe;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Combos de souris (G = clic gauche, D = clic droit), enchaînés à moins de 0,4 s d'écart :
 *   D, G        -> Ronde des Âmes
 *   G, G, D     -> Fente Abyssale
 *   D, D, G     -> Singularité
 *   G, D, G, D  -> Éclipse du Néant (ultime)
 * La séquence est évaluée quand le joueur arrête de cliquer, pour ne pas confondre D,G avec G,D,G,D.
 */
public final class VoidCombos {
    private static final int GAP_TICKS = 8;

    private static final class Buf {
        final StringBuilder seq = new StringBuilder();
        int stamp;
        CombatCast.Token hand;
    }

    private static final Map<UUID, Buf> BUFS = new HashMap<>();

    private VoidCombos() {}

    public static void clearPlayer(UUID playerId) {
        BUFS.remove(playerId);
    }

    public static void onClick(ServerPlayer p, int button) {
        if (!(p.getMainHandItem().getItem() instanceof VoidScytheItem)) return;
        Buf b = BUFS.computeIfAbsent(p.getUUID(), k -> new Buf());
        if (b.hand==null || !b.hand.valid()){b.seq.setLength(0);b.hand=CombatCast.capture(p);}
        if(b.hand==null)return;
        if (b.seq.length() >= 6) b.seq.setLength(0);
        b.seq.append(button == 0 ? 'G' : 'D');
        final int stamp = ++b.stamp;

        Scheduler.later(GAP_TICKS, () -> {
            if (b.stamp != stamp || b.hand==null || !b.hand.valid()) return; // un clic plus récent a prolongé la séquence
            String s = b.seq.toString();
            b.seq.setLength(0);
            int skill = switch (s) {
                case "DG" -> 0;
                case "GGD" -> 1;
                case "DDG" -> 2;
                case "GDGD" -> 3;
                default -> -1;
            };
            if (skill >= 0 && p.isAlive()) VoidSkills.cast(p, skill);
        });
    }
}
