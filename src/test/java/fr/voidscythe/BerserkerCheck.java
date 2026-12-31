package fr.voidscythe;
public final class BerserkerCheck {
    private static void close(float actual,float expected){if(Math.abs(actual-expected)>0.0001f)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        close(BerserkerRules.RUPTURE*30,40.5f);
        close(BerserkerRules.CYCLONE*30*2,48);
        close((BerserkerRules.INNATE[0]+BerserkerRules.INNATE[1]+BerserkerRules.INNATE[2])*30,87);
        int hit=0;for(int i=0;i<4;i++)hit=BerserkerRules.nextFury(hit,false);
        if(hit!=4||BerserkerRules.nextFury(3,true)!=1||BerserkerRules.UNLOCK!=0||BerserkerRules.INNATE_CHARGE!=360||
           BerserkerRules.INNATE_TICKS<36||BerserkerRules.COOLDOWN[0]!=240||BerserkerRules.COOLDOWN[1]!=360||BerserkerRules.COOLDOWN[2]!=560)
            throw new AssertionError("incorrect timing or charge");
        close(30*BerserkerGuardRules.COUNTER_DAMAGE,39);
        close(20*BerserkerGuardRules.BLOCK_DAMAGE,7);
        if(!BerserkerGuardRules.perfect(7)||BerserkerGuardRules.perfect(8)||BerserkerGuardRules.perfect(-1)
           ||!BerserkerGuardRules.facing(.9)||BerserkerGuardRules.facing(-.9)
           ||BerserkerGuardRules.spend(20,24)!=0)throw new AssertionError("incorrect guard timing/cost");
        System.out.println("Berserker new mechanics and guard checks passed");
    }
}
