package fr.voidscythe;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/** Server-only. Capture the count before Epic Fight debits the innate slot.
 * Only queue the follow-up if the original cast actually plays to recovery. */
final class EchoFinisher {
    private static final String EF = "yesman.epicfight.";
    private static final String ID = VoidMod.MOD_ID + ":echo_du_vide";
    private static final Logger LOG = LogUtils.getLogger();
    private static final UUID KEY = UUID.fromString("27d801cd-d9ce-4a14-accd-c352d83163e2");
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static Api api;
    static record Charge(int stacks,float resource){}
    private record Pending(ItemStack item,Charge charge,long expires){}
    private static final Map<ServerPlayer,Pending> TRANSFERS=new WeakHashMap<>();

    /** Capture only the active Echo slot; never copy Gungnir or another weapon's charge. */
    static Charge captureCharge(ServerPlayer player){
        if(api==null||!player.isAlive())return null;
        try{
            Object patch=api.patch.invoke(null,player,api.player);
            if(patch==null)return null;
            Object slot=api.getSlot.invoke(patch,api.innate);
            return slot!=null&&api.isEcho(slot)?new Charge((int)api.getStack.invoke(slot),(float)api.getResource.invoke(slot)):null;
        }catch(ReflectiveOperationException|RuntimeException ex){LOG.warn("Cannot capture Echo charge",ex);return null;}
    }
    static record HudCharge(int stacks,int max,int resource,int capacity){}
    static HudCharge hudCharge(ServerPlayer player,boolean spear){return hudCharge(player,spear?1:0);}
    static HudCharge hudCharge(ServerPlayer player,int kind){
        if(api==null)return null;
        try{
            Object patch=api.patch.invoke(null,player,api.player);
            if(patch==null)return null;
            Object slot=api.getSlot.invoke(patch,api.innate);
            if(slot==null||(boolean)api.disabled.invoke(slot))return null;
            Object skill=api.getSkill.invoke(slot);
            if(skill==null||!(kind==2?BerserkerEpic.ID:kind==1?GungnirEpic.ID:ID).equals(String.valueOf(api.id.invoke(skill))))return null;
            return new HudCharge((int)api.getStack.invoke(slot),(int)api.max.invoke(skill),
                    Math.round((float)api.getResource.invoke(slot)),Math.round((float)api.getMaxResource.invoke(slot)));
        }catch(ReflectiveOperationException|RuntimeException ex){return null;}
    }
    static void transferCharge(ServerPlayer p,ItemStack replacement,Charge charge){
        if(charge!=null)TRANSFERS.put(p,new Pending(replacement,charge,CombatCast.now(p)+20));
    }
    private static void replaceTransfer(ServerPlayer p,ItemStack previous,ItemStack replacement){
        Pending pending=TRANSFERS.get(p);
        if(pending!=null&&pending.item()==previous)TRANSFERS.put(p,new Pending(replacement,pending.charge(),pending.expires()));
    }
    static void clearPlayer(ServerPlayer p){TRANSFERS.remove(p);STATES.remove(p);}

    private static boolean unavailable;

    private EchoFinisher() {}

    static boolean claimSpearContact(ServerPlayer p){
        State state=STATES.get(p);
        if(state==null||!state.spearCast||state.innateCast==null||!state.innateCast.valid())return false;
        state.innateCast=null;
        return true;
    }

    static int charges(ServerPlayer p) {
        State state = STATES.get(p);
        return state == null ? 0 : Math.max(0, Math.min(10, state.count));
    }

    private static final class State {
        int count = -1;
        int remaining;
        boolean playing;
        boolean reportError;
        int retry;
        boolean synced;
        int cooldown;
        CombatCast.Token innateCast;
        boolean spearCast;
    }

