package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.SuitStance.Mode;
import com.mcumod.core.suit.SuitTask;
import com.mcumod.core.suit.SuitTask.Kind;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.KnownStation;
import com.mcumod.phases.stark.station.Stations;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import com.mcumod.phases.stark.ward.Legion;
import com.mcumod.phases.stark.ward.SuitOrders;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The Legion Protocol: several suits under orders, those that escort, the ones that come for a while. {@code MCU_PART}: iron_legion for all of
 * it, or legion_ and rules, help, eight, mishaps, left (the game closed in the middle of it) or films alone. The parts are counted at every tick.
 */
final class LegionScenes extends HeroScenes {

	private static final int SUIT = 8, STATIONS = 10;
	private static final List<SuitDefinition> SUITS = List.of(Phase2Suits.MARK_43, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase1Suits.MARK_VIII, Phase3Suits.MARK_46, Phase2Suits.MARK_42,
			Phase3Suits.MARK_45, Phase3Suits.MARK_47, Phase1Suits.MARK_VII, Phase3Suits.MARK_39);
	private static final String[] FULL = {Legion.PROTOCOL, "suit_reinforcements", Legion.PLATING, Legion.PLATING, Legion.PLATING, Legion.TWINS, "iron_legion"};

	private static volatile int least, most, distinct, together;
	private static volatile double closest;
	private static volatile String odd = "", close = "";
	private static volatile List<BlockPos> places = List.of();
	/** When each of those that are out was first there, and how many ticks each has been. */
	private static final Map<UUID, Integer> FIRST = new LinkedHashMap<>(), STAYED = new LinkedHashMap<>();
	private static final Set<UUID> HUNTED = new HashSet<>();
	private static boolean counting;

