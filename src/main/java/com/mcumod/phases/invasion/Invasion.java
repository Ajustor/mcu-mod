package com.mcumod.phases.invasion;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.invasion.InvasionRules.Stage;
import com.mcumod.phases.invasion.InvasionRules.Wave;
import com.mcumod.phases.invasion.entity.Chariot;
import com.mcumod.phases.invasion.entity.Chitauri;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mcumod.phases.invasion.entity.Invader;
import com.mcumod.phases.invasion.entity.Leviathan;
import com.mcumod.phases.story.Stories;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * An invasion while it goes on: the hole, the waves, the bar. All it has to remember is an {@link InvasionState}, kept with the
 * level; its soldiers ask {@link #has} whether they still belong here, so that none stays behind, wherever they were.
 */
final class Invasion {

	static final int BLUE = 0x5FB4FF;
	private static final int MISSING = 45;

	private final ServerLevel level;
	private final BlockPos device;
	private final Set<UUID> alive = new LinkedHashSet<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.invasion"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private Stage stage = Stage.NOTICE;
	private Wave toCome = Wave.NONE;
	private int clock, wave, size, batches, gone;
	private boolean changed = true;
	/** Seconds since each was last there: whoever wandered off, or sleeps where nobody is, does not hold the others up. */
	private final Map<UUID, Integer> unseen = new HashMap<>();

	Invasion(ServerLevel level, BlockPos device) {
		this.level = level;
		this.device = device;
		show(SkyHole.Phase.CHARGING, 0, 0);
		save();
	}

	/** Taken up where it was left. */
	Invasion(ServerLevel level, InvasionState state) {
		this.level = level;
		device = state.device();
		stage = state.stage();
		clock = state.clock();
		wave = state.wave();
		size = state.size();
		toCome = state.toCome();
		alive.addAll(state.alive());
		batches = state.batches();
		gone = state.gone();
		switch (stage) {
			case NOTICE -> show(SkyHole.Phase.CHARGING, clock, 0);
			case RISING -> show(SkyHole.Phase.RISING, clock, 0);
			case OPENING -> show(SkyHole.Phase.OPENING, clock, 0);
			case WAVES, HOLD -> show(SkyHole.Phase.OPEN, 0, 1);
			case CLOSING -> show(SkyHole.Phase.CLOSING, clock, 1);
		}
	}

	private void show(SkyHole.Phase phase, int ago, float from) {
		level.setAttached(InvasionModule.SKY_HOLE, new SkyHole(device, SkyHole.planeAbove(device.getY()), phase, level.getGameTime() - ago, from));
	}

	private SkyHole hole() {
		return level.getAttached(InvasionModule.SKY_HOLE);
	}

	private void save() {
		level.setAttached(InvasionModule.INVASION, new InvasionState(device, stage, clock, wave, size, toCome, List.copyOf(alive), batches, gone));
		changed = false;
	}

	boolean has(UUID one) {
		return alive.contains(one);
	}

	void fell(UUID one) {
		changed |= alive.remove(one);
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	/** @return false once nothing of it is left */
	boolean tick() {
		if (stage == Stage.CLOSING) return shut();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return true;
		}
		boolean near = level.players().stream().anyMatch(p -> Stories.takesPart(p) && away(p) < InvasionRules.THERE);
		gone = near ? 0 : gone + 1;
		if (gone >= InvasionRules.DESERTED) {
			vanish();
			return true;
		}
		if (level.getGameTime() % 20 == 0) {
			if (near) muster();
			bar();
			save();
		}
		// Out of reach, everything waits.
		if (!near || !level.isPositionEntityTicking(device)) return true;
		if (!level.getBlockState(device).is(InvasionBlocks.PORTAL_DEVICE)) {
			vanish();
			return true;
		}
		clock++;
		switch (stage) {
			case NOTICE -> charge();
			case RISING -> {
				if (clock >= stage.lasts()) next(Stage.OPENING, SkyHole.Phase.OPENING);
				if (clock == 38) sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1f, 0.7f, false);
			}
			case OPENING -> {
				if (clock % 30 == 1) sound(SoundEvents.WARDEN_SONIC_BOOM, 1f, 0.5f, false);
				if (clock < stage.lasts()) break;
				next(Stage.WAVES, SkyHole.Phase.OPEN);
				begin(1);
			}
			case WAVES -> waves();
			case HOLD -> hold();
			case CLOSING -> { }
		}
		hum();
		if (level.getGameTime() % 4 == 0) repel();
		if (changed) save();
		return true;
	}

	private void next(Stage to, SkyHole.Phase phase) {
		stage = to;
		clock = 0;
		changed = true;
		show(phase, 0, 0);
		if (to == Stage.RISING) sound(SoundEvents.BEACON_ACTIVATE, 1f, 0.5f, true);
		if (to == Stage.OPENING) tell("alert.mcu.invasion_open", Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 100);
	}

	/** Those who are not beside it are told where it is. */
	void announce() {
		Alert plain = ChitauriInvasion.INSTANCE.alert(level, device);
		for (ServerPlayer player : near(InvasionRules.THERE)) {
			double x = device.getX() - player.getX(), z = device.getZ() - player.getZ(), away = Math.hypot(x, z);
			if (away < 40) {
				Alerts.send(player, plain);
				continue;
			}
			// South is 0, west 1, north 2, east 3.
			int side = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-x, z)) / 90), 4);
			MutableComponent text = Component.translatable("alert.mcu.invasion.far", Math.round(away / 10) * 10, Component.translatable("direction.mcu." + side));
			Alerts.send(player, new Alert(plain.title(), text, plain.colour(), plain.sound(), plain.ticks()));
		}
	}

	private void charge() {
		if (clock % 12 == 0) level.sendParticles(new DustParticleOptions(BLUE, 1.4f), device.getX() + 0.5, device.getY() + 1.1, device.getZ() + 0.5, 4 + clock / 8, 0.4 + clock / 120.0, 0.5, 0.4 + clock / 120.0, 0);
		if (clock % 20 == 0) level.playSound(null, device, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 2f, 0.6f + clock / 160f);
		if (clock >= stage.lasts()) next(Stage.RISING, SkyHole.Phase.RISING);
	}

	private void begin(int number) {
		wave = number;
		clock = 0;
		toCome = InvasionRules.wave(number, players());
		size = toCome.size();
		changed = true;
		if (number == InvasionRules.LAST) tell("alert.mcu.invasion_leviathan", Alert.HOSTILE, SoundEvents.ENDER_DRAGON_GROWL, 110);
		else if (number > 1) sound(SoundEvents.RAID_HORN.value(), 1f, 0.8f, true);
		bar();
	}

	private void waves() {
		if (toCome.size() > 0) {
			if (clock > InvasionRules.BREATH / 2 && clock % InvasionRules.PACE == 0) send();
			return;
		}
		if (!InvasionRules.over(alive.size(), leviathan(), clock)) return;
		// A breath, then the next.
		if (wave < InvasionRules.LAST) begin(wave + 1);
		else {
			stage = Stage.HOLD;
			clock = 0;
			changed = true;
			tell("alert.mcu.invasion_hold", BLUE, SoundEvents.BEACON_POWER_SELECT, 120);
			bar();
		}
	}

	private void hold() {
		if (toCome.size() > 0 && clock % InvasionRules.PACE == 0) send();
		if (clock % InvasionRules.REINFORCE == 0 && toCome.size() == 0 && InvasionRules.reinforces(batches, alive.size(), cap())) {
			batches++;
			int lancers = level.getRandom().nextInt(InvasionRules.BATCH);
			toCome = new Wave(InvasionRules.BATCH - lancers, lancers, 0, 0);
			changed = true;
		}
		if (alive.isEmpty() && toCome.size() == 0 && clock > InvasionRules.WITHERS && content() == PortalDeviceBlock.Content.FALLEN) shutBy(null);
	}

	/** Somebody out of the loaded land has not fallen, but may have been forgotten by the world: the waves do not wait for them. */
	private boolean leviathan() {
		for (UUID one : alive) if (level.getEntity(one) instanceof Leviathan) return true;
		return false;
	}

	private void muster() {
		for (UUID one : List.copyOf(alive)) {
			if (level.getEntity(one) != null) unseen.remove(one);
			else if (unseen.merge(one, 1, Integer::sum) >= MISSING) {
				unseen.remove(one);
				alive.remove(one); // and it goes the moment it wakes up
			}
		}
	}

	private int cap() {
		return InvasionRules.cap(players(), level.getServer().getCurrentSmoothedTickTime());
	}

	private PortalDeviceBlock.Content content() {
		return level.getBlockState(device).getValue(PortalDeviceBlock.CONTENT);
	}

	private double away(Entity one) {
		return Math.hypot(one.getX() - device.getX() - 0.5, one.getZ() - device.getZ() - 0.5);
	}

	private List<ServerPlayer> near(double within) {
		return level.players().stream().filter(p -> away(p) < within).toList();
	}

	private int players() {
		return Math.max(1, (int) near(InvasionRules.SEES).stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
	}

	private void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : near(InvasionRules.THERE)) Alerts.send(player, alert);
	}

	/** Heard by all who are part of it, as loud as if they were beside: a sky that tears is not a door that creaks. */
	private void sound(SoundEvent sound, float volume, float pitch, boolean fromMachine) {
		Vec3 at = fromMachine ? Vec3.atCenterOf(device) : hole().centre();
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.WEATHER, volume * 9, pitch);
	}

	private void hum() {
		if (clock % 70 == 0 && stage != Stage.NOTICE) sound(SoundEvents.BEACON_AMBIENT, 0.5f, 0.6f, true);
		if (stage.ordinal() >= Stage.OPENING.ordinal() && level.getRandom().nextInt(260) == 0) sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7f, 0.6f + level.getRandom().nextFloat() * 0.3f, false);
	}

	/** Nobody goes through against the current: it throws back whoever comes too near. */
	private void repel() {
		SkyHole hole = hole();
		double radius = SkyHole.RADIUS * hole.width(level.getGameTime());
		if (radius < 2) return;
		Vec3 centre = hole.centre();
		for (ServerPlayer player : level.players()) {
			double up = player.getY() + 1 - centre.y;
			if (player.isSpectator() || player.isPassenger() || Math.abs(up) > 4 || away(player) > radius) continue;
			player.setDeltaMovement(player.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, up > 0 ? 1.1 : -1.1, 0));
			player.syncVelocity = true;
			player.sendOverlayMessage(Component.translatable("message.mcu.portal_repels"));
		}
	}

	// ------------------------------------------------------------------------------------------------ those who come

	private void send() {
		if (alive.size() >= cap()) return;
		RandomSource random = level.getRandom();
		// The big one first, then whoever.
		int soldiers = toCome.soldiers(), lancers = toCome.lancers(), chariots = toCome.chariots();
		if (toCome.leviathans() > 0) {
			Leviathan one = InvasionEntities.LEVIATHAN.create(level, EntitySpawnReason.EVENT);
			if (one == null) return;
			one.toughen(players());
			come(one, 0);
			one.emerge(hole().centre());
			toCome = toCome.plus(0, 0, 0, -1);
			sound(SoundEvents.ENDER_DRAGON_GROWL, 1f, 0.5f, false);
			return;
		}
		int pick = random.nextInt(soldiers + lancers + chariots);
		if (pick < chariots) {
			Chariot one = InvasionEntities.CHITAURI_CHARIOT.create(level, EntitySpawnReason.EVENT);
			if (one == null) return;
			come(one, 0.7);
			one.emerge();
			toCome = toCome.plus(0, 0, -1, 0);
			return;
		}
		boolean lancer = pick - chariots < lancers;
		if (soldier(lancer, null) != null) toCome = lancer ? toCome.plus(0, -1, 0, 0) : toCome.plus(-1, 0, 0, 0);
	}

	/** @param from what they jump off; null for the hole */
	private Chitauri soldier(boolean lancer, Entity from) {
		Vec3 landing = landing(from);
		Chitauri one = (lancer ? InvasionEntities.CHITAURI_LANCER : InvasionEntities.CHITAURI_SOLDIER).create(level, EntitySpawnReason.EVENT);
		if (one == null) return null;
		if (from == null) come(one, 0.6);
		else {
			one.snapTo(from.getX(), from.getY() + 1, from.getZ(), level.getRandom().nextFloat() * 360, 0);
			enlist(one);
		}
		one.fallTo(landing);
		return one;
	}

	/** Near somebody who fights, if possible. */
	private Vec3 landing(Entity from) {
		RandomSource random = level.getRandom();
		List<ServerPlayer> fighters = level.players().stream().filter(p -> Stories.takesPart(p) && away(p) < 64).toList();
		Vec3 around = from != null ? from.position() : fighters.isEmpty() ? Vec3.atCenterOf(device) : fighters.get(random.nextInt(fighters.size())).position();
		for (int i = 0; i < 20; i++) {
			double angle = random.nextDouble() * Math.PI * 2, far = from != null ? random.nextDouble() * 12 : 8 + random.nextDouble() * 18;
			Vec3 at = Invasions.landing(level, around.x + Math.cos(angle) * far, around.z + Math.sin(angle) * far);
			if (at != null) return at;
		}
		// Water everywhere: on the roof, then.
		return Vec3.atBottomCenterOf(device.above());
	}

	/** From somewhere in the hole. */
	private void come(Mob one, double spread) {
		RandomSource random = level.getRandom();
		double angle = random.nextDouble() * Math.PI * 2, out = Math.sqrt(random.nextDouble()) * SkyHole.RADIUS * spread;
		Vec3 centre = hole().centre();
		one.snapTo(centre.x + Math.cos(angle) * out, centre.y + 2, centre.z + Math.sin(angle) * out, random.nextFloat() * 360, 0);
		enlist(one);
	}

	private void enlist(Mob one) {
		((Invader) one).enlist();
		alive.add(one.getUUID());
		level.addFreshEntity(one);
		changed = true;
	}

	int drop(Entity from, int count) {
		int done = 0;
		for (int i = 0; i < count && alive.size() < cap(); i++) if (soldier(level.getRandom().nextBoolean(), from) != null) done++;
		return done;
	}

	// ------------------------------------------------------------------------------------------------ the end

	boolean canClose() {
		return InvasionRules.canClose(stage, wave, toCome.size());
	}

	/** Cut by that player: all who are still there fall, and everybody around has done it. */
	boolean close(ServerPlayer by) {
		if (!canClose()) return false;
		for (ServerPlayer player : near(InvasionRules.CLOSED_WITH)) if (Stories.takesPart(player)) Stories.used(player, "mcu:portal_device");
		shutBy(by);
		return true;
	}

	private void shutBy(ServerPlayer by) {
		// Dying takes them off the list.
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof LivingEntity one && one instanceof Invader) collapse(one, by);
		if (by != null) level.sendParticles(ParticleTypes.EXPLOSION, device.getX() + 0.5, device.getY() + 1, device.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0);
		tell("alert.mcu.invasion_over", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 120);
		closing(true);
	}

	/** As if whoever cut the beam had struck each of them. */
	private void collapse(LivingEntity one, ServerPlayer by) {
		level.sendParticles(new DustParticleOptions(BLUE, 1.2f), one.getX(), one.getY(0.5), one.getZ(), 14, one.getBbWidth() / 3, one.getBbHeight() / 3, one.getBbWidth() / 3, 0);
		if (by != null) one.setLastHurtByPlayer(by, 100);
		one.setHealth(0);
		one.die(by == null ? level.damageSources().genericKill() : level.damageSources().playerAttack(by));
	}

	/** Without a winner: everybody is gone, or the world has become peaceful. */
	void vanish() {
		if (stage == Stage.CLOSING) return;
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof Invader one) ((Entity) one).discard();
		closing(false);
	}

	private void closing(boolean won) {
		float width = hole().width(level.getGameTime());
		alive.clear();
		toCome = Wave.NONE;
		stage = Stage.CLOSING;
		clock = 0;
		show(SkyHole.Phase.CLOSING, 0, width);
		bar.removeAllPlayers();
		// Read from the disk if need be: nothing may stay lit where nobody is.
		level.getChunk(device);
		PortalDeviceBlock.rest(level, device, won);
		sound(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f, true);
		level.setAttached(InvasionModule.LAST_INVASION, level.getGameTime());
		save();
	}

	private boolean shut() {
		if (clock == SkyHole.CLOSES - 16) sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 1f, 0.5f, false);
		if (++clock < stage.lasts()) return true;
		level.removeAttached(InvasionModule.SKY_HOLE);
		level.removeAttached(InvasionModule.INVASION);
		return false;
	}

	/** Who sees it, and what it says. */
	private void bar() {
		List<ServerPlayer> see = near(InvasionRules.SEES);
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!see.contains(player)) bar.removePlayer(player);
		see.forEach(bar::addPlayer);
		int left = alive.size() + toCome.size();
		switch (stage) {
			case NOTICE, RISING, OPENING -> {
				bar.setName(Component.translatable("event.mcu.invasion"));
				int before = switch (stage) {
					case NOTICE -> 0;
					case RISING -> SkyHole.CHARGES;
					default -> SkyHole.CHARGES + SkyHole.RISES;
				};
				bar.setProgress(Mth.clamp((before + clock) / (float) (SkyHole.CHARGES + SkyHole.RISES + SkyHole.OPENS), 0f, 1f));
			}
			case WAVES -> {
				bar.setName(Component.translatable(canClose() ? "event.mcu.invasion_last" : "event.mcu.invasion_wave", wave, InvasionRules.LAST));
				bar.setProgress(InvasionRules.bar(left, size));
			}
			default -> {
				bar.setName(Component.translatable("event.mcu.invasion_hold"));
				bar.setColor(BossEvent.BossBarColor.WHITE);
				bar.setProgress(1f);
			}
		}
	}
}
