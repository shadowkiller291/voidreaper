package fr.voidscythe;

/**
 * Local, adaptive quality for VoidReaper effects only. No global setting changes.
 * A slow frame lowers decorative particle density; sustained recovery restores it.
 * Separate budgets ensure hits and shockwaves do not get crowded out by sparks.
 */
final class VoidFxBudget {
    private static final int[] SPARK_SPAWN={40,18,8}, LARGE_SPAWN={12,8,4};
    private static final int[] BOLT_SPAWN={16,10,5}, BOLT_DRAW={32,18,8};
    private static final int[] SPARK_DRAW={180,72,30}, LARGE_DRAW={36,18,9};
    private static final double[] SPARK_DISTANCE={28,20,12}, LARGE_DISTANCE={32,24,16};
    private int tier, slowFrames, goodFrames, sparkSpawn, largeSpawn, boltSpawn, sparkDraw, largeDraw, boltDraw;
    private double frameMs=16.7;
    private long lastFrame;

    int tier(){return tier;}

    void reset() {
        tier=slowFrames=goodFrames=0;
        frameMs=16.7;
        lastFrame=0;
        tick();
        sparkDraw=largeDraw=boltDraw=0;
    }

    void tick(){sparkSpawn=largeSpawn=boltSpawn=0;}

    void frame(long now) {
        sparkDraw=largeDraw=boltDraw=0;
        long elapsed=now-lastFrame;
        lastFrame=now;
        if(elapsed<=0 || elapsed>250_000_000L){slowFrames=goodFrames=0;return;}
        double measured=elapsed/1_000_000.0;
        frameMs+=.14*(measured-frameMs);
        int desired=frameMs>30 ? 2 : frameMs>21 ? 1 : 0;
        if(desired>tier){
            goodFrames=0;
            if(++slowFrames>=8){tier=desired;slowFrames=0;}
        }else{
            slowFrames=0;
            // Hysteresis prevents flickering quality when frame time straddles a threshold.
            boolean recover=tier==2 ? frameMs<24 : tier==1 && frameMs<17.5;
            if(recover){if(++goodFrames>=90){tier--;goodFrames=0;}}
            else goodFrames=0;
        }
    }

    boolean visible(int kind,double distanceSquared,double radius){
        double range=(kind==1||kind==3) ? LARGE_DISTANCE[tier]+Math.min(14,Math.abs(radius)) : SPARK_DISTANCE[tier];
        return distanceSquared<=range*range && (kind==1 || kind==3 || distanceSquared>=1.6);
    }

    boolean spawn(int kind,double distanceSquared,double radius) {
        if(!visible(kind,distanceSquared,radius))return false;
        if(kind==3){
            if(boltSpawn>=BOLT_SPAWN[tier])return false;
            boltSpawn++;
        }else if(kind==0){
            if(sparkSpawn>=SPARK_SPAWN[tier])return false;
            sparkSpawn++;
        }else{
            if(largeSpawn>=LARGE_SPAWN[tier])return false;
            largeSpawn++;
        }
        return true;
    }

    boolean draw(int kind,double distanceSquared,double radius) {
        if(!visible(kind,distanceSquared,radius))return false;
        if(kind==3){
            if(boltDraw>=BOLT_DRAW[tier])return false;
            boltDraw++;
        }else if(kind==0){
            if(sparkDraw>=SPARK_DRAW[tier])return false;
            sparkDraw++;
        }else{
            if(largeDraw>=LARGE_DRAW[tier])return false;
            largeDraw++;
        }
        return true;
    }

    int lifetime(int kind) {
        return kind==1 ? 8-tier : kind==2 ? 5 : 5-tier;
    }
}
