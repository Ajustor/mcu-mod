package com.mcumod.phases.phase2.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.Ground;
import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.PlacePictures;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Walks;
import com.mcumod.phases.story.world.Layout;
import com.mcumod.phases.story.world.Post;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The bunker of HYDRA, whatever its kind and its land: two ways in, one spine, its people on their feet, and as much to take as before. */
class HydraBasePlanTest {

	static HydraBasePlan.Parts parts() {
		return new HydraBasePlan.Parts(HydraBasePlan.Parts.facing(Blocks.END_ROD), HydraBasePlan.Parts.facing(Blocks.END_ROD), HydraBasePlan.Parts.facing(Blocks.END_ROD),
			Blocks.BEACON.defaultBlockState(), Blocks.BLUE_ICE.defaultBlockState(), Blocks.JUKEBOX.defaultBlockState());
	}

	/** Told all together: a drawing is mended in one go. */
	private interface Look {
		void at(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong);
	}

	private static final Map<String, Look> LOOKS = new LinkedHashMap<>();
	private static final Map<String, List<String>> WRONG = new HashMap<>();
	private static int looked;

	/** Each land is looked at once by all, and forgotten: it is a heavy thing to keep. */
	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		LOOKS.put("door", HydraBasePlanTest::byTheDoor);
		LOOKS.put("shaft", HydraBasePlanTest::byTheShaft);
		LOOKS.put("people", HydraBasePlanTest::people);
		LOOKS.put("cell", HydraBasePlanTest::cell);
		LOOKS.put("rooms", HydraBasePlanTest::rooms);
		LOOKS.put("loot", HydraBasePlanTest::loot);
		LOOKS.put("hanging", HydraBasePlanTest::hanging);
		LOOKS.put("lamp", HydraBasePlanTest::lamp);
		LOOKS.put("near", HydraBasePlanTest::near);
		LOOKS.put("walls", HydraBasePlanTest::walls);
		Map<Sketch, HydraBasePlan.Drawn> drawn = new IdentityHashMap<>();
		for (HydraBasePlan.Kind kind : HydraBasePlan.Kind.values()) {
			Consumer<Sketch> draw = s -> drawn.put(s, HydraBasePlan.draw(s, kind, parts()));
			for (double slope : new double[] {0, 0.1, -0.22, 0.3}) look(Walks.all(kind.name(), new double[] {slope}, draw), drawn);
			look(Walks.real(kind.name(), new LandSurvey.Asked("hydra_base", "hydra_base", new HydraBaseFeature()), 14, 2, draw), drawn);
		}
	}

	private static void look(List<Walks.Laid> all, Map<Sketch, HydraBasePlan.Drawn> drawn) {
		Walks.each(all, (laid, been) -> LOOKS.forEach((what, look) -> {
			List<String> wrong = new ArrayList<>();
			look.at(laid, drawn.get(laid.sketch()), been, wrong);
			for (String one : wrong) WRONG.computeIfAbsent(what, key -> new ArrayList<>()).add(laid.name() + ": " + one);
		}));
		looked += all.size();
		drawn.clear();
	}

	private static void right(String what) {
		List<String> wrong = WRONG.getOrDefault(what, List.of());
		assertTrue(LOOKS.containsKey(what) && looked >= 60, what + " " + looked);
		assertTrue(wrong.isEmpty(), wrong.size() + " wrong\n" + String.join("\n", wrong.subList(0, Math.min(40, wrong.size()))));
	}

	private static BlockPos on(HydraBasePlan.Drawn base, BlockPos at) {
		return base.faced().on(at.getX(), at.getY(), at.getZ());
	}

	@Test
	void oneGetsToTheScepterByTheDoor() {
		right("door");
	}

	private static void byTheDoor(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		if (!been.contains(on(base, base.door()))) wrong.add("the door");
		if (!Walks.near(been, on(base, base.chest()), 2)) wrong.add("the scepter");
		if (!Walks.near(been, on(base, base.transmitter()), 1)) wrong.add("the radio");
		if (!been.contains(on(base, base.shaftFoot().south()))) wrong.add("the engines");
		for (BlockPos lamp : base.layout().lamps()) if (lamp.getY() < base.yard() + 1 && !Walks.near(been, on(base, lamp), 7)) wrong.add("the lamp or box at " + lamp);
	}

	@Test
	void theShaftIsAnotherWayIn() {
		right("shaft");
	}

	private static void byTheShaft(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		if (!Walks.near(been, on(base, base.shaftTop()), 0)) wrong.add("its top, " + base.shaftTop());
		for (int y = base.shaftFoot().getY(); y <= base.shaftTop().getY(); y++) if (!been.contains(on(base, base.shaftFoot().atY(y)))) wrong.add("the ladder at " + y);
	}

	@Test
	void everybodyStandsWhereHeIsSent() {
		right("people");
	}

	private static void people(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		for (Layout.Stand one : base.layout().stands()) {
			if (!been.contains(on(base, one.at()))) wrong.add(one.guard() + " at " + one.at());
			for (BlockPos to : one.rounds()) if (!Walks.near(been, on(base, to), 1)) wrong.add("round of " + one.guard() + " at " + to);
		}
		for (BlockPos to : base.way()) if (!Walks.near(been, on(base, to), 1)) wrong.add("the way out at " + to);
		BlockPos cell = on(base, base.cell());
		if (laid.world().at(cell.getX(), cell.getY(), cell.getZ()) != null) wrong.add("in the wall of his cell");
	}

	@Test
	void aCellIsShut() {
		right("cell");
	}

	private static void cell(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		// The test walks through a door that is shut; nothing but it leads there.
		Set<BlockPos> doors = new HashSet<>();
		for (int z : HydraBasePlan.DOORS) doors.add(new BlockPos(-7, base.yard() + HydraBasePlan.CELLARS, z));
		for (int z = -4; z <= 6; z++) for (int up = 0; up < 3; up++) {
			BlockPos at = on(base, new BlockPos(-7, base.yard() + HydraBasePlan.CELLARS + up, z));
			BlockState bar = laid.world().at(at.getX(), at.getY(), at.getZ());
			if (bar == null) wrong.add("a hole at " + z + " +" + up);
		}
		if (doors.stream().noneMatch(door -> on(base, door).distManhattan(on(base, base.cell())) == 2)) wrong.add("no door to him");
	}

	/** Whoever receives there, whoever comes from another room and whoever is held for a contract: all where one gets on foot, and out again. */
	@Test
	void thereIsRoomForThoseWhoCameLater() {
		right("rooms");
	}

	private static void rooms(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		BlockPos host = HydraBaseRooms.HOST.above(base.yard());
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (!been.contains(on(base, host.offset(x, 0, z)))) wrong.add("no room around whoever receives: " + x + ", " + z);
		for (Layout.Stand one : base.layout().stands()) if (one.at().closerThan(host, 2)) wrong.add("on the feet of " + one.guard());
		if (!been.contains(on(base, HydraBaseRooms.ENTRY.above(base.yard())))) wrong.add("the way in he looks at");
		for (BlockPos room : HydraBaseRooms.INSIDE) if (!been.contains(on(base, room.above(base.yard())))) wrong.add("the room at " + room);
		int free = 0;
		for (int door : HydraBasePlan.DOORS) {
			BlockPos cell = HydraBaseRooms.cell(door).above(base.yard());
			if (!been.contains(on(base, cell))) wrong.add("the cell at " + door);
			if (!cell.closerThan(base.cell(), 3)) free++;
		}
		if (free != 2) wrong.add(free + " cells without anybody");
	}

	/** Found again from what the radio knows, in those that stand already as well. */
	@Test
	void theRoomsTurnWithThePlace() {
		for (Rotation turn : Rotation.values()) for (Mirror mirror : List.of(Mirror.NONE, Mirror.FRONT_BACK)) for (double slope : new double[] {0, 0.2, -0.2}) for (HydraBasePlan.Kind kind : HydraBasePlan.Kind.values()) {
			HydraBasePlan.Drawn base = HydraBasePlan.draw(new Sketch(Ground.measure((x, z) -> (int) Math.round((x + z) * slope), Ground.Cover.GRASS), 5, turn, mirror), kind, parts());
			Function<BlockPos, BlockPos> there = at -> base.faced().turned(at.above(base.yard()));
			HydraBaseRooms rooms = HydraBaseRooms.of(base.faced().turned(base.transmitter()), base.told());
			String name = turn + " " + mirror + " " + slope + " " + kind;
			assertEquals(there.apply(HydraBaseRooms.HOST), rooms.host(), name);
			assertEquals(java.util.Arrays.stream(HydraBaseRooms.INSIDE).map(there).toList(), rooms.inside(), name);
			assertEquals(1, rooms.cells().stream().filter(base.faced().turned(base.cell())::equals).count(), name);
			double look = Math.toRadians(rooms.facing());
			BlockPos in = there.apply(HydraBaseRooms.ENTRY).subtract(rooms.host());
			assertEquals(1, (-Math.sin(look) * in.getX() + Math.cos(look) * in.getZ()) / Math.hypot(in.getX(), in.getZ()), 1e-3, "looks at whoever comes in, " + name);
		}
		assertNull(HydraBaseRooms.of(BlockPos.ZERO, null));
	}

	@Test
	void thereIsAsMuchToTakeAsThereWas() {
		right("loot");
	}

	private static void loot(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		int chests = 0, iron = 0;
		for (int x = -34; x <= 34; x++) for (int z = -34; z <= 34; z++) for (int y = -25; y < 40; y++) {
			BlockState state = laid.world().at(x, y, z);
			if (state == null) continue;
			if (state.is(Blocks.CHEST)) chests++;
			if (state.is(Blocks.IRON_BLOCK)) iron++;
		}
		if (chests != 1) wrong.add(chests + " chests");
		if (iron > 3) wrong.add(iron + " blocks of iron");
		List<Post.Guard> guards = base.layout().stands().stream().map(Layout.Stand::guard).sorted().toList();
		if (!guards.equals(List.of(Post.Guard.RIFLEMAN, Post.Guard.RIFLEMAN, Post.Guard.RIFLEMAN, Post.Guard.HEAVY, Post.Guard.OFFICER))) wrong.add("guards " + guards);
		if (!base.layout().caches().getFirst().table().equals("hydra_base")) wrong.add("table");
	}

	@Test
	void nothingHangsInTheAir() {
		right("hanging");
	}

	private static void hanging(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		List<String> hanging = Walks.hanging(laid);
		if (!hanging.isEmpty()) wrong.add(hanging.size() + " hang: " + hanging.subList(0, Math.min(6, hanging.size())));
	}

	/** The lamp of the tower sees the ground it sweeps, not its own roof. */
	@Test
	void theLampSeesTheYard() {
		right("lamp");
	}

	private static void lamp(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		BlockPos lamp = on(base, base.layout().light());
		double[] from = {lamp.getX() + 0.5, lamp.getY() + 1.15, lamp.getZ() + 0.5};
		int seen = 0, all = 0;
		for (int x = -12; x <= 12; x += 4) for (int z = 14; z <= 26; z += 4) {
			BlockPos to = on(base, new BlockPos(x, base.yard(), z));
			all++;
			boolean open = true;
			for (double t = 0.06; t < 0.93 && open; t += 0.01) {
				BlockState there = laid.world().at((int) Math.floor(from[0] + (to.getX() + 0.5 - from[0]) * t), (int) Math.floor(from[1] + (to.getY() + 1.5 - from[1]) * t), (int) Math.floor(from[2] + (to.getZ() + 0.5 - from[2]) * t));
				open = there == null || !there.isSolidRender();
			}
			if (open) seen++;
		}
		if (seen < all * 0.7) wrong.add("sees " + seen + " of " + all);
	}

	/** What the radio and the guards are told holds however the place is turned. */
	@Test
	void whatTheyAreToldTurnsWithThePlace() {
		for (Rotation turn : Rotation.values()) for (Mirror mirror : List.of(Mirror.NONE, Mirror.FRONT_BACK)) for (double slope : new double[] {0, 0.2, -0.2}) {
			Sketch s = new Sketch(Ground.measure((x, z) -> (int) Math.round((x + z) * slope), Ground.Cover.GRASS), 5, turn, mirror);
			HydraBasePlan.Drawn base = HydraBasePlan.draw(s, HydraBasePlan.Kind.GARRISON, parts());
			BlockPos radio = base.faced().turned(base.transmitter());
			PlacePictures world = new PlacePictures(List.of());
			world.lay(s, (x, z) -> (int) Math.round((x + z) * slope));
			String name = turn + " " + mirror + " " + slope;
			BlockPos chest = base.faced().turned(base.chest());
			assertTrue(world.at(chest.getX(), chest.getY(), chest.getZ()).is(Blocks.CHEST), name);
			// The place is turned as a whole: what is far from the radio on the drawing is as far in the world.
			for (Layout.Stand one : base.layout().stands()) assertEquals(one.at().distSqr(base.transmitter()), base.faced().turned(one.at()).subtract(radio).distSqr(BlockPos.ZERO), 1e-6, name);
			BlockPos front = base.faced().turned(0, 0, 1).subtract(base.faced().turned(0, 0, 0));
			if (slope != 0) assertTrue(slope * (front.getX() + front.getZ()) < 0, "looks down the slope, " + name + " " + front);
		}
	}

	/** Where an older world left room for the old bunker only. */
	@Test
	void whatIsAlwaysDrawnIsNearTheMiddle() {
		right("near");
	}

	private static void near(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		List<BlockPos> all = new ArrayList<>(List.of(base.chest(), base.transmitter(), base.cell(), base.door(), base.shaftTop()));
		all.addAll(base.layout().lamps());
		for (BlockPos at : all) if (Math.abs(at.getX()) > 16 || Math.abs(at.getZ()) > 16) wrong.add("far: " + at);
		if (base.layout().light().getY() - base.yard() >= 20) wrong.add("a tower too high");
	}

	/** Bars and boxes hold to something. */
	@Test
	void whatHangsOnAWallHasOne() {
		right("walls");
	}

	private static void walls(Walks.Laid laid, HydraBasePlan.Drawn base, Set<BlockPos> been, List<String> wrong) {
		for (int x = -34; x <= 34; x++) for (int z = -34; z <= 34; z++) for (int y = -25; y < 40; y++) {
			BlockState state = laid.world().at(x, y, z);
			if (state == null || !state.is(Blocks.END_ROD)) continue;
			Direction out = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
			BlockState wall = laid.world().at(x - out.getStepX(), y - out.getStepY(), z - out.getStepZ());
			if (wall == null || wall.getBlock() instanceof IronBarsBlock || !wall.isSolidRender()) wrong.add("a lamp or a box on nothing at " + x + "," + y + "," + z + " " + out);
		}
	}
}
