package com.mcumod.phases.outriders;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.core.energy.DomeGap;
import com.mcumod.core.energy.DomeGaps;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergySphere;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.outriders.AssaultState.Chiefs;
import com.mcumod.phases.outriders.OutriderRules.Stage;
import com.mcumod.phases.outriders.entity.Lieutenant;
import com.mcumod.phases.outriders.entity.NeedleShip;
import com.mcumod.phases.outriders.entity.Outrider;
import com.mcumod.phases.outriders.entity.OutriderEntities;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.wakanda.WakandaCities;
import com.mcumod.phases.wakanda.WakandaCities.City;
import com.mcumod.phases.wakanda.WakandaPlan;
import com.mcumod.phases.wakanda.block.DomeGeneratorBlock;
import com.mcumod.phases.wakanda.block.WakandaBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The assault on a hidden city while it goes on: three ships, the Outriders on its dome, the section that gives way, their two
 * lieutenants. All it has to remember is an {@link AssaultState}, kept with the level, with how the city was before: whatever ends it,
 * {@link #restore} puts that back, once. No block is moved, broken or put down for it.
 */
public final class Assault {

	/** Seconds after which one that is not loaded any more is taken off the list. */
	private static final int MISSING = 45;
	private static final int EMBER = 0xFF8A3D;

	private final ServerLevel level;
	private final City city;
	private final Set<UUID> alive = new LinkedHashSet<>();
	/** The players who were there while it was held: those who lie dead when it is won have won too. */
	private final Set<UUID> fought = new HashSet<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final List<BlockPos> ships = new ArrayList<>();
	private final Map<BlockPos, NeedleShip> shown = new HashMap<>();
	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.outriders"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10),
			domeBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("event.mcu.outriders_dome"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
	private final EnergyReserve before;
	private final long posts;
	/** The dome as it was a second ago at most: only what it has left ever changes. */
	private EnergyDome dome;
	private Stage stage = Stage.NOTICE;
	private Chiefs chiefs = Chiefs.NONE;
	private boolean open, changed = true;
	private float shield = OutriderRules.SHIELD;
	private int generator = OutriderRules.GENERATOR, clock, wave = 1, size, toCome, gone, sent, players = 1, warned, giantAway = OutriderRules.BACK, lanceAway = OutriderRules.BACK;
	private long rippled, heard;
	private int ripples;

	Assault(ServerLevel level, City city, Stage first, int wave) {
		this.level = level;
		this.city = city;
		this.wave = wave;
		dome = EnergyDomes.of(level, city.generator());
		before = dome.reserve();
		posts = WakandaCities.posts(level, city);
		players = players();
		stage = first;
		dusk(false, 0);
		if (first == Stage.LAST) last();
		save();
	}

	/** Taken up where it was left. */
	Assault(ServerLevel level, AssaultState state) {
		this.level = level;
		city = WakandaCities.all(level).stream().filter(c -> c.middle().equals(state.middle())).findFirst().orElse(new City(state.middle(), 0));
		dome = EnergyDomes.of(level, city.generator());
		stage = state.stage();
		clock = state.clock();
		wave = state.wave();
		size = state.size();
		toCome = state.toCome();
		alive.addAll(state.alive());
		chiefs = state.chiefs();
		shield = state.shield();
		generator = state.generator();
		gone = state.gone();
		open = state.open();
		posts = state.posts();
		before = state.reserve();
		ships.addAll(state.ships());
		dusk(stage == Stage.SETTLING, stage == Stage.SETTLING || stage == Stage.NOTICE ? clock : 1000);
		if (open && stage != Stage.SETTLING) gap(1000);
	}

	private void dusk(boolean lifts, int ago) {
		level.setAttached(OutriderModule.DUSK, new Dusk(city.middle(), lifts, level.getGameTime() - ago));
	}

	private void gap(int ago) {
		level.setAttached(DomeGaps.GAP, new DomeGap(city.generator(), 0, OutriderRules.GAP, OutriderRules.ARCH, level.getGameTime() - ago));
	}

	private void save() {
		level.setAttached(OutriderModule.ASSAULT, new AssaultState(city.middle(), stage, clock, wave, size, toCome, List.copyOf(alive), chiefs, shield, generator, gone, open, posts, before, List.copyOf(ships)));
		changed = false;
	}

	// ------------------------------------------------------------------------------------------------ what its creatures ask

	boolean has(UUID one) {
		return stage != Stage.SETTLING && (alive.contains(one) || chiefs.has(one));
	}

	boolean owns(NeedleShip ship) {
		return shown.containsValue(ship);
	}

	public EnergySphere sphere() {
		return dome == null ? new EnergySphere(at(0, 0), WakandaPlan.RADIUS) : dome.sphere();
	}

	/** Whether there is a way in. */
	public boolean isOpen() {
		return open;
	}

	public BlockPos generator() {
		return city.generator();
	}

	public BlockPos middle() {
		return city.middle();
	}

	/** On the ground of the city, counted from its middle. Its gate looks at +z. */
	public Vec3 at(double x, double z) {
		return new Vec3(city.middle().getX() + 0.5 + x, city.middle().getY() + 1, city.middle().getZ() + 0.5 + z);
	}

	/** Where the guard of that post waits behind the gate, before it goes out after them and once it is back; null when it has to stay where it is. */
	Vec3 rally(int post) {
		if (stage == Stage.SETTLING || post < 0 || post >= WakandaPlan.POSTS.size() || WakandaPlan.POSTS.get(post).y() != 1) return null;
		return at(post * 5 % 17 - 8, 56 + post % 3 * 2.5);
	}

	/** One more, whatever was planned: for those who measure what a crowd costs. */
	public void join(Outrider one) {
		alive.add(one.getUUID());
		changed = true;
	}

	void fell(UUID one) {
		changed |= alive.remove(one);
	}

	/** A lieutenant fell to somebody. */
	void beaten(Lieutenant one) {
		if (!chiefs.has(one.getUUID())) return;
		chiefs = chiefs.without(one.getUUID());
		changed = true;
		if (chiefs.fell()) win();
		else tell(one.getType() == OutriderEntities.PROXIMA ? "alert.mcu.proxima_3" : "alert.mcu.cull_obsidian_3", Alert.NEWS, SoundEvents.RAVAGER_DEATH, 90);
	}

	/** One of them strikes the dome there. Each wave of light is a message to everybody: a few are enough. */
	public void batter(ServerLevel level, Vec3 at, float strength) {
		if (stage != Stage.WAVES || open) return;
		shield = OutriderRules.struck(shield, players);
		long now = level.getGameTime();
		if (rippled != now) ripples = 0;
		rippled = now;
		if (ripples++ < 2) EnergyDomes.ripple(level, sphere().surface(at, 0), strength);
		if (now - heard >= 5) {
			heard = now;
			level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2.2f, 0.5f + shield / OutriderRules.SHIELD * 0.4f);
		}
		if (shield <= OutriderRules.SHIELD / 3 && warned != wave) {
			warned = wave;
			tell("alert.mcu.outriders_weak", Alert.HOSTILE, SoundEvents.BELL_BLOCK, 70);
		}
		if (OutriderRules.opens(stage, shield)) open();
	}

	/** One of them strikes the generator. */
	public void bite(ServerLevel level, Outrider by) {
		if (stage == Stage.SETTLING || !open) return;
		generator = Math.max(0, generator - OutriderRules.BITE);
		changed = true;
		Vec3 at = Vec3.atCenterOf(generator());
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.4, at.z, 12, 0.5, 0.4, 0.5, 0.2);
		level.playSound(null, generator(), SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.BLOCKS, 1.4f, 0.6f);
		bars();
		if (generator == 0) lose();
		else if (generator == OutriderRules.GENERATOR / 2 || generator == OutriderRules.GENERATOR - 1) tell("alert.mcu.outriders_generator", Alert.HOSTILE, SoundEvents.BELL_BLOCK, 80);
	}

	// ------------------------------------------------------------------------------------------------ as time goes

	/** @return false once nothing of it is left */
	boolean tick() {
		if (stage == Stage.SETTLING) return settle();
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			vanish();
			return true;
		}
		boolean near = near(OutriderRules.SEES).stream().anyMatch(Stories::takesPart);
		gone = near ? 0 : gone + 1;
		if (gone >= OutriderRules.DESERTED) {
			vanish();
			return true;
		}
		if (level.getGameTime() % 20 == 0) {
			if (cut()) {
				lose();
				return true;
			}
			if (near) {
				players = players();
				if (stage != Stage.NOTICE) near(OutriderRules.SHARED).stream().filter(Stories::takesPart).forEach(p -> fought.add(p.getUUID()));
				muster();
			}
			refill();
			bars();
			save();
		}
		// With nobody there, or everybody at the other end of the city, all of it waits.
		if (!near || !level.isPositionEntityTicking(BlockPos.containing(at(0, 74)))) return true;
		clock++;
		switch (stage) {
			case NOTICE -> fall();
			case WAVES -> waves();
			case LAST -> lead();
			case SETTLING -> { }
		}
		if (changed) save();
		return true;
	}

	/** Whether the generator does not feed the dome any more, whoever saw to that. */
	private boolean cut() {
		dome = EnergyDomes.of(level, generator());
		if (dome == null) return true;
		if (!level.isLoaded(generator())) return false;
		BlockState state = level.getBlockState(generator());
		return !state.is(WakandaBlocks.GENERATOR) || !state.getValue(DomeGeneratorBlock.ON);
	}

	/** What it lost to them is counted here: the dome only says it, and what else strikes it changes nothing. */
	private void refill() {
		EnergyDomes.refill(level, generator(), new EnergyReserve(dome.rules().capacity() * OutriderRules.shows(shield), level.getGameTime(), false));
	}

	private void next(Stage to) {
		stage = to;
		clock = 0;
		changed = true;
	}

	/** The horns of the city, and three needles that come down out of the dark. */
	private void fall() {
		if (clock == 20 || clock == 170) sound(SoundEvents.RAID_HORN.value(), 1.3f, 0.7f);
		if (clock % 70 == 60) sound(SoundEvents.WARDEN_NEARBY_CLOSER, 1f, 0.6f);
		if (clock >= 60 && (clock - 60) % 35 == 0 && ships.size() < OutriderRules.SHIPS) ship(OutriderRules.FALLS);
		if (clock < stage.lasts()) return;
		next(Stage.WAVES);
		begin(wave);
	}

	/** In front of the gate, on open ground: a ship that finds no room there yet is tried again later. */
	private void ship(int falls) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 24; i++) {
			double angle = OutriderRules.ship(ships.size() + 1) + (random.nextDouble() - 0.5) * 0.02 * i, far = OutriderRules.SHIP_FAR - i % 6 * 2.5 + random.nextDouble() * 2;
			Vec3 at = Invasions.landing(level, at(Math.sin(angle) * far, 0).x, at(0, Math.cos(angle) * far).z);
			if (at == null || Math.abs(at.y - city.middle().getY()) > 40) continue;
			BlockPos feet = BlockPos.containing(at);
			ships.add(feet);
			shown.put(feet, NeedleShip.fall(level, feet, level.getGameTime() + falls));
			changed = true;
			return;
		}
	}

	private void begin(int number) {
		wave = number;
		clock = 0;
		toCome = size = OutriderRules.wave(number, players);
		changed = true;
		sound(SoundEvents.RAVAGER_ROAR, 1f, 0.5f);
		bars();
	}

	private void waves() {
		if (toCome > 0) {
			if (clock > OutriderRules.BREATH / 2 && clock % OutriderRules.PACE == 0) send();
			return;
		}
		if (!OutriderRules.over(alive.size(), clock)) return;
		if (wave >= OutriderRules.LAST) {
			last();
			return;
		}
		if (!open) shield = OutriderRules.mend(shield);
		begin(wave + 1);
	}

	/** A section of the dome gives way, in front of the gate. */
	private void open() {
		if (open) return;
		open = true;
		changed = true;
		gap(0);
		Vec3 at = sphere().surface(at(0, WakandaPlan.RADIUS), 0);
		EnergyDomes.ripple(level, at, 3);
		level.sendParticles(ParticleTypes.EXPLOSION, true, true, at.x, at.y + 3, at.z, 12, 4, 3, 1, 0);
		sound(SoundEvents.BEACON_DEACTIVATE, 1.6f, 0.5f);
		sound(SoundEvents.GLASS_BREAK, 1.4f, 0.4f);
		tell("alert.mcu.outriders_open", Alert.HOSTILE, SoundEvents.WITHER_BREAK_BLOCK, 110);
		bars();
	}

	private void last() {
		open();
		next(Stage.LAST);
		wave = OutriderRules.LAST + 1;
		toCome = size = OutriderRules.wave(wave, players);
		giantAway = lanceAway = OutriderRules.BACK;
	}

	/** The last of them, and their two lieutenants: when both have fallen, it is won. */
	private void lead() {
		if (toCome > 0 && clock > DomeGap.OPENS && clock % OutriderRules.PACE == 0) send();
		if (clock < OutriderRules.CHIEFS) return;
		if (clock == OutriderRules.CHIEFS) tell("alert.mcu.outriders_last", Alert.HOSTILE, SoundEvents.WITHER_SPAWN, 110);
		if (!chiefs.giantFell()) {
			if (chiefs.giant().map(level::getEntity).orElse(null) instanceof Lieutenant) giantAway = 0;
			else if (++giantAway >= OutriderRules.BACK) {
				Lieutenant one = chief(OutriderEntities.CULL_OBSIDIAN, -4);
				if (one != null) chiefs = chiefs.giant(one.getUUID());
			}
		}
		if (!chiefs.lanceFell()) {
			if (chiefs.lance().map(level::getEntity).orElse(null) instanceof Lieutenant) lanceAway = 0;
			else if (++lanceAway >= OutriderRules.BACK) {
				Lieutenant one = chief(OutriderEntities.PROXIMA, 4);
				if (one != null) chiefs = chiefs.lance(one.getUUID());
			}
		}
	}

	/** In front of the open section. Only for somebody who can meet them. */
	private Lieutenant chief(EntityType<? extends Lieutenant> type, double side) {
		if (level.players().stream().noneMatch(p -> Stories.takesPart(p) && !p.isCreative() && p.distanceToSqr(at(0, 72)) < 60 * 60)) return null;
		Vec3 at = ground(side, WakandaPlan.RADIUS + 9);
		Lieutenant one = at == null ? null : type.create(level, EntitySpawnReason.EVENT);
		if (one == null) return null;
		one.snapTo(at.x, at.y, at.z, 180, 0);
		one.station(generator(), BlockPos.containing(at(0, 68)), 24);
		one.enlist();
		one.awaken(); // before anybody sees it, or it would be seen standing for a moment
		level.addFreshEntity(one);
		changed = true;
		if (type == OutriderEntities.CULL_OBSIDIAN) giantAway = 0;
		else lanceAway = 0;
		return one;
	}

	/** On the ground there, or a little nearer; null when nothing of it is loaded. */
	private Vec3 ground(double x, double z) {
		for (int i = 0; i < 8; i++) {
			Vec3 at = Invasions.landing(level, at(x, 0).x, at(0, z - i * (z > WakandaPlan.RADIUS ? 0.7 : 1)).z);
			if (at != null) return at;
		}
		return null;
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
		for (BlockPos at : ships) {
			NeedleShip ship = shown.get(at);
			if ((ship == null || ship.isRemoved()) && level.isPositionEntityTicking(at)) shown.put(at, NeedleShip.fall(level, at, level.getGameTime()));
		}
		if (stage != Stage.NOTICE && ships.size() < OutriderRules.SHIPS && level.getGameTime() % 100 == 0) ship(OutriderRules.FALLS);
	}

	private List<ServerPlayer> near(double within) {
		return level.players().stream().filter(p -> Math.hypot(p.getX() - city.middle().getX(), p.getZ() - city.middle().getZ()) < within).toList();
	}

	private int players() {
		return Math.max(1, (int) near(OutriderRules.SEES).stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
	}

	private int cap() {
		return OutriderRules.cap(players, level.getServer().getCurrentSmoothedTickTime());
	}

	/** One more jumps down from a ship. */
	private void send() {
		if (alive.size() >= cap()) return;
		RandomSource random = level.getRandom();
		List<BlockPos> down = shown.entrySet().stream().filter(e -> !e.getValue().isRemoved() && e.getValue().isDown(level.getGameTime()) && level.isPositionEntityTicking(e.getKey())).map(Map.Entry::getKey).toList();
		double angle = random.nextDouble() * Math.PI * 2;
		Vec3 at, speed = new Vec3(Math.sin(angle) * 0.45, 0.2, Math.cos(angle) * 0.45);
		if (!down.isEmpty()) at = Vec3.atBottomCenterOf(down.get(random.nextInt(down.size()))).add(Math.sin(angle) * 3.4, 6, Math.cos(angle) * 3.4);
		else {
			// No ship in sight of anybody: out of the grass, nearer to the dome.
			double turn = Math.toRadians(random.nextDouble() * 70 - 35), far = WakandaPlan.RADIUS + 10 + random.nextDouble() * 8;
			at = Invasions.landing(level, at(Math.sin(turn) * far, 0).x, at(0, Math.cos(turn) * far).z);
		}
		Outrider one = at == null ? null : OutriderEntities.OUTRIDER.create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		one.snapTo(at.x, at.y, at.z, (float) -Math.toDegrees(angle), 0);
		one.enlist(OutriderRules.digs(sent++));
		one.fall(speed);
		alive.add(one.getUUID());
		toCome--;
		changed = true;
		level.addFreshEntity(one);
		level.sendParticles(new DustParticleOptions(EMBER, 1.6f), at.x, at.y + 0.6, at.z, 10, 0.4, 0.4, 0.4, 0);
	}

	void tell(String key, int colour, SoundEvent sound, int ticks) {
		Alert alert = new Alert(Component.translatable(key), Component.translatable(key + ".text"), colour, sound, ticks);
		for (ServerPlayer player : near(OutriderRules.SEES)) Alerts.send(player, alert);
	}

	/** Heard by all who are part of it, wherever they are: from the side of the gate. */
	private void sound(SoundEvent sound, float volume, float pitch) {
		for (ServerPlayer player : near(OutriderRules.SEES)) level.playSound(null, player.getX(), player.getY() + 6, player.getZ() + 12, sound, SoundSource.WEATHER, volume, pitch);
	}

	// ------------------------------------------------------------------------------------------------ the end

	private void win() {
		if (stage == Stage.SETTLING) return;
		near(OutriderRules.SHARED).stream().filter(Stories::takesPart).forEach(p -> fought.add(p.getUUID()));
		List<ServerPlayer> winners = level.getServer().getPlayerList().getPlayers().stream().filter(p -> fought.contains(p.getUUID())).toList();
		// The others were nothing without them.
		for (UUID id : List.copyOf(alive)) if (level.getEntity(id) instanceof Outrider one) {
			if (!winners.isEmpty()) one.setLastHurtByPlayer(winners.getFirst(), 100);
			one.kill(level);
		}
		tell("alert.mcu.outriders_over", Alert.NEWS, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 140);
		for (ServerPlayer player : winners) {
			Stories.used(player, Assaults.HELD);
			OutriderRewards.give(player);
		}
		settling();
	}

	private void lose() {
		if (stage == Stage.SETTLING) return;
		tell("alert.mcu.outriders_lost", Alert.HOSTILE, SoundEvents.WITHER_DEATH, 140);
		leave();
	}

	/** Without a winner: everybody is gone, the world has become peaceful, or somebody stopped it. */
	void vanish() {
		if (stage != Stage.SETTLING) leave();
	}

	private void leave() {
		for (UUID id : List.copyOf(alive)) go(id);
		chiefs.giant().ifPresent(this::go);
		chiefs.lance().ifPresent(this::go);
		settling();
	}

	private void go(UUID id) {
		if (!(level.getEntity(id) instanceof LivingEntity one)) return;
		level.sendParticles(ParticleTypes.POOF, one.getX(), one.getY(0.5), one.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
		one.discard();
	}

	private void settling() {
		alive.clear();
		toCome = 0;
		chiefs = Chiefs.NONE;
		open = false;
		next(Stage.SETTLING);
		restore();
		dusk(true, 0);
		shown.values().forEach(NeedleShip::leave);
		bar.removeAllPlayers();
		domeBar.removeAllPlayers();
		sound(SoundEvents.BEACON_ACTIVATE, 1f, 0.6f);
		save();
	}

	/** The city is what it was: its dome whole and with what it had, and those who live there at their posts, unhurt. */
	private void restore() {
		level.removeAttached(DomeGaps.GAP);
		EnergyDomes.refill(level, generator(), before);
		WakandaCities.mend(level, city, posts);
	}

	private boolean settle() {
		if (++clock < stage.lasts()) return true;
		level.removeAttached(OutriderModule.DUSK);
		level.removeAttached(OutriderModule.ASSAULT);
		return false;
	}

	/** Who sees them, and what they say. */
	private void bars() {
		if (stage == Stage.SETTLING) return;
		List<ServerPlayer> see = near(OutriderRules.SEES);
		boolean first = stage != Stage.LAST, second = stage != Stage.NOTICE; // the lieutenants bring their own
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!first || !see.contains(player)) bar.removePlayer(player);
		for (ServerPlayer player : new ArrayList<>(domeBar.getPlayers())) if (!second || !see.contains(player)) domeBar.removePlayer(player);
		if (first) see.forEach(bar::addPlayer);
		if (second) see.forEach(domeBar::addPlayer);
		if (stage == Stage.NOTICE) bar.setProgress(OutriderRules.bar(clock, stage.lasts()));
		else {
			bar.setName(Component.translatable("event.mcu.outriders_wave", Math.min(wave, OutriderRules.LAST), OutriderRules.LAST));
			bar.setProgress(OutriderRules.bar(alive.size() + toCome, size));
		}
		domeBar.setName(Component.translatable(open ? "event.mcu.outriders_generator" : "event.mcu.outriders_dome"));
		domeBar.setColor(open ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PURPLE);
		domeBar.setProgress(open ? OutriderRules.bar(generator, OutriderRules.GENERATOR) : OutriderRules.bar(shield, OutriderRules.SHIELD));
	}
}
