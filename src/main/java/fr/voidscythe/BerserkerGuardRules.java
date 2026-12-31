package fr.voidscythe;
/** Independent guard balance, tested without launching the client. */
final class BerserkerGuardRules {
    static final int WINDOW=7, LEASE=15, RECOVERY=22, MAX_GUARD=100, PARRY_COST=18, BLOCK_COST=24;
    static final float BLOCK_DAMAGE=.35f, COUNTER_DAMAGE=1.30f;
    static boolean facing(double dot){return dot>.25;}
    static boolean perfect(long age){return age>=0&&age<=WINDOW;}
    static int spend(int stamina,int amount){return Math.max(0,stamina-amount);}
    private BerserkerGuardRules(){}
}
