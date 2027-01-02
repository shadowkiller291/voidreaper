package fr.voidscythe;

public final class TwinRulesCheck {
    public static void main(String[] args){
        for(int i=0;i<5;i++){
            TwinRules r=new TwinRules();
            int result=-1;long t=0;
            for(char c:TwinRules.MIX[i].toCharArray())result=r.combo(c-'0',t+=8);
            assert result==i;
        }
        TwinRules r=new TwinRules();
        assert r.combo(3,0)==5;
        for(int i=0;i<10;i++){assert r.combo(1,10*i)==-1;assert r.step==i%5;}
        assert r.combo(2,118)==-1;
        r.queue(1,10);r.queue(2,12);assert r.take(20)==1;assert r.take(20)==0;
        r.queue(2,100);assert r.take(111)==0;
        for(int kind=1;kind<=8;kind++){
            r.prompt(kind,100);
            int token=r.serial;
            assert r.answer(1,114,token-1)==0;
            while(r.route!=0){
                int note=r.note();
                int grade=r.answer(note==4?3:note,r.due+4,r.serial);
                assert grade==(r.route==0?2:0);
            }
            assert r.answer(1,114,token)==0;
        }
        r.prompt(1,0);assert r.answer(2,14,r.serial)==-1;
        r.prompt(1,0);assert r.answer(1,28,r.serial)==1;
        r.prompt(1,0);assert r.answer(1,29,r.serial)==-1;
        r.prompt(1,0);assert r.answer(1,1,r.serial)==0;
        r.clear();assert r.route==0&&r.mask==0&&r.queued==0;
        for(int h=7;h<=46;h++)assert r.releaseGrade(h)==(h>=17&&h<=23?2:h>=12&&h<=32?1:-1);
        System.out.println("Twin input, combos, QTE tokens, timing and cleanup passed");
    }
}
