package fr.voidscythe;

/** Pure rules also exercised by CI, independent of Minecraft runtime. */
final class GungnirRules {
    static final String[] NAMES={"Lancer Divin","Frappe d’Odin","Saut Astral","Tempête d’Asgard","Œil d’Odin","Frappe Percutante","Courroux d’Asgard","Bénédiction d’Odin"};
    static final String[] COMBOS={"GD","GGD","DG","DDG","DGD","GDG","GGDD","DDGG"};
    static final int[] COOLDOWN={160,100,100,200,240,160,440,400};
    static final int INNATE_HITS=100;
    static final int INNATE_CHARGE=1000;
    /** One elimination is one point; damage never enters this calculation. */
    static float killCharge(float previous){return Math.min(INNATE_CHARGE,Math.max(0,previous)+1f);}
    static final double INNATE_RANGE=7.5;
    // Aim cone: generous melee width near the grip, narrowing angularly at distance.
    static boolean fractureCone(double forward,double lateralSquared,double distanceSquared){
        return forward>=-.25 && distanceSquared<=INNATE_RANGE*INNATE_RANGE && lateralSquared<=Math.pow(1.05+Math.max(0,forward)*.57,2);
    }
    static final int RANGE=250, WINDOW=8, RESET=60, MAX_STACK=5;
    static int skill(String s){for(int i=0;i<COMBOS.length;i++)if(COMBOS[i].equals(s))return i;return -1;}
    static float multiplier(int combo){return 1f+.05f*Math.max(0,Math.min(MAX_STACK,combo));}
    private GungnirRules(){}
}