    private static final class Api {
        private static Class<?> type(String path) throws ClassNotFoundException {
            return Class.forName(EF + path);
        }
        final Class<?> player = type("world.capabilities.entitypatch.player.ServerPlayerPatch");
        final Class<?> slot = type("skill.SkillSlot");
        final Object innate = type("skill.SkillSlots").getField("WEAPON_INNATE").get(null);
        final Class<?> container = type("skill.SkillContainer");
        final Class<?> listener = type("world.entity.eventlistener.PlayerEventListener");
        final Class<?> eventType = type("world.entity.eventlistener.PlayerEventListener$EventType");
        final Object cast = eventType.getField("SKILL_CAST_EVENT").get(null);
        final Class<?> asset = type("api.asset.AssetAccessor");
        final Class<?> timeline = type("api.animation.AnimationPlayer");
        final Method patch = type("world.capabilities.EpicFightCapabilities").getMethod("getEntityPatch", Entity.class, Class.class);
        final Method getSlot = player.getMethod("getSkill", slot);
        final Method getSkill = container.getMethod("getSkill");
        final Class<?> capability = type("world.capabilities.item.CapabilityItem");
        final Class<?> patchType = type("world.capabilities.entitypatch.player.PlayerPatch");
        final Method registered = type("api.data.reloader.SkillManager").getMethod("getSkill", String.class);
        final Method capabilityOf = type("world.capabilities.EpicFightCapabilities")
                .getMethod("getItemStackCapability", ItemStack.class);
        final Method bound = capability.getMethod("getInnateSkill", patchType, ItemStack.class);
        final Method equip = capability.getMethod("changeWeaponInnateSkill", patchType, ItemStack.class);
        final Method disabled = container.getMethod("isDisabled");
        final Method getStack = container.getMethod("getStack");
        final Method getResource = container.getMethod("getResource");
        final Method getMaxResource = container.getMethod("getMaxResource");
        final Method stackSync = type("skill.Skill").getMethod("setStackSynchronize",container,int.class);
        final Method resourceSync = type("skill.Skill").getMethod("setConsumptionSynchronize",container,float.class);
        final Class<?> castEvent=type("world.entity.eventlistener.SkillCastEvent");
        final Method cancelCast=castEvent.getMethod("setCanceled",boolean.class);
        final Method executable=castEvent.getMethod("isExecutable");
        final Method canceled=castEvent.getMethod("isCanceled");

        final Method id = type("skill.Skill").getMethod("getRegistryName");
        final Method max = type("skill.Skill").getMethod("getMaxStack");
        final Method getListener = player.getMethod("getEventListener");
        final Method subscribe = listener.getMethod("addEventListener", eventType, UUID.class, Consumer.class);
        final Method castSlot = type("world.entity.eventlistener.SkillCastEvent").getMethod("getSkillContainer");
        final Method animator = player.getMethod("getAnimator");
        final Method playback = type("api.animation.Animator").getMethod("getPlayerFor", asset);
        final Method current = timeline.getMethod("getAnimation");
        final Method elapsed = timeline.getMethod("getElapsedTime");
        final Method lookup = type("api.animation.AnimationManager").getMethod("byKey", String.class);
        final Method reserve = player.getMethod("reserveAnimation", asset);
        Api() throws ReflectiveOperationException {}

        boolean isEcho(Object equipped) throws ReflectiveOperationException {
            Object skill = getSkill.invoke(equipped);
            return skill != null && ID.equals(String.valueOf(id.invoke(skill)));
        }

