package fr.voidscythe;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.UUID;

/** Gungnir, limited administrative distribution; independent of the unique scythe. */
public final class GungnirItem extends SwordItem {
    private static final UUID REACH=UUID.fromString("6fa6cde9-b2e1-4f2e-982c-f746f22f2601");
    private static final UUID SPEED=UUID.fromString("6fa6cde9-b2e1-4f2e-982c-f746f22f2602");
    private static final UUID ARMOR=UUID.fromString("6fa6cde9-b2e1-4f2e-982c-f746f22f2603");
    public GungnirItem(Properties props){super(Tiers.NETHERITE,25,-2.0f,props);}
    @Override public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot,ItemStack stack){
        if(slot!=EquipmentSlot.MAINHAND)return ImmutableMultimap.of();
        return ImmutableMultimap.<Attribute,AttributeModifier>builder()
            .put(Attributes.ATTACK_DAMAGE,new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,"Gungnir damage",29,AttributeModifier.Operation.ADDITION))
            .put(Attributes.ATTACK_SPEED,new AttributeModifier(BASE_ATTACK_SPEED_UUID,"Gungnir cadence",-2,AttributeModifier.Operation.ADDITION))
            .put(ForgeMod.ENTITY_REACH.get(),new AttributeModifier(REACH,"Gungnir melee reach",2,AttributeModifier.Operation.ADDITION))
            .put(Attributes.MOVEMENT_SPEED,new AttributeModifier(SPEED,"Gungnir agility",.08,AttributeModifier.Operation.MULTIPLY_TOTAL))
            .put(Attributes.ARMOR,new AttributeModifier(ARMOR,"Gungnir defense",5,AttributeModifier.Operation.ADDITION)).build();
    }
    @Override public Component getName(ItemStack stack){
        return Component.translatable(getDescriptionId(stack)).withStyle(s->s.withColor(0xFFD36B).withBold(true));
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(player.getItemInHand(hand));
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.BLOCK;}
    @Override public int getUseDuration(ItemStack stack){return 72000;}

    private static Component gold(String s){return Component.literal(s).withStyle(st->st.withColor(0xF5C45A));}
    private static Component muted(String s){return Component.literal(s).withStyle(st->st.withColor(0xC5B28D));}
    @Override public void appendHoverText(ItemStack stack,@Nullable Level level,List<Component> tip,TooltipFlag flag){
        tip.add(gold("Lance d’Odin • LIMITÉE"));
        tip.add(muted("ᚷ  ─── ◈ ───  ᛟ"));
        tip.add(gold("30 dégâts • 37,5 au combo maximal"));
        tip.add(muted("+5 % par impact • max +25 % • décharge au 5e"));
        tip.add(muted("Lancer : 250 blocs max • Durabilité : 800"));
        tip.add(muted("Clic droit maintenu : garde tournoyante"));
        tip.add(muted("Parade au bon moment : contre-attaque frontale"));
        tip.add(gold("⚔  Techniques  |  G = gauche · D = droit"));
        for(int i=0;i<8;i++){
            String key=(i<4?"":"Maj + ")+new String[]{"Z","X","C","V"}[i%4];
            tip.add(muted(GungnirRules.NAMES[i]+"  ["+key+" / "+GungnirRules.COMBOS[i]+"]"));
        }
        tip.add(gold("Innate • Serment des Runes"));
        tip.add(muted(GungnirRules.INNATE_CHARGE+" éliminations • 1 point par mob, quels que soient ses PV"));
        tip.add(muted("100 impacts simultanés • toutes les cibles dans le cône"));
        tip.add(muted("Fracture spatiale : cône de 7,5 blocs • ennemis visibles"));
        tip.add(gold("Souffle de Gungnir"));
        tip.add(muted("Foudre runique à chaque impact • décharge tous les 5 coups."));
        tip.add(muted("Ta propre foudre ne peut ni te blesser ni incendier le terrain."));
        tip.add(muted("ᚷ  ─── ◈ ───  ᛟ"));
        tip.add(muted("Forgée par les fils d’Ivaldi, offerte à Odin."));
        tip.add(muted("Une lance qui poursuit le destin de sa cible."));
    }
}
