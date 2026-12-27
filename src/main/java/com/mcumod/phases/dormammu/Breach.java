package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.dormammu.BreachRules.Cause;
import com.mcumod.phases.dormammu.BreachRules.Stage;
import com.mcumod.phases.dormammu.entity.DarkAnchor;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.dormammu.entity.DormammuEntities;
import com.mcumod.phases.dormammu.entity.Zealot;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Garrison;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * A breach while it is open: its three anchors, those who guard them, the bar. All it has to remember is a {@link BreachState}, kept
 * with the level; its zealots and its anchors ask whether they still belong here, so that none stays behind. No block of the world is
 * moved, broken or put down for it.
 */
final class Breach {

	private static final int MISSING = 45;
	private static final int VIOLET = 0x9A4CFF;

	/** One of the three, as it goes on. */
	private static final class Hold {
		final BlockPos at;
		final Set<UUID> guards = new LinkedHashSet<>();
		int left = BreachRules.ANCHOR, toCome, sent, bare;
		DarkAnchor shown;

		Hold(BlockPos at) {
			this.at = at;
		}
	}

	private final ServerLevel level;
	private final BlockPos at;
	private final Cause cause;
	private final List<Hold> holds = new ArrayList<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.breach"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
	private Stage stage = Stage.NOTICE;
	private int clock, gone;
	private boolean changed;

	Breach(ServerLevel level, BlockPos at, Cause cause) {
		this.level = level;
		this.at = at;
		this.cause = cause;
		double from = level.getRandom().nextDouble() * Math.PI * 2;
		for (int i = 0; i < BreachRules.ANCHORS; i++) holds.add(new Hold(place(from + i * Math.PI * 2 / BreachRules.ANCHORS)));
		show();
		save();
	}

	/** Taken up where it was left. */
	Breach(ServerLevel level, BreachState state) {
		this.level = level;
		at = state.at();
		cause = state.cause();
		stage = state.stage();
		clock = state.clock();
		gone = state.gone();
		for (BreachState.Anchor one : state.anchors()) {
			Hold hold = new Hold(one.at());
			hold.left = one.left();
			hold.guards.addAll(one.guards());
			hold.toCome = one.toCome();
			hold.bare = one.bare();
			holds.add(hold);
		}
		show();
	}

	/** On open ground, on that side. */
	private BlockPos place(double angle) {
		for (int i = 0; i < 40; i++) {
			double turn = angle + (level.getRandom().nextDouble() - 0.5) * (0.5 + i * 0.05);
			double far = BreachRules.NEAREST + level.getRandom().nextDouble() * (BreachRules.FARTHEST - BreachRules.NEAREST);
			Vec3 one = Invasions.landing(level, at.getX() + 0.5 + Math.cos(turn) * far, at.getZ() + 0.5 + Math.sin(turn) * far);
			if (one != null && Math.abs(one.y - at.getY()) < 8 + i / 4 && holds.stream().noneMatch(h -> h.at.closerThan(BlockPos.containing(one), 9))) return BlockPos.containing(one);
		}
		return BlockPos.containing(at.getX() + Math.cos(angle) * 4, at.getY(), at.getZ() + Math.sin(angle) * 4);
	}

	private void show() {
		level.setAttached(DormammuModule.BREACH_VIEW, new BreachView(at, stage, level.getGameTime() - clock, holds.stream().filter(h -> h.left > 0 || stage == Stage.CLOSING).map(h -> h.at).toList()));
	}

	private void save() {
		level.setAttached(DormammuModule.BREACH, new BreachState(at, cause, stage, clock,
				holds.stream().map(h -> new BreachState.Anchor(h.at, h.left, List.copyOf(h.guards), h.toCome, h.bare)).toList(), gone));
		changed = false;
	}

	boolean has(UUID one) {
		return stage != Stage.CLOSING && holds.stream().anyMatch(h -> h.guards.contains(one));
	}

	boolean owns(DarkAnchor one) {
		return stage == Stage.OPEN && holds.stream().anyMatch(h -> h.shown == one && h.left > 0);
	}

