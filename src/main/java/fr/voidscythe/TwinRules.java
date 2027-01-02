package fr.voidscythe;

/** Pure server clock rules. Button masks: blade 1, gun 2, both 3. */
final class TwinRules {
    static final int WIND=7, FULL=20, LIMIT=46, GAP=24, BUFFER=10;
    static final int LEFT=1, RIGHT=2, BOTH=3, ALTERNATE=4, PRECISION=5, SEQUENCE=6, FINISH=7, COUNTER=8;
    static final String[] NOTES={"","1","2","3","12","1","212","23","4"};
    static final String[] MIX={"112","221","1212","2112","1122"};
    private String chain="";
    private long last=-100;
    int mask,queued,route,index,serial,grade,option,previous,step;
    long pressed,expires,due,resultUntil;
    boolean clean,charging;
    void idle(){mask=queued=0;charging=false;}
    void clear(){idle();route=0;chain="";step=0;previous=0;}
    void resetCombo(){chain="";step=previous=0;}
    int combo(int button,long now){
        if(now-last>GAP)resetCombo();
        last=now;
        if(button==3){resetCombo();return 5;}
        chain+=button;
        if(chain.length()>4)chain=chain.substring(1);
        step=button==previous?(step+1)%5:0;
        previous=button;
        for(int i=MIX.length-1;i>=0;i--)if(chain.endsWith(MIX[i])){
            if(i!=0)resetCombo();
            return i;
        }
        return -1;
    }
    void prompt(int kind,long now){
        if(route!=0||mask!=0||queued!=0)return;
        route=kind;index=grade=0;clean=true;due=now+14;serial++;
    }
    int note(){return route==0?0:NOTES[route].charAt(index)-'0';}
    int resolve(int value,long now){
        option=value;grade=clean?2:1;route=0;resultUntil=now+18;return grade;
    }
    int fail(long now){route=0;grade=-1;resultUntil=now+16;return -1;}
    int answer(int value,long now,int token){
        if(route==0||token!=serial)return 0;
        if(now<due-12)return 0;
        if(now>due+14||(note()!=4&&note()!=value))return fail(now);
        clean&=now>=due-3&&now<=due+5;
        if(++index==NOTES[route].length())return resolve(value,now);
        due=now+12;serial++;
        return 0;
    }
    void queue(int value,long now){
        if(queued==0||now>expires){queued=value;expires=now+BUFFER;}
    }
    int take(long now){
        int v=now<=expires?queued:0;queued=0;return v;
    }
    int releaseGrade(long held){return held>=17&&held<=23?2:held>=12&&held<=32?1:-1;}
}