        void listen(ServerPlayer owner, Object patchObject, State state) throws ReflectiveOperationException {
            Consumer<Object> onCast = event -> {
                try {
                    Object equipped = castSlot.invoke(event);
                    Object skill=getSkill.invoke(equipped);
                    if(skill==null)return;
                    String skillId=String.valueOf(id.invoke(skill));
                    if(KatanaEpic.ID.equals(skillId)){
                        if(!ChronoCombat.held(owner) || Temporal.charges(owner)<5 || ChronoCombat.casting(owner)){
                            cancelCast.invoke(event,true);
                            owner.displayClientMessage(Component.translatable("tooltip.voidscythe.jiku.charges",Temporal.charges(owner)),true);
                        }
                        return;
                    }
                    boolean echo=ID.equals(skillId), spear=GungnirEpic.ID.equals(skillId);
                    boolean axe=BerserkerEpic.ID.equals(skillId);
                    if(axe){
                        if((boolean)canceled.invoke(event))return;
                        if(!(owner.getMainHandItem().getItem() instanceof BerserkerItem)){cancelCast.invoke(event,true);return;}
                        if(owner.experienceLevel<BerserkerRules.UNLOCK||CombatCast.busy(owner)||BerserkerGuard.blocking(owner)){
                            cancelCast.invoke(event,true);return;
                        }
                        if(!(boolean)executable.invoke(event)||((int)getStack.invoke(equipped)<=0&&!owner.isCreative()))return;
                        if(CombatCast.start(owner,BerserkerRules.INNATE_TICKS)==null)cancelCast.invoke(event,true);
                        return;
                    }
                    if((!echo&&!spear) || (echo&&!(owner.getMainHandItem().getItem() instanceof VoidScytheItem))
                            || (spear&&!(owner.getMainHandItem().getItem() instanceof GungnirItem)))return;
                    if((boolean)canceled.invoke(event))return;
                    if(CombatCast.busy(owner)||TRANSFERS.containsKey(owner)){
                        cancelCast.invoke(event,true);return;
                    }
                    int stacks=(int)getStack.invoke(equipped);
                    if(!(boolean)executable.invoke(event)|| (stacks<=0&&!owner.isCreative()))return;
                    // Keep the manual casts and the two native innates mutually exclusive.
                    CombatCast.Token token=CombatCast.start(owner,echo?(stacks==10?96:72):17);
                    if(token==null){cancelCast.invoke(event,true);return;}
                    state.playing=false;state.remaining=0;
                    state.innateCast=token;state.spearCast=spear;
                    state.remaining=echo&&stacks==10?78:0;
                } catch (ReflectiveOperationException ex) {
                    state.remaining = 0;
                    LOG.error("Cannot read Echo cast", ex);
                }
            };
            Object bus = getListener.invoke(patchObject);
            subscribe.invoke(bus, cast, KEY, onCast);
            listenForHits(owner, patchObject, bus);
        }

        // Epic Fight 20.15.5 adds attack damage at priority 10. Only mask
        // the basic flag around that callback, never change actual damage.
        void listenForHits(ServerPlayer owner, Object patchObject, Object bus)
                throws ReflectiveOperationException {
            Object damage = eventType.getField("DEAL_DAMAGE_EVENT_DAMAGE").get(null);
            Class<?> hit = type("world.entity.eventlistener.DealDamageEvent$Damage");
            Class<?> source = type("world.damagesource.EpicFightDamageSource");
            Method damageSource = hit.getMethod("getDamageSource");
            Method amount = hit.getMethod("getAttackDamage");
            Method basic = source.getMethod("isBasicAttack");
            Method mark = source.getMethod("setBasicAttack", boolean.class);
            Method resource = container.getMethod("getResource");
            Method full = container.getMethod("isFull");
            Method charge = type("skill.Skill").getMethod("setConsumptionSynchronize", container, float.class);
            Method add = listener.getMethod("addEventListener", eventType, UUID.class, Consumer.class, int.class);
            Map<Object,Object> pending = new java.util.IdentityHashMap<>();
            Consumer<Object> before = event -> {
                if (!(owner.getMainHandItem().getItem() instanceof VoidScytheItem)) return;
                try {
                    Object src = damageSource.invoke(event);
                    Object slotNow = getSlot.invoke(patchObject, innate);
                    if (src == null || !(boolean) basic.invoke(src) || slotNow == null || !isEcho(slotNow)) return;
                    mark.invoke(src, false);
                    pending.put(event, src);
                } catch (ReflectiveOperationException ex) {
                    LOG.error("Echo hit filter unavailable", ex);
                }
            };
            Consumer<Object> after = event -> {
                Object src = pending.remove(event);
                if (src == null) return;
                try {
                    mark.invoke(src, true);
                    Object slotNow = getSlot.invoke(patchObject, innate);
                    if (!((float) amount.invoke(event) > 0) || slotNow == null || !isEcho(slotNow)
                            || (boolean) disabled.invoke(slotNow) || (boolean) full.invoke(slotNow)) return;
                    // Reaching the configured threshold increments the stack and resets the gauge.
                    charge.invoke(getSkill.invoke(slotNow), slotNow, (float) resource.invoke(slotNow) + 1f);
                } catch (ReflectiveOperationException ex) {
                    LOG.error("Cannot synchronize Echo hit", ex);
                }
            };
            add.invoke(bus, damage, UUID.fromString("f2f145cd-b366-4ac7-a318-f40b95820109"), after, 9);
            add.invoke(bus, damage, UUID.fromString("f2f145cd-b366-4ac7-a318-f40b95820111"), before, 11);
        }

