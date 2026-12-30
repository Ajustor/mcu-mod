package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import com.mcumod.core.world.Grain;
import com.mcumod.core.world.Scenery;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Touches;
import com.mcumod.phases.story.entity.Prisoner;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.world.AlarmBlockEntity;
import com.mcumod.phases.story.world.HydraBlocks;
import com.mcumod.phases.story.world.Layout;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.SearchlightBlockEntity;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Where HYDRA keeps Loki's scepter: a bunker under a mound, its concrete front sunk in the ground, a yard behind wire with a tower and its lamp.
 * Under the guard room and the armoury, stairs go down to the cells, the engines and the laboratory. One comes in by the door, or by the shaft
 * that airs the engines.
 *
 * <p>The front is in the south of the drawing, and down the slope in the world ({@link Faced}). Heights are counted from the yard.
 */
final class HydraBasePlan {

	/** How it was kept. */
	enum Kind {
		/** Everything in order: flags, a truck, a tower on the right. */
		GARRISON,
		/** Painted like the woods, with twice the trucks and crates under nets. */
		DEPOT,
		/** Older, eaten by moss, its wire torn and its mast down. What is in its laboratory leaks. */
		FORGOTTEN
	}

	/** Where feet are, in the bunker and under it. */
	static final int ROOMS = -2, CELLARS = -10;
	/** Half of the wire, and as far as what is always drawn goes. */
	static final int FENCE = 22;
	private static final int FRONT = 10;
	private static final String[] EMBLEM = {".#####.", ".#.#.#.", "..###..", "#.###.#", ".#.#.#."};
	static final int[] DOORS = {-3, 1, 5};

