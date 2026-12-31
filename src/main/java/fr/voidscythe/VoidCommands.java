package fr.voidscythe;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidCommands {
    private VoidCommands() {}

    /** /voidlevel <1-200> : fixe le niveau de la faux (test, op niveau 2). */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("berserker")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    var p=ctx.getSource().getPlayerOrException();
                    if(!p.getInventory().add(new net.minecraft.world.item.ItemStack(VoidMod.BERSERKER.get()))){
                        ctx.getSource().sendFailure(Component.literal("Inventaire plein."));return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Berserker • exemplaire attribué."),true);
                    return Command.SINGLE_SUCCESS;
                }));
        e.getDispatcher().register(Commands.literal("gungnir")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    var p=ctx.getSource().getPlayerOrException();
                    var stack=new net.minecraft.world.item.ItemStack(VoidMod.GUNGNIR.get());
                    if(!p.getInventory().add(stack)){
                        ctx.getSource().sendFailure(Component.literal("Inventaire plein."));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Gungnir • exemplaire attribué."),true);
                    return Command.SINGLE_SUCCESS;
                }));
        e.getDispatcher().register(Commands.literal("voidlevel")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("niveau", IntegerArgumentType.integer(1, VoidScytheItem.MAX_LEVEL))
                        .executes(ctx -> {
                            int n = IntegerArgumentType.getInteger(ctx, "niveau");
                            VoidState st = VoidState.get(ctx.getSource().getServer());
                            st.level = n;
                            st.xp = 0;
                            st.setDirty();
                            ctx.getSource().sendSuccess(() -> Component.literal("Niveau de Mukyoku Shin'en : " + n), true);
                            return Command.SINGLE_SUCCESS;
                        })));
    }
}