        // Use the weapon's own binding. A bare setSkill would leave canExecute
        // and basic-attack charge gain broken, and would not notify the client.
        String sync(ServerPlayer p, Object patchObject) throws ReflectiveOperationException {
            Object expected = registered.invoke(null, ID);
            if (expected == null) return "compétence absente du registre";
            if (lookup.invoke(null, VoidMod.MOD_ID + ":biped/skill/echo_agony") == null)
                return "animation introuvable";
            ItemStack held = p.getMainHandItem();
            Object cap = capabilityOf.invoke(null, held);
            if (bound.invoke(cap, patchObject, held) != expected) {
                // Older stacks may retain a capability acquired before a datapack reload.
                ItemStack refreshed = held.copy();
                Object freshCap = capabilityOf.invoke(null, refreshed);
                if (bound.invoke(freshCap, patchObject, refreshed) != expected)
                    return "liaison de la faux absente (" + cap.getClass().getSimpleName() + ")";
                if (!ItemStack.matches(held, refreshed) || p.getMainHandItem() != held)
                    return "objet en cours de changement";
                p.setItemInHand(InteractionHand.MAIN_HAND, refreshed);
                replaceTransfer(p,held,refreshed);
                held = refreshed;
                cap = freshCap;
            }
            equip.invoke(cap, patchObject, held);
            Object slotNow = getSlot.invoke(patchObject, innate);
            if (slotNow == null || getSkill.invoke(slotNow) != expected || (boolean) disabled.invoke(slotNow))
                return "emplacement inactif";
            LOG.info("Astral Paradox 1.2.5: {} equipped and synchronized via {}", ID, cap.getClass().getName());
            return null;
        }

        void restoreTransfer(ServerPlayer p,Object equipped) throws ReflectiveOperationException {
            Pending pending=TRANSFERS.get(p);
            if(pending==null)return;
            if(p.getMainHandItem()!=pending.item() || CombatCast.now(p)>pending.expires()){
                TRANSFERS.remove(p);return;
            }
            if(equipped==null||!isEcho(equipped)||(boolean)disabled.invoke(equipped))return;
            Charge saved=pending.charge();
            int stack=Math.max(0,Math.min(10,saved.stacks()));
            float limit=(float)getMaxResource.invoke(equipped);
            if(limit<=0)return;
            float gauge=Math.max(0f,Math.min(limit,saved.resource()));
            Object skill=getSkill.invoke(equipped);
            // Epic Fight's 'set resource to zero' can decrement the stack; write the final stack last.
            if(stack!=(int)getStack.invoke(equipped)||Math.abs(gauge-(float)getResource.invoke(equipped))>.0001f){
                if(gauge>=limit&&stack==10)stackSync.invoke(skill,equipped,stack);
                resourceSync.invoke(skill,equipped,gauge);
                stackSync.invoke(skill,equipped,stack);
            }
            TRANSFERS.remove(p);
        }

