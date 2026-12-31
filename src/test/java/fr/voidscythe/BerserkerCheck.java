package fr.voidscythe;
public final class BerserkerCheck {
    private static void close(float actual,float expected){if(Math.abs(actual-expected)>0.0001f)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        close(BerserkerRules.heal(30,100),1.5f);
        close(BerserkerRules.heal(100,4),.2f);
        close(BerserkerRules.heal(-1,30),0);
        close(BerserkerRules.bleedPulse(500)*BerserkerRules.BLEED_PULSES,25);
        close(BerserkerRules.bleedPulse(20)*BerserkerRules.BLEED_PULSES,1);
        close(30*BerserkerRules.ASSAULT,37.5f);
        close(30*BerserkerRules.DEVASTATION,45);
        close(30*BerserkerRules.RAGE_DAMAGE,39);
        close(30*BerserkerRules.INNATE,49.5f);
        if(BerserkerRules.BLEED_PULSES*BerserkerRules.BLEED_INTERVAL!=200||
           BerserkerRules.RAGE_DURATION!=160||BerserkerRules.COOLDOWN[0]!=300||
           BerserkerRules.COOLDOWN[1]!=400||BerserkerRules.COOLDOWN[2]!=600||
           BerserkerRules.UNLOCK!=50)throw new AssertionError("incorrect timing");
        close(30*BerserkerGuardRules.COUNTER_DAMAGE,39);
        close(20*BerserkerGuardRules.BLOCK_DAMAGE,7);
        if(!BerserkerGuardRules.perfect(7)||BerserkerGuardRules.perfect(8)||BerserkerGuardRules.perfect(-1)
           ||!BerserkerGuardRules.facing(.9)||BerserkerGuardRules.facing(-.9)
           ||BerserkerGuardRules.spend(20,24)!=0)throw new AssertionError("incorrect guard timing/cost");
        System.out.println("Berserker mechanics and guard checks passed");
    }
}