	private LegionScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		plan(y);
	}

	private static void plan(int y) {
		List<BlockPos> all = new ArrayList<>();
		for (int i = 0; i < STATIONS; i++) all.add(new BlockPos(50 + 5 * (i % 5), y, 8 + 5 * (i / 5)));
		places = List.copyOf(all);
	}

	/** For two players: eight stations and their suits, and an owner who has learnt all of it. */
	static void lay(ServerPlayer owner, int y) {
		ServerLevel level = owner.level();
		plan(y);
		HeroPowers.addXp(owner, IronManAbilities.PATH, 1_000_000);
		HeroProgress progress = HeroPowers.progress(owner);
		for (String skill : FULL) progress = progress.buy(SkillTree.get(skill));
		owner.setAttached(McuAttachments.HERO_PROGRESS, progress);
		for (int i = 0; i < 8; i++) {
			var state = StarkBlocks.STATION.defaultBlockState();
			level.setBlockAndUpdate(places.get(i), state);
			state.getBlock().setPlacedBy(level, places.get(i), state, owner, ItemStack.EMPTY);
			((SuitStationBlockEntity) level.getBlockEntity(places.get(i))).accept(owner.getUUID(), pieces(level, SUITS.get(i), 190_000 - 10_000 * i));
		}
		least = most = 8 * SUIT;
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> watch(server.overworld()));
		counting = true;
	}

	/** The parts now, the fewest and the most there were, whole suits at home. */
	static String report(ServerLevel level) {
		return parts(level) + " " + least + " " + most + " " + homes(level);
	}

	static void play(ClientGameTestContext ctx, String part) {
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> watch(server.overworld()));
		counting = true;
		boolean all = part.equals("iron_legion");
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			LegionScenes scenes = new LegionScenes(ctx, sp, ground);
			scenes.stage();
			if (all || part.equals("legion_rules")) scenes.rules();
			if (all || part.equals("legion_help")) scenes.help();
			if (all || part.equals("legion_mishaps")) scenes.mishaps();
			if (all || part.equals("legion_eight")) scenes.eight(); // after those where the player dies: from here on there are two in that world
			if (part.equals("legion_films")) scenes.films();
			if (all || part.equals("legion_left")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (all || part.equals("legion_left")) try (TestSingleplayerContext sp = save.open()) {
			LegionScenes scenes = new LegionScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** Every tick, on the server: how many parts there are, who is out and since when, whom they fight, how close they get. */
	private static void watch(ServerLevel level) {
		int n = parts(level), tick = level.getServer().getTickCount();
		if (n < least || n > most) odd += (odd.isEmpty() ? "" : ", ") + n + " at " + tick;
		least = Math.min(least, n);
		most = Math.max(most, n);
		List<? extends SuitSentry> out = level.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.isAlive() && s.suit() != null && s.task().isCalled());
		Set<UUID> targets = new HashSet<>();
		for (SuitSentry suit : out) {
			FIRST.putIfAbsent(suit.getUUID(), tick);
			STAYED.merge(suit.getUUID(), 1, Integer::sum);
			if (suit.getTarget() == null) continue;
			targets.add(suit.getTarget().getUUID());
			HUNTED.add(suit.getTarget().getUUID());
		}
		distinct = Math.max(distinct, targets.size());
		together = Math.max(together, out.size());
		for (SuitSentry one : out) for (SuitSentry other : out) {
			if (one.getId() >= other.getId() || one.mode() == Mode.APART || other.mode() == Mode.APART || one.distanceTo(other) >= closest) continue;
			closest = one.distanceTo(other);
			close = one.suit().id() + " " + one.mode() + " and " + other.suit().id() + " " + other.mode() + " at " + tick;
		}
	}

	private static int parts(ServerLevel overworld) {
		int n = 0;
		for (ServerLevel level : overworld.getServer().getAllLevels()) n += StationScenes.carried(level) + Stations.of(level).inTransit().mapToInt(StationScenes::one).sum();
		for (BlockPos at : places) {
			if (overworld.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) { // nobody near: what is known of it
				for (ServerPlayer p : overworld.getServer().getPlayerList().getPlayers()) for (KnownStation station : Stations.of(overworld).of(p.getUUID())) if (station.pos().equals(at)) n += Integer.bitCount(station.mask());
			} else if (overworld.getBlockEntity(at) instanceof SuitStationBlockEntity there) for (SuitPiece piece : SuitPiece.values()) n += StationScenes.one(there.piece(piece));
		}
		return n;
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "immediate_respawn true", "mob_griefing false", "keep_inventory false")) command("gamerule " + rule);
		command("time set noon");
		command("spawnpoint @a 60 " + y + " 0");
	}

	/** Nothing and nobody but the player, with these skills of the way, or none of it. */
	private void clean(String... skills) {
		command("gamemode survival @a");
		level(l -> {
			for (BlockPos at : places) {
				if (l.getBlockEntity(at) instanceof SuitStationBlockEntity station) for (SuitPart part : SuitPart.values()) while (!station.release(part).isEmpty()) ;
				l.removeBlock(at, false);
			}
			return 0;
		});
		command("kill @e[type=!minecraft:player]");
		command("kill @e[type=minecraft:item]");
		command("effect clear @a");
		for (int up = 0; up <= 12; up += 3) command("fill 30 " + (y + up) + " -40 90 " + (y + up + 2) + " 20 air");
		command("fill 30 " + (y - 1) + " -40 90 " + (y - 1) + " 20 grass_block");
		learn(skills);
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(4);
		start(0);
	}

	private void learn(String... skills) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			HeroPowers.addXp(p, IronManAbilities.PATH, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p);
			for (String skill : skills) progress = progress.buy(SkillTree.get(skill));
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ready();
	}

	private void ready() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
	}

	private void start(int suits) {
		ctx.waitTicks(1);
		sp.getServer().runOnServer(s -> {
			least = most = suits * SUIT;
			odd = close = "";
			distinct = together = 0;
			closest = 1000;
			FIRST.clear();
			STAYED.clear();
			HUNTED.clear();
		});
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private <T> T player(Function<ServerPlayer, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private Vec3 at(double x, double up, double z) {
		return new Vec3(x, y + up, z);
	}

	/** One of theirs, with that suit in it unless it is null. */
	private void station(int which, SuitDefinition suit, long charge) {
		BlockPos at = places.get(which);
		int[] id = UUIDUtil.uuidToIntArray(player(ServerPlayer::getUUID));
		level(l -> l.setBlockAndUpdate(at, StarkBlocks.STATION.defaultBlockState()));
		command("data merge block " + at.getX() + " " + at.getY() + " " + at.getZ() + " {owner:[I;" + id[0] + "," + id[1] + "," + id[2] + "," + id[3] + "]}");
		if (suit != null) level(l -> {
			if (!((SuitStationBlockEntity) l.getBlockEntity(at)).accept(l.players().getFirst().getUUID(), pieces(l, suit, charge))) McuMod.LOGGER.error("[check] FAIL the station refused the suit");
			return 0;
		});
	}

	/** As many suits, each in its station, the first ones with the most charge. */
	private void stations(int many) {
		for (int i = 0; i < many; i++) station(i, SUITS.get(i), 190_000 - 10_000 * i);
		ctx.waitTicks(14); // they make themselves known within a few ticks
		start(many);
	}

	private static List<ItemStack> pieces(ServerLevel level, SuitDefinition suit, long charge) {
		List<ItemStack> pieces = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(StationScenes.marked(level, suit, piece, charge));
		return pieces;
	}

	private SuitSentry stand(SuitDefinition suit, Vec3 at, SuitTask task) {
		level(l -> SuitSentry.stand(l, l.players().getFirst().getUUID(), pieces(l, suit, 180_000), at, 180, task));
		ctx.waitTicks(4);
		return out(suit);
	}

	private SuitSentry out(SuitDefinition suit) {
		return level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.suit() == suit).stream().findFirst().orElse(null));
	}

	private int called() {
		return level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.task().isCalled()).size());
	}

	private int homes() {
		return level(l -> (int) places.stream().filter(at -> l.getBlockEntity(at) instanceof SuitStationBlockEntity station && station.isWhole()).count());
	}

	private boolean isIn(int which, SuitDefinition suit) {
		return level(l -> l.getBlockEntity(places.get(which)) instanceof SuitStationBlockEntity station && station.isWhole() && station.suit() == suit);
	}

	private String states() {
		return level(l -> {
			StringBuilder all = new StringBuilder(homes(l) + " home, " + Stations.of(l).travelling(l.getServer().getPlayerList().getPlayers().getFirst().getUUID()).size() + " on the way");
			for (SuitSentry s : l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved())) all.append("; ").append(s.suit().id()).append(' ').append(s.task().kind()).append(' ').append(s.mode()).append(s.isDark() ? " dark" : "");
			return all.toString();
		});
	}

	private static int homes(ServerLevel l) {
		return (int) places.stream().filter(at -> l.getBlockEntity(at) instanceof SuitStationBlockEntity station && station.isWhole()).count();
	}

	private <T extends Mob> T mob(EntityType<T> type, double x, double z, double health, boolean still) {
		return level(l -> {
			T made = type.create(l, EntitySpawnReason.COMMAND);
			made.snapTo(x, y, z, 0, 0);
			made.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
			if (made.getAttribute(Attributes.ARMOR) != null) made.getAttribute(Attributes.ARMOR).setBaseValue(0);
			made.setHealth((float) health);
			made.setNoAi(still);
			made.setPersistenceRequired();
			l.addFreshEntity(made);
			return made;
		});
	}

	private SuitOrders.Reply give(SuitDefinition suit, Kind kind, LivingEntity whom) {
		return level(l -> SuitOrders.give(l, l.players().getFirst().getUUID(), l.players().getFirst().position(), suit, kind, whom));
	}

	private int ordered() {
		return level(l -> {
			UUID me = l.players().getFirst().getUUID();
			return l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.task().isOrdered()).size() + (int) Stations.of(l).away(me).stream().filter(a -> a.task() != null && a.task().isOrdered()).count();
		});
	}

	private void whole(String what, int suits) {
		int now = level(LegionScenes::parts);
		check(what + ": " + suits + " suit(s) at every tick (" + least + " to " + most + " parts, now " + now + ")" + (least == most ? "" : " " + odd), least == suits * SUIT && most == suits * SUIT && now == suits * SUIT);
	}

	private float energy() {
		return player(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private int cooldown(AbilityId ability) {
		return player(p -> (int) p.getAttachedOrCreate(McuAttachments.COOLDOWNS).remaining(ability.toString(), p.level().getGameTime()));
	}

	private void help(boolean crouching) {
		press(Reserve.key(ctx, ActionSlot.SLOT_8), crouching);
	}

	private void legion() {
		press(Keys.ULTIMATE, true);
	}

	private void press(KeyMapping key, boolean crouching) {
		if (crouching) ctx.getInput().holdKey(Keys.SNEAK);
		if (crouching) ctx.waitTicks(3);
		tap(key, 2);
		if (crouching) ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.waitTicks(1);
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component said ? said.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** How far apart the first moments of those that came are, in ticks. */
	private static boolean oneByOne() {
		List<Integer> all = FIRST.values().stream().sorted().toList();
		for (int i = 1; i < all.size(); i++) if (all.get(i) - all.get(i - 1) < 3) return false;
		return true;
	}

	// ------------------------------------------------------------------------------------------------ what one always has

	private void rules() {
		// How many orders at once.
		int[] limits = new int[3];
		String[][] learnt = {{}, {Legion.PROTOCOL}, FULL};
		for (int i = 0; i < 3; i++) {
			clean(learnt[i]);
			int limit = limits[i] = player(SuitOrders::limit);
			stations(6);
			List<Mob> sheep = new ArrayList<>();
			for (int k = 0; k < 6; k++) sheep.add(mob(EntityTypes.SHEEP, 48 + 5 * k, -10, 20, true));
			int before = 0;
			for (int k = 0; k < limit; k++) if (give(null, Kind.FOLLOW, sheep.get(k)).before() != null) before++;
			ctx.waitTicks(30);
			// One that is named and still at home: without a name the last of them would go there.
			SuitDefinition next = SUITS.get(java.util.stream.IntStream.range(0, 6).filter(k -> isIn(k, SUITS.get(k))).findFirst().orElseThrow());
			if (give(next, Kind.FOLLOW, sheep.get(limit)).before() != null) before++;
			ctx.waitTicks(30);
			soon(100, () -> ordered() == limit);
			check("with " + learnt[i].length + " skills, " + limits[i] + " under orders at once (" + ordered() + "), one more stops the first (" + before + ")", ordered() == limits[i] && before == 1);
			check("all of them there", until(400, () -> level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.task().isOrdered()).size()) == limit));
			ctx.waitTicks(220); // on purpose: long enough for those that are too many to notice
			check("and still so later: " + ordered(), ordered() == limits[i]);
			whole("orders", 6);
		}
		check("one, two, four: " + java.util.Arrays.toString(limits), limits[0] == 1 && limits[1] == 2 && limits[2] == 4);

		// The only one there is can be told something else, however many there could be.
		clean(FULL);
		stations(1);
		Mob one = mob(EntityTypes.SHEEP, 55, -10, 20, true), two = mob(EntityTypes.SHEEP, 65, -10, 20, true);
		give(null, Kind.FOLLOW, one);
		check("a lone suit changes its mind", until(300, () -> out(SUITS.getFirst()) != null) && give(null, Kind.FOLLOW, two).isDone() && level(l -> out(l).task().whom().orElseThrow().equals(two.getUUID())));

		escort();
		blows();
	}

	private static SuitSentry out(ServerLevel l) {
		return l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved()).getFirst();
	}

	private void escort() {
		clean();
		SuitSentry lazy = stand(Phase2Suits.MARK_43, at(57.5, 0, 3.5), SuitTask.idle(at(57.5, 0, 3.5)));
		SuitSentry second = stand(Phase1Suits.MARK_IX, at(63.5, 0, 3.5), SuitTask.idle(at(63.5, 0, 3.5)));
		SuitSentry posted = stand(Phase3Suits.MARK_46, at(66.5, 0, 0.5), SuitTask.guard(at(66.5, 0, 0.5)));
		SuitSentry big = stand(Phase2Suits.HULKBUSTER, at(54.5, 0, 0.5), SuitTask.idle(at(54.5, 0, 0.5)));
		command("tp @a 60.5 " + y + " -14.5 180 5");
		ctx.waitTicks(120); // on purpose: long enough for them to come, had they learnt to
		check("nobody escorts without the way", level(l -> lazy.distanceTo(l.players().getFirst()) > 14 && second.distanceTo(l.players().getFirst()) > 14));
		command("tp @a 60.5 " + y + " 0.5 180 5");
		learn(Legion.PROTOCOL);
		ctx.waitTicks(20);
		command("tp @a 60.5 " + y + " -14.5 180 5");
		check("suits that were not posted come along", until(300, () -> level(l -> lazy.distanceTo(l.players().getFirst()) < 7.5 && second.distanceTo(l.players().getFirst()) < 7.5)));
		check("apart from each other (" + level(l -> lazy.distanceTo(second)) + ")", level(l -> lazy.distanceTo(second)) > 2);
		check("the one that was posted has not moved", level(l -> posted.position().distanceTo(at(66.5, 0, 0.5)) < 1.5));
		check("nor has the Hulkbuster", level(l -> big.position().distanceTo(at(54.5, 0, 0.5)) < 1.5));
		check("said to escort", level(l -> lazy.doing() == SuitTask.Doing.FOLLOW && lazy.task().kind() == Kind.GUARD && posted.doing() == SuitTask.Doing.GUARD));
		// In the air too.
		server(p -> {
			p.getAbilities().mayfly = p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("gamemode creative @a");
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("tp @a 60.5 " + (y + 12) + " -24.5 180 5");
		check("up there as well", until(300, () -> level(l -> lazy.distanceTo(l.players().getFirst()) < 8 && second.distanceTo(l.players().getFirst()) < 8 && lazy.mode().isInTheAir())));
		ctx.waitTicks(40); // on purpose: they are there, and must not close in on each other
		check("still apart (" + level(l -> lazy.distanceTo(second)) + ")", level(l -> lazy.distanceTo(second)) > 2);
		command("tp @a 60.5 " + y + " -14.5 180 5");
		command("gamemode survival @a");
		// They fight what comes near them.
		Mob husk = mob(EntityTypes.HUSK, 60.5, -24.5, 40, false);
		check("and they fight", until(300, () -> level(l -> !husk.isAlive())));
		// Told to stay, one stays.
		level(l -> lazy.guard());
		ctx.waitTicks(10);
		command("tp @a 60.5 " + y + " 2.5 180 5");
		check("told to stay, it stays; the other one comes", until(300, () -> level(l -> second.distanceTo(l.players().getFirst()) < 7.5)) && level(l -> lazy.distanceTo(l.players().getFirst()) > 9));
		// What was called with the key comes along afterwards.
		server(p -> lazy.come(p));
		check("called, it stands by them", until(300, () -> level(l -> lazy.task().kind() == Kind.GUARD && lazy.task().loose())));
		// Stepping out of a suit leaves it there: that is where it was parked.
		server(p -> dress(p, Phase1Suits.MARK_X));
		ctx.waitTicks(20);
		server(p -> SuitSentry.stepOut(p.level(), p));
		until(100, () -> out(Phase1Suits.MARK_X) != null && level(l -> !out(l, Phase1Suits.MARK_X).isBusy()));
		check("one that was stepped out of is parked there", level(l -> !out(l, Phase1Suits.MARK_X).task().loose()));
		// An old save knows of no such thing: see SuitTaskTest.
	}

	private static SuitSentry out(ServerLevel l, SuitDefinition suit) {
		return l.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.suit() == suit).getFirst();
	}

	private float firstShot(String... skills) {
		clean(skills);
		Mob husk = mob(EntityTypes.HUSK, 60.5, -8.5, 500, true);
		stand(Phase2Suits.MARK_43, at(60.5, 0, -2.5), SuitTask.guard(at(60.5, 0, -2.5)));
		until(200, () -> level(l -> husk.getHealth() < 500));
		return 500 - level(l -> husk.getHealth());
	}

	private float blow(int plating) {
		String[] skills = {Legion.PROTOCOL, "suit_reinforcements", Legion.PLATING, Legion.PLATING, Legion.PLATING};
		clean(java.util.Arrays.copyOf(skills, 2 + plating));
		SuitSentry suit = stand(Phase2Suits.MARK_43, at(60.5, 0, -2.5), SuitTask.guard(at(60.5, 0, -2.5)));
		return level(l -> {
			suit.hurtServer(l, l.damageSources().magic(), 20);
			return suit.getMaxHealth() - suit.getHealth();
		});
	}

	private long spent() {
		SuitSentry suit = out(Phase2Suits.MARK_43);
		long before = charge(suit);
		ctx.waitTicks(400);
		return before - charge(suit);
	}

	private long charge(SuitSentry suit) {
		return level(l -> SuitCharge.get(suit.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)));
	}

	private void blows() {
		float plain = firstShot(), legion = firstShot(Legion.PROTOCOL);
		check("a shot does " + plain + ", then " + legion, plain == 5 && legion == 7);
		float[] own = new float[2];
		learn();
		own[0] = player(p -> HeroPowers.damage(p, IronManAbilities.PATH, 10));
		learn(Legion.PROTOCOL);
		own[1] = player(p -> HeroPowers.damage(p, IronManAbilities.PATH, 10));
		check("the owner's own go from " + own[0] + " to " + own[1], Math.abs(own[1] / own[0] - 0.9f) < 0.001f);
		check("half of it at a player", player(p -> Legion.shot(p, p)) == 3.5f && Legion.shot(null, player(p -> p)) == 5);

		float bare = blow(0);
		long guard = spent();
		float plated = blow(3);
		long thrifty = spent();
		check("a blow of 20 takes " + bare + ", then " + plated + " at rank 3", bare == 20 && Math.abs(plated - 11) < 0.01f);
		check("twenty seconds on guard cost " + guard + ", then " + thrifty, guard >= 360 && guard <= 440 && Math.abs(thrifty / (double) guard - 0.7) < 0.08);
	}

	// ------------------------------------------------------------------------------------------------ reinforcements

	private void help() {
		clean(Legion.PROTOCOL, "suit_reinforcements");
		stations(4);
		SuitSentry posted = stand(Phase3Suits.MARK_45, at(68.5, 0, 2.5), SuitTask.guard(at(68.5, 0, 2.5)));
		start(5);
		Mob[] husks = {mob(EntityTypes.HUSK, 55.5, -12.5, 120, false), mob(EntityTypes.HUSK, 65.5, -12.5, 120, false)};
		command("effect give @a minecraft:resistance infinite 4 true");
		float energy = energy();
		help(false);
		check("told how many: " + overlay(), overlay().contains("2"));
		float spent = energy - energy(); // 150 out of a gauge worth 2.5 times that; the reactor may have given 15 back since
		check("it costs " + spent + " and rests " + cooldown(Legion.REINFORCEMENTS), (spent == 60 || spent == 45) && cooldown(Legion.REINFORCEMENTS) > 600);
		ctx.waitTicks(20);
		shot("h_leaving");
		check("two come", until(300, () -> called() == 2));
		check("the most charged ones", out(SUITS.get(0)) != null && out(SUITS.get(1)) != null && isIn(2, SUITS.get(2)) && isIn(3, SUITS.get(3)));
		check("not together", oneByOne());
		check("one husk each", until(100, () -> distinct == 2));
		shot("h_fighting");
		check("both husks die", until(500, () -> level(l -> !husks[0].isAlive() && !husks[1].isAlive())));
		check("they stay to the end", called() == 2);
		check("then both go home: " + states(), until(900, () -> homes() == 4));
		int[] stayed = sp.getServer().computeOnServer(s -> STAYED.values().stream().mapToInt(i -> i).toArray());
		check("after thirty seconds: " + java.util.Arrays.toString(stayed) + " ticks", stayed.length == 2 && java.util.Arrays.stream(stayed).allMatch(i -> i >= 600 && i <= 660));
		check("each where it was", isIn(0, SUITS.get(0)) && isIn(1, SUITS.get(1)));
		check("the one that was posted fought from there, and is there again", until(300, () -> level(l -> posted.position().distanceTo(at(68.5, 0, 2.5)) < 1.5 && posted.task().equals(SuitTask.guard(posted.task().place())))));
		whole("reinforcements", 5);

		// One of them is told something: it has an order of its own from there on. The others do not count.
		ready();
		help(false);
		until(300, () -> called() == 2);
		Mob sheep = mob(EntityTypes.SHEEP, 50.5, -8.5, 20, true), other = mob(EntityTypes.SHEEP, 70.5, -8.5, 20, true);
		SuitOrders.Reply first = give(SUITS.get(0), Kind.FOLLOW, sheep), next = give(SUITS.get(2), Kind.FOLLOW, other);
		check("an order to one of them, and to one that was home: nobody stops", first.isDone() && next.isDone() && first.before() == null && next.before() == null && ordered() == 2 && called() == 1);
		check("the one that was only called goes home", until(1000, () -> isIn(1, SUITS.get(1))));
		check("the two others are still there, " + ordered(), ordered() == 2 && !isIn(0, SUITS.get(0)));
		level(l -> {
			sheep.discard();
			other.discard();
			return 0;
		});
		check("until there is nobody to protect", until(900, () -> homes() == 4));
		whole("an order meanwhile", 5);

		// Four, crouching when the suit has something else on the key; the Mark 42 all in one.
		clean(FULL);
		stations(8);
		server(p -> dress(p, Phase1Suits.MARK_X));
		start(9); // the one they wear is counted too
		ctx.waitTicks(20);
		level(l -> {
			SuitCharge.set(((SuitStationBlockEntity) l.getBlockEntity(places.get(5))).chest(), 200_000);
			return 0;
		});
		ctx.waitTicks(25);
		ready();
		help(true);
		check("four come", until(300, () -> called() == 4));
		check("the Mark 42 among them, whole", out(Phase2Suits.MARK_42) != null && level(l -> out(l, Phase2Suits.MARK_42).parts().size() == SUIT));
		check("one by one, none on another (" + closest + ", " + close + ")", oneByOne() && closest > 1.5);
		ctx.waitTicks(40);
		shot("h_four");
		check("the key can be another one", player(p -> {
			HeroProgress progress = HeroPowers.progress(p).assign(ActionSlot.ULTIMATE, Legion.REINFORCEMENTS.toString());
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
			return progress.assigned(ActionSlot.ULTIMATE).equals(Legion.REINFORCEMENTS.toString());
		}));
		check("home", until(1000, () -> homes() == 8));
		ready();
		tap(Keys.ULTIMATE, 4);
		check("there it works: " + cooldown(Legion.REINFORCEMENTS), cooldown(Legion.REINFORCEMENTS) > 0 && until(300, () -> called() == 4));
		check("home again", until(1000, () -> homes() == 8));
		whole("four", 9);

		// The Mark 42 away keeps its key: meanwhile the reinforcements ask to crouch.
		clean(FULL);
		stations(2);
		server(p -> dress(p, Phase2Suits.MARK_42));
		start(3);
		ctx.waitTicks(20);
		ready();
		sendAway("the reinforcements");
		check("and nobody is called", called() == 0 && cooldown(Legion.REINFORCEMENTS) == 0);
		ready();
		crouch(Reserve.key(ctx, ActionSlot.SLOT_8));
		stand(Reserve.last(ActionSlot.SLOT_8));
		check("crouching, it is the reinforcements", cooldown(Legion.REINFORCEMENTS) > 0 && until(300, () -> called() == 2));
		check("who go home", until(1000, () -> homes() == 2));
		comesBack();
		undress();
		start(2);
		ready();
		press(Reserve.key(ctx, ActionSlot.SLOT_8), 2);
		check("then the key alone is the reinforcements again", cooldown(Legion.REINFORCEMENTS) > 0 && until(300, () -> called() == 2));
	}

	// ------------------------------------------------------------------------------------------------ the Iron Legion

	private void eight() {
		clean(FULL);
		stations(9);
		station(9, SUITS.get(9), 2_000);
		ctx.waitTicks(14);
		start(10);
		sp.getServer().runOnServer(Doll::join);
		command("tp " + Doll.NAME + " 66.5 " + y + " -4.5 0 0");
		command("effect give @a minecraft:resistance infinite 4 true");
		List<Mob> husks = new ArrayList<>();
		for (int i = 0; i < 8; i++) husks.add(mob(EntityTypes.HUSK, 46.5 + 4 * i, -16.5 - i % 2 * 3, 90, true));
		Mob wolf = mob(EntityTypes.WOLF, 52.5, -6.5, 20, true);
		legion();
		check("told how many: " + overlay(), overlay().contains("8"));
		check("it rests " + cooldown(Legion.IRON_LEGION) + " ticks", cooldown(Legion.IRON_LEGION) > 3000);
		ctx.waitTicks(30);
		shot("l_leaving");
		check("eight come: " + states(), until(400, () -> together == 8));
		check("one by one", oneByOne());
		check("the empty one has stayed", isIn(9, SUITS.get(9)));
		shot("l_there");
		check("each on somebody else (" + distinct + ")", until(120, () -> distinct == 8));
		check("none on another (" + closest + ", " + close + ")", closest > 0.9);
		// An ally in danger comes before the rest.
		Mob bites = mob(EntityTypes.HUSK, 67.5, -5.5, 60, false);
		level(l -> {
			bites.setTarget(l.getServer().getPlayerList().getPlayerByName(Doll.NAME));
			return 0;
		});
		check("one covers the ally", until(60, () -> level(l -> HUNTED.contains(bites.getUUID()))));
		check("whoever bit them dies", until(300, () -> level(l -> !bites.isAlive())));
		int blocked = cooldown(Legion.IRON_LEGION);
		legion();
		check("not twice", cooldown(Legion.IRON_LEGION) < blocked && called() <= 8);
		check("the husks die", until(700, () -> level(l -> husks.stream().noneMatch(LivingEntity::isAlive))));
		check("the ally and the wolf have not been touched", level(l -> wolf.getHealth() == 20 && !HUNTED.contains(wolf.getUUID()) && HUNTED.stream().noneMatch(id -> l.getEntity(id) != null && !(l.getEntity(id) instanceof Enemy))));
		check("all of them go home: " + states(), until(1200, () -> homes() == 10));
		int[] stayed = sp.getServer().computeOnServer(s -> STAYED.values().stream().mapToInt(i -> i).toArray());
		// Counted from when the last one is there: the first has waited for it.
		check("after forty-five seconds: " + java.util.Arrays.toString(stayed) + " ticks", stayed.length == 8 && java.util.Arrays.stream(stayed).allMatch(i -> i >= 900 && i <= 1020));
		check("each where it was", java.util.stream.IntStream.range(0, 10).allMatch(i -> isIn(i, SUITS.get(i))));
		whole("Iron Legion", 10);

		// Together with the reinforcements: eight in all.
		ready();
		help(false);
		until(300, () -> called() == 4);
		legion();
		check("eight with those that were there: " + states(), until(400, () -> called() == 8) && together == 8);
		command("tp @a[name=!" + Doll.NAME + "] 60.5 " + y + " -30.5 180 5");
		ctx.waitTicks(160);
		shot("l_around");
		check("they go along, apart from each other (" + spread() + ")", level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.task().isCalled()).stream().allMatch(s -> s.distanceTo(l.players().stream().filter(p -> !p.getGameProfile().name().equals(Doll.NAME)).findFirst().orElseThrow()) < 9)) && spread() > 1.3);
		check("and home", until(1300, () -> homes() == 10));
		whole("both", 10);
	}

	private double spread() {
		return level(l -> {
			List<? extends SuitSentry> all = l.getEntities(Phase2Entities.SUIT_SENTRY, s -> s.task().isCalled());
			return all.stream().flatMap(a -> all.stream().filter(b -> b != a).map(b -> (double) a.distanceTo(b))).min(Comparator.naturalOrder()).orElse(0.0);
		});
	}

	// ------------------------------------------------------------------------------------------------ whatever goes wrong

	private void mishaps() {
		// Nobody to call.
		clean(FULL);
		refused("none of them has a station", "station");
		station(0, null, 0);
		station(1, SUITS.get(1), 3_000);
		ctx.waitTicks(14);
		refused("one without charge", "charge");
		level(l -> ((SuitStationBlockEntity) l.getBlockEntity(places.get(1))).release(SuitPart.HELMET));
		ctx.waitTicks(14);
		refused("one without its helmet", "complete");

		for (boolean landed : new boolean[]{false, true}) {
			String when = landed ? " with all of them there" : " with some on their way";
			// Their owner dies.
			eightOut(landed);
			server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1000));
			ctx.waitTicks(20);
			soon(60, () -> cooldown(Legion.IRON_LEGION) > 3000);
			check("dead" + when + ", they rest all the same: " + cooldown(Legion.IRON_LEGION), cooldown(Legion.IRON_LEGION) > 3000);
			check("they go home: " + states(), until(700, () -> homes() == 8));
			whole("dead" + when, 8);

			// They leave for another dimension.
			eightOut(landed);
			command("execute in minecraft:the_nether run tp @a 60.5 128 0.5");
			ctx.waitTicks(5);
			check("in the Nether", soon(200, () -> test(p -> p.level().dimension() == Level.NETHER)));
			check("they go home: " + states(), until(900, () -> level(l -> Stations.of(l).of(l.getServer().getPlayerList().getPlayers().getFirst().getUUID()).stream().filter(KnownStation::whole).count()) == 8));
			command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
			ctx.waitTicks(40);
			soon(100, () -> homes() == 8);
			check("eight of them in their stations: " + states(), homes() == 8);
			whole("in another dimension" + when, 8);

			// Far away at once.
			eightOut(landed);
			command("tp @a 900.5 " + (y + 1) + " 0.5 180 5");
			ctx.waitTicks(200);
			McuMod.LOGGER.info("[check] note: far away{}: {}", when, states());
			command("tp @a 60.5 " + y + " 0.5 180 5");
			check("far away and back, all of them are home in the end: " + states(), until(2000, () -> homes() == 8));
			whole("far away" + when, 8);
		}

		// A station is gone, another has been taken.
		eightOut(true);
		level(l -> l.removeBlock(places.get(0), false));
		station(1, Phase3Suits.MARK_39, 100_000);
		ctx.waitTicks(2);
		start(9);
		check("those that have a station go home: " + states(), until(1500, () -> homes() == 7 && called() == 0));
		check("the two others stand guard near their owner: " + states(), level(l -> l.getEntities(Phase2Entities.SUIT_SENTRY, s -> !s.isRemoved() && s.task().loose()).size()) == 2);
		whole("two stations less", 9);

		// Their owner steps into one of them.
		eightOut(true);
		command("execute at @e[type=mcu:suit_sentry,limit=1,sort=nearest] run tp @a ~1.5 ~ ~");
		server(p -> {
			SuitSentry near = p.level().getEntities(Phase2Entities.SUIT_SENTRY, s -> true).stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow();
			near.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, near.position());
		});
		boolean worn = until(100, () -> test(p -> com.mcumod.assistant.Suits.worn(p) != null));
		check("one of them is worn, the others go home: " + states(), worn && until(1500, () -> homes() == 7 && called() == 0));
		whole("one is worn", 8);

		// One of them runs dry.
		eightOut(true);
		SuitSentry dry = out(SUITS.getFirst());
		level(l -> {
			SuitCharge.set(dry.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), 300);
			return 0;
		});
		check("the others go home: " + states(), until(1500, () -> homes() == 7 && called() <= 1));
		check("the dry one waits: " + states(), level(l -> dry.isDark() || dry.isRemoved()));
		whole("one is dry", 8);
	}

	private void eightOut(boolean landed) {
		clean(FULL);
		stations(8);
		legion();
		if (landed) check("eight are there", until(400, () -> called() == 8));
		else ctx.waitTicks(128);
		McuMod.LOGGER.info("[check] note: {}", states());
	}

	private void refused(String how, String why) {
		for (AbilityId ability : List.of(Legion.REINFORCEMENTS, Legion.IRON_LEGION)) {
			ready();
			ctx.waitTicks(3);
			float energy = energy();
			if (ability == Legion.IRON_LEGION) legion();
			else help(false);
			check(how + ": nothing is spent, and it says why: " + overlay(), energy() >= energy && cooldown(ability) == 0 && overlay().contains(why));
		}
	}

	// ------------------------------------------------------------------------------------------------ stopping

	private void beforeStopping() {
		clean(FULL);
		stations(8);
		legion();
		// Some have landed, others are on their way.
		check("some are there and some are not: " + states(), until(400, () -> called() >= 3) && called() < 8);
		whole("before stopping", 8);
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		int now = level(LegionScenes::parts);
		check("the game starts again: " + now + " parts, " + states(), now == 8 * SUIT);
		start(8);
		check("nobody is called any more", called() == 0);
		check("it still rests: " + cooldown(Legion.IRON_LEGION), cooldown(Legion.IRON_LEGION) > 3000);
		check("still of that way", test(p -> Legion.PROTOCOL.equals(HeroPowers.progress(p).branch(IronManAbilities.PATH)) && !Artillery.GUNNER.equals(HeroPowers.progress(p).branch(IronManAbilities.PATH))));
		check("they are all home: " + states(), until(900, () -> homes() == 8));
		whole("after stopping", 8);
	}

	// ------------------------------------------------------------------------------------------------ films

	private void film(String name, Runnable what) {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (only.isEmpty() || only.contains(name)) {
			what.run();
			FixedCamera.leave(ctx);
		}
	}

	private void films() {
		command("gamerule send_command_feedback false");
		command("time set 10800");
		ctx.getInput().resizeWindow(1280, 720);
		film("renforts", () -> {
			clean(Legion.PROTOCOL, "suit_reinforcements");
			station(1, SUITS.get(0), 190_000);
			station(2, SUITS.get(1), 180_000);
			station(3, SUITS.get(4), 90_000);
			ctx.waitTicks(20);
			for (int i = 0; i < 4; i++) mob(EntityTypes.HUSK, 54.5 + 3.5 * i, -8.5 - i % 2 * 2, 45, true);
			command("effect give @a minecraft:resistance infinite 4 true");
			ready();
			FixedCamera.place(ctx, new Vec3(64.5, y + 3.2, -6.8), new Vec3(59.6, y + 2, 4), 70);
			Film film = Film.start(ctx, "renforts").roll(8);
			help(false);
			film.roll(125);
			FixedCamera.place(ctx, new Vec3(64.6, y + 3, 2.4), new Vec3(60, y + 2.4, -8), 70);
			film.roll(110).stop();
			McuMod.LOGGER.info("[check] note: {}", states());
		});
		film("iron_legion", () -> {
			clean(FULL);
			stations(8);
			for (int i = 0; i < 8; i++) mob(EntityTypes.HUSK, 46.5 + 4 * i, -13.5 - i % 2 * 3, 60, true);
			command("effect give @a minecraft:resistance infinite 4 true");
			ready();
			FixedCamera.place(ctx, new Vec3(64.5, y + 3.4, -8.5), new Vec3(60, y + 2.6, 4), 80);
			Film film = Film.start(ctx, "iron_legion").roll(8);
			legion();
			film.roll(158);
			FixedCamera.place(ctx, new Vec3(67, y + 4.6, 3.4), new Vec3(60.5, y + 2.8, -8), 78);
			film.roll(120).stop();
			McuMod.LOGGER.info("[check] note: {}", states());
		});
		film("escorte", () -> {
			clean(Legion.PROTOCOL);
			for (int i = 0; i < 3; i++) stand(SUITS.get(i), at(56.5 + 4 * i, 0, 3 + 2 * i), SuitTask.idle(at(56.5 + 4 * i, 0, 3 + 2 * i)));
			ctx.waitTicks(80);
			ctx.runOnClient(mc -> mc.options.bobView().set(false)); // the steps of the player would shake that camera
			FixedCamera.place(ctx, new Vec3(73, y + 3.4, -14), new Vec3(60.5, y + 2.2, -6.8), 62);
			Film film = Film.start(ctx, "escorte").roll(8);
			ctx.getInput().holdKey(Keys.FORWARD);
			film.roll(58);
			ctx.getInput().releaseKey(Keys.FORWARD);
			film.roll(70).stop();
			McuMod.LOGGER.info("[check] note: {}", states());
		});
	}
}
