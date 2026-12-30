package fr.voidscythe;

/** Pure shared combat rules. Explicit attacks may hit neutral creatures; area effects may not. */
final class CombatPolicy {
    private CombatPolicy() {}
    static boolean direct(boolean self, boolean alive, boolean allied, boolean owned,
                          boolean player, boolean pvpAllowed, boolean spectator) {
        return !self && alive && !allied && !owned && (!player || (pvpAllowed && !spectator));
    }
    static boolean area(boolean direct, boolean player, boolean hostile, boolean provoked) {
        return direct && (player || hostile || provoked);
    }
    static int sharedStrikeLimit(boolean scythe, boolean spear) {
        return scythe ? 6 : spear ? Integer.MAX_VALUE : 0;
    }
}