	private static final Block GREY = Blocks.CONCRETE.pick(DyeColor.GRAY), PALE = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY), BLACK = Blocks.CONCRETE.pick(DyeColor.BLACK),
			RED = Blocks.CONCRETE.pick(DyeColor.RED), GREEN = Blocks.DYED_TERRACOTTA.pick(DyeColor.GREEN), BAGS = Blocks.PACKED_MUD, GLASS = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE);

	/** What the rest of the mod and the tests want to know of it, on the sketch. @param told what its radio knows: the same, from there and turned */
	record Drawn(Faced faced, Kind kind, int yard, BlockPos transmitter, BlockPos chest, Layout layout, Layout told, List<BlockPos> way, BlockPos cell, BlockPos shaftTop, BlockPos shaftFoot, BlockPos door) {
	}

	/** The blocks of the mod it is made of: a test has none of them. */
	record Parts(Function<Direction, BlockState> lamp, Function<Direction, BlockState> siren, Function<Direction, BlockState> handle, BlockState light, BlockState charge, BlockState radio) {

		static Parts real() {
			return new Parts(facing(HydraBlocks.ALARM_LAMP), facing(HydraBlocks.SIREN), facing(HydraBlocks.ALARM_SWITCH), HydraBlocks.SEARCHLIGHT.defaultBlockState(), HydraBlocks.CHARGE.defaultBlockState(),
					StoryBlocks.TRANSMITTER.defaultBlockState().setValue(TransmitterBlock.POST, Post.HYDRA_BASE));
		}

		static Function<Direction, BlockState> facing(Block block) {
			return out -> block.defaultBlockState().setValue(BlockStateProperties.FACING, out);
		}
	}

	private final Faced s;
	private final Kind kind;
	private final Parts parts;
	private final Grain grain;
	/** The yard, from the middle of the place; and on which side the tower is. */
	private final int f, side;
	private final boolean whole;
	private int shaft;

	private final BlockPos transmitter, chest, light;
	private final List<BlockPos> lamps = new ArrayList<>(), sirens = new ArrayList<>();

	private HydraBasePlan(Sketch sketch, Kind kind, Parts parts) {
		this.parts = parts;
		this.s = Faced.downhill(sketch, 16);
		this.kind = kind;
		this.grain = sketch.grain.of(3);
		double yard = 0;
		for (int x = -8; x <= 8; x += 4) for (int z = 12; z <= 20; z += 4) yard += s.before(x, z) / 15;
		this.f = Mth.clamp((int) Math.round(yard), -6, 1);
		this.side = kind == Kind.DEPOT ? -1 : 1;
		this.whole = sketch.within() > FENCE + 1;
		this.transmitter = new BlockPos(3, f + CELLARS, -14);
		this.chest = new BlockPos(0, f + CELLARS + 1, -14);
		this.light = new BlockPos(side * 11, f + 14, 15);
	}

	static Kind kind(Sketch s) {
		return Kind.values()[(int) (s.grain.at(3, 3, 3) * Kind.values().length)];
	}

	static Drawn draw(Sketch s, Kind kind, Parts parts) {
		HydraBasePlan plan = new HydraBasePlan(s, kind, parts);
		plan.lay();
		plan.rooms();
		plan.front();
		plan.shaft();
		plan.guardRoom();
		plan.armoury();
		plan.cells();
		plan.engines();
		plan.laboratory();
		plan.lights();
		plan.tower();
		plan.mast();
		plan.yard();
		if (plan.whole) {
			plan.fence();
			plan.truck(-plan.side * 10, 11);
			if (kind == Kind.DEPOT) plan.truck(-plan.side * 14, 11);
			plan.gate();
		}
		return plan.people();
	}

	// ------------------------------------------------------------------------------------------------ the land

	private static double out(double at, double low, double high) {
		return Math.max(0, Math.max(low - at, at - high));
	}

	private void lay() {
		int far = Math.min(30, s.s.within());
		for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
			double before = s.before(x, z), low, high;
			if (z < FRONT) {
				double mound = Math.hypot(out(x, -11, 11), out(z, -6, 9)), roof = Math.hypot(out(x, -13, 13), out(z, -15, 9));
				low = Math.max(4 - mound * 0.55 + (mound > 0 ? (grain.patch(x, z, 5) - 0.5) * 1.6 : 0), -Math.max(0, roof - 1) * 0.5);
				high = 4.4 + (9 - z) * 0.7 + out(x, -11, 11) * 0.8;
			} else {
				double off = Math.hypot(out(x, -17, 17), out(z, 0, 21));
				low = -off * 0.5;
				high = off * 0.6;
			}
			double wanted = Mth.clamp(before, f + low, f + high);
			if (Math.abs(wanted - before) > 0.01 || low == high) s.land(x, z, wanted, 1);
		}
		// Down to the door, between two walls.
		for (int x = -3; x <= 3; x++) for (int z = FRONT; z <= 15; z++) {
			s.land(x, z, f + (z <= 13 ? ROOMS : ROOMS + 1), 1);
			s.soil(x, z, Blocks.SMOOTH_STONE, Blocks.STONE);
			if (z == 13 || z == 15) s.put(x, f + (z == 13 ? ROOMS : ROOMS + 1), z, Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.LIGHT_GRAY), Direction.SOUTH));
		}
		for (int way = -1; way <= 1; way += 2) for (int z = FRONT + 1; z <= 15; z++) for (int y = ROOMS - 2; y <= 0; y++) s.put(way * 4, f + y, z, y == 0 ? capped(way * 4, z) : GREY.defaultBlockState());
	}

	private BlockState capped(int x, int z) {
		return Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK).defaultBlockState();
	}

	/** What it is built of, seen from outside: as the years or the painters left it. */
	private Block skin(int x, int y, int z) {
		double patch = grain.patch(x + y * 0.7, z + y * 1.1, 4), at = grain.at(x, y, z);
		return switch (kind) {
			case GARRISON -> y % 4 == 0 ? PALE : GREY;
			case DEPOT -> patch < 0.4 ? GREEN : patch > 0.66 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN) : GREY;
			case FORGOTTEN -> at < 0.1 ? Blocks.CRACKED_STONE_BRICKS : patch > 0.62 && at < 0.7 ? Blocks.MOSSY_COBBLESTONE : at > 0.93 ? Blocks.TUFF : GREY;
		};
	}

	// ------------------------------------------------------------------------------------------------ the shell

	/** From the inside: these blocks are air, those around them walls unless they are the air of the next room. */
	private void room(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int y = y0 - 1; y <= y1 + 1; y++) for (int z = z0 - 1; z <= z1 + 1; z++) {
			boolean floor = y < y0, wall = x < x0 || x > x1 || z < z0 || z > z1;
			if (!floor && !wall && y <= y1) {
				s.put(x, f + y, z, Blocks.AIR);
				continue;
			}
			if (s.get(x, f + y, z) != null && s.get(x, f + y, z).isAir()) continue;
			s.put(x, f + y, z, floor ? (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES : wall && y == y0 + 2 && y0 == CELLARS ? RED
					// Pale above a dark foot: what little light there is would be lost otherwise.
					: y >= y0 + 2 ? PALE : GREY);
		}
	}

	private void open(int x0, int y0, int z0, int x1, int y1, int z1) {
		s.air(x0, f + y0, z0, x1, f + y1, z1);
	}

	private void rooms() {
		int up = ROOMS, low = CELLARS;
		room(-2, up, 3, 2, up + 3, 8);
		room(-10, up, 3, -4, up + 3, 8);
		room(4, up, 3, 10, up + 3, 8);
		room(-2, low, -5, 2, up + 3, 1);
		room(-3, low, 3, 5, low + 4, 5);
		room(4, low, -7, 5, low + 3, 2);
		room(-8, low, -14, 8, low + 6, -8);
		room(-11, low, -4, -5, low + 3, 6);
		room(8, low, -4, 12, low + 3, 4);
		for (int way = -1; way <= 1; way += 2) open(way * 3, up, 5, way * 3, up + 2, 6);
		open(-2, up, 2, -1, up + 2, 2);
		open(1, low, 2, 2, low + 2, 2);
		open(-4, low, 3, -4, low + 2, 4);
		open(6, low, -1, 7, low + 2, 0);
		// Two flights, and a landing between them.
		BlockState down = Scenery.steps(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.SOUTH), back = Scenery.steps(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.NORTH);
		for (int z = 1; z >= -2; z--) {
			for (int x = -2; x <= -1; x++) {
				s.put(x, f + up - 2 + z, z, down);
				s.fill(x, f + low - 1, z, x, f + up - 3 + z, z, GREY);
			}
			for (int x = 1; x <= 2; x++) {
				s.put(x, f + low - z + 1, z, back);
				if (z < 1) s.fill(x, f + low - 1, z, x, f + low - z, z, GREY);
			}
			s.fill(0, f + low - 1, z, 0, f + up + 3, z, GREY);
		}
		s.fill(-2, f + low, -5, 2, f + low + 3, -3, GREY);
		for (int x = -2; x <= 2; x++) for (int z = -5; z <= -3; z++) s.put(x, f + low + 3, z, (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
	}

	private void front() {
		for (int x = -11; x <= 11; x++) {
			int top = Math.abs(x) <= 4 ? 8 : 4;
			for (int y = ROOMS - 1; y <= top; y++) for (int z = 9; z <= FRONT; z++) {
				boolean pylon = Math.abs(x) <= 4 && y > 1;
				if (y == top) s.put(x, f + y, z, Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK));
				else s.put(x, f + y, z, pylon && Math.abs(x) < 4 ? BLACK : skin(x, y, z));
			}
		}
		for (int row = 0; row < EMBLEM.length; row++) for (int i = 0; i < 7; i++) s.put(i - 3, f + 7 - row, FRONT, EMBLEM[row].charAt(i) == '#' ? RED : BLACK);
		// Two ribs hold what is above the door.
		for (int way = -1; way <= 1; way += 2) {
			for (int y = 1; y <= 7; y++) s.put(way * 4, f + y, FRONT + 1, y == 7 ? Scenery.steps(Blocks.CONCRETE_STAIRS.pick(DyeColor.GRAY), Direction.NORTH) : GREY.defaultBlockState());
			s.put(way * 4, f, FRONT + 1, GREY);
			// Where one looks out, and shoots.
			for (int x = 6; x <= 8; x++) {
				s.put(way * x, f, 9, Blocks.AIR);
				s.put(way * x, f, FRONT, Blocks.IRON_BARS);
				s.put(way * x, f + 1, FRONT + 1, Scenery.stepsUpsideDown(Blocks.CONCRETE_STAIRS.pick(DyeColor.BLACK), Direction.NORTH));
			}
			s.put(way * 4, f + 1, FRONT + 2, Blocks.LANTERN.defaultBlockState());
			s.put(way * 4, f, FRONT + 2, GREY);
			for (int x : kind == Kind.GARRISON ? new int[] {6, 9} : new int[] {9}) banner(way * x, f + 3);
			wing(way);
		}
		s.air(-1, f + ROOMS, 9, 1, f, FRONT);
		s.fill(-1, f + 1, FRONT, 1, f + 1, FRONT, Blocks.CHISELED_DEEPSLATE);
		// As thick as it has to be, and left open: too heavy to be moved each time.
		for (int z = FRONT + 1; z <= FRONT + 3; z++) for (int y = ROOMS; y <= 0; y++) s.put(2, f + y, z, z == FRONT + 2 && y == -1 ? PALE : Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY));
		s.put(1, f - 1, FRONT + 2, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST).setValue(TrapDoorBlock.OPEN, true));
	}

	/** On both sides of the front, for as long as the mound is higher than the yard. */
	private void wing(int way) {
		for (int x = 12; x <= Math.min(26, s.s.within()); x++) {
			int behind = s.feet(way * x, 9), yard = s.feet(way * x, FRONT);
			if (behind - yard < 1) return;
			for (int y = yard - 2; y < behind; y++) s.put(way * x, y, FRONT, skin(way * x, y - f, FRONT));
			s.put(way * x, behind, FRONT, Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK));
		}
	}

	private void banner(int x, int y) {
		s.put(x, y, FRONT + 1, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
		s.then(x, y, FRONT + 1, HydraBasePlan::embroidered);
	}

	private static void embroidered(WorldGenLevel level, BlockPos pos, net.minecraft.world.level.block.Rotation turn) {
		if (!(level.getBlockEntity(pos) instanceof BannerBlockEntity banner)) return;
		var pattern = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, McuMod.id("hydra")));
		if (pattern.isEmpty()) return;
		CompoundTag tag = new CompoundTag();
		tag.store("patterns", BannerPatternLayers.CODEC, level.registryAccess().createSerializationContext(NbtOps.INSTANCE), new BannerPatternLayers.Builder().add(pattern.get(), DyeColor.BLACK).build());
		banner.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
	}

	// ------------------------------------------------------------------------------------------------ the other way in

	private static final int SHAFT_X = 11, SHAFT_Z = -4;

	/** Air for the engines. The grating of its cowl was never put back. */
	private void shaft() {
		shaft = s.feet(SHAFT_X, SHAFT_Z);
		for (int x = SHAFT_X - 5; x <= SHAFT_X + 6; x++) for (int z = SHAFT_Z - 5; z <= SHAFT_Z + 5; z++) {
			double away = Math.max(out(x, SHAFT_X - 1, SHAFT_X + 2), out(z, SHAFT_Z - 1, SHAFT_Z + 1));
			if (away < 4) s.land(x, z, shaft, 1 - away / 4);
		}
		for (int y = f + CELLARS + 4; y <= shaft + 3; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			if (x == 0 && z == 0 && y < shaft + 3) continue;
			// One has to stand up on the ladder to step out.
			if (y == shaft + 3) s.put(SHAFT_X + x, y, SHAFT_Z + z, Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY));
			else if (x == 1 && z == 0 && y >= shaft && y < shaft + 2) s.put(SHAFT_X + x, y, SHAFT_Z + z, Blocks.AIR);
			else s.put(SHAFT_X + x, y, SHAFT_Z + z, y > shaft && x != 1 && (x == 0 || z == 0) && z != -1 ? Blocks.IRON_BARS : GREY);
		}
		for (int y = f + CELLARS; y <= shaft; y++) s.put(SHAFT_X, y, SHAFT_Z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		// Nobody sees it from the yard.
		int[][] bushes = {{-2, 1}, {-2, 0}, {-2, 2}, {-1, 2}, {0, 2}, {0, 3}, {1, 2}, {-1, -2}, {1, -2}};
		for (int[] at : bushes) bush(SHAFT_X + at[0], SHAFT_Z + at[1], grain.at(at[0], 5, at[1]) < 0.4 ? 2 : 1);
	}

	private void bush(int x, int z, int high) {
		for (int y = 0; y < high; y++) s.rest(x, y, z, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
	}

	// ------------------------------------------------------------------------------------------------ inside

	private static BlockState shut(Direction towards) {
		return Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, towards).setValue(TrapDoorBlock.OPEN, true);
	}

	private static BlockState screen(Direction towards) {
		return Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, towards);
	}

	private void guardRoom() {
		int y = f + ROOMS;
		// Bunks, one over the other.
		for (int z = 3; z <= 4; z++) for (int up = 0; up <= 2; up += 2) s.put(-10, y + up, z, z == 3 ? Scenery.steps(Blocks.WOOL_STAIRS.pick(DyeColor.GRAY), Direction.NORTH) : up == 0 ? Blocks.WOOL_SLAB.pick(DyeColor.RED).defaultBlockState() : Scenery.upper(Blocks.WOOL_SLAB.pick(DyeColor.RED)));
		s.put(-10, y + 1, 3, Blocks.IRON_BARS);
		s.put(-10, y + 2, 5, Blocks.IRON_BARS);
		s.put(-10, y + 1, 5, Blocks.IRON_BARS);
		s.put(-10, y, 5, Blocks.IRON_BARS);
		// Where they eat and play cards.
		s.put(-7, y, 6, Scenery.upper(Blocks.SMOOTH_STONE_SLAB));
		s.put(-6, y, 6, Scenery.upper(Blocks.SMOOTH_STONE_SLAB));
		s.put(-8, y, 6, Scenery.steps(Blocks.DARK_OAK_STAIRS, Direction.WEST));
		s.put(-6, y + 1, 6, Blocks.LANTERN);
		s.put(-4, y, 3, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.SOUTH));
		s.put(-5, y, 3, Blocks.BARREL);
		s.put(-6, y, 3, Blocks.CAULDRON);
		s.put(-4, y, 8, Blocks.CARTOGRAPHY_TABLE);
		s.put(-9, y, 8, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH).setValue(LecternBlock.HAS_BOOK, true));
		s.then(-9, y, 8, Touches.book("hydra_orders", "Kdt. Rauch", 4));
		handle(-10, y + 1, 7, Direction.EAST);
	}

	/** The box that ends the alarm. */
	private void handle(int x, int y, int z, Direction out) {
		s.put(x, y, z, parts.handle.apply(out));
		BlockPos here = s.turned(x, y, z), radio = s.turned(transmitter);
		s.then(x, y, z, (level, pos, turn) -> {
			if (level.getBlockEntity(pos) instanceof AlarmBlockEntity box) box.belongs(radio.subtract(here));
		});
		lamps.add(new BlockPos(x, y, z));
	}

	private void armoury() {
		int y = f + ROOMS;
		// Racks behind bars, crates, and something to try them on.
		for (int x = 5; x <= 9; x++) {
			s.put(x, y, 3, x % 2 == 0 ? Blocks.SMITHING_TABLE : Blocks.POLISHED_DEEPSLATE);
			s.put(x, y + 1, 3, x % 2 == 0 ? Blocks.LIGHTNING_ROD.waxed().unaffected() : Blocks.IRON_BARS);
			s.put(x, y + 2, 3, Scenery.stepsUpsideDown(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.NORTH));
		}
		s.put(10, y, 8, Blocks.TARGET);
		s.put(10, y + 1, 8, Blocks.TARGET);
		s.put(10, y, 3, Blocks.ANVIL);
		s.put(10, y, 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.then(10, y, 5, Touches.loot("hydra_bunker"));
		s.put(10, y, 6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
		s.put(10, y + 1, 6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
		s.put(4, y, 8, Blocks.GRINDSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.GrindstoneBlock.FACE, AttachFace.FLOOR));
		for (int x = 6; x <= 7; x++) s.put(x, y, 6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.put(6, y + 1, 6, Blocks.CARPET.pick(DyeColor.GREEN));
	}

	private void cells() {
		int y = f + CELLARS;
		for (int z = -4; z <= 6; z++) {
			boolean wall = z == -1 || z == 3;
			if (wall) s.fill(-11, y, z, -7, y + 3, z, GREY);
			else for (int up = 0; up <= 3; up++) s.put(-7, y + up, z, up == 3 ? GREY : Blocks.IRON_BARS);
		}
		for (int door : DOORS) {
			for (int up = 0; up <= 1; up++) s.put(-7, y + up, door, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, up == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
			s.put(-7, y + 2, door, GREY);
			s.fill(-7, y, door + 1, -7, y + 2, door + 1, GREY);
			s.put(-6, y + 1, door + 1, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.EAST));
			// A plank to sleep on, a bucket.
			s.put(-11, y, door - 1, Scenery.steps(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
			s.put(-11, y, door, Blocks.DARK_OAK_SLAB);
			s.put(-11, y, door + 1, Blocks.CAULDRON);
		}
		s.put(-8, y + 3, 5, Blocks.COBWEB);
		s.put(-5, y, 6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.put(-5, y + 1, 6, Blocks.LANTERN);
	}

	/** Which of the three is not empty. */
	private int held() {
		return DOORS[kind.ordinal()];
	}

	/** What makes the light, and gives its name to the smell. */
	private void engines() {
		int y = f + CELLARS;
		for (int z = 1; z <= 4; z++) for (int x = 9; x <= 11; x++) {
			boolean end = z == 1 || z == 4;
			s.put(x, y, z, end ? Blocks.POLISHED_DEEPSLATE : Blocks.BLAST_FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.BlastFurnaceBlock.LIT, x == 9 && z == 2).setValue(net.minecraft.world.level.block.BlastFurnaceBlock.FACING, x == 11 ? Direction.EAST : Direction.WEST).getBlock());
			if (x == 10) s.put(x, y + 1, z, end ? Scenery.steps(Blocks.POLISHED_DEEPSLATE_STAIRS, z == 1 ? Direction.SOUTH : Direction.NORTH) : Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.UP));
			else if (!end) s.put(x, y + 1, z, Blocks.IRON_BARS);
		}
		s.fill(10, y + 2, 3, 10, y + 3, 3, Blocks.IRON_BARS);
		s.put(12, y, -1, screen(Direction.WEST));
		s.put(12, y + 1, -1, Blocks.COPPER_BARS.waxed().unaffected());
		s.put(12, y, 0, Blocks.REDSTONE_LAMP);
		s.put(8, y, 4, Blocks.BARREL);
	}

	private void laboratory() {
		int y = f + CELLARS;
		// The scepter under the many heads, and the radio beside it.
		for (int row = 0; row < EMBLEM.length; row++) for (int i = 0; i < 7; i++) s.put(i - 3, y + 6 - row, -15, EMBLEM[row].charAt(i) == '#' ? RED : BLACK);
		for (int x = -1; x <= 1; x++) s.put(x, y, -14, Blocks.IRON_BLOCK);
		s.put(chest.getX(), chest.getY(), chest.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		s.then(chest.getX(), chest.getY(), chest.getZ(), Touches.loot("hydra_base"));
		// What they take from the Tesseract, in a jar.
		boolean broken = kind == Kind.FORGOTTEN;
		for (int x = -6; x <= -4; x++) for (int z = -12; z <= -10; z++) {
			boolean middle = x == -5 && z == -11, corner = x != -5 && z != -11;
			s.put(x, y, z, middle ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
			for (int up = 1; up <= 4; up++) {
				if (middle) s.put(x, y + up, z, parts.charge);
				else if (!(broken && x == -4 && up > 1 && up < 4 && z != -12)) s.put(x, y + up, z, corner ? Blocks.IRON_BARS : GLASS);
			}
			s.put(x, y + 5, z, middle ? Blocks.CHISELED_DEEPSLATE : corner ? Blocks.POLISHED_DEEPSLATE_SLAB : Blocks.POLISHED_DEEPSLATE);
		}
		s.put(-5, y + 6, -11, Blocks.COPPER_BARS.waxed().unaffected());
		for (int way = -1; way <= 1; way += 2) for (int up = 0; up <= 3; up++) s.put(-8, y + up, -11 + way * 2, up == 0 ? Blocks.POLISHED_DEEPSLATE : up == 3 ? Blocks.LIGHTNING_ROD.waxed().unaffected() : Blocks.COPPER_BARS.waxed().unaffected());
		if (broken) {
			// It got out, and grew.
			s.put(-8, y, -8, parts.charge);
			s.put(-7, y, -8, GLASS);
			s.put(-8, y, -9, Blocks.PACKED_ICE);
			s.put(-8, y + 1, -8, Blocks.PACKED_ICE);
		}
		// Benches, and what they read the results on.
		for (int z = -13; z <= -9; z++) s.put(8, y, z, z == -12 ? Blocks.SMITHING_TABLE.defaultBlockState() : z == -11 || z == -10 ? screen(Direction.WEST) : Scenery.upper(Blocks.SMOOTH_STONE_SLAB));
		s.put(8, y + 1, -13, Blocks.BREWING_STAND);
		s.put(8, y + 1, -9, Blocks.BREWING_STAND);
		s.put(7, y, -14, Blocks.CARTOGRAPHY_TABLE);
		s.put(8, y, -14, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		// The table one would not like to lie on.
		for (int x = 0; x <= 2; x++) s.put(x, y, -9, x == 0 ? Scenery.steps(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.WEST) : Scenery.upper(Blocks.POLISHED_DEEPSLATE_SLAB));
		s.put(1, y + 6, -9, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		handle(8, y + 1, -11, Direction.WEST);
	}

	/** Cold lamps in the ceilings, and the red ones that only turn when they have to. */
	private void lights() {
		int up = f + ROOMS + 4, low = f + CELLARS;
		int[][] cold = {{0, up, 6}, {-5, up, 4}, {-9, up, 6}, {5, up, 6}, {9, up, 4}, {-1, up, -4}, {1, low + 5, 4}, {4, low + 5, 4}, {4, low + 4, 1}, {4, low + 4, -2}, {5, low + 4, -6}, {-6, low + 4, 5}, {-6, low + 4, 3}, {-6, low + 4, 0},
				{-6, low + 4, -3}, {10, low + 4, -1}, {9, low + 4, 3}, {3, low + 7, -12}, {3, low + 7, -9}, {-2, low + 7, -11}, {7, low + 7, -11}, {-6, low + 7, -9}, {-6, low + 7, -13}};
		for (int[] at : cold) if (kind != Kind.FORGOTTEN || grain.at(at[0], 8, at[2]) < 0.8) s.put(at[0], at[1], at[2], Blocks.SEA_LANTERN);
		int[][] red = {{0, up - 1, 4}, {-7, up - 1, 6}, {7, up - 1, 4}, {-2, low + 4, 4}, {4, low + 3, -4}, {-5, low + 3, 1}, {9, low + 3, -2}, {5, low + 6, -11}};
		for (int[] at : red) lamp(at[0], at[1], at[2], Direction.DOWN);
		lamp(0, f + 2, FRONT + 1, Direction.SOUTH);
		siren(3, low + 3, 5, Direction.NORTH);
	}

	private void lamp(int x, int y, int z, Direction out) {
		s.put(x, y, z, parts.lamp.apply(out));
		lamps.add(new BlockPos(x, y, z));
	}

	private void siren(int x, int y, int z, Direction out) {
		s.put(x, y, z, parts.siren.apply(out));
		sirens.add(new BlockPos(x, y, z));
	}

	// ------------------------------------------------------------------------------------------------ outside

	private static final int TOWER_Z = 13, DECK = 10;

	private void tower() {
		int tx = side * 13;
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
			s.put(tx + x, f - 1, TOWER_Z + z, GREY);
			if (x != 0 && z != 0) for (int y = 0; y < DECK - 1; y++) s.put(tx + x, f + y, TOWER_Z + z, y == 0 ? BLACK : Blocks.POLISHED_DEEPSLATE_WALL);
			else if (x != 0) for (int y = 3; y < DECK; y += 3) s.put(tx + x, f + y, TOWER_Z + z, Blocks.IRON_BARS);
		}
		s.fill(tx, f, TOWER_Z, tx, f + DECK - 2, TOWER_Z, GREY);
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
			boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2, edge = Math.abs(x) == 2 || Math.abs(z) == 2;
			s.put(tx + x, f + DECK - 1, TOWER_Z + z, edge ? BLACK : Blocks.DARK_OAK_PLANKS);
			if (corner) s.fill(tx + x, f + DECK, TOWER_Z + z, tx + x, f + DECK + 2, TOWER_Z + z, GREY);
			else if (edge) s.put(tx + x, f + DECK, TOWER_Z + z, x == 0 || z == 0 ? Blocks.IRON_BARS : GREY);
			// Part of the roof went with the wind, in the oldest.
			boolean gone = kind == Kind.FORGOTTEN && grain.at(x, 14, z) < 0.45 && !(x == -side * 2) && z != 2;
			if (!gone) s.put(tx + x, f + DECK + 3, TOWER_Z + z, corner ? BLACK.defaultBlockState() : edge ? Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK).defaultBlockState() : Scenery.upper(Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK)));
		}
		for (int y = 0; y < DECK; y++) s.put(tx, f + y, TOWER_Z + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
		s.put(tx, f + DECK + 2, TOWER_Z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		siren(tx - side, f + DECK - 3, TOWER_Z, side > 0 ? Direction.WEST : Direction.EAST);
		s.put(tx, f + DECK - 3, TOWER_Z, GREY);
		// Its lamp, on the corner that looks at the yard.
		s.put(light.getX(), light.getY(), light.getZ(), parts.light);
		BlockPos here = s.turned(light), radio = s.turned(transmitter).subtract(here), middle = s.turned(-side * 5, f, 20).subtract(here);
		BlockPos across = s.turned(1, 0, 0), out = s.turned(0, 0, 1);
		s.then(light.getX(), light.getY(), light.getZ(), (level, pos, turn) -> {
			if (level.getBlockEntity(pos) instanceof SearchlightBlockEntity lamp) lamp.sweeps(radio, middle, across, out);
		});
	}

	/** What gives them away from far. */
	private void mast() {
		int x = -7, z = -2, y = s.feet(x, z), high = kind == Kind.FORGOTTEN ? 5 : 13;
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			s.land(x + i, z + j, y, 1);
			s.rest(x + i, 0, z + j, i == 0 && j == 0 ? GREY : Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY));
		}
		for (int up = 1; up <= high; up++) s.put(x, y + up, z, up < 4 ? Blocks.POLISHED_DEEPSLATE_WALL : Blocks.IRON_BARS);
		for (int up = 6; up < high; up += 3) for (int way = -1; way <= 1; way += 2) for (int far = 1; far <= (up == 9 ? 1 : 2); far++) {
			s.put(x + way * far, y + up, z, Blocks.IRON_BARS);
			if (up == 9) s.put(x, y + up, z + way * far, Blocks.IRON_BARS);
		}
		if (high > 6) s.put(x, y + high + 1, z, Blocks.REDSTONE_BLOCK);
		else for (int i = 1; i <= 7; i++) s.rest(x + 1 + i, 0, z - i / 3, i == 7 ? Blocks.LIGHTNING_ROD.waxed().unaffected() : Blocks.IRON_BARS);
	}

	private void yard() {
		int far = whole ? 21 : 16;
		for (int x = -far + 1; x < far; x++) for (int z = FRONT + 1; z < far; z++) {
			if (Math.abs(x) <= 3 && z <= 15) continue;
			double worn = grain.patch(x, z, 5) + (grain.at(x, z) - 0.5) * 0.3;
			boolean road = Math.abs(x) <= 3;
			if (road || worn > (kind == Kind.FORGOTTEN ? 0.68 : 0.42)) s.soil(x, z, road && Math.abs(x) == 2 ? Blocks.PACKED_MUD : worn > 0.6 ? Blocks.COARSE_DIRT : Blocks.GRAVEL, Blocks.DIRT);
			s.clear(x, z);
		}
		// Bags of sand to lie behind, on both sides of the way in.
		for (int way = -1; way <= 1; way += 2) for (int x = 5; x <= 7; x++) for (int up = 0; up <= (x == 6 ? 1 : 0); up++) s.put(way * x, f + up, 16, up == 0 ? BAGS.defaultBlockState() : Blocks.MUD_BRICK_SLAB.defaultBlockState());
		crates(side * 7, 12);
		if (kind == Kind.DEPOT) net(-side * 7, 13);
	}

	private void crates(int x, int z) {
		s.put(x, f, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		s.put(x + 1, f, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.SOUTH));
		s.put(x, f + 1, z, Blocks.CARPET.pick(DyeColor.GREEN));
		s.put(x, f, z + 1, Blocks.SMOOTH_STONE_SLAB);
	}

	/** Leaves of cloth over what must not be seen from the sky. */
	private void net(int x, int z) {
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			boolean corner = i != 0 && j != 0;
			if (corner) s.fill(x + i, f, z + j, x + i, f + 2, z + j, Blocks.DARK_OAK_FENCE);
			s.put(x + i, f + 3, z + j, Blocks.WOOL_SLAB.pick(grain.at(i, 21, j) < 0.5 ? DyeColor.GREEN : DyeColor.BROWN));
		}
		s.put(x, f, z, Blocks.BARREL);
		s.put(x, f, z - 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
	}

	private void fence() {
		for (int way = 0; way < 4; way++) for (int i = -FENCE; i < FENCE; i++) {
			int x = way == 0 ? i : way == 1 ? FENCE : way == 2 ? -i : -FENCE, z = way == 0 ? -FENCE : way == 1 ? i : way == 2 ? FENCE : -i;
			if (z == FENCE && Math.abs(x) <= 3) continue;
			boolean post = Math.floorMod(i, 4) == 2 || z == FENCE && Math.abs(x) == 4;
			if (!post && kind == Kind.FORGOTTEN && grain.patch(x, z, 4) > 0.6) continue;
			for (int up = 0; up <= (post ? 2 : 1); up++) s.rest(x, up, z, post ? Blocks.COBBLED_DEEPSLATE_WALL : Blocks.IRON_BARS);
			// Barbs, as much as blocks can have some.
			if (!post) s.rest(x, 2, z, Scenery.along(Blocks.IRON_CHAIN, way % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
		}
	}

	private void gate() {
		int post = s.feet(-side * 4, FENCE);
		for (int way = -1; way <= 1; way += 2) s.rest(way * 4, 3, FENCE, Blocks.LANTERN);
		// The bar is up: nobody bothers any more.
		for (int up = 0; up <= 5; up++) s.rest(-side * 5, up, FENCE - 1, up == 0 ? GREY : Blocks.CONCRETE.pick((up & 1) == 0 ? DyeColor.WHITE : DyeColor.RED));
		// A box for whoever has the bad hours.
		int x = side * 6, z = FENCE - 3;
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			boolean open = i == -side && j == 0, inside = i == 0 && j == 0;
			for (int up = 0; up <= 3; up++) s.put(x + i, f + up, z + j, up == 3 ? Blocks.CONCRETE_SLAB.pick(DyeColor.BLACK) : inside || open && up < 2 ? Blocks.AIR : up == 1 && i == 0 ? Blocks.STAINED_GLASS.pick(DyeColor.GRAY) : GREY);
		}
		// To the road, wherever it is.
		for (int far = FENCE; far <= 32; far++) for (int i = -3; i <= 3; i++) if (grain.at(i, 31, far) < 1.15 - (far - FENCE) * 0.08) {
			s.soil(i, far, Math.abs(i) == 2 ? Blocks.PACKED_MUD : Blocks.GRAVEL, Blocks.DIRT);
			s.clear(i, far);
		}
	}

	/** Its nose to the gate. */
	private void truck(int mid, int z) {
		Block paint = kind == Kind.DEPOT ? GREEN : Blocks.DYED_TERRACOTTA.pick(DyeColor.GRAY), canvas = Blocks.WOOL.pick(kind == Kind.DEPOT ? DyeColor.BROWN : DyeColor.GREEN);
		for (int x = -1; x <= 1; x++) for (int i = 0; i <= 7; i++) {
			boolean wheel = x != 0 && (i == 1 || i == 2 || i == 6), cab = i == 5 || i == 6;
			s.put(mid + x, f, z + i, wheel ? Blocks.COAL_BLOCK : i == 7 && x != 0 ? Blocks.PEARLESCENT_FROGLIGHT : i < 5 ? BLACK : paint);
			if (i == 7) s.put(mid + x, f + 1, z + i, Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY));
			else if (cab) {
				s.put(mid + x, f + 1, z + i, i == 6 || x != 0 ? Blocks.STAINED_GLASS.pick(DyeColor.GRAY) : paint);
				s.put(mid + x, f + 2, z + i, i == 6 ? Blocks.CONCRETE_SLAB.pick(DyeColor.GRAY) : paint);
			} else {
				s.put(mid + x, f + 1, z + i, x == 0 ? i == 4 ? canvas : i == 1 ? Blocks.BARREL : Blocks.AIR : canvas);
				s.put(mid + x, f + 2, z + i, x == 0 ? canvas.defaultBlockState() : Scenery.steps(Blocks.WOOL_STAIRS.pick(kind == Kind.DEPOT ? DyeColor.BROWN : DyeColor.GREEN), x < 0 ? Direction.EAST : Direction.WEST));
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ those who live there

	private BlockPos to(int x, int y, int z) {
		return new BlockPos(x, f + y, z);
	}

	private BlockPos from(BlockPos origin, BlockPos at) {
		return s.turned(at).subtract(s.turned(origin));
	}

	private List<BlockPos> from(BlockPos origin, List<BlockPos> all) {
		return all.stream().map(at -> from(origin, at)).toList();
	}

	private Drawn people() {
		int low = CELLARS, a = side, b = -side;
		List<BlockPos> yard = List.of(to(a * 9, 0, 13), to(a * 9, 0, 18), to(0, 0, 18), to(b * 7, 0, 19), to(b * 16, 0, 19), to(b * 16, 0, 12), to(b * 16, 0, 19), to(b * 7, 0, 19), to(0, 0, 18), to(a * 9, 0, 18));
		List<BlockPos> under = List.of(to(4, low, 4), to(4, low, -6), to(5, low, -9), to(4, low, -6), to(4, low, 4), to(-2, low, 4), to(-5, low, 4), to(-5, low, -3), to(-5, low, 4), to(-2, low, 4));
		List<Layout.Stand> stands = List.of(new Layout.Stand(Post.Guard.RIFLEMAN, yard.getFirst(), 4, yard), new Layout.Stand(Post.Guard.RIFLEMAN, under.getFirst(), 4, under),
				new Layout.Stand(Post.Guard.RIFLEMAN, to(a * 13 - a, DECK, TOWER_Z), 1, List.of()), new Layout.Stand(Post.Guard.OFFICER, to(3, low, -11), 3, List.of()),
				new Layout.Stand(Post.Guard.HEAVY, to(-7, ROOMS, 4), 3, List.of()));
		BlockPos cell = HydraBaseRooms.cell(held()).above(f);
		List<BlockPos> way = List.of(to(-6, low, held()), to(-5, low, 4), to(-2, low, 4), to(1, low, 3), to(1, low + 4, -3), to(-1, low + 4, -3), to(-1, ROOMS, 3), to(0, ROOMS, 6), to(0, ROOMS, 12), to(0, 0, 17),
				new BlockPos(0, s.feet(0, 24), 24), new BlockPos(0, s.feet(0, 30), 30));

		Layout layout = new Layout(from(transmitter, BlockPos.ZERO), stands.stream().map(one -> new Layout.Stand(one.guard(), from(transmitter, one.at()), one.radius(), from(transmitter, one.rounds()))).toList(),
				List.of(new Post.Cache(from(transmitter, chest), "hydra_base")), from(transmitter, lamps), from(transmitter, sirens), from(transmitter, light));
		s.put(transmitter.getX(), transmitter.getY(), transmitter.getZ(), parts.radio);
		s.then(transmitter.getX(), transmitter.getY(), transmitter.getZ(), (level, pos, turn) -> {
			if (level.getBlockEntity(pos) instanceof TransmitterBlockEntity radio) radio.laid(layout);
		});
		// They are there before anybody comes: nobody sees them appear.
		for (Layout.Stand one : stands) {
			BlockPos radio = from(one.at(), transmitter);
			List<BlockPos> rounds = from(one.at(), one.rounds());
			s.then(one.at().getX(), one.at().getY(), one.at().getZ(), com.mcumod.phases.story.world.Garrison.stands(one.guard(), radio, one.radius(), rounds));
		}
		List<BlockPos> out = from(cell, way);
		s.then(cell.getX(), cell.getY(), cell.getZ(), Touches.somebody(level -> new Prisoner(StoryEntities.PRISONER, level), one -> one.captive(out.stream().map(one.blockPosition()::offset).toList())));

		BlockPos door = new BlockPos(0, f + ROOMS, FRONT);
		Layout onSketch = new Layout(BlockPos.ZERO, stands, List.of(new Post.Cache(chest, "hydra_base")), lamps, sirens, light);
		return new Drawn(s, kind, f, transmitter, chest, onSketch, layout, way, cell, new BlockPos(SHAFT_X + 1, shaft, SHAFT_Z), new BlockPos(SHAFT_X, f + CELLARS, SHAFT_Z), door);
	}
}
