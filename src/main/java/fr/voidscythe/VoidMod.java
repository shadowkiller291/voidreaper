package fr.voidscythe;

import net.minecraft.world.item.Item;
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

    // Pas dans l'onglet créatif : exemplaire unique, obtenu avec /voidscythe
    public static final RegistryObject<Item> VOID_SCYTHE = ITEMS.register("void_scythe",
            () -> new VoidScytheItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> ECLIPSE_SCYTHE = ITEMS.register("void_scythe_eclipse",
            () -> new VoidScytheItem(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    public VoidMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        VoidParticles.TYPES.register(bus);
        EchoDuVide.install(bus);
        ModNetwork.register();
    }
}

