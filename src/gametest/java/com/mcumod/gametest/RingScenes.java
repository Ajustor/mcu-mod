package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.assistant.AssistantHud;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.RingWalk;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.JarvisServerBlock;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.FloorPlan;
import com.mcumod.phases.stark.platform.SuitRingBlock;
import com.mcumod.phases.stark.platform.SuitRingBlockEntity;
import com.mcumod.phases.stark.station.SuitStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The ring of Stark tower: one walks through it. The pieces of armour are counted at the end of every tick of the server, whatever happens on the way. */
final class RingScenes extends HeroScenes {

	private static final int SUIT = SuitPiece.values().length;
	private static final List<Block> FLOOR = List.of(Blocks.GRASS_BLOCK, Blocks.SMOOTH_STONE, Blocks.GLASS, Blocks.SAND, Blocks.IRON_BLOCK);

	private static BlockPos at = BlockPos.ZERO, rack;
	private static volatile int least, most;
	private static volatile String odd = "";
	private static boolean counting;

	private RingScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		at = new BlockPos(64, y - 1, 0);
	}

	static void play(ClientGameTestContext ctx) {
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> look(server.overworld()));
		counting = true;
		int ground, failures;
		TestWorldSave save;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			RingScenes scenes = new RingScenes(ctx, sp, ground);
			scenes.stage();
			if (part.isEmpty() || part.equals("walk")) {
				scenes.floor();
				scenes.through();
			}
			if (part.isEmpty() || part.equals("troubles")) scenes.troubles();
			if (part.isEmpty() || part.equals("jarvis")) scenes.jarvis();
			if (part.equals("look")) scenes.pictures();
			if (part.equals("film")) scenes.films();
			if (part.isEmpty() || part.equals("save")) scenes.beforeStopping();
			failures = scenes.failures;
			save = sp.getWorldSave();
			if (!part.isEmpty() && !part.equals("save")) {
				McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
				return;
			}
		}
		try (TestSingleplayerContext sp = save.open()) {
			RingScenes scenes = new RingScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.afterStopping();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ helpers

	private static void look(ServerLevel level) {
		int pieces = pieces(level);
		if (pieces < least || pieces > most) odd = pieces + " at " + level.getGameTime();
		least = Math.min(least, pieces);
		most = Math.max(most, pieces);
	}

	private static SuitRingBlockEntity ring(ServerLevel level) {
		return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null && level.getBlockEntity(at) instanceof SuitRingBlockEntity ring ? ring : null;
	}

	private static ItemStack worn(ServerPlayer player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
	}

	private static int pieces(ServerLevel level) {
		int n = 0;
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).getItem() instanceof MarkSuitPieceItem) n++;
		for (ItemEntity item : level.getEntities(EntityTypes.ITEM, e -> !e.isRemoved())) if (item.getItem().getItem() instanceof MarkSuitPieceItem) n++;
		for (SuitPiece piece : SuitPiece.values()) {
			if (ring(level) instanceof SuitRingBlockEntity ring && !ring.piece(piece).isEmpty()) n++;
			if (rack != null && level.getBlockEntity(rack) instanceof SuitStationBlockEntity station && !station.piece(piece).isEmpty()) n++;
		}
		return n;
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private void count() {
		level(l -> {
			least = most = pieces(l);
			odd = "";
			return 0;
		});
	}

	private void counted(String what) {
		check(what + ": " + SUIT + " pieces at every tick (" + least + " to " + most + ") " + odd, least == SUIT && most == SUIT);
	}

	private void stage() {
		for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "immediate_respawn true", "random_tick_speed 0", "show_advancement_messages false", "send_command_feedback false")) command("gamerule " + rule);
		command("time set noon");
		command("gamemode survival @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		clean();
	}

	private static BlockPos cell(int x, int z) {
		return at.offset(x, 0, z);
	}

	private static Block floor(int x, int z) {
		return FLOOR.get(Math.floorMod(x + 3 * z, FLOOR.size()));
	}

	private void clean() {
		level(l -> {
			if (ring(l) != null) l.removeBlock(at, false);
			return 0;
		});
		command("kill @e[type=!minecraft:player]");
		command("fill 54 " + (y - 3) + " -10 74 " + (y - 1) + " 10 minecraft:stone");
		command("fill 54 " + y + " -10 74 " + (y + 4) + " 10 minecraft:air");
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			for (int x = -1; x <= 1; x++) for (int z = -4; z <= 4; z++) p.level().setBlock(cell(x, z), floor(x, z).defaultBlockState(), 2 | 16);
		});
		entrance();
	}

	/** Three steps from it, looking along the walkway: the entrance is towards the south. */
	private void entrance() {
		stand(0, 7.5, 180);
	}

	private void stand(double x, double z, float yaw) {
		command("tp @a[name=!" + Doll.NAME + "] " + (at.getX() + 0.5 + x) + " " + y + " " + (at.getZ() + 0.5 + z) + " " + yaw + " 10");
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(4);
	}

	private void ready(SuitDefinition suit, SuitPiece... pieces) {
		level(l -> {
			if (ring(l) == null) FloorItem.set(FloorPlan.RING, l, at, Direction.SOUTH);
			for (SuitPiece piece : pieces) if (!ring(l).hang(new ItemStack(Phase1Items.piece(suit, piece)))) McuMod.LOGGER.error("[check] FAIL a piece was refused");
			TestPower.fill(l, at);
			return 0;
		});
		count();
	}

	private int on() {
		return sp.getServer().computeOnServer(s -> on(s.getPlayerList().getPlayers().getFirst()));
	}

	private static int on(ServerPlayer p) {
		int n = 0;
		for (SuitPiece piece : SuitPiece.values()) if (worn(p, piece).getItem() instanceof MarkSuitPieceItem) n++;
		return n;
	}

	private int in() {
		return level(l -> ring(l).count());
	}

	private boolean busy() {
		return level(l -> ring(l) != null && ring(l).isBusy());
	}

	private boolean isSlow() {
		return test(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(McuMod.id("suit_ring")) != null);
	}

	/** Where they are along the walkway, from its middle, the entrance at the positive end. */
	private double along() {
		return ctx.computeOnClient(mc -> mc.player.getZ() - at.getZ() - 0.5);
	}

	/** Forward until there. @return whether they got there */
	private boolean walk(java.util.function.BooleanSupplier until) {
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean there = soon(300, until);
		ctx.getInput().releaseKey(options -> options.keyUp);
		return there;
	}

	// ------------------------------------------------------------------------------------------------ the floor

	private void place() {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StarkBlocks.RING));
			p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false)));
		});
	}

	private boolean isFloor() {
		return level(l -> {
			for (int x = -1; x <= 1; x++) for (int z = -4; z <= 4; z++) if (!l.getBlockState(cell(x, z)).is(floor(x, z))) return false;
			return true;
		});
	}

	private void floor() {
		level(l -> l.removeBlock(cell(1, -4), false));
		place();
		check("not over a hole: it stays in the hand", test(p -> !p.getMainHandItem().isEmpty()) && level(l -> ring(l) == null));
		level(l -> l.setBlock(cell(1, -4), floor(1, -4).defaultBlockState(), 2 | 16));
		place();
		check("it takes the place of 27 blocks", level(l -> {
			for (int x = -1; x <= 1; x++) for (int z = -4; z <= 4; z++) {
				BlockState state = l.getBlockState(cell(x, z));
				if (!state.is(StarkBlocks.RING) || state.getValue(SuitRingBlock.FACING) != Direction.SOUTH || !SuitRingBlock.middle(state, cell(x, z)).equals(at)) return false;
			}
			return ring(l) != null;
		}) && test(p -> p.getMainHandItem().isEmpty()));
		level(l -> l.destroyBlock(cell(-1, 3), true));
		check("one of them is broken: the floor is as it was", until(20, this::isFloor));
		check("and it is there to be picked up, once", level(l -> l.getEntities(EntityTypes.ITEM, e -> e.getItem().is(StarkBlocks.RING.asItem())).size()) == 1);
		for (Direction facing : Direction.Plane.HORIZONTAL) check("facing " + facing, level(l -> {
			FloorItem.set(FloorPlan.RING, l, at, facing);
			Direction along = facing.getOpposite();
			boolean good = true;
			for (int i = -4; i <= 4; i++) {
				BlockState state = l.getBlockState(at.relative(along, i));
				good &= state.is(StarkBlocks.RING) && state.getValue(SuitRingBlock.Z) == i + 4 && SuitRingBlock.middle(state, at.relative(along, i)).equals(at);
			}
			l.removeBlock(at, false);
			return good && l.getBlockState(at.relative(along, 4)).getBlock() != StarkBlocks.RING;
		}));
		clean();
	}

	// ------------------------------------------------------------------------------------------------ through it

	private void through() {
		ready(Phase1Suits.MARK_III, SuitPiece.values());
		check("nobody has come in yet", !busy() && in() == SUIT);
		check("the ring goes with whoever walks in", walk(() -> along() < 3.2) && busy());
		check("one is slowed down", isSlow());
		check("the legs are on halfway to the middle", walk(() -> on() == 2) && Math.abs(along() - 1.5) < 0.6);
		double stopped = along();
		ctx.waitTicks(10);
		float walked = level(l -> ring(l).walk().walked());
		ctx.waitTicks(30); // on purpose: nothing may happen
		check("one stops, it stops, for as long as one likes (" + stopped + ")", busy() && on() == 2 && in() == 2 && level(l -> ring(l).walk().walked()) == walked);
		check("the ring is around them", ctx.computeOnClient(mc -> mc.level.getBlockEntity(at) instanceof SuitRingBlockEntity ring && Math.abs(-ring.at(1f) - (mc.player.getZ() - at.getZ() - 0.5)) < 0.05));
		shot("a_halfway");
		check("then the breastplate", walk(() -> on() == 3) && Math.abs(along() + 1.2) < 0.6);
		check("the helmet last", walk(() -> on() == SUIT) && in() == 0);
		check("and one walks out", walk(() -> along() < -5.5) && !busy() && !isSlow());
		long left = level(l -> ring(l).power().getAmount());
		check("it took its current: " + left + " are left", left == com.mcumod.phases.stark.StarkPower.PLATFORM_CAPACITY - SUIT * com.mcumod.phases.stark.StarkPower.PLATFORM_PIECE);
		counted("on");

		// Back by the other end, without any current.
		level(l -> {
			try (var transaction = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
				ring(l).power().use(left);
				transaction.commit();
			}
			return 0;
		});
		stand(0, -7.5, 0);
		check("from the other end it takes it off, the helmet first", walk(() -> on() == 3) && test(p -> worn(p, SuitPiece.HELMET).isEmpty()) && along() < 0);
		shot("b_off");
		check("all of it is in the ring", walk(() -> on() == 0) && in() == SUIT && along() > 0);
		check("out", walk(() -> along() > 5.5) && !busy() && !isSlow());
		counted("off");

		entrance();
		check("not enough current to put it on: one just walks through", walk(() -> along() < -5.5) && on() == 0 && in() == SUIT);
		level(l -> {
			TestPower.fill(l, at);
			return 0;
		});
		entrance();
		ctx.getInput().holdKey(options -> options.keyShift);
		check("crouching, one passes", walk(() -> along() < -1) && on() == 0 && !busy());
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5); // on purpose: nothing may happen
		check("even if one stands up on the way", walk(() -> along() < -5.5) && on() == 0 && in() == SUIT);
		stand(4, 0, 90);
		check("across it, nothing happens", walk(() -> ctx.computeOnClient(mc -> mc.player.getX()) < at.getX() - 2) && on() == 0 && in() == SUIT);
		counted("passing");

		check("empty, it lets one through", level(l -> {
			ring(l).rack(java.util.Collections.nCopies(SUIT, ItemStack.EMPTY), null);
			return ring(l).isEmpty();
		}));
		entrance();
		check("without a word", walk(() -> along() < -5.5) && !busy() && on() == 0);
		clean();
	}

	// ------------------------------------------------------------------------------------------------ what may go wrong

	private void halfway() {
		clean();
		ready(Phase1Suits.MARK_III, SuitPiece.values());
		check("halfway: two are on", walk(() -> on() == 2) && busy());
	}

	private void parted(String what) {
		check(what + ": " + on() + " on, " + in() + " in, one is free", soon(20, () -> !busy()) && on() == 2 && in() == 2 && !isSlow());
		counted(what);
	}

	private void troubles() {
		halfway();
		ctx.runOnClient(mc -> mc.player.setYRot(0f));
		check("one turns back", walk(() -> along() > 5.5));
		parted("turned back");
		entrance();
		check("and comes again for the rest", walk(() -> along() < -5.5) && (on() == SUIT && in() == 0 || on() == 0 && in() == SUIT));
		counted("again");

		halfway();
		ctx.runOnClient(mc -> mc.player.setYRot(90f));
		check("one leaves by the side", walk(() -> !busy()));
		parted("aside");

		halfway();
		server(p -> p.hurtServer(p.level(), p.damageSources().generic(), 2f));
		ctx.waitTicks(3);
		parted("hurt");

		halfway();
		command("tp @a 200 " + y + " 200");
		check("gone in one leap: free where they are", soon(40, () -> !isSlow()) && on() == 2);
		entrance();
		parted("far away");

		halfway();
		command("gamemode creative @a"); // nobody knows what is there
		command("execute in minecraft:the_nether run tp @a 0 100 0");
		check("in another world too", soon(200, () -> !isSlow()) && on() == 2);
		command("execute in minecraft:overworld run tp @a 64 " + y + " 8");
		sp.getConnection().waitForChunksRender();
		command("gamemode survival @a");
		entrance();
		count(); // that land was put away meanwhile
		parted("in another world");

		halfway();
		level(l -> l.destroyBlock(cell(1, 2), true));
		check("broken around them: the floor is as it was, one is free", until(20, this::isFloor) && !isSlow() && on() == 2);
		counted("broken");

		// Somebody else in there meanwhile, who then leaves the game.
		clean();
		ready(Phase1Suits.MARK_III, SuitPiece.values());
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = Doll.join(s);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			doll.teleportTo(at.getX() + 0.5, y, at.getZ() + 4.8);
		});
		ctx.waitTicks(3);
		steps(0.1, () -> onDoll() == 2);
		check("somebody else is in there", onDoll() == 2 && busy());
		check("one at a time: whoever follows only walks through", walk(() -> along() < -5.5) && on() == 0 && onDoll() == 2 && busy());
		sp.getServer().runOnServer(s -> s.getPlayerList().remove(s.getPlayerList().getPlayerByName(Doll.NAME)));
		check("they leave the game with what is on them: the rest stays", soon(20, () -> !busy()) && in() == 2);
		clean();
	}

	private int onDoll() {
		return sp.getServer().computeOnServer(s -> on(s.getPlayerList().getPlayerByName(Doll.NAME)));
	}

	/** Somebody else walks on, towards the far end. */
	private void steps(double by, java.util.function.BooleanSupplier until) {
		soon(200, () -> {
			sp.getServer().runOnServer(s -> {
				ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
				Doll.walk(doll, List.of(doll.position().add(0, 0, -by)));
			});
			return until.getAsBoolean();
		});
	}

	// ------------------------------------------------------------------------------------------------ JARVIS

	private void ask(String sentence, String part) {
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			AssistantHud.clear();
			AssistantHud.last();
			mc.player.connection.sendCommand("jarvis " + sentence);
		});
		String[] said = {null};
		until(400, () -> {
			String now = ctx.computeOnClient(mc -> AssistantHud.last());
			if (now != null) said[0] = now;
			return now != null && now.contains(part);
		});
		check("\"" + sentence + "\": " + said[0], said[0] != null && said[0].contains(part));
	}

	private JarvisServerBlockEntity base(ServerLevel level) {
		return (JarvisServerBlockEntity) level.getBlockEntity(new BlockPos(60, y, 0));
	}

	private boolean racked() {
		return level(l -> l.getBlockEntity(rack) instanceof SuitStationBlockEntity station && station.isWhole());
	}

	private void jarvis() {
		clean();
		ready(Phase1Suits.MARK_III);
		rack = new BlockPos(59, y, -2);
		server(p -> {
			for (int x = 59; x <= 62; x++) p.level().setBlockAndUpdate(new BlockPos(x, y, -1), StarkBlocks.CABLE.defaultBlockState());
			p.level().setBlockAndUpdate(new BlockPos(62, y - 1, -1), StarkBlocks.CABLE.defaultBlockState());
			BlockState state = StarkBlocks.JARVIS_SERVER.defaultBlockState().setValue(JarvisServerBlock.FACING, Direction.SOUTH);
			p.level().setBlockAndUpdate(new BlockPos(60, y, 0), state);
			state.getBlock().setPlacedBy(p.level(), new BlockPos(60, y, 0), state, p, ItemStack.EMPTY);
			p.level().setBlockAndUpdate(rack, StarkBlocks.STATION.defaultBlockState().setValue(SuitStationBlock.FACING, Direction.NORTH));
		});
		command("setblock 58 " + y + " -1 mcu:arc_generator[facing=south,reactor=3]");
		check("a base with a station and a ring", until(600, () -> level(l -> base(l).devices().size()) == 2) && until(100, () -> ctx.computeOnClient(mc -> com.mcumod.client.assistant.JarvisBase.hearing() != null)));
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VI, piece)));
				p.level().getBlockState(rack).useItemOn(p.getMainHandItem(), p.level(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(rack), Direction.UP, rack, false));
			}
		});
		check("the Mark 6 waits in the station", racked());
		count();
		ask("prepare the mark 6 on the platform", "no");
		check("there is no platform there", racked());
		ask("prepare the mark 6 in the ring", "ring");
		check("it is in the ring", in() == SUIT && !racked());
		check("walked through, it is on", walk(() -> along() < -5.5) && on() == SUIT);
		stand(0, -7.5, 0);
		check("and off on the way back", walk(() -> along() > 5.5) && on() == 0);
		check("it has gone back to its station by itself", soon(20, this::racked) && in() == 0);
		counted("with JARVIS");
		rack = null;
		command("setblock 60 " + y + " 0 minecraft:air");
		clean();
	}

	// ------------------------------------------------------------------------------------------------ the game stops

	private void beforeStopping() {
		halfway();
		counted("before stopping");
	}

	private void afterStopping() {
		sp.getConnection().waitForChunksRender();
		count();
		check("the game stopped halfway and started again: " + least + " pieces", least == SUIT);
		check("nobody is slowed down", !isSlow());
		entrance();
		check("it works again", walk(() -> along() < -5.5) && !busy() && (on() == SUIT && in() == 0 || on() == 0 && in() == SUIT));
		counted("since");
		level(l -> l.destroyBlock(at, true));
		check("it still knows its floor", until(20, this::isFloor));
		counted("and broken");
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/** @param x blocks to the east of its middle; z: to the south; up: above the floor; to: looked at, along the walkway, then above the floor */
	private void camera(double x, double z, double up, double to, double look, int fov) {
		cut();
		double yaw = Math.toDegrees(Math.atan2(x, to - z)), pitch = Math.toDegrees(Math.atan2(up - look, Math.hypot(x, z - to)));
		command("summon minecraft:armor_stand " + (at.getX() + 0.5 + x) + " " + (y + up) + " " + (at.getZ() + 0.5 + z) + " {Marker:1b,Invisible:1b,NoGravity:1b,Tags:[\"eye\"],Rotation:[" + yaw + "f," + pitch + "f]}");
		until(40, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.ARMOR_STAND && e.isInvisible()) mc.setCameraEntity(e);
			return mc.getCameraEntity() != mc.player;
		}));
		ctx.runOnClient(mc -> {
			mc.options.fov().set(fov);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(12);
	}

	private void cut() {
		ctx.runOnClient(mc -> {
			mc.setCameraEntity(mc.player);
			mc.options.fov().set(70);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		command("kill @e[tag=eye]");
		ctx.waitTicks(5);
	}

	/** Somebody who is not whoever looks is at the entrance, and the suit waits. */
	private void workshop(SuitDefinition suit) {
		clean();
		command("fill 48 " + (y - 1) + " -14 62 " + (y - 1) + " 14 minecraft:light_gray_concrete");
		command("fill 66 " + (y - 1) + " -14 82 " + (y - 1) + " 14 minecraft:light_gray_concrete");
		command("gamemode spectator @a[name=!" + Doll.NAME + "]");
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME) != null ? s.getPlayerList().getPlayerByName(Doll.NAME) : Doll.join(s);
			reset(doll);
			HeroPowers.grantPath(doll, IronManAbilities.PATH);
			doll.teleportTo(at.getX() + 0.5, y, at.getZ() + 6.2);
			doll.setYRot(180f);
			doll.setYHeadRot(180f);
		});
		ready(suit, SuitPiece.values());
		ctx.waitTicks(10);
	}

	private double dollAlong() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayerByName(Doll.NAME).getZ() - at.getZ() - 0.5);
	}

	/** Still pictures, for whoever works on the models. */
	private void pictures() {
		workshop(Phase1Suits.MARK_III);
		camera(4.6, 5, 2.6, 0, 0.9, 60);
		shot("a0_rest");
		camera(0.4, 5.4, 1.7, 0, 1.1, 50);
		shot("a1_front");
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_III, Phase1Suits.MARK_I)) {
			if (suit != Phase1Suits.MARK_III) workshop(suit);
			camera(4.2, -3.4, 2.1, 0.2, 1, 65);
			for (int i = 0; dollAlong() > -4.6 && i < 40; i++) {
				double from = dollAlong();
				steps(0.09, () -> dollAlong() < from - 0.35);
				ctx.waitTicks(2);
				if (dollAlong() < 4.2) shot("b_" + suit.id() + "_" + (100 + i));
			}
			check("the " + suit.id() + " is on", onDoll() == SUIT);
		}
		cut();
		command("gamemode survival @a");
	}

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		if (only.isEmpty() || only.contains("mark3")) third("mark3", Phase1Suits.MARK_III);
		if (only.isEmpty() || only.contains("mark6")) third("mark6", Phase1Suits.MARK_VI);
		if (only.isEmpty() || only.contains("eyes")) ownEyes();
	}

	private void third(String name, SuitDefinition suit) {
		workshop(suit);
		camera(4.4, -3.6, 2.0, 0.3, 1, 65);
		Film film = Film.start(ctx, "ring_" + name).roll(6);
		film.until(220, () -> stepped(-0.1, -5.6)).roll(10).stop();
		check("the " + suit.id() + " is on", onDoll() == SUIT);
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
			doll.setYRot(0f);
			doll.setYHeadRot(0f);
		});
		camera(4.4, 3.6, 2.0, -0.3, 1, 65);
		film = Film.start(ctx, "ring_" + name + "_off").roll(6);
		film.until(220, () -> stepped(0.1, 5.6)).roll(10).stop();
		check("the " + suit.id() + " is off", onDoll() == 0 && in() == SUIT);
	}

	private boolean stepped(double by, double to) {
		sp.getServer().runOnServer(s -> {
			ServerPlayer doll = s.getPlayerList().getPlayerByName(Doll.NAME);
			Doll.walk(doll, List.of(doll.position().add(0, 0, by)));
		});
		return by < 0 ? dollAlong() < to : dollAlong() > to;
	}

	private void ownEyes() {
		cut();
		sp.getServer().runOnServer(s -> Doll.with(s, s.getPlayerList()::remove));
		clean();
		command("gamemode survival @a");
		ready(Phase1Suits.MARK_III, SuitPiece.values());
		stand(0.2, 6.5, 180);
		ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(20);
		Film film = Film.start(ctx, "ring_eyes").roll(6);
		ctx.getInput().holdKey(options -> options.keyUp);
		film.until(300, () -> along() < -5.5);
		ctx.getInput().releaseKey(options -> options.keyUp);
		film.roll(20).stop();
		ctx.getInput().resizeWindow(854, 480);
		check("it is on", on() == SUIT);
	}
}
