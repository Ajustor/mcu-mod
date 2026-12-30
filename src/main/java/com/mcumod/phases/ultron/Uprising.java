package com.mcumod.phases.ultron;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.ultron.UprisingRules.Stage;
import com.mcumod.phases.ultron.UprisingRules.Wave;
import com.mcumod.phases.ultron.block.CoreBlock;
import com.mcumod.phases.ultron.block.UltronBlocks;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronEntities;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * An uprising while it goes on: the core, the waves that come for it, their master, the bars. All it has to remember is an
 * {@link UprisingState}, kept with the level; its drones ask {@link #has} whether they still belong here, so that none stays
 * behind. No block of the world is moved, broken or put down for it.
 */
final class Uprising {

	private static final int MISSING = 45, BACK = 100;

	private final ServerLevel level;
	private final BlockPos at;
	private final boolean story;
	private final Set<UUID> alive = new LinkedHashSet<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.uprising"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10),
			coreBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.core"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
	private Stage stage = Stage.NOTICE;
	private Wave toCome = Wave.NONE;
	private UUID master;
	private int clock, wave, size, core = UprisingRules.CORE, gone, sent, missing, warned;
	private boolean changed = true;

	Uprising(ServerLevel level, BlockPos at, boolean story, boolean held) {
		this.level = level;
		this.at = at;
		this.story = story;
		wave = UprisingRules.first(held);
		show(Rising.Phase.WAKING, 0);
		save();
	}

	/** Taken up where it was left. */
	Uprising(ServerLevel level, UprisingState state) {
		this.level = level;
		at = state.at();
		story = state.story();
		stage = state.stage();
		clock = state.clock();
		wave = state.wave();
		size = state.size();
		toCome = state.toCome();
		alive.addAll(state.alive());
		master = state.master().orElse(null);
		core = state.core();
		gone = state.gone();
		switch (stage) {
			case NOTICE -> show(Rising.Phase.WAKING, clock);
			case QUAKE -> show(Rising.Phase.SHAKING, clock);
			case WAVES, MASTER -> show(Rising.Phase.ALOFT, 1000);
			case SETTLING -> show(Rising.Phase.SETTLING, clock);
		}
	}

	private void show(Rising.Phase phase, int ago) {
		level.setAttached(UltronModule.RISING, new Rising(at, phase, level.getGameTime() - ago, story));
	}

	private void save() {
		level.setAttached(UltronModule.UPRISING, new UprisingState(at, story, stage, clock, wave, size, toCome, List.copyOf(alive), Optional.ofNullable(master), core, gone));
		changed = false;
	}

	BlockPos at() {
		return at;
	}

	boolean has(UUID one) {
		return alive.contains(one) || one.equals(master);
	}

	void fell(UUID one) {
		changed |= alive.remove(one);
	}

	/** He fell to somebody: that is the end of it. */
	void beaten(UUID one) {
		if (!one.equals(master)) return;
		master = null;
		win();
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	/** @return false once nothing of it is left */
	boolean tick() {
		if (stage == Stage.SETTLING) return settle();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return true;
		}
		boolean near = level.players().stream().anyMatch(p -> Stories.takesPart(p) && away(p) < UprisingRules.THERE);
		gone = near ? 0 : gone + 1;
		if (gone >= UprisingRules.DESERTED) {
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
		if (story && !level.getBlockState(at).is(UltronBlocks.CORE)) {
			vanish();
			return true;
		}
		clock++;
		switch (stage) {
			case NOTICE -> wake();
			case QUAKE -> quake();
			case WAVES -> waves();
			case MASTER -> master();
			case SETTLING -> { }
		}
		hum();
		if (changed) save();
		return true;
	}

	private void next(Stage to, Rising.Phase phase) {
		stage = to;
		clock = 0;
		changed = true;
		if (phase != null) show(phase, 0);
	}

	private void wake() {
		if (clock % 10 == 0) level.sendParticles(new DustParticleOptions(UltronDrone.RED, 1.5f), at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 4 + clock / 12, 0.7, 0.7, 0.7, 0);
		if (clock % 20 == 0) level.playSound(null, at, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 2.4f, 0.5f + clock / 220f);
		if (clock < stage.lasts()) return;
		next(Stage.QUAKE, Rising.Phase.SHAKING);
		tell("alert.mcu.uprising_quake", Alert.HOSTILE, SoundEvents.WARDEN_EMERGE, 100);
	}

	private void quake() {
		if (clock % 9 == 1) sound(SoundEvents.DEEPSLATE_BREAK, 1f, 0.4f + level.getRandom().nextFloat() * 0.2f);
		if (clock % 34 == 1) sound(SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 0.4f);
		if (clock % 3 == 0) {
			// Dust out of the ground, all over the town.
			double angle = level.getRandom().nextDouble() * Math.PI * 2, far = 4 + level.getRandom().nextDouble() * 26;
			Vec3 from = Invasions.landing(level, at.getX() + Math.cos(angle) * far, at.getZ() + Math.sin(angle) * far);
			if (from != null) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, from.x, from.y + 0.2, from.z, 5, 0.9, 0.1, 0.9, 0.02);
		}
		if (clock < stage.lasts()) return;
		next(Stage.WAVES, Rising.Phase.ALOFT);
		begin(wave);
	}

	private void begin(int number) {
		wave = number;
		clock = 0;
		sent = 0;
		toCome = UprisingRules.wave(number, players());
		size = toCome.size();
		changed = true;
		if (number == UprisingRules.LAST) tell("alert.mcu.uprising_last", Alert.HOSTILE, SoundEvents.RAID_HORN.value(), 90);
		else sound(SoundEvents.RAID_HORN.value(), 1f, 0.7f);
		bars();
	}

	private void waves() {
		if (toCome.size() > 0) {
			if (clock > UprisingRules.BREATH / 2 && clock % UprisingRules.PACE == 0) send();
			return;
		}
		if (!UprisingRules.over(alive.size(), clock)) return;
		if (wave < UprisingRules.LAST) {
			core = UprisingRules.mend(core);
			begin(wave + 1);
			return;
		}
		if (!story) {
			win();
			return;
		}
		// Held, for everybody around: that much is behind them, whatever comes next.
		for (ServerPlayer player : near(UprisingRules.SHARED)) if (Stories.takesPart(player)) Stories.used(player, Uprisings.HELD);
		next(Stage.MASTER, null);
		missing = BACK - 60;
		bars();
	}

	/** Until he falls. If he lost sight of everybody he left: he comes again for whoever does, where he would see them. */
	private void master() {
		if (master != null && level.getEntity(master) instanceof Ultron) {
			missing = 0;
			return;
		}
		BlockPos square = at.subtract(Post.SOKOVIA_CORE).offset(Post.SQUARE);
		if (level.players().stream().noneMatch(p -> Stories.takesPart(p) && !p.isCreative() && (master == null ? away(p) < 28 : Ultron.sees(square, p))) || ++missing < BACK) return;
		missing = 0;
		Ultron one = UltronEntities.ULTRON.create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		Vec3 from = Vec3.atBottomCenterOf(square).add(0, 11, 0);
		one.snapTo(from.x, from.y, from.z, 0, 0);
		one.station(at.subtract(Post.SOKOVIA_CORE).offset(Post.SOKOVIA.at), square, 16);
		one.enlist();
		master = one.getUUID();
		one.awaken(); // before he is there, or he would be seen standing for a moment
		level.addFreshEntity(one);
		changed = true;
		tell("alert.mcu.ultron", Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 110);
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
		return UprisingRules.cap(players(), level.getServer().getCurrentSmoothedTickTime());
	}

	private double away(Entity one) {
		return Math.hypot(one.getX() - at.getX() - 0.5, one.getZ() - at.getZ() - 0.5);
	}

	private List<ServerPlayer> near(double within) {
		return level.players().stream().filter(p -> away(p) < within).toList();
	}

	private int players() {
		return Math.max(1, (int) near(UprisingRules.SEES).stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
	}

	/** Those who are not beside it are told where it is. */
	void announce() {
		Alert plain = SokoviaUprising.INSTANCE.alert(level, at);
		for (ServerPlayer player : near(UprisingRules.THERE)) {
			double x = at.getX() - player.getX(), z = at.getZ() - player.getZ(), away = Math.hypot(x, z);
			if (story || away < 40) {
				Alerts.send(player, plain);
				continue;
			}
			// South is 0, west 1, north 2, east 3.
			int side = Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-x, z)) / 90), 4);
			MutableComponent text = Component.translatable("alert.mcu.uprising.far", Math.round(away / 10) * 10, Component.translatable("direction.mcu." + side));
			Alerts.send(player, new Alert(plain.title(), text, plain.colour(), plain.sound(), plain.ticks()));
		}
	}

	private void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : near(UprisingRules.THERE)) Alerts.send(player, alert);
	}

	/** Heard by all who are part of it. */
	private void sound(SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, sound, SoundSource.WEATHER, volume * 6, pitch);
	}

	private void hum() {
		if (clock % 70 == 0 && stage != Stage.NOTICE) sound(SoundEvents.BEACON_AMBIENT, 0.5f, 0.5f);
		if (stage.ordinal() >= Stage.WAVES.ordinal() && level.getRandom().nextInt(240) == 0) sound(SoundEvents.DEEPSLATE_BREAK, 0.8f, 0.4f);
	}

	// ------------------------------------------------------------------------------------------------ those who come

	private void send() {
		if (alive.size() >= cap()) return;
		RandomSource random = level.getRandom();
		int pick = random.nextInt(toCome.size());
		boolean carrier = pick < toCome.carriers(), striker = !carrier && pick < toCome.carriers() + toCome.strikers();
		EntityType<UltronDrone> type = carrier ? UltronEntities.ULTRON_CARRIER : striker ? UltronEntities.ULTRON_STRIKER : UltronEntities.ULTRON_SENTINEL;
		// Out of the sky, from a different side each time.
		double angle = sent * 2.4 + random.nextDouble();
		Vec3 heart = Vec3.atCenterOf(at), landing = landing(heart, angle);
		UltronDrone one = type.create(level, EntitySpawnReason.EVENT);
		if (one == null || landing == null) return;
		Vec3 from = heart.add(Math.cos(angle) * 44, 20 + random.nextDouble() * 8, Math.sin(angle) * 44);
		if (!level.isPositionEntityTicking(BlockPos.containing(from))) from = landing.add(0, 24, 0);
		one.snapTo(from.x, from.y, from.z, 0, 0);
		enlist(one, UprisingRules.seeks(sent++));
		if (!carrier) one.flyTo(landing);
		level.addFreshEntity(one);
		toCome = carrier ? toCome.plus(0, 0, -1) : striker ? toCome.plus(0, -1, 0) : toCome.plus(-1, 0, 0);
	}

	private Vec3 landing(Vec3 around, double angle) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 24; i++) {
			double turn = angle + (random.nextDouble() - 0.5) * (0.4 + i * 0.25), far = 15 + random.nextDouble() * 11;
			Vec3 one = Invasions.landing(level, around.x + Math.cos(turn) * far, around.z + Math.sin(turn) * far);
			if (one != null && Math.abs(one.y - around.y) < 14) return one;
		}
		return null;
	}

	void enlist(UltronDrone one, boolean seeks) {
		one.enlist(seeks ? at : null);
		alive.add(one.getUUID());
		changed = true;
	}

	/** Out of a carrier, or at the call of their master. */
	int drop(Entity from, int count) {
		int done = 0;
		for (int i = 0; i < count && alive.size() < cap(); i++) {
			UltronDrone one = Uprisings.release(level, from, i);
			if (one == null) continue;
			enlist(one, false);
			level.addFreshEntity(one);
			done++;
		}
		return done;
	}

	boolean hasRoom() {
		return alive.size() < cap();
	}

	/** A blow on the core. */
	void strike(UltronDrone by) {
		if (stage != Stage.WAVES) return;
		core = UprisingRules.strike(core, UprisingRules.BLOW);
		changed = true;
		Vec3 heart = Vec3.atCenterOf(at);
		level.sendParticles(new DustParticleOptions(0x57B8FF, 1.4f), heart.x, heart.y, heart.z, 14, 0.5, 0.5, 0.5, 0);
		level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7f, 0.7f);
		bars();
		if (core == 0) {
			tell("alert.mcu.uprising_lost", Alert.HOSTILE, SoundEvents.WITHER_DEATH, 130);
			leave();
			return;
		}
		if (core <= UprisingRules.CORE / 3 && warned != wave) {
			warned = wave;
			tell("alert.mcu.uprising_core", Alert.HOSTILE, SoundEvents.BELL_BLOCK, 70);
		}
	}

	// ------------------------------------------------------------------------------------------------ the end

	private void win() {
		if (stage == Stage.SETTLING) return;
		ServerPlayer by = near(UprisingRules.SHARED).stream().filter(Stories::takesPart).findFirst().orElse(null);
		// Dying takes them off the list.
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof UltronDrone one) {
			if (by != null) one.setLastHurtByPlayer(by, 100);
			one.setHealth(0);
			one.die(by == null ? level.damageSources().genericKill() : level.damageSources().playerAttack(by));
		}
		if (!story) {
			spoils();
			tell("alert.mcu.uprising_over", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 120);
		}
		settling();
	}

	/** What a core that nobody called leaves behind. */
	private void spoils() {
		Vec3 heart = Vec3.atCenterOf(at);
		var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("events/uprising")));
		for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, heart).create(LootContextParamSets.CHEST))) {
			level.addFreshEntity(new ItemEntity(level, heart.x, heart.y, heart.z, stack));
		}
		level.sendParticles(ParticleTypes.EXPLOSION, heart.x, heart.y, heart.z, 3, 0.4, 0.4, 0.4, 0);
	}

	/** Without a winner: everybody is gone, or the world has become peaceful. */
	void vanish() {
		if (stage != Stage.SETTLING) leave();
	}

	private void leave() {
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof UltronDrone one) go(one);
		if (master != null && level.getEntity(master) instanceof Ultron one) go(one);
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
		next(Stage.SETTLING, Rising.Phase.SETTLING);
		bar.removeAllPlayers();
		coreBar.removeAllPlayers();
		if (story) {
			// Read from the disk if need be: nothing may stay lit where nobody is.
			level.getChunk(at);
			CoreBlock.light(level, at, false);
		}
		sound(SoundEvents.BEACON_DEACTIVATE, 1f, 0.5f);
		level.setAttached(UltronModule.LAST_UPRISING, level.getGameTime());
		save();
	}

	private boolean settle() {
		if (clock % 9 == 1) sound(SoundEvents.DEEPSLATE_BREAK, 0.8f, 0.5f);
		if (++clock < stage.lasts()) return true;
		level.removeAttached(UltronModule.RISING);
		level.removeAttached(UltronModule.UPRISING);
		return false;
	}

	/** Who sees them, and what they say. */
	private void bars() {
		List<ServerPlayer> see = near(UprisingRules.SEES);
		boolean waves = stage == Stage.WAVES, first = stage != Stage.MASTER;
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!first || !see.contains(player)) bar.removePlayer(player);
		for (ServerPlayer player : new ArrayList<>(coreBar.getPlayers())) if (!waves || !see.contains(player)) coreBar.removePlayer(player);
		if (first) see.forEach(bar::addPlayer);
		if (waves) see.forEach(coreBar::addPlayer);
		if (waves) {
			bar.setName(Component.translatable("event.mcu.uprising_wave", wave, UprisingRules.LAST));
			bar.setProgress(UprisingRules.bar(alive.size() + toCome.size(), size));
			coreBar.setProgress(core / (float) UprisingRules.CORE);
		} else {
			int before = stage == Stage.NOTICE ? 0 : Stage.NOTICE.lasts();
			bar.setProgress(Mth.clamp((before + clock) / (float) (Stage.NOTICE.lasts() + Stage.QUAKE.lasts()), 0f, 1f));
		}
	}
}