	void fell(UUID one) {
		for (Hold hold : holds) if (hold.guards.remove(one)) {
			changed = true;
			if (hold.guards.isEmpty() && hold.toCome == 0 && hold.left > 0) {
				double x = hold.at.getX() + 0.5, z = hold.at.getZ() + 0.5;
				level.playSound(null, hold.at, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2f, 1.4f);
				for (ServerPlayer player : near(BreachRules.SEES)) if (Math.hypot(player.getX() - x, player.getZ() - z) < 40) player.sendOverlayMessage(Component.translatable("message.mcu.anchor_bare"));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	/** @return false once nothing of it is left */
	boolean tick() {
		if (stage == Stage.CLOSING) return close();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return true;
		}
		boolean near = level.players().stream().anyMatch(p -> Stories.takesPart(p) && away(p) < BreachRules.THERE);
		gone = near ? 0 : gone + 1;
		if (gone >= BreachRules.DESERTED) {
			vanish();
			return true;
		}
		if (level.getGameTime() % 20 == 0) {
			if (near) muster();
			bars();
			save();
		}
		// Out of reach, everything waits.
		if (!near || !level.isPositionEntityTicking(at)) return true;
		clock++;
		if (stage == Stage.NOTICE) {
			if (clock % 40 == 1) sound(SoundEvents.WARDEN_HEARTBEAT, 1f, 0.5f);
			if (clock % 34 == 20) sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.4f);
			if (clock < stage.lasts()) return true;
			next(Stage.OPEN);
			for (Hold hold : holds) hold.toCome = BreachRules.guards(players());
			tell("alert.mcu.breach_open", Alert.HOSTILE, SoundEvents.WARDEN_EMERGE, 110);
			return true;
		}
		for (Hold hold : holds) if (hold.left > 0) keep(hold);
		if (clock % 90 == 30) sound(SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.4f);
		if (changed) save();
		return true;
	}

	private void next(Stage to) {
		stage = to;
		clock = 0;
		show();
		save();
	}

	/** Its splinter stands, and those who guard it come out one by one. */
	private void keep(Hold hold) {
		if (!level.isPositionEntityTicking(hold.at)) return;
		if (hold.shown == null || hold.shown.isRemoved()) {
			hold.shown = new DarkAnchor(DormammuEntities.ANCHOR, level);
			hold.shown.snapTo(hold.at.getX() + 0.5, hold.at.getY(), hold.at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
			level.addFreshEntity(hold.shown);
			level.sendParticles(ParticleTypes.EXPLOSION, hold.at.getX() + 0.5, hold.at.getY() + 1, hold.at.getZ() + 0.5, 3, 0.4, 0.6, 0.4, 0);
		}
		hold.bare = hold.guards.isEmpty() && hold.toCome == 0 ? hold.bare + 1 : 0;
		if (BreachRules.reinforces(hold.guards.size(), hold.bare)) hold.toCome = 1;
		if (hold.toCome > 0 && clock % BreachRules.PACE == 4) send(hold);
		hold.shown.show(!hold.guards.isEmpty() || hold.toCome > 0, hold.left);
	}

	private void send(Hold hold) {
		Zealot one = (BreachRules.isAdept(hold.sent) ? DormammuEntities.ADEPT : DormammuEntities.ZEALOT).create(level, EntitySpawnReason.EVENT);
		Vec3 foot = Vec3.atBottomCenterOf(hold.at), spot = Garrison.spot(level, foot, 1.6, 4, 24);
		if (one == null) return;
		if (spot == null) spot = foot;
		one.snapTo(spot.x, spot.y, spot.z, (float) Math.toDegrees(Math.atan2(-(at.getX() - spot.x), at.getZ() - spot.z)), 0);
		one.setYHeadRot(one.getYRot());
		one.setYBodyRot(one.getYRot());
		one.enlist();
		one.station(null, hold.at, 18);
		one.stepOut();
		hold.guards.add(one.getUUID());
		hold.sent++;
		hold.toCome--;
		level.addFreshEntity(one);
		level.sendParticles(new DustParticleOptions(VIOLET, 2f), spot.x, spot.y + 1, spot.z, 40, 0.3, 0.9, 0.3, 0);
		level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1.2f, 0.6f);
		changed = true;
	}

	void strike(DarkAnchor by, int amount) {
		for (Hold hold : holds) {
			if (hold.shown != by || hold.left <= 0 || stage != Stage.OPEN) continue;
			hold.left = Math.max(0, hold.left - amount);
			by.show(false, hold.left);
			level.sendParticles(new DustParticleOptions(VIOLET, 1.8f), by.getX(), by.getY() + 1.3, by.getZ(), 20, 0.4, 0.9, 0.4, 0);
			changed = true;
			bars();
			if (hold.left > 0) return;
			by.discard();
			hold.shown = null;
			level.sendParticles(ParticleTypes.EXPLOSION, by.getX(), by.getY() + 1, by.getZ(), 4, 0.6, 0.8, 0.6, 0);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, by.getX(), by.getY() + 1, by.getZ(), 120, 0.5, 1, 0.5, 0.6);
			level.playSound(null, hold.at, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3f, 0.4f);
			level.playSound(null, hold.at, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.4f, 0.6f);
			show();
			save();
			int open = (int) holds.stream().filter(h -> h.left > 0).count();
			if (open == 0) win();
			else for (ServerPlayer player : near(BreachRules.SEES)) player.sendOverlayMessage(Component.translatable("message.mcu.anchor_closed", BreachRules.ANCHORS - open, BreachRules.ANCHORS));
			return;
		}
	}

