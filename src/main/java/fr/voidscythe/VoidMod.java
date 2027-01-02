package fr.voidscythe;

import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(VoidMod.MOD_ID)
public class VoidMod {
    public static final String MOD_ID = "voidscythe";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final RegistryObject<Item> GUIDE=ITEMS.register("astral_codex",AstralCodex::new);
    public static final RegistryObject<Item> BLADE=ITEMS.register("final_edge",()->new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.NETHERITE,18,-1.7f,new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> GUN=ITEMS.register("final_pulse",()->new Item(new Item.Properties().durability(1800).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> JIKU=ITEMS.register("jiku_zangetsu",KatanaItem::new);

    // Pas dans l'onglet créatif : exemplaire unique, obtenu avec /voidscythe
    public static final RegistryObject<Item> VOID_SCYTHE = ITEMS.register("void_scythe",
            () -> new VoidScytheItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> ECLIPSE_SCYTHE = ITEMS.register("void_scythe_eclipse",
            () -> new VoidScytheItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> GUNGNIR=ITEMS.register("gungnir",
            () -> new GungnirItem(new Item.Properties().durability(800).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> BERSERKER=ITEMS.register("berserker",
            () -> new BerserkerItem(new Item.Properties().durability(800).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,MOD_ID);
    public static final RegistryObject<EntityType<GungnirProjectile>> GUNGNIR_PROJECTILE=ENTITIES.register("gungnir_projectile",
            () -> EntityType.Builder.<GungnirProjectile>of(GungnirProjectile::new,MobCategory.MISC)
                    .sized(.25f,.25f).clientTrackingRange(10).updateInterval(1).build(MOD_ID+":gungnir_projectile"));

    public VoidMod() {
        yesman.epicfight.world.capabilities.item.WeaponCategory.ENUM_MANAGER.registerEnumCls(MOD_ID, FinalityCategory.class);
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        LegendaryForge.register();
        AstralAltar.BLOCKS.register(bus);AstralAltar.SOUNDS.register(bus);AstralAltar.TYPES.register(bus);
        ITEMS.register(bus);
        DeferredRegister<net.minecraft.world.item.CreativeModeTab> tabs=DeferredRegister.create(
            net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,MOD_ID);
        tabs.register("astral_paradox",()->net.minecraft.world.item.CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.literal("Astral Paradox"))
            .icon(()->new net.minecraft.world.item.ItemStack(JIKU.get()))
            .displayItems((params,out)->{
                out.accept(GUIDE.get());
                out.accept(AstralAltar.ITEM.get());out.accept(AstralAltar.DISC.get());
                out.accept(VOID_SCYTHE.get());
                out.accept(GUNGNIR.get());
                out.accept(BERSERKER.get());
                out.accept(JIKU.get());
                out.accept(BLADE.get());out.accept(GUN.get());
                LegendaryForge.parts.forEach(part->out.accept(part.get()));
            }).build());
        tabs.register(bus);
        ENTITIES.register(bus);
        VoidParticles.TYPES.register(bus);
        AstralEffects.TYPES.register(bus);
        EchoDuVide.install(bus);
        GungnirEpic.install(bus);
        BerserkerEpic.install(bus);
        KatanaEpic.install(bus);
        ModNetwork.register();
    }
}