        void update(ServerPlayer p) throws ReflectiveOperationException {
            Object patchObject=patch.invoke(null,p,player);
            if(patchObject==null)return;
            State state=STATES.get(p);
            if(state==null){
                state=new State();listen(p,patchObject,state);STATES.put(p,state);
            }
            if(!(p.getMainHandItem().getItem() instanceof VoidScytheItem)){
                TRANSFERS.remove(p);state.remaining=0;state.count=-1;state.synced=false;return;
            }
            Object equipped = getSlot.invoke(patchObject, innate);
            if (!state.synced || equipped == null || !isEcho(equipped) || (boolean) disabled.invoke(equipped)) {
                state.remaining = 0;
                if (state.retry > 0) {
                    state.retry--;
                    return;
                }
                String error = sync(p, patchObject);
                if (error != null) {
                    state.retry = 19;
                    if (!state.reportError) {
                        LOG.warn("Astral Paradox 1.2.5: " + error);
                        p.displayClientMessage(Component.literal("Écho du Vide • " + error), true);
                        state.reportError = true;
                    }
                    return;
                }
                state.synced = true;
                equipped = getSlot.invoke(patchObject, innate);
            }
            state.reportError = false;
            restoreTransfer(p,equipped);
            int stacks = (int) getStack.invoke(equipped);
            if (state.count != stacks) {
                state.count = stacks;
                int limit = (int) max.invoke(getSkill.invoke(equipped));
                p.displayClientMessage(Component.literal("Écho du Vide • " + stacks + "/" + limit
                        + (stacks == 10 ? " • Retournée prête" : "")), true);
            }
            if (state.remaining <= 0) return;
            if(state.innateCast==null||!state.innateCast.valid()){state.remaining=0;return;}
            state.remaining--;
            Object echo = lookup.invoke(null, VoidMod.MOD_ID + ":biped/skill/echo_agony");
            if (echo == null) return;
            Object track = playback.invoke(animator.invoke(patchObject), echo);
            if (track == null || current.invoke(track) != echo) {
                // A short link animation can precede the attack. Never finish an interrupted cast.
                if (state.playing || state.remaining < 71) state.remaining = 0;
                return;
            }
            state.playing = true;
            if ((float) elapsed.invoke(track) < 3.38f) return;
            state.remaining = 0;
            Object flip = lookup.invoke(null, VoidMod.MOD_ID + ":biped/skill/echo_reversal");
            if (flip != null) reserve.invoke(patchObject, flip);
        }
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if (unavailable || event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.isAlive() || (!(p.getMainHandItem().getItem() instanceof VoidScytheItem) && !(p.getMainHandItem().getItem() instanceof GungnirItem) && !(p.getMainHandItem().getItem() instanceof BerserkerItem) && !ChronoCombat.held(p))) {
            TRANSFERS.remove(p);
            State state = STATES.get(p);
            if (state != null) {
                state.remaining = 0;
                state.innateCast=null;
                state.count = -1;
                state.synced = false;
                state.retry = 0;
                state.reportError = false;
            }
            return;
        }
        Pending transfer=TRANSFERS.get(p);
        if(transfer!=null && (transfer.item()!=p.getMainHandItem()||CombatCast.now(p)>transfer.expires()))TRANSFERS.remove(p);
        try {
            State previous = STATES.get(p);
            if (previous != null && previous.cooldown > 0) {
                previous.cooldown--;
                return;
            }
            if (api == null) api = new Api();
            api.update(p);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            State state = STATES.get(p);
            if (api == null) unavailable = true;
            if (state != null) {
                state.cooldown = 100;
                state.remaining = 0;
                state.synced = false;
            }
            LOG.error("Cannot synchronize Echo with Epic Fight", ex);
        }
    }
}

