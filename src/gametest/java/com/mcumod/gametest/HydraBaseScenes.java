package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.world.Ground;
import com.mcumod.core.world.LaidStructure;
import com.mcumod.core.world.Place;
import com.mcumod.core.world.Sketch;
import com.mcumod.phases.phase2.world.HydraBaseFeature;
import com.mcumod.phases.story.entity.Baron;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.Prisoner;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.AlarmBlock;
import com.mcumod.phases.story.world.BaseAlarm;
import com.mcumod.phases.story.world.HydraBlocks;
import com.mcumod.phases.story.world.Layout;
import com.mcumod.phases.story.world.SearchlightBlock;
import com.mcumod.phases.story.world.SearchlightBlockEntity;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The bunker of HYDRA: who sees and who does not, the one alarm, the lamp of the tower, the man in the cell; then what it looks like where the world put it. */
final class HydraBaseScenes extends HydraFights {

	private static final int AT = 200;
	private Bunker base;

	private HydraBaseScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("sides".equals(Played.part(""))) {
			BunkerScenes.sides(ctx);
			return;
		}
		if ("rules".equals(Played.part(""))) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
				sp.getConnection().waitForChunksRender();
				HydraBaseScenes scenes = new HydraBaseScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
				scenes.rules();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
			}
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(McuShowcaseClientGameTest.seed(null))).create()) {
			new HydraBaseScenes(ctx, sp, 100).look("films".equals(Played.part("")));
		}
	}

	// ------------------------------------------------------------------------------------------------ rules

	private <T> T on(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void here(java.util.function.Consumer<ServerLevel> what) {
		sp.getServer().runOnServer(s -> what.accept(s.overworld()));
	}

	private TransmitterBlockEntity radio(ServerLevel level) {
		return (TransmitterBlockEntity) level.getBlockEntity(base.radio());
	}

	private boolean rings() {
		return on(level -> radio(level).alarm().isOn());
	}

	/** But for Strucker, who keeps to his room. */
	private List<HydraAgent> agents(ServerLevel level) {
		return level.getEntitiesOfClass(HydraAgent.class, new AABB(base.radio()).inflate(70), one -> one.isAlive() && !(one instanceof Baron));
	}

	/** Lamps of the alarm that are lit, of those there are. */
	private int[] lamps() {
		return on(level -> {
			List<BlockPos> all = radio(level).layout().lamps();
			return new int[] {(int) all.stream().filter(at -> level.getBlockState(base.radio().offset(at)).getValue(AlarmBlock.LIT)).count(), all.size()};
		});
	}

	private void go(double x, double y, double z) {
		Vec3 at = base.at(x, y, z);
		put(at.x, at.y, at.z);
	}

	/** The one of the yard, alone awake, turned to the south of the drawing. The others sleep, and Strucker for good: he would call more of them. */
	private void sentinel(double x, double z) {
		here(level -> {
			level.getEntitiesOfClass(Baron.class, new AABB(base.radio()).inflate(70)).forEach(one -> one.setNoAi(true));
			HydraAgent one = null;
			for (HydraAgent agent : agents(level)) {
				agent.setNoAi(true);
				agent.setTarget(null);
				// Or he would go on where he was going, on waking.
				agent.getNavigation().stop();
				if (isOfYard(agent)) one = agent;
			}
			if (one == null) throw new AssertionError("nobody in the yard");
			Vec3 at = base.at(x, 0, z), to = base.at(x, 0, z + 10);
			float yaw = (float) Math.toDegrees(Math.atan2(at.x - to.x, to.z - at.z));
			one.snapTo(at.x, at.y, at.z, yaw, 0);
			one.setYHeadRot(yaw);
			one.setYBodyRot(yaw);
		});
	}

	/** He keeps the spot he is on: he neither walks his round nor strolls about. */
	private static void wakes(HydraAgent one) {
		one.watches(List.of(one.blockPosition()));
		one.setNoAi(false);
	}

	private HydraAgent sentinel(ServerLevel level) {
		return agents(level).stream().filter(this::isOfYard).findFirst().orElseThrow();
	}

	/** By his round, wherever he is: the other one walks his in the cellars. */
	private boolean isOfYard(HydraAgent agent) {
		return !agent.rounds().isEmpty() && agent.rounds().getFirst().getY() >= base.at(0, 0, 0).y - 0.5;
	}

	private boolean notices() {
		return test(p -> sentinel(p.level()).notices(p));
	}

	private void crouch(boolean on) {
		if (on) ctx.getInput().holdKey(options -> options.keyShift);
		else ctx.getInput().releaseKey(options -> options.keyShift);
		within(40, p -> p.isCrouching() == on);
	}

	private void rules() {
		for (String c : List.of("time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "difficulty normal")) command(c);
		build("hydra_base", AT);
		base = bunker(AT);
		check("the base is found by its radio", base != null);
		if (base == null) return;
		manned();
		lostWays();
		sight();
		alarm();
		searchlight();
		prisoner();
		alone();
	}

	private void manned() {
		Layout layout = on(level -> radio(level).layout());
		check("its radio knows where everything is", layout != null && layout.stands().size() == 5 && layout.sirens().size() == 2);
		check("five of them, there with the place", within(100, p -> agents(p.level()).size() == 5));
		check("two make rounds", on(level -> agents(level).stream().filter(agent -> agent.rounds().size() > 5).count()) == 2);
		check("lamps and boxes hang where they are said to be", on(level -> layout.lamps().stream().allMatch(at -> level.getBlockState(base.radio().offset(at)).getBlock() instanceof AlarmBlock)));
		check("sirens as well", on(level -> layout.sirens().stream().allMatch(at -> level.getBlockState(base.radio().offset(at)).is(HydraBlocks.SIREN))));
		check("the armoury has something, for whoever opens it first", on(level -> level.getBlockEntity(base.block(10, -2, 5)) instanceof BarrelBlockEntity barrel && barrel.getLootTable() != null && barrel.getLootTable().identifier().equals(McuMod.id("chests/hydra_bunker"))));
		// Somebody he does not see: they walk all the same.
		command("gamemode spectator @a");
		go(0, 14, 24);
		Vec3 from = on(level -> sentinel(level).position());
		check("the one of the yard walks his round", within(1200, p -> sentinel(p.level()).position().distanceTo(from) > 9));
	}

	/** Whatever becomes of his way, he goes on with what is left of it. */
	private void lostWays() {
		HydraAgent guard = on(this::sentinel);
		List<BlockPos> rounds = guard.rounds();
		here(level -> guard.watches(List.of()));
		check("his way taken from him while he walks: he stops there", within(200, p -> guard.isAlive() && guard.getNavigation().isDone()));
		here(level -> guard.watches(rounds));
		check("given back, he starts again", within(1200, p -> near(guard, rounds.get(2))));

		// One of the corners is built over: nobody can stand there any more.
		List<BlockPos> built = on(level -> build(level, BlockPos.betweenClosedStream(rounds.get(4).offset(-1, 0, -1), rounds.get(4).offset(1, 2, 1))));
		check("a corner is built over", !built.isEmpty());
		check("he goes on to the next one", within(2400, p -> near(guard, rounds.get(5))));
		check("and all the way round", within(2400, p -> near(guard, rounds.get(0))));
		here(level -> built.forEach(at -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState())));

		List<BlockPos> walls = on(level -> {
			BlockPos feet = guard.blockPosition();
			return build(level, BlockPos.betweenClosedStream(feet.offset(-2, 0, -2), feet.offset(2, 2, 2)).filter(at -> Math.max(Math.abs(at.getX() - feet.getX()), Math.abs(at.getZ() - feet.getZ())) == 2));
		});
		BlockPos shut = on(level -> guard.blockPosition());
		check("shut in, he stays there and well", !within(200, p -> !guard.isAlive() || guard.blockPosition().distManhattan(shut) > 5));
		here(level -> walls.forEach(at -> level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState())));
		check("let out, he walks again", within(1200, p -> guard.blockPosition().distManhattan(shut) > 9));
	}

	private static boolean near(Entity one, BlockPos to) {
		return one.position().distanceTo(Vec3.atBottomCenterOf(to)) < 2.5;
	}

	/** Stone where there was nothing; returns where. */
	private static List<BlockPos> build(ServerLevel level, java.util.stream.Stream<BlockPos> where) {
		List<BlockPos> free = where.map(BlockPos::immutable).filter(at -> level.getBlockState(at).isAir()).toList();
		free.forEach(at -> level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
		return free;
	}

	private void sight() {
		sentinel(0, 14);
		command("gamemode survival @a");
		server(this::reset);
		go(0, 0, 19);
		command("effect give @a minecraft:resistance infinite 4 true");
		check("he sees whoever stands in front of him", notices());
		go(0, -1, 12);
		check("and whoever breathes in his neck", notices());
		sentinel(0, 18);
		go(0, -2, 12);
		check("not who comes from behind", !notices());
		sentinel(0, 14);
		go(0, 0, 29);
		check("fifteen blocks in the day are not enough to hide", notices());
		crouch(true);
		check("unless one crouches", !notices());
		crouch(false);
		command("time set midnight");
		check("nor at night, out of the light", within(100, p -> p.level().getMaxLocalRawBrightness(p.blockPosition()) < 6) && !notices());
		command("time set noon");
	}

	private void alarm() {
		int[] all = lamps();
		check("all is dark, " + all[1] + " lamps", all[0] == 0 && all[1] >= 10 && !rings());
		sentinel(0, 14);
		// In front of him, near and on the same ground: he will not miss him, wherever he turns to on waking.
		go(0, 0, 18.5);
		sentinel(0, 16);
		HydraAgent guard = on(this::sentinel);
		List<BlockPos> rounds = guard.rounds();
		here(level -> wakes(guard));
		boolean radio = within(200, p -> guard.action() == Trooper.RADIO);
		check("he takes his radio before his gun", radio && !rings());
		if (!radio) trace(guard);
		server(p -> guard.hurtServer(p.level(), p.damageSources().playerAttack(p), 1));
		check("struck, he lets go of it", within(4, p -> guard.action() != Trooper.RADIO) && !rings());
		shot("b1_seen");
		check("and tries again: the alarm rings", within(400, p -> radio(p.level()).alarm().isOn()));
		all = lamps();
		check("every lamp turns, " + all[0] + " of " + all[1], all[0] == all[1]);
		check("the lamp of the tower is on him", within(40, p -> p.level().getBlockState(base.light()).getValue(SearchlightBlock.LIT)));
		shot("b2_alarm");
		// The others were asleep: they come now. Not the officer: he calls more of them, whether it rings or not.
		here(level -> guard.watches(rounds));
		here(level -> agents(level).stream().filter(agent -> agent.rank() != HydraAgent.Rank.OFFICER).forEach(agent -> agent.setNoAi(false)));
		Vec3 hall = on(level -> agents(level).stream().filter(agent -> agent.rank() == HydraAgent.Rank.HEAVY).findFirst().orElseThrow().position());
		check("the big one leaves his room", within(600, p -> agents(p.level()).stream().filter(agent -> agent.rank() == HydraAgent.Rank.HEAVY).findFirst().orElseThrow().position().distanceTo(hall) > 6));
		check("nobody was made for it", on(level -> agents(level).size()) == 5);

		// Seen by nobody any more.
		here(level -> agents(level).forEach(agent -> agent.setNoAi(true)));
		here(level -> agents(level).forEach(agent -> agent.setTarget(null)));
		put(AT + 0.5, high + 14, 60.5);
		command("setblock " + AT + " " + (high + 13) + " 60 minecraft:glass");
		check("it ends by itself", within(BaseAlarm.LASTS * 3, p -> !radio(p.level()).alarm().isOn()));
		check("and every lamp is out", within(60, p -> lamps()[0] == 0));
		check("that of the tower as well, by day", within(60, p -> !p.level().getBlockState(base.light()).getValue(SearchlightBlock.LIT)));

		here(level -> radio(level).alarm().raise(level, base.block(0, 0, 18)));
		check("it rings once more", rings() && lamps()[0] == lamps()[1]);
		go(-8, -2, 7);
		face(Vec3.atCenterOf(base.block(-10, -1, 7)));
		use();
		check("a box ends it for everybody", within(20, p -> !radio(p.level()).alarm().isOn()) && lamps()[0] == 0);
		here(level -> radio(level).alarm().raise(level, base.block(0, 0, 18)));
		check("not to ring again at once", !rings());
		shot("b3_box");
	}

	/** Where the lamp of the tower will shine then at the earliest, on the ground and with nothing in between. */
	static Vec3 lit(ServerLevel level, Bunker base, int ticks) {
		SearchlightBlockEntity lamp = (SearchlightBlockEntity) level.getBlockEntity(base.light());
		for (int t = ticks; t < ticks + SearchlightBlockEntity.PERIOD; t += 5) {
			Vec3 at = lamp.aim(level.getGameTime() + t, 0);
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
			Vec3 body = new Vec3(at.x, ground + 0.9, at.z);
			if (Math.abs(ground - at.y) < 1.5 && SearchlightBlockEntity.end(level, lamp.head(), body).distanceTo(lamp.head()) >= body.distanceTo(lamp.head())) return new Vec3(at.x, ground, at.z);
		}
		throw new AssertionError("it shines nowhere");
	}

	private void searchlight() {
		check("it can ring again later", within(BaseAlarm.QUIET * 3, p -> radio(p.level()).alarm().canRing()));
		command("time set midnight");
		check("at night the lamp of the tower is lit", within(100, p -> p.level().getBlockState(base.light()).getValue(SearchlightBlock.LIT)));
		double[] far = on(level -> {
			SearchlightBlockEntity lamp = (SearchlightBlockEntity) level.getBlockEntity(base.light());
			double most = 0, step = 0;
			for (int t = 0; t <= SearchlightBlockEntity.PERIOD; t++) {
				most = Math.max(most, lamp.aim(t, 0).distanceTo(lamp.aim(0, 0)));
				step = Math.max(step, lamp.aim(t + 1, 0).distanceTo(lamp.aim(t, 0)));
			}
			return new double[] {most, step};
		});
		check("it sweeps, without a jump: " + Math.round(far[0]) + " blocks, " + far[1] + " at most in a tick", far[0] > 12 && far[1] < 0.35);
		// The guards sleep: only the lamp may see him, where it stays the longest and nothing hides him from it.
		Vec3 lit = on(this::mostLit);
		put(lit.x, lit.y, lit.z);
		boolean caught = within(SearchlightBlockEntity.PERIOD * 3, p -> radio(p.level()).alarm().isOn());
		check("whoever stays in its way is caught", caught);
		if (!caught) McuMod.LOGGER.info("[walk] not seen at {}, the lamp is at {}", lit, base.light());
		check("and it does not leave him", within(40, p -> ((SearchlightBlockEntity) p.level().getBlockEntity(base.light())).aim(0, 0).distanceTo(p.position()) < 3));
		shot("b4_caught");
		here(level -> radio(level).alarm().calm(level));
		command("gamemode creative @a");
		command("time set noon");
	}

	/** Where somebody stands in its light for the most ticks of a sweep. */
	private Vec3 mostLit(ServerLevel level) {
		SearchlightBlockEntity lamp = (SearchlightBlockEntity) level.getBlockEntity(base.light());
		Vec3 head = lamp.head(), best = null;
		int most = 0;
		for (int at = 0; at < SearchlightBlockEntity.PERIOD; at += 8) {
			Vec3 aim = lamp.aim(at, 0);
			Vec3 feet = new Vec3(aim.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(aim.x), (int) Math.floor(aim.z)), aim.z), body = feet.add(0, 0.9, 0);
			// Seen from the lamp, and not up on something.
			if (Math.abs(feet.y - base.at(0, 0, 18).y) > 1.1 || SearchlightBlockEntity.end(level, head, body).distanceTo(head) < body.distanceTo(head)) continue;
			int ticks = 0;
			for (int t = 0; t < SearchlightBlockEntity.PERIOD; t++) {
				Vec3 way = lamp.aim(t, 0).subtract(head).normalize();
				if (head.add(way.scale(body.subtract(head).dot(way))).distanceTo(body) < 0.8) ticks++;
			}
			if (ticks > most) {
				most = ticks;
				best = feet;
			}
		}
		if (best == null) throw new AssertionError("the lamp lights nothing in the yard");
		return best;
	}

	private void prisoner() {
		command("gamemode survival @a");
		// Each back where he belongs, and still: this is about the man they keep.
		here(level -> {
			List<HydraAgent> agents = agents(level);
			List<Layout.Stand> stands = radio(level).layout().stands();
			for (HydraAgent agent : agents) {
				Layout.Stand his = stands.stream().filter(one -> one.guard().name().equals(agent.rank().name()) && one.rounds().stream().map(base.radio()::offset).toList().equals(agent.rounds())).findFirst().orElseThrow();
				Vec3 at = Vec3.atBottomCenterOf(base.radio().offset(his.at()));
				agent.setNoAi(true);
				agent.setPos(at.x, at.y, at.z);
			}
		});
		Prisoner[] all = on(level -> level.getEntitiesOfClass(Prisoner.class, new AABB(base.radio()).inflate(40)).toArray(Prisoner[]::new));
		check("one man in a cell", all.length == 1 && !all[0].isFree());
		if (all.length != 1) return;
		Prisoner man = all[0];
		check("he stays there, and nothing can hurt him", on(level -> !man.hurtServer(level, level.damageSources().generic(), 5) && man.isPersistenceRequired()));
		Vec3 cell = man.position();
		// In front of the bars: he does not need to have his door opened.
		Vec3 front = base.at(-5.6, -10, IntStream.of(-3, 1, 5).boxed().min(java.util.Comparator.comparingDouble(z -> base.at(-9, -10, z).distanceTo(cell))).orElseThrow() - 1);
		put(front.x, front.y, front.z);
		face(man.getEyePosition());
		ctx.waitTicks(10);
		shot("b5_prisoner");
		server(p -> man.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO));
		check("he is free", on(level -> man.isFree()));
		check("and gives what he had, once", on(level -> dropped(level, man) == 2));
		server(p -> man.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO));
		check("not twice", on(level -> dropped(level, man) == 2));
		check("he leaves his cell on foot", within(400, p -> man.position().distanceTo(cell) > 5));
		boolean[] door = {false};
		check("goes up, out by the door and through the gate", within(2400, p -> {
			if (man.position().distanceTo(base.at(0, -2, 10)) < 2.5) door[0] = true;
			return man.isRemoved() || man.position().distanceTo(base.at(0, 0, 24)) < 4;
		}) && door[0]);
		if (!door[0]) McuMod.LOGGER.info("[walk] he is at {}, on his way {}", man.position(), man.way());
		put(AT + 0.5, high - 10, 90.5);
		check("and nobody sees him again", within(2400, p -> man.isRemoved()));
	}

	private static int dropped(ServerLevel level, Entity by) {
		return level.getEntitiesOfClass(ItemEntity.class, by.getBoundingBox().inflate(12), item -> item.getItem().is(StoryItems.TESSERACT_CELL)).stream().map(ItemEntity::getItem).mapToInt(ItemStack::getCount).sum()
				+ level.players().stream().mapToInt(p -> p.getInventory().countItem(StoryItems.TESSERACT_CELL)).sum();
	}

	/** Everybody leaves, and comes back. */
	private void alone() {
		here(level -> agents(level).forEach(agent -> agent.setNoAi(false)));
		command("gamemode creative @a");
		command("forceload remove all");
		command("tp @a 3000 100 3000");
		check("nobody near: the base sleeps", within(2400, p -> !p.level().areEntitiesLoaded(ChunkPos.pack(base.radio())) && p.level().getChunkSource().getChunkNow(base.radio().getX() >> 4, base.radio().getZ() >> 4) == null));
		// Near enough for them to walk: they do not beyond 56 blocks.
		go(0, 14, 24);
		check("the same five are there on coming back", within(2400, p -> p.level().areEntitiesLoaded(ChunkPos.pack(base.radio())) && p.level().isLoaded(base.radio()) && agents(p.level()).size() == 5));
		check("they still know their rounds", on(level -> agents(level).stream().filter(agent -> agent.rounds().size() > 5).count()) == 2);
		HydraAgent guard = on(this::sentinel);
		Vec3 from = on(level -> guard.position());
		boolean walks = within(1200, p -> guard.position().distanceTo(from) > 9);
		check("and walk them", walks);
		if (!walks) trace(guard);
		check("and the radio its base", on(level -> radio(level).layout() != null && radio(level).alarm().canRing()));
		command("gamemode survival @a");
		sentinel(0, 16);
		go(0, 0, 18.5);
		here(level -> wakes(guard));
		check("they still see, and ring", within(400, p -> radio(p.level()).alarm().isOn()));
		check("and shoot", within(400, p -> !p.level().getEntitiesOfClass(EnergyBolt.class, new AABB(p.blockPosition()).inflate(20)).isEmpty()));
		command("gamemode creative @a");
		check("the cell stays empty", on(level -> level.getEntitiesOfClass(Prisoner.class, new AABB(base.radio()).inflate(60)).isEmpty()));
	}

	private void trace(HydraAgent one) {
		here(level -> McuMod.LOGGER.info("[walk] he is at {}, age {}, removed {}, asleep {}, ticks here {}, target {}, on the ground {}, goes to {}, done {}, home {}, rounds {}, player {} away in {}", one.position(), one.tickCount, one.getRemovalReason(),
				one.isNoAi(), level.isPositionEntityTicking(one.blockPosition()), one.getTarget(), one.onGround(), one.getNavigation().getTargetPos(), one.getNavigation().isDone(), one.getHomePosition(), one.rounds(),
				level.players().getFirst().distanceTo(one), level.players().getFirst().position()));
	}

	// ------------------------------------------------------------------------------------------------ pictures

	private void look(boolean filmsOnly) {
		for (String c : List.of("gamemode spectator @a", "time set 4000", "gamerule advance_time false", "gamerule advance_weather false", "weather clear", "gamerule spawn_mobs false", "difficulty normal")) command(c);
		ctx.getInput().resizeWindow(1600, 900);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(9);
			mc.gui.toastManager().clear();
		});
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		Set<String> kinds = new HashSet<>(), lands = new HashSet<>();
		for (int i = 0; i < 24 && (kinds.size() < 3 || lands.size() < 3); i++) {
			double angle = i * 2.4, away = 600 + i * 600;
			String[] found = find(BlockPos.containing(Math.cos(angle) * away, 0, Math.sin(angle) * away));
			if (found == null || base == null || !(kinds.add(found[0]) | lands.add(found[1]))) continue;
			if (!filmsOnly) pictures("hydra_" + found[0] + "_" + found[1] + "_");
			if (filmsOnly) {
				films();
				return;
			}
		}
	}

	/** One of them, as /locate finds it: its kind and its land. */
	private String[] find(BlockPos from) {
		return sp.getServer().computeOnServer(s -> {
			var level = s.overworld();
			var holder = s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, McuMod.id("hydra_base")));
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), from, 100, false);
			if (found == null) return null;
			BlockPos middle = LaidStructure.feet(found.getFirst());
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z);
			String kind = HydraBaseFeature.kind(new Sketch(new Ground(new int[Ground.SIDE * Ground.SIDE], Ground.Cover.GRASS), Place.seed(level.getSeed(), middle.getX(), middle.getZ())));
			String land = level.getBiome(middle).unwrapKey().orElseThrow().identifier().getPath();
			base = Bunker.near(level, middle);
			McuMod.LOGGER.info("[check] place hydra_base {} at {} in {}", kind, middle.toShortString(), land);
			return new String[] {kind, land};
		});
	}

	private void pictures(String id) {
		int a = base.side(), b = -a;
		command("time set 3500");
		picture(id + "1_loin", 55, a * 10, 17, 44, 0, 2, 6);
		picture(id + "2_porte", 70, b, 2.4, 25, 0, 2, 9);
		picture(id + "3_cour", 75, a * 15, 5, 24, b * 6, 1, 11);
		picture(id + "4_butte", 65, 24, 14, -20, 2, 4, 4);
		picture(id + "5_salle_de_garde", 85, -4.2, 0.4, 7.6, -10, -1.4, 4);
		picture(id + "6_armurerie", 85, 4.4, 0.4, 7.4, 9.5, -1.2, 3.4);
		picture(id + "7_laboratoire", 85, 6.6, -6.4, -8.6, -4, -7.4, -13);
		picture(id + "8_cellules", 85, -5, -8, -3.4, -8, -9, 5);
		picture(id + "8b_couloir", 80, 4.6, -8.2, 4.6, 4.5, -8.6, -8);
		picture(id + "8c_machines", 85, 8.6, -7.6, -3.6, 11, -8.8, 3);
		command("time set 17500");
		picture(id + "9_nuit", 60, b * 14, 9, 36, a * 5, 3, 9);
		here(level -> radio(level).alarm().raise(level, base.block(0, 0, 18)));
		picture(id + "9b_alarme", 75, b, 4, 25, a * 2, 3, 9);
		picture(id + "9c_alarme_labo", 85, 6.6, -6.4, -8.6, -4, -7.4, -13);
		here(level -> radio(level).alarm().calm(level));
	}

	private void films() {
		int a = base.side(), b = -a;
		command("time set 17500");
		film("hydra-projecteur", 320, 65, b * 15, 9, 34, a * 4, 3, 12);
		film("hydra-laboratoire", 100, 85, 6.6, -6.4, -8.6, -4, -7.4, -13);
		// Somebody in the yard: it rings, and they come.
		aim(70, b, 5, 26, a * 2, 1.5, 10);
		Film alarm = Film.start(ctx, "hydra-alarme");
		alarm.roll(20);
		here(level -> radio(level).alarm().raise(level, base.block(0, 0, 17)));
		alarm.roll(180).stop();
		here(level -> radio(level).alarm().calm(level));
		Prisoner man = on(level -> level.getEntitiesOfClass(Prisoner.class, new AABB(base.radio()).inflate(40)).getFirst());
		// From the side his door does not hide when it opens.
		double held = on(level -> IntStream.of(-3, 1, 5).boxed().min(java.util.Comparator.comparingDouble(z -> base.at(-9, -10, z).distanceTo(man.position()))).orElseThrow());
		aim(80, -5, -8, held > 2 ? -3.4 : 6.4, -6.6, -9, held);
		here(level -> agents(level).forEach(Entity::discard));
		Film free = Film.start(ctx, "hydra-prisonnier");
		free.roll(20);
		server(p -> man.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO));
		free.roll(150).stop();
	}

	private void film(String name, int ticks, int fov, double x, double y, double z, double tx, double ty, double tz) {
		aim(fov, x, y, z, tx, ty, tz);
		Film.start(ctx, name).roll(ticks).stop();
	}

	private void picture(String name, int fov, double x, double y, double z, double tx, double ty, double tz) {
		aim(fov, x, y, z, tx, ty, tz);
		ctx.takeScreenshot(name);
	}

	private void aim(int fov, double x, double y, double z, double tx, double ty, double tz) {
		Vec3 to = base.at(tx, ty, tz), wanted = base.at(x, y, z);
		// Outside, not in a hill that happens to be there.
		Vec3 from = y < 1.5 ? wanted : new Vec3(wanted.x, Math.max(wanted.y, on(level -> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wanted.x), (int) Math.floor(wanted.z))) + 1.7), wanted.z);
		command("execute in minecraft:overworld run tp @a " + from.x + " " + (from.y - 1.62) + " " + from.z + " facing " + to.x + " " + to.y + " " + to.z);
		ctx.runOnClient(mc -> mc.options.fov().set(fov));
		ctx.waitTicks(30);
		// Not the corners of the square: they are never sent.
		ctx.waitFor(mc -> {
			int cx = mc.player.chunkPosition().x(), cz = mc.player.chunkPosition().z();
			for (int i = -6; i <= 6; i++) for (int j = -6; j <= 6; j++) if (i * i + j * j < 40 && mc.level.getChunk(cx + i, cz + j, ChunkStatus.FULL, false) == null) return false;
			return true;
		}, 6000);
		sp.getConnection().waitForChunksRender(false, 2400);
		ctx.runOnClient(mc -> {
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(true);
		});
		ctx.waitTicks(10);
	}
}
