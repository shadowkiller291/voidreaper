package fr.voidscythe;

final class ChronoRules {
    static final String[] NAMES={"Jikū Danzetsu","Toki Tobashi","Gyakkō","Jikan Teishi"};
    static final String[] CODE={"DDGGD","GGDDG","DGDGGD","GDDGDG"};
    static final int[] COUNT={12,18,24,30}, CD={180,260,700,1100};
    static final String[] GRADE={"PERFECT","NEAR FLAWLESS","GREAT","GOOD","POOR","FAILED"};
    static final float[] POWER={1,.9f,.8f,.65f,.4f,0};
    // Beat times relative to the beginning of a round, in server ticks.
    static int due(int spell,int n){
        int t=20;
        for(int i=0;i<n;i++)t+=10-spell-(i*3/COUNT[spell])+(i%5==2?1:0);
        return Math.round(t*1.2f);
    }
    static double window(int spell){return 4-.5*spell;}
    static boolean correct(int spell,int index,int bits,int button,double elapsed){
        return ((bits>>>index)&1)==button && Math.abs(elapsed-due(spell,index))<=window(spell);
    }
    static int selection(String s){
        if("DGDD".startsWith(s))return s.equals("DGDD")?4:-1;
        for(int i=0;i<4;i++)if(CODE[i].startsWith(s))return CODE[i].equals(s)?i:-1;
        return -2;
    }
}
