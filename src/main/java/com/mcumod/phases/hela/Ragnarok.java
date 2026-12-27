package com.mcumod.phases.hela;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.hela.RagnarokRules.Stage;
import com.mcumod.phases.hela.RagnarokRules.Wave;
import com.mcumod.phases.hela.entity.DeadOne;
import com.mcumod.phases.hela.entity.Fenris;
import com.mcumod.phases.hela.entity.Hela;
import com.mcumod.phases.hela.entity.HelaBlade;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.story.Stories;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ragnarok while it goes on: the dead on the bridge, Fenris, the observatory they march on, and Hela in the palace. All it has to
 * remember is a {@link RagnarokState}, kept with Asgard; its creatures ask {@link #has} whether they still belong here, so that none
 * stays behind. No block of Asgard is moved, broken or put down for it.
 */
final class Ragnarok {

	/** Seconds after which one that is not loaded any more is taken off the list. */
	private static final int MISSING = 45;
	private static final int RED = 0xFF4A2E;
	/** Where Hela waits, in front of the steps of the throne. */
	static final BlockPos THRONE = new BlockPos(0, AsgardPlan.GROUND, AsgardPlan.HALL_BACK + 15);

	private final ServerLevel level;
	private final Set<UUID> alive = new LinkedHashSet<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.ragnarok"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10),
			gateBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.observatory"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
	private Stage stage;
	private Wave toCome = Wave.NONE;
	private UUID master;
	private boolean beast, changed = true;
	private int clock, wave = 1, size, gate = RagnarokRules.GATE, gone, sent, missing, warned;

	/** @param wave the first one */
	Ragnarok(ServerLevel level, Stage first, int wave) {
		this.level = level;
		this.wave = wave;
		stage = first;
		if (first == Stage.THRONE) missing = RagnarokRules.BACK - RagnarokRules.COMES;
		show(first == Stage.THRONE ? Embers.Phase.RED : Embers.Phase.RISING, 0);
		save();
	}

	/** Taken up where it was left. */
	Ragnarok(ServerLevel level, RagnarokState state) {
		this.level = level;
		stage = state.stage();
		clock = state.clock();
		wave = state.wave();
		size = state.size();
		toCome = state.toCome();
		alive.addAll(state.alive());
		master = state.master().orElse(null);
		beast = state.beast();
		gate = state.gate();
		gone = state.gone();
		switch (stage) {
			case NOTICE -> show(Embers.Phase.RISING, clock);
			case WAVES -> show(Embers.Phase.GREEN, 1000);
			case THRONE -> show(Embers.Phase.RED, 1000);
			case SETTLING -> show(gate == 0 ? Embers.Phase.LIFTING : Embers.Phase.FADING, clock);
		}
	}

	private void show(Embers.Phase phase, int ago) {
		level.setAttached(HelaModule.EMBERS, new Embers(phase, level.getGameTime() - ago));
	}

	private void save() {
		level.setAttached(HelaModule.RAGNAROK, new RagnarokState(stage, clock, wave, size, toCome, List.copyOf(alive), Optional.ofNullable(master), beast, gate, gone));
		changed = false;
	}

	boolean has(UUID one) {
		return alive.contains(one) || one.equals(master);
	}

	void fell(UUID one) {
		changed |= alive.remove(one);
	}

	/** Fenris or Hela fell to somebody. */
	void beaten(UUID one) {
		if (!one.equals(master)) return;
		master = null;
		changed = true;
		if (stage == Stage.THRONE) win();
		else if (beast) {
			beast = false;
			tell("alert.mcu.fenris_3", Alert.NEWS, SoundEvents.RAVAGER_DEATH, 90);
		}
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	/** @return false once nothing of it is left */
	boolean tick() {
		if (stage == Stage.SETTLING) return settle();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return true;
		}
		boolean near = level.players().stream().anyMatch(Stories::takesPart);
		gone = near ? 0 : gone + 1;
		if (gone >= RagnarokRules.DESERTED) {
			vanish();
			return true;
		}
		if (level.getGameTime() % 20 == 0) {
			if (near) muster();
			bars();
			save();
		}
		// Without anybody, or while all are at the other end of Asgard, everything waits.
		if (!near || stage != Stage.THRONE && !level.isPositionEntityTicking(Ragnaroks.GATE)) return true;
		clock++;
		switch (stage) {
			case NOTICE -> wake();
			case WAVES -> waves();
			case THRONE -> throne();
			case SETTLING -> { }
		}
		if (changed) save();
		return true;
	}

	private void next(Stage to, Embers.Phase phase) {
		stage = to;
		clock = 0;
		changed = true;
		show(phase, 0);
	}

	/** The horn, then green lights come up all along the bridge. */
	private void wake() {
		if (clock % 4 == 0) {
			RandomSource random = level.getRandom();
			for (int i = 0; i < 2 + clock / 30; i++) {
				double z = 70 + random.nextDouble() * 125;
				level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.8f), true, true, random.nextDouble() * 8 - 4, AsgardPlan.GROUND + 0.3, z, 4, 0.4, 0.5, 0.4, 0);
			}
		}
		if (clock == 90) sound(SoundEvents.RAID_HORN.value(), 1.4f, 0.55f);
		if (clock % 60 == 30) sound(SoundEvents.WARDEN_NEARBY_CLOSER, 1f, 0.5f);
		if (clock < stage.lasts()) return;
		next(Stage.WAVES, Embers.Phase.GREEN);
		begin(wave);
	}

	private void begin(int number) {
		wave = number;
		clock = 0;
		sent = 0;
		toCome = RagnarokRules.wave(number, players());
		size = toCome.size();
		beast = number == RagnarokRules.LAST;
		missing = 0;
		changed = true;
		if (beast) tell("alert.mcu.ragnarok_last", Alert.HOSTILE, SoundEvents.RAVAGER_ROAR, 100);
		else sound(SoundEvents.RAID_HORN.value(), 1f, 0.5f);
		bars();
	}

	private void waves() {
		if (beast && clock > RagnarokRules.BREATH) fenris();
		if (toCome.size() > 0) {
			if (clock > RagnarokRules.BREATH / 2 && clock % RagnarokRules.PACE == 0) send();
			return;
		}
		if (!RagnarokRules.over(alive.size(), clock, beast)) return;
		if (wave < RagnarokRules.LAST) {
			gate = RagnarokRules.mend(gate);
			begin(wave + 1);
			return;
		}
		// Held, for everybody who was there: that much is behind them, whatever comes next.
		for (ServerPlayer player : near(RagnarokRules.SHARED)) if (Stories.takesPart(player)) {
			player.setAttached(HelaModule.BRIDGE_HELD, true);
			Stories.used(player, Ragnaroks.HELD);
		}
		fall(near(RagnarokRules.SHARED).stream().filter(Stories::takesPart).findFirst().orElse(null));
		next(Stage.THRONE, Embers.Phase.RED);
		missing = RagnarokRules.BACK - RagnarokRules.COMES;
		tell("alert.mcu.ragnarok_held", RED, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 130);
		bars();
	}

	/** Until he falls. If he lost sight of everybody, he comes again for whoever is on the bridge. */
	private void fenris() {
		if (master != null && level.getEntity(master) instanceof Fenris) {
			missing = 0;
			return;
		}
		if (master != null && ++missing < RagnarokRules.BACK) return;
		if (level.players().stream().noneMatch(p -> Stories.takesPart(p) && !p.isCreative() && p.getZ() > 70)) return;
		Vec3 at = risen(0, RagnarokRules.FENRIS_Z);
		Fenris one = at == null ? null : HelaEntities.FENRIS.create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		missing = 0;
		one.snapTo(at.x, at.y, at.z, 0, 0);
		one.station(Ragnaroks.GATE, BlockPos.containing(at), 60);
		one.enlist();
		master = one.getUUID();
		one.awaken(); // before he is there, or he would be seen standing for a moment
		level.addFreshEntity(one);
		changed = true;
		tell("alert.mcu.fenris", Alert.HOSTILE, SoundEvents.RAVAGER_ROAR, 90);
	}

	/** She waits for whoever enters the hall, and again when she lost sight of everybody. */
	private void throne() {
		if (master != null && level.getEntity(master) instanceof Hela) {
			missing = 0;
			return;
		}
		if (level.players().stream().noneMatch(p -> Stories.takesPart(p) && !p.isCreative() && Ragnaroks.isInHall(p))) return;
		if (clock % 6 == 0) level.sendParticles(new DustParticleOptions(HelaBlade.GREEN, 1.8f), true, true, THRONE.getX() + 0.5, THRONE.getY() + 1, THRONE.getZ() + 0.5, 14, 0.6, 1, 0.6, 0);
		if (++missing < RagnarokRules.BACK) return;
		missing = 0;
		Hela one = HelaEntities.HELA.create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		one.snapTo(THRONE.getX() + 0.5, THRONE.getY(), THRONE.getZ() + 0.5, 0, 0);
		one.station(THRONE, THRONE, 20);
		one.enlist();
		master = one.getUUID();
		one.awaken();
		level.addFreshEntity(one);
		changed = true;
		bars();
		tell("alert.mcu.hela", Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 110);
	}

	/** Somebody out of the loaded land has not fallen, but may have been forgotten by the world: the waves do not wait for them. */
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
		return RagnarokRules.cap(players(), level.getServer().getCurrentSmoothedTickTime());
	}

	private List<ServerPlayer> near(double within) {
		return level.players().stream().filter(p -> Math.hypot(p.getX(), p.getZ() - Ragnaroks.GATE.getZ()) < within).toList();
	}

	private int players() {
		return Math.max(1, (int) near(RagnarokRules.SEES).stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
	}

	void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : level.players()) Alerts.send(player, alert);
	}

	/** Heard by all who are part of it, wherever they are. */
	private void sound(SoundEvent sound, float volume, float pitch) {
		for (ServerPlayer player : level.players()) level.playSound(null, player.getX(), player.getY() + 6, player.getZ() - 12, sound, SoundSource.WEATHER, volume, pitch);
	}

	// ------------------------------------------------------------------------------------------------ those who come

	/** On the bridge there, or nearer to the observatory when nobody has that end of it in sight. */
	private Vec3 risen(double x, double z) {
		for (; z < Ragnaroks.GATE.getZ() - 24; z += 8) {
			Vec3 at = new Vec3(x + 0.5, AsgardPlan.GROUND, z);
			if (level.isPositionEntityTicking(BlockPos.containing(at))) return at;
		}
		return null;
	}

	private void send() {
		if (alive.size() >= cap()) return;
		RandomSource random = level.getRandom();
		boolean archer = random.nextInt(toCome.size()) < toCome.archers();
		Vec3 at = risen(random.nextInt(7) - 3, RagnarokRules.RISE_Z - random.nextDouble() * RagnarokRules.RISE_LONG);
		DeadOne one = at == null ? null : (archer ? HelaEntities.DEAD_ARCHER : HelaEntities.DEAD_WARRIOR).create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		raise(one, at, !archer && RagnarokRules.marches(sent));
		sent++;
		toCome = archer ? toCome.plus(0, -1) : toCome.plus(-1, 0);
	}

	void raise(DeadOne one, Vec3 at, boolean marches) {
		one.snapTo(at.x, at.y, at.z, 0, 0);
		one.station(Ragnaroks.GATE, Ragnaroks.GATE.north(12), 26);
		one.enlist(marches);
		alive.add(one.getUUID());
		changed = true;
		one.rise();
		level.addFreshEntity(one);
		one.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.6f);
	}

	boolean hasRoom() {
		return stage == Stage.WAVES && alive.size() < cap();
	}

	/** A blow on the door of the observatory. */
	void strike() {
		if (stage != Stage.WAVES) return;
		gate = RagnarokRules.strike(gate, RagnarokRules.BLOW);
		changed = true;
		Vec3 at = Vec3.atBottomCenterOf(Ragnaroks.GATE);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.2, at.z, 10, 1, 0.6, 0.6, 0.1);
		level.playSound(null, Ragnaroks.GATE, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 0.6f);
		bars();
		if (gate == 0) {
			tell("alert.mcu.ragnarok_lost", Alert.HOSTILE, SoundEvents.WITHER_DEATH, 130);
			leave();
			return;
		}
		if (gate <= RagnarokRules.GATE / 3 && warned != wave) {
			warned = wave;
			tell("alert.mcu.ragnarok_gate", Alert.HOSTILE, SoundEvents.BELL_BLOCK, 70);
		}
	}

	// ------------------------------------------------------------------------------------------------ the end

	/** All of the dead at once. Dying takes them off the list. */
	private void fall(ServerPlayer by) {
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof DeadOne one) {
			if (by != null) one.setLastHurtByPlayer(by, 100);
			one.setHealth(0);
			one.die(by == null ? level.damageSources().genericKill() : level.damageSources().playerAttack(by));
		}
		alive.clear();
	}

	private void win() {
		if (stage == Stage.SETTLING) return;
		fall(null);
		tell("alert.mcu.ragnarok_over", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 130);
		settling();
	}

	/** Without a winner: everybody is gone, or the world has become peaceful. */
	void vanish() {
		if (stage != Stage.SETTLING) leave();
	}

	private void leave() {
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof DeadOne one) go(one);
		if (master != null && level.getEntity(master) instanceof LivingEntity one) go(one);
		settling();
	}

	private void go(LivingEntity one) {
		level.sendParticles(ParticleTypes.POOF, one.getX(), one.getY(0.5), one.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
		one.discard();
	}

	private void settling() {
		alive.clear();
		toCome = Wave.NONE;
		master = null;
		beast = false;
		next(Stage.SETTLING, stage == Stage.THRONE ? Embers.Phase.FADING : Embers.Phase.LIFTING);
		bar.removeAllPlayers();
		gateBar.removeAllPlayers();
		sound(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
		save();
	}

	private boolean settle() {
		if (++clock < stage.lasts()) return true;
		level.removeAttached(HelaModule.EMBERS);
		level.removeAttached(HelaModule.RAGNAROK);
		return false;
	}

	/** Who sees them, and what they say. */
	private void bars() {
		List<ServerPlayer> see = near(RagnarokRules.SEES);
		boolean waves = stage == Stage.WAVES, first = waves || stage == Stage.NOTICE || stage == Stage.THRONE && !(master != null && level.getEntity(master) instanceof Hela);
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!first || !see.contains(player)) bar.removePlayer(player);
		for (ServerPlayer player : new ArrayList<>(gateBar.getPlayers())) if (!waves || !see.contains(player)) gateBar.removePlayer(player);
		if (first) see.forEach(bar::addPlayer);
		if (waves) see.forEach(gateBar::addPlayer);
		if (waves) {
			bar.setName(Component.translatable("event.mcu.ragnarok_wave", wave, RagnarokRules.LAST));
			bar.setProgress(RagnarokRules.bar(alive.size() + toCome.size(), size));
			gateBar.setProgress(gate / (float) RagnarokRules.GATE);
		} else if (stage == Stage.THRONE) {
			bar.setName(Component.translatable("event.mcu.ragnarok_throne"));
			bar.setColor(BossEvent.BossBarColor.RED);
			bar.setProgress(1);
		} else bar.setProgress(Mth.clamp(clock / (float) Stage.NOTICE.lasts(), 0f, 1f));
	}
}