	/** Somebody out of the loaded land has not fallen, but may have been forgotten by the world: the anchors do not wait for them. */
	private void muster() {
		for (Hold hold : holds) for (UUID one : List.copyOf(hold.guards)) {
			if (level.getEntity(one) != null) unseen.remove(one);
			else if (unseen.merge(one, 1, Integer::sum) >= MISSING) {
				unseen.remove(one);
				fell(one); // and it goes the moment it wakes up
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ the end

	private void win() {
		for (ServerPlayer player : near(BreachRules.SHARED)) if (Stories.takesPart(player)) Stories.used(player, Breaches.CLOSED);
		spoils();
		if (cause == Cause.WILD) tell("alert.mcu.breach_over", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 120);
		else {
			Breaches.rift(level, at, DarkRift.Kind.MIRROR, DarkRift.LONG);
			tell("alert.mcu.breach_flees", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 150);
		}
		leave();
	}

	private void spoils() {
		Vec3 heart = Vec3.atCenterOf(at);
		var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("events/breach")));
		for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, heart).create(LootContextParamSets.CHEST))) {
			ServerPlayer near = near(BreachRules.SHARED).stream().filter(Stories::takesPart).findFirst().orElse(null);
			Vec3 to = near == null ? heart : near.position().add(0, 0.5, 0);
			level.addFreshEntity(new ItemEntity(level, to.x, to.y, to.z, stack));
		}
	}

	/** Without a winner: everybody is gone, or the world has become peaceful. */
	void vanish() {
		if (stage != Stage.CLOSING) leave();
	}

	private void leave() {
		for (Hold hold : holds) {
			for (UUID id : hold.guards) if (level.getEntity(id) instanceof Zealot one) one.vanish(level);
			hold.guards.clear();
			hold.toCome = 0;
			if (hold.shown != null) hold.shown.discard();
			hold.shown = null;
		}
		bar.removeAllPlayers();
		sound(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
		level.setAttached(DormammuModule.LAST_BREACH, level.getGameTime());
		next(Stage.CLOSING);
	}

	private boolean close() {
		if (++clock < stage.lasts()) return true;
		level.removeAttached(DormammuModule.BREACH_VIEW);
		level.removeAttached(DormammuModule.BREACH);
		return false;
	}

	// ------------------------------------------------------------------------------------------------ who is there

	private double away(Entity one) {
		return Math.hypot(one.getX() - at.getX() - 0.5, one.getZ() - at.getZ() - 0.5);
	}

	private List<ServerPlayer> near(double within) {
		return level.players().stream().filter(p -> away(p) < within).toList();
	}

	private int players() {
		return Math.max(1, (int) near(BreachRules.SEES).stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
	}

	/** Those who are not beside it are told where it is. */
	void announce() {
		Alert plain = DarkBreach.INSTANCE.alert(level, at);
		for (ServerPlayer player : near(BreachRules.THERE)) {
			double x = at.getX() - player.getX(), z = at.getZ() - player.getZ(), away = Math.hypot(x, z);
			if (away < 40) {
				Alerts.send(player, plain);
				continue;
			}
			// South is 0, west 1, north 2, east 3.
			int side = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-x, z)) / 90), 4);
			MutableComponent text = Component.translatable("alert.mcu.breach.far", Math.round(away / 10) * 10, Component.translatable("direction.mcu." + side));
			Alerts.send(player, new Alert(plain.title(), text, plain.colour(), plain.sound(), plain.ticks()));
		}
	}

	private void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : near(BreachRules.THERE)) Alerts.send(player, alert);
	}

	/** Heard by all who are part of it. */
	private void sound(SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, sound, SoundSource.WEATHER, volume * 5, pitch);
	}

	private void bars() {
		List<ServerPlayer> see = near(BreachRules.SEES);
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!see.contains(player)) bar.removePlayer(player);
		see.forEach(bar::addPlayer);
		if (stage == Stage.NOTICE) {
			bar.setProgress(Math.clamp(clock / (float) stage.lasts(), 0f, 1f));
			return;
		}
		int open = (int) holds.stream().filter(h -> h.left > 0).count();
		bar.setName(Component.translatable("event.mcu.breach_anchors", BreachRules.ANCHORS - open, BreachRules.ANCHORS));
		bar.setProgress(BreachRules.bar(holds.stream().mapToInt(h -> h.left).toArray()));
	}
}
