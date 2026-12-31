package fr.voidscythe;
/** Pure mechanics, shared with the release validation. */
final class BerserkerRules {
    static final int UNLOCK=50, BLEED_PULSES=5, BLEED_INTERVAL=40, RAGE_DURATION=160;
    static final int[] COOLDOWN={300,400,600};
    static final float BLEED_CHANCE=.20f, BLEED_TOTAL=.05f, LIFESTEAL=.05f, RAGE_DAMAGE=1.30f;
    static final float ASSAULT=1.25f, DEVASTATION=1.50f, INNATE=1.65f;
    static final int INNATE_CHARGE=600;
    static float bleedPulse(float maxHealth){return Math.max(0,maxHealth)*BLEED_TOTAL/BLEED_PULSES;}
    static float heal(float damage,float health){return Math.max(0,Math.min(damage,health))*LIFESTEAL;}
    private BerserkerRules(){}
}
