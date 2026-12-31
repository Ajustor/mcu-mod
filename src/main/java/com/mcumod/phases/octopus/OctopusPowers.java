package com.mcumod.phases.octopus;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.PathConflicts;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.phases.octopus.ArmTasks.Job;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What the arms of each player are doing, once a tick, and the energy it takes. Everything ends here in one go, and cleanly: no energy, arms
 * taken off or in the way of a suit, death, another world, a spectator, somebody stronger who holds them.
 */
final class OctopusPowers {

	/** Ticks between two times the battery pays for what is spent little by little. */
	private static final int BILLS = 10;
	/** The gauge moves by half a percent: everybody's pools are sent whole. */
	private static final float NOTCH = 0.5f;

	private static final Map<UUID, Rig> RIGS = new HashMap<>();

	private OctopusPowers() {
	}

	/** Before the arms themselves tick: what they are told is seen at once. */
	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(OctopusPowers::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> RIGS.clear());
		ClawGrab.register();
		ArmsLift.register();
		ClawWard.register();
		ClawDig.register();
	}

	/** Null for whoever has none on. */
	static Rig of(ServerPlayer player) {
		Rig rig = RIGS.get(player.getUUID());
		return rig != null && rig.player == player ? rig : null;
	}

	static Collection<Rig> all() {
		return RIGS.values();
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) tick(player);
		RIGS.values().removeIf(rig -> {
			if (server.getPlayerList().getPlayer(rig.player.getUUID()) == rig.player) return false;
			end(rig);
			return true;
		});
	}

	private static void tick(ServerPlayer player) {
		Rig rig = RIGS.get(player.getUUID());
		if (rig != null && (rig.player != player || rig.level != player.level())) {
			end(rig);
			RIGS.remove(player.getUUID());
			rig = null;
		}
		if (!OctopusArms.wears(player)) {
			if (rig != null) {
				end(rig);
				RIGS.remove(player.getUUID());
				ClawDig.forget(player);
			}
			gauge(player, false);
			return;
		}
		boolean fresh = rig == null;
		if (fresh) RIGS.put(player.getUUID(), rig = new Rig(player));
		// Says so itself when it may not be: once. Then without a word, as soon as nothing is in its way. What everybody sees of the arms is a tick
		// behind when they come off: only those that are still there give it.
		if (!HeroPowers.has(player, Octopus.PATH) && Gear.wears(player, OctopusItems.ARMS) && (fresh || PathConflicts.between(HeroPowers.paths(player), Octopus.PATH).isEmpty())) HeroPowers.grantPath(player, Octopus.PATH);
		ArmsStow stow = OctopusArms.stow(player);
		boolean before = rig.out > 0;
		rig.out = fresh ? stow.end() : stow.step(rig.out);
		if (before && rig.out <= 0) sound(player, SoundEvents.CHEST_LOCKED, 0.5f, 1.6f);
		rig.tasks.stow(!stow.isOut() || rig.out < 1);
		boolean ready = stow.isOut() && Octopus.isReady(player) && !Hulkbuster.isGripped(player);
		if (!ready) {
			if (rig.active) end(rig);
			rig.asked = null;
		} else {
			if (rig.out >= 1 && rig.asked != null) {
				Runnable asked = rig.asked;
				rig.asked = null;
				asked.run();
			}
			run(rig);
		}
		if (rig.stows && !ArmsLift.isLifted(player)) putAway(rig);
		ClawDig.tell(rig, ready);
		if (player.tickCount % BILLS == 0) gauge(player, HeroPowers.has(player, Octopus.PATH));
	}

	private static void run(Rig rig) {
		long now = rig.now();
		rig.active = true;
		int over = rig.tasks.over(now);
		for (int i = 0; i < ArmChain.ARMS; i++) if ((over >> i & 1) != 0) OctopusArms.release(rig.player, i);
		ArmsLift.tick(rig, now);
		ClawGrab.tick(rig, now);
		ClawStrikes.tick(rig, now);
		ClawWard.tick(rig, now);
		ClawDig.tick(rig, now);
		Engineer.tick(rig, now);
		SteelGrip.tick(rig, now);
		for (int arm; (arm = rig.tasks.tooMany()) != ArmTasks.NONE; ) {
			if (rig.tasks.job(arm) == Job.GRAB) ClawGrab.letGo(rig);
			else rig.release(arm);
		}
		if (rig.owed > 0 && rig.player.tickCount % BILLS == 0) settle(rig);
	}

	/** Whatever they were doing, no longer: the arms fall, or hang as they do. */
	static void end(Rig rig) {
		boolean lifted = ArmsLift.isLifted(rig.player);
		if (!rig.active && !lifted) return;
		rig.active = false;
		ClawGrab.letGo(rig);
		ClawWard.lower(rig.player);
		if (lifted) ArmsLift.end(rig);
		rig.forget();
		OctopusArms.release(rig.player);
	}

	// ------------------------------------------------------------------------------------------------ in and out of the harness

	/** The way they go from now on, half way through or not. */
	static void stow(Rig rig, ArmsStow how) {
		boolean out = OctopusArms.stow(rig.player).isOut();
		OctopusArms.stow(rig.player, how);
		if (out != how.isOut()) sound(rig.player, out ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, 0.6f, how == ArmsStow.RUSH ? 1.5f : 1.1f);
	}

	/** At once, whatever they were doing. */
	private static void putAway(Rig rig) {
		end(rig);
		rig.stows = false;
		rig.asked = null;
		rig.tasks.stow(true);
		stow(rig, ArmsStow.IN);
	}

	/** Into the harness, or out of it again: with some energy left or without any. Whoever they carry is put down first. */
	static final class Stow extends PlayerAbility {
		Stow() {
			super(Octopus.STOW, Octopus.PATH, AbilityCost.free(8));
		}

		@Override
		protected boolean canUse(Player player) {
			return OctopusArms.wears(player) && HeroPowers.has(player, Octopus.PATH) && player.isAlive() && !player.isSpectator();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Rig rig = of(player);
			if (rig == null || Hulkbuster.isGripped(player)) return false;
			if (rig.stows) { // not down yet, and not wanted any more
				rig.stows = false;
				ArmsLift.land(player, false);
			} else if (!OctopusArms.stow(player).isOut()) stow(rig, ArmsStow.OUT);
			else if (ArmsLift.isLifted(player)) {
				ClawGrab.letGo(rig);
				rig.stows = true;
				ArmsLift.land(player, true);
			} else putAway(rig);
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ energy

	/** What that costs this player. */
	private static float price(ServerPlayer player, float base) {
		return ArmsCost.of(base, HeroPowers.bonus(player, Octopus.PATH, Passive.COST), HeroPowers.rank(player, Octopus.STEEL) > 0);
	}

	/** All of it now, or nothing and false. */
	static boolean pay(Rig rig, float base) {
		return OctopusCharge.spend(rig.player, Math.round(price(rig.player, base)));
	}

	/** The same for what somebody asked for: they are told when it is too much. */
	static boolean buy(Rig rig, float base) {
		if (pay(rig, base)) return true;
		Octopus.say(rig.player, "short");
		return false;
	}

	/** Little by little. */
	static void drain(Rig rig, float base) {
		rig.drain(price(rig.player, base));
	}

	private static void settle(Rig rig) {
		long due = (long) rig.owed;
		rig.owed -= due;
		if (due == 0 || OctopusCharge.spend(rig.player, due)) return;
		ItemStack arms = Gear.get(rig.player, GearSlot.BACK); // less than that is left: that was the last of it
		OctopusCharge.set(arms, 0);
		Gear.set(rig.player, GearSlot.BACK, arms);
		Octopus.say(rig.player, "empty");
		sound(rig.player, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.4f);
	}

	/** What the battery has, where heroes look for what they have left. */
	private static void gauge(ServerPlayer player, boolean on) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!on) {
			if (pool.isEnabled(Octopus.CHARGE)) player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(Octopus.CHARGE, false));
			return;
		}
		float left = OctopusCharge.get(Gear.get(player, GearSlot.BACK)) * 100f / OctopusCharge.CAPACITY;
		left = (float) Math.ceil(left / NOTCH) * NOTCH;
		if (pool.isEnabled(Octopus.CHARGE) && pool.get(Octopus.CHARGE) == left) return;
		player.setAttached(McuAttachments.RESOURCES, pool.setEnabled(Octopus.CHARGE, true).with(Octopus.CHARGE, left));
	}

	// ------------------------------------------------------------------------------------------------ sounds

	static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), sound, SoundSource.PLAYERS, volume, pitch * (0.95f + 0.1f * player.getRandom().nextFloat()));
	}

	static void sound(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
		sound(player, sound.value(), volume, pitch);
	}
}
