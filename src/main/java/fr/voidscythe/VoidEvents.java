package fr.voidscythe;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VoidMod.MOD_ID)
public final class VoidEvents {
    private VoidEvents() {}

    private static boolean holding(Player p) {
        return p.getMainHandItem().getItem() instanceof VoidScytheItem;
    }

    private static int tier(Player p) {
        return VoidScytheItem.getTier(VoidScytheItem.getLevel(p.getMainHandItem()));
    }

    private static boolean hasScythe(Player p) {
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof VoidScytheItem) return true;
        for (ItemStack s : p.getInventory().offhand) if (s.getItem() instanceof VoidScytheItem) return true;
        for (ItemStack s : p.getInventory().armor) if (s.getItem() instanceof VoidScytheItem) return true;
        return false;
    }

    // ---- tick serveur : planificateur + retour de la faux à son propriétaire ----
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Scheduler.tick();
        MinecraftServer server = e.getServer();
        if (server == null || server.getTickCount() % 40 != 0) return;
        VoidState st = VoidState.get(server);
        if (!st.pending || st.owner == null) return;
        ServerPlayer p = server.getPlayerList().getPlayer(st.owner);
        if (p == null || !p.isAlive()) return;
        if (hasScythe(p)) {
            st.pending = false;
            st.setDirty();
        } else if (p.getInventory().add(new ItemStack(VoidMod.VOID_SCYTHE.get()))) {
            st.pending = false;
            st.setDirty();
            p.displayClientMessage(Component.literal("Le néant te rend ce qui t'appartient..."), true);
        }
    }

    // ---- impossible de la jeter / de la perdre ----
    @SubscribeEvent
    public static void onItemEntityJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel lv)) return;
        if (!(e.getEntity() instanceof ItemEntity ie)) return;
        if (!(ie.getItem().getItem() instanceof VoidScytheItem)) return;
        MinecraftServer server = lv.getServer();
        VoidState st = VoidState.get(server);
        if (st.owner == null) return; // pas d'exemplaire "officiel" enregistré
        e.setCanceled(true);
        st.pending = true;
        st.setDirty();
    }

    // ---- esquive ----
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !holding(p)) return;
        if (e.getSource().getEntity() == null) return;
        float chance = 0.10f + (tier(p) >= 4 ? 0.05f : 0f);
        if (p.getRandom().nextFloat() < chance) {
            e.setCanceled(true);
            p.displayClientMessage(Component.literal("✦ Pas de Spectre ✦"), true);
            p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 20, 0.4, 0.6, 0.4, 0.1);
        }
    }

    // ---- garde du néant : -50 % de dégâts quand on garde la faux ----
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.isUsingItem() && p.getUseItem().getItem() instanceof VoidScytheItem) {
            e.setAmount(e.getAmount() * 0.5f);
        }
    }

    // ---- palier 1 : vol de vie ----
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && holding(p) && tier(p) >= 1) {
            p.heal(e.getAmount() * 0.05f);
        }
    }

    // ---- palier 5 : pas de dégâts de chute ----
    @SubscribeEvent
    public static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && holding(p) && tier(p) >= 5) {
            e.setDamageMultiplier(0f);
        }
    }

    // ---- effets passifs des paliers ----
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 20 != 0 || !holding(p)) return;
        int t = tier(p);
        if (t >= 3) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false, false));
        if (t >= 5) p.removeEffect(MobEffects.WITHER);
        if (t >= 6) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, false));
        if (t >= 8) {
            for (Monster m : p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(6.0))) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, true, false));
            }
        }
    }

    // ---- /voidscythe : donne l'unique exemplaire (op niveau 2) ----
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("voidscythe")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    VoidState st = VoidState.get(ctx.getSource().getServer());
                    boolean first = st.owner == null;
                    boolean recover = p.getUUID().equals(st.owner) && !hasScythe(p);
                    if (first || recover) {
                        st.owner = p.getUUID();
                        st.pending = false;
                        st.setDirty();
                        ItemStack stack = new ItemStack(VoidMod.VOID_SCYTHE.get());
                        if (!p.getInventory().add(stack)) {
                            st.pending = true; // sera rendue dès qu'il y aura de la place
                            st.setDirty();
                        }
                        return Command.SINGLE_SUCCESS;
                    }
                    ctx.getSource().sendFailure(Component.literal("Il n'existe qu'une seule Voidreaper. Le néant ne se partage pas."));
                    return 0;
                }));
    }
}
