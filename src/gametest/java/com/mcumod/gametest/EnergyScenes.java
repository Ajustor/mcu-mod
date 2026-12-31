package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ArcGeneratorBlock;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkCableBlock;
import com.mcumod.phases.stark.StarkPower;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/** The Arc Generator, the cables, and target blocks that take current for the occasion. */
final class EnergyScenes extends HeroScenes {

	/** What each target has received. */
	private static final Map<BlockPos, SimpleEnergyStorage> TARGETS = new HashMap<>();

	private final BlockPos generator, target;

	EnergyScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
		generator = new BlockPos(60, y, -4);
		target = generator.east(4);
	}

	void play() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) ->
				TARGETS.computeIfAbsent(pos.immutable(), p -> new SimpleEnergyStorage(100_000_000, 100_000_000, 0)), Blocks.TARGET);
		command("gamerule spawn_mobs false");
		command("time set noon");
		command("gamemode survival @a");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		if ("looks".equals(Played.part())) {
			looks();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		command("tp @a 62.5 " + y + " 0.5 180 22");
		ctx.waitTicks(20);

		hold(new ItemStack(StarkBlocks.GENERATOR), false, p -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atBottomCenterOf(generator), Direction.UP, generator.below(), false))));
		check("the housing faces the player", state(generator).is(StarkBlocks.GENERATOR) && state(generator).getValue(ArcGeneratorBlock.FACING) == Direction.SOUTH);
		for (int i = 1; i <= 3; i++) set(generator.east(i), "mcu:stark_cable");
		set(target, "target");
		set(generator.south(), "mcu:stark_cable");
		check("a cable joins the generator, the next cable and the machine", joins(generator.east(), Direction.WEST) && joins(generator.east(), Direction.EAST) && joins(generator.east(3), Direction.EAST));
		check("but neither the housing nor the ground", !joins(generator.south(), Direction.NORTH) && !joins(generator.east(), Direction.DOWN));
		set(generator.south(), "air");
		ctx.waitTicks(10);
		shot("a0_empty");
		check("nothing without a reactor", rate(target) == 0);

		use(new ItemStack(Phase1Items.reactor(ArcReactor.PALLADIUM)), false);
		check("the reactor is in, out of the hand", state(generator).getValue(ArcGeneratorBlock.REACTOR) == 1 && test(p -> p.getMainHandItem().isEmpty()));
		check("nothing without palladium", rate(target) == 0);
		use(new ItemStack(Phase1Items.PALLADIUM_INGOT, 5), false);
		check("one ingot in", test(p -> p.getMainHandItem().getCount() == 4));
		use(new ItemStack(Phase1Items.PALLADIUM_INGOT, 4), true);
		check("crouching with palladium: all of it goes in, in one go", test(p -> p.getMainHandItem().isEmpty()));
		ctx.waitTicks(10);
		double rate = rate(target);
		check("the machine receives " + rate + " FE/t", rate == 40 && state(generator).getValue(ArcGeneratorBlock.LIT));
		use(ItemStack.EMPTY, false);
		shot("a1_running");

		set(generator.above(), "redstone_block");
		ctx.waitTicks(5);
		check("a signal stops it", until(60, () -> rate(target) == 0 && !state(generator).getValue(ArcGeneratorBlock.LIT)));
		use(ItemStack.EMPTY, false);
		shot("a2_held");
		set(generator.above(), "air");
		ctx.waitTicks(5);
		check("and it starts again", until(60, () -> rate(target) == 40));

		set(generator.east(2), "air");
		ctx.waitTicks(5);
		check("a cable less, and it is cut", until(60, () -> rate(target) == 0 && !joins(generator.east(3), Direction.WEST)));
		int burning = burning();
		ctx.waitTicks(30); // on purpose: the time some of an ingot would burn
		check("nobody takes the current: no palladium burns (" + burning + ")", burning > 0 && burning() == burning);
		set(generator.east(2), "mcu:stark_cable");
		ctx.waitTicks(5);
		check("mended", until(60, () -> rate(target) == 40));

		BlockPos second = generator.east(2).north();
		set(second, "target");
		ctx.waitTicks(5);
		double one = rate(target), two = rate(second);
		check("two machines share: " + one + " and " + two, one == 20 && two == 20);
		set(second, "air");

		set(generator.above(), "hopper");
		server(p -> ((Container) p.level().getBlockEntity(generator.above())).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 30)));
		ctx.waitTicks(180);
		check("a hopper fills it up to sixteen", until(200, () -> test(p -> ((Container) p.level().getBlockEntity(generator)).getItem(0).getCount() == 16)));
		server(p -> ((Container) p.level().getBlockEntity(generator.above())).clearContent());
		set(generator.above(), "air");

		use(new ItemStack(Phase1Items.reactor(ArcReactor.NANOTECH)), false);
		check("the one before is given back", test(p -> p.getInventory().contains(new ItemStack(Phase1Items.reactor(ArcReactor.PALLADIUM)))));
		ctx.waitTicks(10);
		rate = rate(target);
		check("a better reactor: " + rate + " FE/t", rate == 1920);
		BlockPos other = generator.east(2).above();
		set(other, "mcu:arc_generator[facing=south,reactor=4]");
		ctx.waitTicks(10);
		rate = rate(target);
		check("two of them, and no more than the cable carries: " + rate + " FE/t", rate == StarkPower.CABLE_LIMIT);
		shot("b0_two_generators");
		set(other, "air");

		use(ItemStack.EMPTY, true);
		ctx.waitTicks(5);
		check("crouching with nothing in the hand: the reactor is back", until(60, () -> state(generator).getValue(ArcGeneratorBlock.REACTOR) == 0 && rate(target) == 0
				&& test(p -> p.getInventory().contains(new ItemStack(Phase1Items.ARC_REACTOR_NANOTECH)))));
		use(new ItemStack(Phase1Items.ARC_REACTOR_NANOTECH), false);
		BlockPos wet = generator.east(3).south();
		set(wet, "water");
		hold(new ItemStack(StarkBlocks.CABLE), false, p -> p.getMainHandItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atBottomCenterOf(wet), Direction.UP, wet.below(), false))));
		check("a cable keeps the water it is put in", state(wet).is(StarkBlocks.CABLE) && state(wet).getValue(StarkCableBlock.WATERLOGGED) && joins(wet, Direction.NORTH));
		set(wet, "air");

		farAway();

		command("tp @a 62.5 " + y + " 0.5 180 22");
		ctx.waitTicks(20);
		server(p -> {
			p.getInventory().clearContent();
			p.level().destroyBlock(generator, true);
		});
		ctx.waitTicks(5);
		// On the ground, or already picked up.
		check("broken, it gives everything back", until(60, () -> test(p -> Stream.concat(p.getInventory().getNonEquipmentItems().stream(),
				p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(12)).stream().map(ItemEntity::getItem)).map(ItemStack::getItem).collect(Collectors.toSet())
				.containsAll(Set.of(Phase1Items.ARC_REACTOR_NANOTECH, Phase1Items.PALLADIUM_INGOT, StarkBlocks.GENERATOR.asItem())))));
		looks();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** What they look like, from up close, away from the others. */
	private void looks() {
		int z = -24;
		command("fill 52 " + (y - 1) + " " + (z - 6) + " 82 " + (y - 1) + " " + (z + 6) + " smooth_stone");
		command("fill 52 " + y + " " + (z - 6) + " 82 " + (y + 4) + " " + (z + 6) + " air");
		command("gamemode spectator @a");
		tap(Keys.HIDE_HUD, 2);
		// Empty, stopped, then the four of them running.
		int[] reactors = {0, 1, 1, 2, 3, 4};
		for (int i = 0; i < 6; i++) {
			BlockPos at = new BlockPos(56 + 2 * i, y, z);
			set(at, "mcu:arc_generator[facing=south,reactor=" + reactors[i] + "]");
			if (i > 1) level(l -> {
				((Container) l.getBlockEntity(at)).setItem(0, new ItemStack(Phase1Items.PALLADIUM_INGOT, 4));
				return 0;
			});
		}
		closeUp("g0_generators", 61.5, 2.6, z + 9, 61.5, 0.5, z, 38);
		String[] names = {"empty", "stopped", "palladium", "refined", "new_element", "nanotech"};
		for (int i = 0; i < 6; i++) closeUp("g1_" + i + "_" + names[i], 57.4 + 2 * i, 1.3, z + 3, 56.55 + 2 * i, 0.5, z + 0.6, 34);
		for (int i = 0; i < 6; i++) check("generator " + names[i], state(new BlockPos(56 + 2 * i, y, z)).getValue(ArcGeneratorBlock.LIT) == i > 1);
		closeUp("g2_behind", 63.6, 1.9, z - 2.2, 62.5, 0.5, z + 0.5, 34);
		for (int i = 0; i < 6; i++) set(new BlockPos(56 + 2 * i, y, z), "air");

		// On all its sides, cables: straight, bent, crossing, and an end.
		BlockPos g = new BlockPos(60, y + 1, z);
		set(g, "mcu:arc_generator[facing=south,reactor=3]");
		for (int i = 1; i <= 3; i++) set(g.east(i), "mcu:stark_cable");
		set(g.east(3).south(), "mcu:stark_cable");
		set(g.east(3).south(2), "mcu:stark_cable");
		for (int i = 1; i <= 2; i++) set(g.west(i), "mcu:stark_cable");
		set(g.west(2).below(), "mcu:stark_cable");
		set(g.above(), "mcu:stark_cable");
		set(g.north(), "mcu:stark_cable");
		set(g.below(), "mcu:stark_cable");
		closeUp("h0_cables", 63.2, 3.4, z + 5.2, 60.9, 1.4, z + 0.6, 50);
		closeUp("h1_sides", 62.6, 2.9, z + 3, 60.7, 1.6, z + 0.5, 34);
		closeUp("h2_from_behind", 62.6, 3.2, z - 2.6, 60.6, 1.5, z + 0.5, 40);
		BlockPos c = new BlockPos(70, y + 1, z);
		for (int i = 0; i <= 7; i++) set(c.east(i), "mcu:stark_cable");
		set(c.east(1).below(), "mcu:stark_cable");
		for (Direction side : new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH}) set(c.east(4).relative(side), "mcu:stark_cable");
		set(c.east(7).south(), "mcu:stark_cable");
		set(c.offset(2, 1, 2), "mcu:stark_cable");
		closeUp("i0_cable", 75.5, 4, z + 6, 74.2, 1.3, z + 0.5, 44);
		closeUp("i1_end_and_straight", 71.4, 2.4, z + 2.6, 71.2, 1.4, z + 0.5, 40);
		closeUp("i2_crossing", 75.6, 2.8, z + 2.6, 74.5, 1.5, z + 0.5, 40);
		closeUp("i3_bend", 79, 2.6, z + 2.8, 77.3, 1.5, z + 0.7, 40);
		tap(Keys.HIDE_HUD, 2);

		// Where the reactor goes, for who has one in the hand.
		command("gamemode creative @a");
		set(g.north(), "air");
		set(g, "mcu:arc_generator[facing=south]");
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.PALLADIUM_INGOT));
		});
		closeUp("j0_other_item", 61.9, 1.62, z + 3, 60.5, 1.5, z + 0.9, 60);
		check("no frame for anything else", aimed() == null);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.ARC_REACTOR_MARK_2)));
		ctx.waitTicks(100); // what this item unlocks is told, then goes away
		closeUp("j1_aimed", 61.9, 1.62, z + 3, 60.5, 1.5, z + 0.9, 60);
		check("a frame around the housing", aimed() == Direction.SOUTH);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Phase1Items.ARC_REACTOR_NEW_ELEMENT));
		});
		ctx.waitTicks(100);
		closeUp("j2_from_behind", 62.4, 1.62, z - 1.6, 60.7, 1.5, z + 0.4, 60);
		check("the other hand and another side do too", aimed() == Direction.SOUTH);
		server(p -> p.getInventory().clearContent());
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}

	private Direction aimed() {
		return ctx.computeOnClient(com.mcumod.client.render.stark.ReactorAim::aimed);
	}

	/** A line of cables running into a chunk that is not loaded, then is, then is not any more. */
	private void farAway() {
		int x = 4096, floor = 150;
		BlockPos near = new BlockPos(x + 15, floor, 8), beyond = near.east();
		command("forceload add " + x + " 0");
		waitFor(near, true);
		ctx.waitTicks(100); // those around it come after it
		// Loading one chunk loads those around it too: the first one that is not.
		int far = level(l -> {
			int chunk = x >> 4;
			while (l.getChunkSource().getChunkNow(chunk, 0) != null) chunk++;
			return chunk;
		});
		BlockPos edge = new BlockPos((far << 4) - 1, floor, 8), over = edge.east();
		level(l -> { // without a word to the neighbours: the game itself would load the chunk
			for (BlockPos at = near; at.getX() <= edge.getX(); at = at.east()) l.setBlock(at, StarkBlocks.CABLE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			return 0;
		});
		ctx.waitTicks(20);
		boolean before = loaded(over);
		check("nothing to feed on this side", push(near) == 0);
		ctx.waitTicks(20); // on purpose: the time a chunk would take to come
		check("a cable loads no chunk (chunk " + far + ")", !before && !loaded(over));
		command("forceload add " + over.getX() + " 0");
		waitFor(over, true);
		level(l -> l.setBlock(over, Blocks.TARGET.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
		check("once loaded, what is beyond is reached", push(near) == 100);
		command("forceload remove " + over.getX() + " 0");
		waitFor(over, false);
		before = loaded(over);
		long given = push(near);
		ctx.waitTicks(20); // on purpose: the time a chunk would take to come
		check("gone again: nothing, and it stays gone (" + before + ", " + given + ")", !before && given == 0 && !loaded(over));
		command("forceload add " + over.getX() + " 0");
		waitFor(over, true);
		check("back again, reached again", push(near) == 100);
		command("forceload remove all");
	}

	private long push(BlockPos cable) {
		return level(l -> {
			try (Transaction transaction = Transaction.openOuter()) {
				long given = EnergyStorage.SIDED.find(l, cable, Direction.WEST).insert(100, transaction);
				transaction.commit();
				return given;
			}
		});
	}

	private boolean loaded(BlockPos pos) {
		return level(l -> l.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null);
	}

	private void waitFor(BlockPos pos, boolean loaded) {
		for (int i = 0; i < 60 && loaded(pos) != loaded; i++) ctx.waitTicks(10);
	}

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	/** FE a tick that target receives, over a second. */
	private double rate(BlockPos at) {
		long[] before = sample(at);
		ctx.waitTicks(20);
		long[] after = sample(at);
		return (after[0] - before[0]) / (double) (after[1] - before[1]);
	}

	private long[] sample(BlockPos at) {
		return level(l -> new long[] {TARGETS.containsKey(at) ? TARGETS.get(at).amount : 0, l.getGameTime()});
	}

	private int burning() {
		return level(l -> l.getBlockEntity(generator).saveCustomOnly(l.registryAccess()).getIntOr("Burning", 0));
	}

	private BlockState state(BlockPos at) {
		return level(l -> l.getBlockState(at));
	}

	private boolean joins(BlockPos cable, Direction side) {
		return state(cable).getValue(StarkCableBlock.PROPERTY_BY_DIRECTION.get(side));
	}

	private void set(BlockPos at, String block) {
		command("setblock " + at.getX() + " " + at.getY() + " " + at.getZ() + " " + block);
	}

	private void hold(ItemStack with, boolean crouching, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> then) {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, with);
			p.setShiftKeyDown(crouching);
			then.accept(p);
			p.setShiftKeyDown(false);
		});
		ctx.waitTicks(2);
	}

	/** The front of the generator, clicked with that in the hand. */
	private void use(ItemStack with, boolean crouching) {
		hold(with, crouching, p -> {
			var hit = new BlockHitResult(Vec3.atCenterOf(generator).add(0, 0, 0.45), Direction.SOUTH, generator, false);
			p.gameMode.useItemOn(p, p.level(), with, InteractionHand.MAIN_HAND, hit); // what the server does with a click
		});
	}
}
