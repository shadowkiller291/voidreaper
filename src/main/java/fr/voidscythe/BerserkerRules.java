package fr.voidscythe;
/** Independent Berserker combat balance. Values shared by HUD and native phases. */
final class BerserkerRules {
    static final int UNLOCK=0, INNATE_CHARGE=360, INNATE_TICKS=39;
    static final int[] COOLDOWN={240,360,560};
    static final int FURY_HITS=4, FURY_WINDOW=120, FURY_RECOVERY=30, VOW_DURATION=120;
    static final float FURY_HEAL=2f, RUPTURE=1.35f, CYCLONE=.80f, VOW_DAMAGE=1.15f;
    static final float[] INNATE={.75f,.85f,1.30f};
    static final int FURY_GUARD=12, VOW_GUARD=35;
    static int nextFury(int hits,boolean expired){return Math.min(FURY_HITS,(expired?0:hits)+1);}
    private BerserkerRules(){}
}
