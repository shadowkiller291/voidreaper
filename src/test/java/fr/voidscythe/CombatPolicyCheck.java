package fr.voidscythe;

/** Standalone checks, executable without a Minecraft installation. */
public final class CombatPolicyCheck {
    public static void main(String[] args) {
        assert CombatPolicy.direct(false,true,false,false,false,false,false);
        assert !CombatPolicy.direct(true,true,false,false,false,false,false);
        assert !CombatPolicy.direct(false,false,false,false,false,false,false);
        assert !CombatPolicy.direct(false,true,true,false,false,true,false);
        assert !CombatPolicy.direct(false,true,false,true,false,true,false);
        assert !CombatPolicy.direct(false,true,false,false,true,false,false);
        assert !CombatPolicy.direct(false,true,false,false,true,true,true);
        assert CombatPolicy.direct(false,true,false,false,true,true,false);
        assert !CombatPolicy.area(true,false,false,false);
        assert CombatPolicy.area(true,false,true,false);
        assert CombatPolicy.area(true,false,false,true);
        assert CombatPolicy.area(true,true,false,false);
        assert !CombatPolicy.area(false,true,true,true);
        assert CombatPolicy.sharedStrikeLimit(true,false)==6;
        assert CombatPolicy.sharedStrikeLimit(false,true)==Integer.MAX_VALUE;
        assert CombatPolicy.sharedStrikeLimit(false,false)==0;
        VoidFxBudget fx=new VoidFxBudget();
        for(int i=0;i<16;i++)assert fx.spawn(3,10,5.5);
        assert !fx.spawn(3,10,5.5);
        // Lightning cannot reserve a slot needed by the innate or the void shockwaves.
        for(int i=0;i<12;i++)assert fx.spawn(1,10,4);
        assert !fx.spawn(1,10,4);
        fx.tick();assert fx.spawn(3,10,5.5);assert fx.spawn(1,10,4);
        for(int i=0;i<32;i++)assert fx.draw(3,10,5.5);
        assert !fx.draw(3,10,5.5);assert fx.draw(1,10,4);
        System.out.println("Shared PvP, alliances, hostile-only AoE, target limits, independent lightning budget OK");
    }
}
