package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.LogScreen;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.ultron.SelfRepair;
import com.mcumod.phases.ultron.UltronItems;
import com.mcumod.phases.ultron.UltronModule;
import com.mcumod.phases.ultron.UprisingRules;
import com.mcumod.phases.ultron.UprisingState;
import com.mcumod.phases.ultron.Uprisings;
import com.mcumod.phases.ultron.block.AssemblerBlock;
import com.mcumod.phases.ultron.block.CoreBlock;
import com.mcumod.phases.ultron.block.UltronBlocks;
import com.mcumod.phases.ultron.entity.Debris;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mcumod.phases.ultron.entity.UltronEntities;
import com.mcumod.phases.ultron.entity.UltronRules;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The third act: the drones, the factory, the town that rises, Ultron and his two bodies. Short parts, one MCU_PART each. */
final class UltronFights extends HydraFights {

	private static final int FACTORY = 200, TOWN = 300;

	private UltronFights(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "look" -> twice(ctx, UltronFights::new, UltronFights::portraits, null);
			case "kinds" -> twice(ctx, UltronFights::new, UltronFights::kinds, null);
			case "walk" -> twice(ctx, UltronFights::new, UltronFights::ways, null);
			case "event" -> twice(ctx, UltronFights::new, UltronFights::event, UltronFights::eventAgain);
			case "above" -> twice(ctx, UltronFights::new, UltronFights::above, null);
			case "boss" -> twice(ctx, UltronFights::new, UltronFights::boss, UltronFights::bossAgain);
			case "world" -> landscape(ctx);
			default -> twice(ctx, UltronFights::new, UltronFights::act, UltronFights::actAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void story(String... done) {
		Set<String> all = new java.util.HashSet<>(Set.of("mcu:hydra/contact", "mcu:hydra/signal", "mcu:hydra/scepter", "mcu:hydra/laboratory", "mcu:hydra/fortress", "mcu:loki/pegasus", "mcu:loki/tower", "mcu:loki/invasion"));
		for (String one : done) all.add("mcu:ultron/" + one);
		server(p -> p.setAttached(McuAttachments.STORY, new StoryProgress(Map.of("reach:mcu:shield_outpost", 1), all, Map.of(), false)));
		ctx.waitTicks(25);
	}

	private boolean over(String mission) {
		return test(p -> Stories.progress(p).isDone("mcu:ultron/" + mission));
	}

	private int deed(String deed) {
		return sp.getServer().computeOnServer(s -> Stories.progress(s.getPlayerList().getPlayers().getFirst()).deed(deed));
	}

	private UprisingState state() {
		return sp.getServer().computeOnServer(s -> s.overworld().getAttached(UltronModule.UPRISING));
	}

	private boolean stage(int ticks, UprisingRules.Stage stage) {
		return within(ticks, p -> {
			UprisingState now = p.level().getAttached(UltronModule.UPRISING);
			return now != null && now.stage() == stage;
		});
	}

	private static List<? extends UltronDrone> drones(ServerLevel level) {
		return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(UltronDrone.class), Entity::isAlive);
	}

	private int drones() {
		return sp.getServer().computeOnServer(s -> drones(s.overworld()).size());
	}

	private static Ultron ultron(ServerLevel level) {
		return level.getEntities(UltronEntities.ULTRON, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private void strikeAll() {
		server(p -> drones(p.level()).forEach(one -> {
			one.damageCooldownTime = 0;
			one.hurtServer(p.level(), p.damageSources().playerAttack(p), 5000);
		}));
	}

	private <T extends Trooper> void bring(EntityType<T> type, double x, double up, double z, Consumer<T> also) {
		server(p -> {
			T one = type.create(p.level(), EntitySpawnReason.COMMAND);
			one.snapTo(x, high + up, z, 180, 0);
			one.setYBodyRot(180);
			one.setYHeadRot(180);
			also.accept(one);
			p.level().addFreshEntity(one);
		});
	}

	private int action(EntityType<? extends Trooper> type) {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(type, Entity::isAlive).stream().findFirst().map(Trooper::action).orElse(-1));
	}

	private boolean does(EntityType<? extends Trooper> type, int action, int ticks) {
		return within(ticks, p -> p.level().getEntities(type, Entity::isAlive).stream().anyMatch(o -> o.action() == action));
	}

	private void look(EntityType<? extends Entity> type) {
		face(sp.getServer().computeOnServer(s -> s.overworld().getEntities(type, Entity::isAlive).stream().findFirst().map(e -> e.getBoundingBox().getCenter()).orElse(Vec3.ZERO)));
	}

	private void clean() {
		command("kill @e[type=!player]");
		server(ServerPlayer::removeAllEffects);
		server(p -> p.setHealth(p.getMaxHealth()));
		ctx.waitTicks(4);
	}

	private void operate(BlockPos at, double dx, double dy, double dz) {
		put(at.getX() + 0.5 + dx, at.getY() + dy, at.getZ() + 0.5 + dz);
		face(Vec3.atCenterOf(at));
		use();
	}

	private BlockPos core() {
		return new BlockPos(TOWN, high, 0).offset(Post.SOKOVIA_CORE);
	}

	/** Twice, as one has to. */
	private void wake() {
		operate(core(), 0, -1, 2.6);
		use();
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ each kind of drone

	/** Each of them close by, from three sides, and one on its hook. */
	private void portraits() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		for (float turn : new float[]{0, 45, 90, 180}) {
			gone();
			bring(UltronEntities.ULTRON, -3, 0, 5, o -> pose(o, turn));
			command("summon mcu:ultron -0.8 " + high + " 5 {vibranium:1b,NoAI:1b,Rotation:[" + (180 + turn) + "f,0f]}");
			bring(UltronEntities.ULTRON_SENTINEL, 1.4, 0, 5, o -> pose(o, turn));
			bring(UltronEntities.ULTRON_STRIKER, 3.2, 0, 5, o -> pose(o, turn));
			command("setblock 5 " + high + " 5 mcu:drone_shell[facing=" + (turn == 180 ? "south" : turn == 90 ? "east" : "north") + "]");
			put(0.8, high + 0.1, 0.2);
			face(new Vec3(0.8, high + 1.3, 5));
			settle();
			shot("p_" + (int) turn);
		}
		put(-3, high + 0.6, 3.2);
		face(new Vec3(-3, high + 1.8, 5));
		settle();
		shot("q_back");
		gone();
		bring(UltronEntities.ULTRON, -3, 0, 5, o -> pose(o, 20));
		settle();
		shot("q_face");
	}

	private void gone() {
		server(p -> p.level().getEntitiesOfClass(Trooper.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard));
	}

	private static void pose(net.minecraft.world.entity.Mob one, float turn) {
		one.setNoAi(true);
		one.setYRot(180 + turn);
		one.setYBodyRot(180 + turn);
		one.setYHeadRot(180 + turn);
	}

	private void kinds() {
		ground(0, 0, 40);
		command("gamemode creative @a");
		put(0.5, high, 0.5);
		// A portrait of each first.
		bring(UltronEntities.ULTRON_SENTINEL, -1.6, 0, 4.5, o -> o.setNoAi(true));
		bring(UltronEntities.ULTRON_STRIKER, 0.5, 0, 4.5, o -> o.setNoAi(true));
		bring(UltronEntities.ULTRON, 3, 0, 5.2, o -> o.setNoAi(true));
		bring(UltronEntities.ULTRON_CARRIER, 0.5, 3, 9, o -> o.setNoAi(true));
		face(new Vec3(0.6, high + 1.4, 5));
		settle();
		shot("k01_all_of_them");
		clean();

		command("gamemode survival @a");
		arm();
		put(0.5, high, 0.5);
		bring(UltronEntities.ULTRON_SENTINEL, 0.5, 0, 9.5, o -> { });
		check("a sentinel raises its palm", does(UltronEntities.ULTRON_SENTINEL, UltronDrone.PALM, 120));
		look(UltronEntities.ULTRON_SENTINEL);
		ctx.waitTicks(8);
		shot("k02_palm");
		float before = ownHealth();
		check("and burns whoever stays there", within(60, p -> p.getHealth() < before));
		shot("k03_ray");
		server(p -> p.setHealth(p.getMaxHealth()));
		// Whoever moves is not there any more.
		boolean missed = false;
		for (int i = 0; i < 3 && !missed; i++) {
			does(UltronEntities.ULTRON_SENTINEL, Trooper.NONE, 60);
			does(UltronEntities.ULTRON_SENTINEL, UltronDrone.PALM, 120);
			ctx.waitTicks(17);
			float had = ownHealth();
			server(p -> p.teleportTo(p.getX() + 3, p.getY(), p.getZ()));
			ctx.waitTicks(10);
			missed = ownHealth() >= had;
		}
		check("a step aside is enough", missed);
		check("it falls to a sword", slay(UltronEntities.ULTRON_SENTINEL, 30));

		clean();
		arm();
		command("effect give @a minecraft:resistance infinite 2 true");
		put(0.5, high, 0.5);
		bring(UltronEntities.ULTRON_STRIKER, 0.5, 0, 7.5, o -> { });
		check("a striker gathers itself", does(UltronEntities.ULTRON_STRIKER, UltronDrone.COIL, 300));
		look(UltronEntities.ULTRON_STRIKER);
		shot("k04_crouch");
		check("jumps and holds on", does(UltronEntities.ULTRON_STRIKER, UltronDrone.CLING, 500));
		ctx.waitTicks(6);
		shot("k05_clings");
		ctx.getInput().holdKey(options -> options.keyShift);
		check("sneaking shakes it off", within(20, p -> p.level().getEntities(UltronEntities.ULTRON_STRIKER, Entity::isAlive).stream().allMatch(o -> o.action() != UltronDrone.CLING)));
		ctx.getInput().releaseKey(options -> options.keyShift);
		server(p -> p.setHealth(p.getMaxHealth()));
		check("it claws", does(UltronEntities.ULTRON_STRIKER, UltronDrone.CLAW, 200));
		shot("k06_claws");
		check("it falls too", slay(UltronEntities.ULTRON_STRIKER, 30));

		clean();
		arm();
		command("effect give @a minecraft:resistance infinite 2 true");
		put(0.5, high, 0.5);
		bring(UltronEntities.ULTRON_CARRIER, 0.5, 8, 12.5, o -> { });
		check("a carrier sets others down", within(400, p -> !all(p.level(), UltronEntities.ULTRON_STRIKER).isEmpty()));
		look(UltronEntities.ULTRON_CARRIER);
		shot("k07_carrier");
		check("they arrive on their feet", within(200, p -> all(p.level(), UltronEntities.ULTRON_STRIKER).stream().allMatch(o -> !o.isArriving() && o.onGround())));
		for (int i = 0; i < 60 && action(UltronEntities.ULTRON_CARRIER) != UltronDrone.MARK; i++) {
			server(p -> all(p.level(), UltronEntities.ULTRON_STRIKER).forEach(Entity::discard));
			ctx.waitTicks(10);
		}
		check("then it marks where it comes down", action(UltronEntities.ULTRON_CARRIER) == UltronDrone.MARK);
		ctx.waitTicks(16);
		put(0.5, high, -7.5);
		look(UltronEntities.ULTRON_CARRIER);
		shot("k08_mark");
		check("dives", does(UltronEntities.ULTRON_CARRIER, UltronDrone.DIVE, 60));
		check("and lies there", does(UltronEntities.ULTRON_CARRIER, Trooper.DAZED, 60));
		look(UltronEntities.ULTRON_CARRIER);
		shot("k09_down");
		check("within reach of a sword", test(p -> all(p.level(), UltronEntities.ULTRON_CARRIER).getFirst().getY() < high + 0.6));
		check("which ends it", slay(UltronEntities.ULTRON_CARRIER, 60));
		clean();
		bring(UltronEntities.ULTRON_SENTINEL, 4.5, 0, 9.5, o -> { });
		bring(UltronEntities.ULTRON_STRIKER, 5.5, 0, 9.5, o -> { });
		check("they leave each other alone", !within(100, p -> drones(p.level()).stream().anyMatch(o -> o.getTarget() instanceof UltronDrone)));
	}

	// ------------------------------------------------------------------------------------------------ the places, on foot

	private void ways() {
		command("gamerule fall_damage true");
		command("difficulty peaceful"); // nobody at home: only the way counts
		int g = FACTORY, t = TOWN;
		passage("drone_factory", g, () -> walk(g + 0.5, 12) && walk(g - 1.5, 10.5) && walk(g - 4.5, 10.5) && walk(g - 6.5, 10.5) && spiral(g, false)
				&& walk(g - 3.5, 7.5) && walk(g + 0.5, 5.5) && walk(g + 0.5, -6.3) && walk(g + 3.8, -7.9) && walk(g + 9.5, -8.9) && walk(g + 9.5, 9.5) && walk(g + 0.5, 10.5) && walk(g - 3.5, 7.5)
				&& spiral(g, true) && walk(g - 4.5, 10.5) && walk(g + 0.5, 10.5) && walk(g + 0.5, 20.5));
		put(g + 0.5, high - 13, 9.5);
		face(new Vec3(g + 0.5, high - 11, -9));
		settle();
		shot("p01_hall");
		put(g + 8.5, high - 13, -5.5);
		face(new Vec3(g + 5, high - 11, -1));
		shot("p02_shells");
		put(g + 16.5, high + 9, 24.5);
		face(new Vec3(g, high + 1, 0));
		settle();
		shot("p03_depot");
		passage("sokovia", t, () -> walk(t + 0.5, 12) && walk(t + 0.5, 5.5) && walk(t + 0.5, -0.5) && walk(t + 0.5, -4.7) && walk(t - 4, -7.5) && walk(t - 7.6, -7.5) && walk(t - 4, -7.5)
				&& walk(t + 0.5, -4.7) && walk(t + 4, -7.5) && walk(t + 7.6, -7.5) && walk(t + 4, -7.5) && walk(t + 0.5, -4.7) && walk(t + 0.5, 5.5) && walk(t + 0.5, 20.5));
		put(t + 0.5, high, 24.5);
		face(new Vec3(t + 0.5, high + 7, 0));
		settle();
		shot("p04_square");
		put(t + 2.5, high, -2.5);
		face(new Vec3(t + 0.5, high + 1.4, -7.5));
		shot("p05_core");
		put(t - 19.5, high + 17, 22.5);
		face(new Vec3(t, high + 4, -3));
		settle();
		shot("p06_above");
	}

	/** In a real landscape: each is found, reached, and stands where it was announced. A place that does not exist stops nothing. */
	private static void landscape(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("story")).create()) {
			sp.getConnection().waitForChunksRender();
			UltronFights scenes = new UltronFights(ctx, sp, 100);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule advance_time false", "difficulty peaceful", "gamemode creative @a"}) scenes.command(command);
			scenes.story();
			scenes.check("the act begins with the city of the other half (" + scenes.goal() + ")", scenes.goal().equals("wakanda#0"));
			scenes.tap(Keys.JOURNAL, 8);
			scenes.shot("w0_journal");
			scenes.tap(Keys.JOURNAL, 6);
			scenes.command("execute as @a run mcu story skip mcu:ultron/wakanda");
			for (Post post : new Post[]{Post.DRONE_FACTORY, Post.SOKOVIA}) {
				String id = post.structure();
				boolean found = scenes.within(300, p -> Stories.progress(p).places().containsKey(id));
				scenes.check(id + " is located", found);
				if (!found) break;
				int[] at = sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					var where = Stories.progress(p).places().get(id);
					s.overworld().getChunk(where.x() >> 4, where.z() >> 4);
					int top = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, where.x(), where.z());
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					p.teleportTo(where.x() + 0.5, top + 20, where.z() + 48.5);
					return new int[]{where.x(), top, where.z()};
				});
				ctx.waitTicks(20);
				scenes.face(new Vec3(at[0], at[1] - 4, at[2]));
				scenes.settle();
				ctx.waitTicks(20);
				scenes.shot("w_" + post.getSerializedName());
				BlockPos console = sp.getServer().computeOnServer(s -> BlockPos.betweenClosedStream(at[0] - 24, at[1] - 50, at[2] - 24, at[0] + 24, at[1] + 10, at[2] + 24)
						.filter(pos -> s.overworld().getBlockState(pos).is(StoryBlocks.TRANSMITTER)).map(BlockPos::immutable).findFirst().orElse(null));
				scenes.check(id + " stands where it was announced", console != null);
				if (console == null) break;
				BlockPos origin = console.subtract(post.at);
				scenes.stand(origin.getX(), origin.getZ() + 19, 0);
				scenes.check(id + " is reached", scenes.within(80, p -> Stories.progress(p).deed("reach:" + id) > 0));
				ctx.waitTicks(20);
				scenes.face(new Vec3(origin.getX() + 0.5, origin.getY() + 4, origin.getZ()));
				scenes.settle();
				scenes.shot("w_" + post.getSerializedName() + "_near");
				scenes.check(id + " can be entered on foot", scenes.leads(origin, false));
				scenes.check(id + " can be left on foot", scenes.leads(origin, true));
				if (post == Post.SOKOVIA) scenes.check("with houses around it", sp.getServer().computeOnServer(s -> BlockPos.betweenClosedStream(origin.offset(-32, -14, -32), origin.offset(32, 16, 32))
						.filter(pos -> Math.max(Math.abs(pos.getX() - origin.getX()), Math.abs(pos.getZ() - origin.getZ())) > 16 && s.overworld().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BRICK_STAIRS)).count()) > 60);
				scenes.command("execute as @a run mcu story skip mcu:ultron/factory");
				if (post == Post.SOKOVIA) scenes.rises(origin);
			}
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	/** On the ground of that column, or above it. */
	private void stand(int x, int z, int above) {
		server(p -> p.teleportTo(x + 0.5, p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + above, z + 0.5));
	}

	/** Whether one walks out of there to thirty blocks away and back, one block up at a time and three down at most. */
	private boolean leads(BlockPos origin, boolean out) {
		return sp.getServer().computeOnServer(s -> {
			java.util.Deque<int[]> open = new java.util.ArrayDeque<>();
			Set<Long> seen = new java.util.HashSet<>();
			if (out) open.add(new int[]{0, 13});
			else for (int i = -30; i <= 30; i++) for (int side = -30; side <= 30; side += 60) {
				open.add(new int[]{i, side});
				open.add(new int[]{side, i});
			}
			while (!open.isEmpty()) {
				int[] at = open.poll();
				if (Math.max(Math.abs(at[0]), Math.abs(at[1])) > 30 || !seen.add(BlockPos.asLong(at[0], 0, at[1]))) continue;
				if (out ? Math.max(Math.abs(at[0]), Math.abs(at[1])) == 30 : at[0] == 0 && at[1] == 13) return true;
				int here = floor(s.overworld(), origin, at[0], at[1]);
				for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					int up = floor(s.overworld(), origin, at[0] + way[0], at[1] + way[1]) - here;
					if (up <= 1 && up >= -3) open.add(new int[]{at[0] + way[0], at[1] + way[1]});
				}
			}
			return false;
		});
	}

	/** Of that column, under the trees. */
	private static int floor(ServerLevel level, BlockPos origin, int x, int z) {
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(origin.getX() + x, 0, origin.getZ() + z);
		at.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()));
		while (level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.LOGS)) at.move(0, -1, 0);
		return at.getY();
	}

	/** What it looks like where there is a landscape to leave behind. */
	private void rises(BlockPos origin) {
		command("difficulty normal");
		check("the core wakes there", sp.getServer().computeOnServer(s -> Uprisings.start(s.overworld(), origin.offset(Post.SOKOVIA_CORE), null)));
		check("the houses leave the ground", stage(500, UprisingRules.Stage.WAVES));
		ctx.waitTicks(60);
		Vec3 at = Vec3.atBottomCenterOf(origin);
		for (int i = 0; i < 3; i++) {
			stand(origin.getX() + new int[]{0, 32, 30}[i], origin.getZ() + new int[]{18, 14, 62}[i], new int[]{0, 0, 22}[i]);
			face(i == 0 ? at.add(16, 7, 60) : i == 1 ? at.add(60, 4, 30) : at.add(0, 4, 0));
			settle();
			shot("w_rising_" + i);
		}
		server(p -> Uprisings.stop(p.level()));
	}

	// ------------------------------------------------------------------------------------------------ the town that rises

	/** Every block of the town, to compare. */
	private long blocks() {
		return sp.getServer().computeOnServer(s -> {
			long sum = 0;
			for (BlockPos pos : BlockPos.betweenClosed(TOWN - 30, high - 4, -30, TOWN + 30, high + 26, 30)) {
				var state = s.overworld().getBlockState(pos);
				if (!state.is(UltronBlocks.CORE)) sum = sum * 31 + net.minecraft.world.level.block.Block.getId(state);
			}
			return sum;
		});
	}

	private void event() {
		build("sokovia", TOWN);
		arm();
		put(TOWN + 0.5, high, 26.5); // from closer its guards would appear in front of one, and do not
		check("the town is guarded", within(100, p -> drones(p.level()).size() == 3));
		operate(core(), 0, -1, 2.6);
		use();
		ctx.waitTicks(4); // on purpose: a core answers at once
		check("the core does not know whoever has no business there", state() == null);
		story("wakanda", "factory");
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
		strikeAll();
		ctx.waitTicks(30);
		long before = blocks();
		operate(core(), 0, -1, 2.6);
		check("it asks first", state() == null);
		use();
		check("the event begins", state() != null && state().stage() == UprisingRules.Stage.NOTICE);
		ctx.waitTicks(24);
		shot("e01_alert");
		check("the ground shakes", stage(300, UprisingRules.Stage.QUAKE));
		put(TOWN + 0.5, high, 18.5);
		face(new Vec3(TOWN - 1, high + 8, -6));
		ctx.waitTicks(55);
		shot("e02_quake");
		check("the first wave", stage(300, UprisingRules.Stage.WAVES));
		check("drones arrive in the air", within(200, p -> drones(p.level()).stream().anyMatch(UltronDrone::isArriving)));
		ctx.waitTicks(30);
		look(UltronEntities.ULTRON_SENTINEL);
		shot("e03_arrival");
		put(TOWN + 0.5, high, 16.5);
		face(new Vec3(TOWN + 14, high + 5, 60));
		ctx.waitTicks(10);
		shot("e04_the_edge");
		command("gamemode spectator @a");
		put(TOWN + 2.5, high + 40, 70.5);
		face(new Vec3(TOWN, high + 4, 0));
		settle();
		shot("e05_from_outside");
		command("gamemode survival @a");
		put(TOWN + 0.5, high, 4.5);
		check("some go for the core", within(700, p -> drones(p.level()).stream().anyMatch(o -> o.action() == UltronDrone.BREAK)));
		put(TOWN + 3.5, high, -3.5);
		face(Vec3.atCenterOf(core()));
		ctx.waitTicks(6);
		shot("e06_at_the_core");
		check("and it suffers", within(300, p -> p.level().getAttached(UltronModule.UPRISING) instanceof UprisingState now && now.core() < UprisingRules.CORE));
		check("never a crowd (" + drones() + ")", drones() <= UprisingRules.cap(1, 0));
		// Lost on purpose.
		server(p -> {
			UltronDrone one = drones(p.level()).getFirst();
			for (int i = 0; i < UprisingRules.CORE; i++) Uprisings.strike(p.level(), one);
		});
		check("a core that gives way ends it", stage(10, UprisingRules.Stage.SETTLING));
		ctx.waitTicks(20);
		shot("e07_lost");
		check("nobody of them stays", drones() == 0);
		check("nothing is left of it", within(300, p -> !Uprisings.isActive(p.level()) && !p.level().hasAttached(UltronModule.RISING)));
		check("the core is dark", test(p -> !p.level().getBlockState(core()).getValue(CoreBlock.LIT)));
		check("not a block has moved", blocks() == before);
		wake();
		check("it can be done again", state() != null);
		check("up to the second wave", hold(2));
		ctx.waitTicks(60); // on purpose: it has to be under way when it is saved
		check("saved in the middle of it (" + state() + ")", state().wave() == 2);
	}

	private boolean hold(int wave) {
		for (int i = 0; i < 400; i++) {
			UprisingState now = state();
			if (now == null || now.stage() == UprisingRules.Stage.SETTLING) return false;
			if (now.stage() == UprisingRules.Stage.MASTER || now.stage() == UprisingRules.Stage.WAVES && now.wave() >= wave) return true;
			if (now.stage() == UprisingRules.Stage.WAVES) strikeAll();
			ctx.waitTicks(10);
		}
		return false;
	}

	private void eventAgain() {
		ctx.waitTicks(40);
		soon(100, () -> state() != null && state().wave() == 2 && state().stage() == UprisingRules.Stage.WAVES && ctx.computeOnClient(mc -> mc.level.getAttached(UltronModule.RISING) != null));
		check("read again: it goes on (" + state() + ")", state() != null && state().wave() == 2 && state().stage() == UprisingRules.Stage.WAVES);
		check("and is seen", ctx.computeOnClient(mc -> mc.level.getAttached(UltronModule.RISING) != null));
		put(TOWN + 0.5, high, 6.5);
		check("no more of them than there should be", test(p -> drones(p.level()).size() <= p.level().getAttached(UltronModule.UPRISING).alive().size()));
		// Death in the middle.
		command("gamerule immediate_respawn true");
		command("gamerule keep_inventory true");
		command("effect clear @a");
		command("kill @a");
		check("one wakes up elsewhere", within(200, p -> p.isAlive() && p.getX() < TOWN - 160));
		ctx.waitTicks(40); // on purpose: long enough for it to end without anybody, if it did
		check("the town waits", state() != null);
		put(TOWN + 0.5, high, 6.5);
		settle();
		command("effect give @a minecraft:resistance infinite 4 true");
		check("the third wave", hold(3));
		check("a peaceful world ends it", peaceful());
		command("difficulty normal");

		// One that nobody called.
		story("wakanda", "factory", "sokovia");
		check("whoever finished the act may meet one", test(Uprisings::hasFinished));
		put(TOWN + 0.5, high, 30.5);
		command("fill " + (TOWN + 60) + " " + (high - 1) + " -30 " + (TOWN + 120) + " " + (high - 1) + " 30 minecraft:grass_block");
		long before = blocks();
		check("it begins somewhere", sp.getServer().computeOnServer(s -> {
			for (int i = 0; i < 20; i++) if (Uprisings.unbidden(s.overworld(), s.getPlayerList().getPlayers().getFirst())) return true;
			return false;
		}));
		UprisingState far = state();
		check("away from everybody (" + far.at() + ")", !far.story() && Math.hypot(far.at().getX() - TOWN, far.at().getZ() - 30) >= UprisingRules.APART);
		ctx.waitTicks(24);
		shot("e08_far_alert");
		put(far.at().getX() + 7.5, far.at().getY() - 1, far.at().getZ() + 0.5);
		face(Vec3.atCenterOf(far.at()));
		settle();
		shot("e09_a_core_of_its_own");
		check("nothing was put down for it", test(p -> p.level().getBlockState(far.at()).isAir()));
		for (int i = 0; i < 300 && state() != null && state().stage() != UprisingRules.Stage.SETTLING; i++) {
			if (state().stage() == UprisingRules.Stage.WAVES) strikeAll();
			ctx.waitTicks(10);
		}
		check("won without a master", test(p -> ultron(p.level()) == null));
		check("it leaves something", within(40, p -> !p.level().getEntities(net.minecraft.world.entity.EntityTypes.ITEM, i -> i.getItem().is(Phase1Items.VIBRANIUM_INGOT)).isEmpty()));
		check("and is gone", within(300, p -> !Uprisings.isActive(p.level())));
		check("the town was not touched", blocks() == before);
	}

	private boolean peaceful() {
		command("difficulty peaceful");
		return within(400, p -> !Uprisings.isActive(p.level()) && drones(p.level()).isEmpty());
	}

	// ------------------------------------------------------------------------------------------------ Ultron

	/** Until he does that; everything else he starts is let through. */
	private boolean attack(int action, String shot, int after) {
		if (!begins(action)) return false;
		look(UltronEntities.ULTRON);
		ctx.waitTicks(after);
		shot(shot);
		return true;
	}

	/** Waits until he begins that one: blow after blow, whoever stands still ends up out of his arena, and he goes. */
	private boolean begins(int action) {
		Draws draws = new Draws(40, Trooper.NONE, Trooper.NONE, Trooper.AWAKEN, Ultron.BOUND, Ultron.HUSK);
		for (int i = 0; ; i++) {
			if (test(p -> ultron(p.level()) != null && ultron(p.level()).action() == action && ultron(p.level()).actionTime() <= 10)) return true;
			if (!draws.goOn(action(UltronEntities.ULTRON))) return false;
			if (i % 20 == 0) server(p -> {
				drones(p.level()).forEach(Entity::discard);
				onSquare(p);
			});
			ctx.waitTick();
		}
	}

	/** Back near where he belongs, if they were pushed away: from outside his arena nothing hurts him either. */
	private static void onSquare(ServerPlayer p) {
		Ultron he = ultron(p.level());
		if (he == null || !he.hasHome()) return;
		Vec3 home = Vec3.atBottomCenterOf(he.getHomePosition());
		if (home.subtract(p.position()).horizontalDistance() < 18) return;
		Vec3 at = com.mcumod.phases.story.world.Garrison.spot(p.level(), home, 5, 10, 60);
		if (at != null) p.teleportTo(at.x, at.y, at.z);
	}

	/** Everything up to his coming down on the square. */
	private void comes() {
		build("sokovia", TOWN);
		story("wakanda", "factory");
		arm();
		put(TOWN + 0.5, high, 8.5);
		within(100, p -> drones(p.level()).size() == 3);
		strikeAll();
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
		// Straight to the last wave.
		server(p -> p.setAttached(McuAttachments.STORY, Stories.progress(p).atLeast("use:" + Uprisings.HELD, 1)));
		wake();
		check("whoever held it before starts at the last wave (" + state().wave() + ")", state().wave() == UprisingRules.LAST);
		check("which is held", stageAfterWaves());
		put(TOWN + 0.5, high, 14.5);
		check("Ultron comes", within(300, p -> ultron(p.level()) != null));
	}

	/** Whoever flies over the square is in the fight as well. Whoever goes away is told that he left, and he comes again. */
	private void above() {
		comes();
		check("on the square", within(300, p -> ultron(p.level()).onGround() && ultron(p.level()).action() != Trooper.AWAKEN));
		Ultron he = sp.getServer().computeOnServer(s -> ultron(s.overworld()));
		server(p -> {
			p.getAbilities().mayfly = p.getAbilities().flying = true;
			p.onUpdateAbilities();
			drones(p.level()).forEach(Entity::discard);
		});
		// Thrown about by what reaches them, they go back up: it is the place that is tried.
		double[] near = {1e9};
		int[] felt = {0};
		boolean stays = true;
		// Longer than it takes him to forget somebody, and until he has leapt up there: which attack comes is drawn by lot.
		for (int i = 0; i < 4000 && stays && (i < 700 || near[0] >= 5 || felt[0] == 0); i++) {
			if (i % 20 == 0) put(TOWN + 0.5, high + 40, 14.5);
			stays = test(p -> {
				near[0] = Math.min(near[0], he.distanceTo(p));
				if (p.hurtTime > 0) felt[0]++;
				p.setHealth(p.getMaxHealth());
				return !he.isRemoved();
			});
			ctx.waitTick();
		}
		shot("c01_above");
		check("40 blocks over the square, one is still in the fight", stays);
		check("and not out of his reach: " + near[0] + " from him at the nearest, hurt for " + felt[0] + " ticks", near[0] < 5 && felt[0] > 0);
		check("nor is he out of theirs", within(200, p -> {
			if (he.action() == Trooper.AWAKEN) return false;
			float had = he.getHealth();
			he.damageCooldownTime = 0;
			he.hurtServer(p.level(), p.damageSources().playerAttack(p), 20);
			return he.getHealth() < had;
		}));

		put(TOWN + 0.5, high, 14.5);
		check("his bar is there", until(100, () -> bars().contains("Ultron")));
		put(TOWN + 90, high + 4, 0);
		check("nobody there any more: he leaves", within(400, p -> he.isRemoved()) && !test(p -> he.isDeadOrDying()));
		String told = net.minecraft.network.chat.Component.translatable("message.mcu.ultron_left").getString();
		check("which is said to whoever fought him: " + overlay(), until(40, () -> overlay().equals(told)));
		check("no bar is left: " + bars(), until(40, () -> bars().isEmpty()));
		check("he does not come for somebody who is not back", !within(200, p -> ultron(p.level()) != null));
		put(TOWN + 0.5, high, 14.5);
		check("he does when they are", within(300, p -> ultron(p.level()) != null && ultron(p.level()) != he));
		check("with his bar: " + bars(), until(100, () -> bars().contains("Ultron")));
	}

	private String overlay() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** What the bars at the top of the screen say. */
	private List<String> bars() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
				field.setAccessible(true);
				return ((java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay())).values().stream().map(b -> ((net.minecraft.world.BossEvent) b).getName().getString()).toList();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private void boss() {
		comes();
		face(new Vec3(TOWN + 0.5, high + 7, 9));
		ctx.waitTicks(22);
		shot("b01_descent");
		check("on the square", within(300, p -> ultron(p.level()).onGround() && ultron(p.level()).action() != Trooper.AWAKEN));
		look(UltronEntities.ULTRON);
		shot("b02_ultron");
		check("he sweeps", attack(Ultron.SWEEP, "b03_sweep_sign", 14));
		ctx.waitTicks(20);
		shot("b04_sweep");
		check("he lifts the street", attack(Ultron.MAGNET, "b05_debris", 22));
		check("with rings where it falls", test(p -> !p.level().getEntities(UltronEntities.ULTRON_DEBRIS, Entity::isAlive).isEmpty()));
		check("he leaps", attack(Ultron.COIL, "b06_coil", 12));
		check("he calls", attack(Ultron.CALL, "b07_call", 14));
		check("and they come", within(100, p -> !drones(p.level()).isEmpty()));
		dodge();
		// Half way.
		drain(0.5);
		check("his mind leaves", does(UltronEntities.ULTRON, Ultron.HUSK, 120));
		ctx.waitTicks(16);
		look(UltronEntities.ULTRON);
		shot("b08_husk");
		check("into a drone", test(p -> drones(p.level()).stream().filter(UltronDrone::isHost).count() == 1));
		check("the empty body feels nothing", test(p -> {
			Ultron he = ultron(p.level());
			float had = he.getHealth();
			he.damageCooldownTime = 0;
			he.hurtServer(p.level(), p.damageSources().playerAttack(p), 50);
			return he.getHealth() == had;
		}));
		face(sp.getServer().computeOnServer(s -> drones(s.overworld()).stream().filter(UltronDrone::isHost).findFirst().map(e -> e.getBoundingBox().getCenter()).orElse(Vec3.ZERO)));
		shot("b09_host");
		server(p -> drones(p.level()).stream().filter(UltronDrone::isHost).findFirst().orElseThrow().hurtServer(p.level(), p.damageSources().playerAttack(p), 500));
		check("shot down, he has to come back", within(20, p -> ultron(p.level()) != null && ultron(p.level()).isVibranium()));
		check("weakened", test(p -> Math.abs(ultron(p.level()).getHealth() / ultron(p.level()).getMaxHealth() - UltronRules.returnsWith(true)) < 0.03));
		check("in his second body", within(200, p -> ultron(p.level()).action() != Trooper.AWAKEN && ultron(p.level()).onGround()));
		look(UltronEntities.ULTRON);
		shot("b10_vibranium");
	}

	private boolean stageAfterWaves() {
		for (int i = 0; i < 400; i++) {
			if (state() == null) return false;
			if (state().stage() == UprisingRules.Stage.MASTER) return true;
			if (state().stage() == UprisingRules.Stage.WAVES) strikeAll();
			ctx.waitTicks(10);
		}
		return false;
	}

	/** One jump over the ray, and it does nothing. */
	private void dodge() {
		boolean over = false;
		for (int tries = 0; tries < 4 && !over; tries++) {
			command("effect give @a minecraft:resistance infinite 4 true");
			server(p -> {
				drones(p.level()).forEach(Entity::discard);
				p.setHealth(p.getMaxHealth());
			});
			if (!begins(Ultron.SWEEP)) break;
			server(p -> {
				Ultron he = ultron(p.level());
				// Under the open sky: nobody jumps over anything with a roof on their head.
				for (int i = 0; i < 40; i++) {
					Vec3 at = com.mcumod.phases.story.world.Garrison.spot(p.level(), he.position(), 5, 7, 60);
					if (at == null || !p.level().noCollision(net.minecraft.world.phys.AABB.ofSize(at.add(0, 2, 0), 0.8, 4, 0.8))) continue;
					p.teleportTo(at.x, at.y, at.z);
					break;
				}
				drones(p.level()).forEach(Entity::discard);
				p.setHealth(p.getMaxHealth());
				p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE); // only now: his other attacks would kill whoever waits for this one
			});
			// The key waits until the game knows where it was sent: now, not when the ray is there, or on a slow line one jumps four ticks late.
			ctx.runOnClient(mc -> { });
			// One jump, when the ray is about to arrive: it crosses whom it aims at half way.
			int crosses = UltronRules.SWEEP_SIGN + UltronRules.SWEEP_LASTS / 2;
			if (!within(60, p -> ultron(p.level()).action() == Ultron.SWEEP && ultron(p.level()).actionTime() >= crosses - 6)) continue;
			float had = ownHealth();
			ctx.getInput().holdKeyFor(options -> options.keyJump, 2);
			boolean hurt = false;
			StringBuilder way = new StringBuilder();
			for (int i = 0; i < 16; i++) {
				ctx.waitTick();
				hurt |= ownHealth() < had - 0.1f;
				way.append((String) sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					Ultron he = ultron(p.level());
					return " %d:%.2f/%.0f%s".formatted(he == null ? -1 : he.actionTime(), p.getY() - high, p.getHealth(), p.getLastDamageSource() == null ? "" : p.getLastDamageSource().getMsgId() + " of " + p.getLastDamageSource().getDirectEntity());
				}));
			}
			if (hurt) McuMod.LOGGER.info("[sweep]{}", way);
			McuMod.LOGGER.info("[sweep] try {}: {}", tries, hurt ? "burnt" : "over it");
			over = !hurt;
		}
		check("jumping gets one over the ray", over);
		command("effect give @a minecraft:resistance infinite 4 true");
	}

	private void drain(double to) {
		for (int i = 0; i < 100 && test(p -> ultron(p.level()) != null && !ultron(p.level()).isEmpty() && ultron(p.level()).getHealth() > ultron(p.level()).getMaxHealth() * to); i++) {
			server(p -> {
				onSquare(p);
				Ultron he = ultron(p.level());
				he.damageCooldownTime = 0;
				he.hurtServer(p.level(), p.damageSources().playerAttack(p), 60);
				Vec3 home = Vec3.atBottomCenterOf(he.hasHome() ? he.getHomePosition() : he.blockPosition());
				McuMod.LOGGER.info("[ultron] {} of {}, does {} at {}, {} is at {}, {} from home, fights {}", he.getHealth(), he.getMaxHealth(), he.action(), he.position().subtract(home), p.getName().getString(), p.position().subtract(home), home.distanceTo(p.position()), Stories.takesPart(p));
			});
			ctx.waitTicks(10);
		}
	}

	private void bossAgain() {
		ctx.waitTicks(40);
		check("read again: he is there, in his second body", soon(100, () -> test(p -> ultron(p.level()) != null && ultron(p.level()).isVibranium())));
		command("effect give @a minecraft:resistance infinite 4 true");
		// Everybody leaves: he does too, and comes back for whoever returns.
		put(TOWN - 140, high + 4, 0);
		command("gamemode creative @a");
		server(p -> {
			Ultron he = ultron(p.level());
			if (he != null) he.discard();
		});
		ctx.waitTicks(30);
		command("gamemode survival @a");
		put(TOWN + 0.5, high, 12.5);
		check("one who was lost comes again", within(400, p -> ultron(p.level()) != null));
		within(300, p -> ultron(p.level()).action() != Trooper.AWAKEN);
		drain(0.5);
		check("and flees again", does(UltronEntities.ULTRON, Ultron.HUSK, 120));
		check("left alone, he comes back stronger", within(UltronRules.AWAY + 60, p -> {
			onSquare(p);
			return ultron(p.level()).isVibranium() && ultron(p.level()).getHealth() > ultron(p.level()).getMaxHealth() * 0.55;
		}));
		within(300, p -> ultron(p.level()).action() != Trooper.AWAKEN);
		Ultron he = sp.getServer().computeOnServer(s -> ultron(s.overworld()));
		drain(0);
		// One who sees nobody any more leaves, and that is no victory.
		check("he falls", within(200, p -> ultron(p.level()) == null) && test(p -> he.isDeadOrDying()));
		ctx.waitTicks(15);
		shot("b11_the_end");
		check("and it counts", deed("defeat:mcu:ultron") == 1);
		check("his drones go with him", within(60, p -> drones(p.level()).isEmpty()));
		check("the town comes down", within(300, p -> !Uprisings.isActive(p.level()) && !p.level().getBlockState(core()).getValue(CoreBlock.LIT)));
	}

	// ------------------------------------------------------------------------------------------------ the act

	private void act() {
		ground(0, 0, 60);
		put(0.5, high, 40.5);
		story();
		check("the third act begins (" + goal() + ")", goal().equals("wakanda#0"));
		tap(Keys.JOURNAL, 8);
		shot("a01_journal");
		tap(Keys.JOURNAL, 6);
		// The city and its king are played for real in the scene wakanda, part world.
		server(p -> {
			Stories.reached(p, "mcu:wakanda", p.blockPosition());
			Stories.used(p, "mcu:tchalla");
		});
		check("a word with the king opens the next (" + goal() + ")", over("wakanda"));

		build("drone_factory", FACTORY);
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		BlockPos origin = new BlockPos(FACTORY, high, 0), terminal = origin.offset(Post.DRONE_FACTORY.at), assembler = origin.offset(Post.ASSEMBLER);
		put(FACTORY + 0.5, high, 24.5); // from closer they would appear in front of one, and do not
		command("gamemode survival @a");
		boolean guarded = within(100, p -> drones(p.level()).size() == 5);
		check("its guards (" + drones() + ")", guarded);
		check("each has room to stand", test(p -> drones(p.level()).stream().allMatch(e -> p.level().noCollision(e, e.getBoundingBox().deflate(0.05)))));
		check("the factory is found", within(60, p -> Stories.progress(p).deed("reach:mcu:drone_factory") == 1));
		strikeAll();
		put(FACTORY + 0.5, high - 13, 4.5);
		face(Vec3.atCenterOf(assembler));
		check("the assembler makes one more", within(500, p -> !drones(p.level()).isEmpty()));
		shot("a02_assembler");
		strikeAll();
		operate(terminal, 0, 0, 2);
		ctx.waitTicks(10);
		check("the terminal opens", soon(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof LogScreen)));
		shot("a03_terminal");
		tap(InputConstants.KEY_ESCAPE, 6);
		check("and was asked for (" + goal() + ")", goal().equals("factory#2"));
		check("reading stops nothing", test(p -> p.level().getBlockState(assembler).getValue(AssemblerBlock.RUNNING)));
		operate(assembler, 0, 0, 2.4);
		ctx.waitTicks(4);
		soon(40, () -> goal().equals("factory#3"));
		check("the assembler stops (" + goal() + ")", goal().equals("factory#3") && test(p -> !p.level().getBlockState(assembler).getValue(AssemblerBlock.RUNNING)));
		shot("a04_stopped");
		strikeAll();
		check("for good", !within(340, p -> !drones(p.level()).isEmpty()));
		handIn(FACTORY, "a05_report");
		check("the second mission ends", over("factory"));

		build("sokovia", TOWN);
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		put(TOWN + 0.5, high, 12.5);
		command("gamemode survival @a");
		check("the town is found", within(60, p -> Stories.progress(p).deed("reach:mcu:sokovia") == 1));
		within(60, p -> drones(p.level()).size() == 3);
		strikeAll();
		operate(new BlockPos(TOWN, high, 0).offset(Post.SOKOVIA.at), 0, 0, 2);
		ctx.waitTicks(10);
		check("the radio has something to say", soon(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof LogScreen)));
		shot("a06_radio");
		tap(InputConstants.KEY_ESCAPE, 6);
		wake();
		check("held to the end", stageAfterWaves());
		check("enough of them fell (" + deed("defeat:#mcu:ultron_drones") + ", " + goal() + ")", within(10, p -> Stories.progress(p).deed("defeat:#mcu:ultron_drones") >= 12) && goal().equals("sokovia#3"));
		// Lost now: only the last wave is to do again.
		sp.getServer().runOnServer(s -> Uprisings.stop(s.overworld()));
		check("given up", within(300, p -> !Uprisings.isActive(p.level())));
		wake();
		check("taken up at the last wave", state() != null && state().wave() == UprisingRules.LAST);
		check("held again", stageAfterWaves());
		put(TOWN + 0.5, high, 12.5);
		check("he comes", within(300, p -> ultron(p.level()) != null));
		within(300, p -> ultron(p.level()).action() != Trooper.AWAKEN);
		drain(0.5);
		within(200, p -> drones(p.level()).stream().anyMatch(UltronDrone::isHost));
		strikeAll();
		within(300, p -> ultron(p.level()).isVibranium() && ultron(p.level()).action() != Trooper.AWAKEN);
		drain(0);
		check("he falls (" + goal() + ")", within(200, p -> Stories.progress(p).deed("defeat:mcu:ultron") == 1));
		check("the town settles", within(300, p -> !Uprisings.isActive(p.level())));
		handIn(TOWN, "a07_the_end_of_act_three");
		check("the act ends", over("sokovia"));
		check("with his core", carried(UltronItems.ULTRON_CORE) == 1);
		wake();
		check("the core of the town stays silent", state() == null);

		// What it is good for.
		server(p -> {
			reset(p);
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(UltronItems.ULTRON_CORE));
			ItemStack chest = new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST));
			chest.setDamageValue(20);
			p.setItemSlot(EquipmentSlot.CHEST, chest);
		});
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
		put(TOWN + 0.5, high, 24.5);
		face(new Vec3(TOWN + 0.5, high + 6, 60));
		use();
		check("it is used up", test(SelfRepair::has) && carried(UltronItems.ULTRON_CORE) == 0);
		check("and a worn suit mends itself", within(300, p -> p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() < 20));
	}

	private void actAgain() {
		ctx.waitTicks(30);
		soon(100, () -> goal().equals("heimdall#0"));
		check("read again: the act is over, the next one begins (" + goal() + ")", over("sokovia") && goal().equals("heimdall#0"));
		check("what the core taught is kept", test(SelfRepair::has));
		command("gamerule immediate_respawn true");
		command("kill @a");
		ctx.waitTicks(30);
		soon(100, () -> test(p -> p.isAlive()));
		check("even after death", test(SelfRepair::has));
	}
}
