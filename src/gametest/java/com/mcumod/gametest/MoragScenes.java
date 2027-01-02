package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.morag.DrownedTemple;
import com.mcumod.phases.phase3.morag.Morag;
import com.mcumod.phases.phase3.morag.MoragLand;
import com.mcumod.phases.phase3.morag.OrbStandBlock;
import com.mcumod.phases.phase3.morag.OrbTaken;
import com.mcumod.phases.phase3.morag.Tide;
import com.mcumod.phases.phase3.space.Planet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;

/** Morag: the planet, its temple, its tide. {@code MCU_PART}: land, temple or tide. */
final class MoragScenes extends HeroScenes {

	/** Hears of everybody who takes the Orb. */
	private static int taken;
	private static boolean listens;

	MoragScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		if (!listens) OrbTaken.EVENT.register((level, player, stand) -> taken++);
		listens = true;
		taken = 0;
		server(this::reset);
		switch (Played.part("land")) {
			case "temple" -> temple();
			case "tide" -> tide();
			default -> land();
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private <T> T there(Function<ServerLevel, T> read) {
		return sp.getServer().computeOnServer(s -> read.apply(s.getLevel(Morag.KEY)));
	}

	/** Moves time on, never back, to so many ticks into the next tide. */
	private void clock(int into) {
		sp.getServer().runOnServer(s -> {
			long now = s.overworld().getGameTime();
			((ServerLevelData) s.overworld().getLevelData()).setGameTime(now + Math.floorMod(into - Tide.into(now), Tide.PERIOD));
		});
		ctx.waitTicks(3);
	}

	private void to(double x, double y, double z, float yaw, float pitch) {
		command("execute in mcu:morag run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
	}

	private void picture(double x, double y, double z, float yaw, float pitch, String name) {
		to(x, y, z, yaw, pitch);
		ctx.waitTicks(60);
		shot(name);
	}

	private void far(int chunks) {
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(chunks);
			mc.options.broadcastOptions();
		});
	}

	/** Key of the line over the inventory, "" if there is none. */
	private String told() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = Hud.class.getDeclaredField("overlayMessageString");
				field.setAccessible(true);
				return field.get(mc.gui.hud) instanceof Component line && line.getContents() instanceof TranslatableContents text ? text.getKey() : "";
			} catch (ReflectiveOperationException e) {
				return e.toString();
			}
		});
	}

	// ------------------------------------------------------------------------------------------------ the land

	private void land() {
		clock(2000);
		command("gamemode survival @a");
		command("weather clear");
		String wrong = new ShipScenes(ctx, sp, y).down(Planet.MORAG, MoragLand.SHORE, "l1");
		check("down in the ship, then on one's feet on dry land (" + wrong + ")", wrong == null);
		check("the advancement", until(60, () -> new ShipScenes(ctx, sp, y).advanced("morag")));
		check("on the way down one is told where the sea is (" + told() + ")", told().equals("message.mcu.morag_high"));
		ctx.waitTicks(200); // on purpose: time for one's breath to run out, if there were no air
		check("one breathes there, with nothing on", test(p -> p.getHealth() >= p.getMaxHealth() && p.getAirSupply() >= p.getMaxAirSupply() && p.getInventory().isEmpty()));
		check("it rains, for the server and for whoever is there", there(level -> level.isRaining() && level.isRainingAt(new BlockPos(8, MoragLand.SHORE + 1, MoragLand.LAND_Z))) && ctx.computeOnClient(mc -> mc.level.isRaining()));
		check("not on Earth", !sp.getServer().computeOnServer(s -> s.overworld().isRaining()));
		check("the ship rests on the island", there(level -> level.getEntities(com.mcumod.phases.phase3.entity.Phase3Entities.BENATAR, e -> e.onGround() && !e.isInWater()).size()) == 1);
		String cost = there(level -> {
			long start = System.nanoTime();
			for (int i = 0; i < 64; i++) level.getChunk(200 + i % 8, 200 + i / 8);
			return String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - start) / 64e6);
		});
		McuMod.LOGGER.info("[check] a new chunk in {} ms, all steps included", cost);
		check("a ruin of the open sea has its barrel", ruin());
		command("gamemode spectator @a");
		far(16);
		picture(24, 84, 126, 158, 14, "l2_from_the_ship");
		ctx.waitTicks(100);
		picture(24, 84, 126, 158, 14, "l2_from_the_ship");
		picture(70, 125, 110, 140, 26, "l3_from_above");
		picture(-120, 76, 120, 235, 0, "l4_from_the_sea");
		picture(-60, 95, -130, 330, 12, "l5_behind");
		picture(44, 68, 2, 165, 0, "l6_the_shore");
		picture(140, 90, -40, 250, 8, "l7_the_open_sea");
		picture(-10, 50, 130, 40, 0, "l8_under_water");
		far(8);
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		check("dry again at home", until(100, () -> ctx.computeOnClient(mc -> mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && !mc.level.isRaining())));
	}

	private boolean ruin() {
		int[] at = null;
		for (int x = -400; x <= 400 && at == null; x += 100) for (int z = -400; z <= 400 && at == null; z += 100) if (MoragLand.ruins(x, z).length > 0) at = MoragLand.ruins(x, z)[0];
		int[] pos = at;
		return pos != null && there(level -> {
			level.getChunk(pos[0] >> 4, pos[2] >> 4);
			return stacks(level, new BlockPos(pos[0], pos[1], pos[2])) >= 2;
		});
	}

	/** Stacks in the barrel there, less than 0 if there is an Infinity Stone among them or no barrel. */
	private static int stacks(ServerLevel level, BlockPos pos) {
		if (!(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity barrel)) return -1;
		barrel.unpackLootTable(null);
		int stacks = 0;
		for (int i = 0; i < barrel.getContainerSize(); i++) {
			if (!UniqueStones.in(barrel.getItem(i)).isEmpty() || barrel.getItem(i).is(Phase3Items.GROOT_BRANCH)) return -2;
			if (!barrel.getItem(i).isEmpty()) stacks++;
		}
		return stacks;
	}

	// ------------------------------------------------------------------------------------------------ the temple

	static final BlockPos ORB = new BlockPos(DrownedTemple.ORB[0], DrownedTemple.ORB[1], DrownedTemple.ORB[2]), FIELD = new BlockPos(0, 66, -60), OUT = new BlockPos(23, 66, -45);

	private boolean open(BlockPos pos) {
		return there(level -> level.getBlockState(pos).getValue(BlockStateProperties.OPEN));
	}

	private boolean holds() {
		return there(level -> level.getBlockState(ORB).getValue(OrbStandBlock.HOLDS));
	}

	private void use() {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(6);
	}

	private void temple() {
		clock(Tide.LOW_AT + 200);
		command("gamemode survival @a");
		to(0.5, 66, 80.5, 180, 0);
		check("one is told that the way is open", until(200, () -> told().equals("message.mcu.morag_low")));
		until(200, () -> there(level -> level.getEntities(Phase2Entities.ORLONI, e -> true).size()) >= 3);
		String things = there(level -> {
			StringBuilder wrong = new StringBuilder();
			for (DrownedTemple.Thing thing : DrownedTemple.things()) {
				BlockPos pos = new BlockPos(thing.x(), thing.y(), thing.z());
				level.getChunk(pos);
				boolean fine = switch (thing.kind()) {
					case CRYPT_LOOT, LOOTER_LOOT -> stacks(level, pos) >= 3;
					case LOG -> level.getBlockEntity(pos) instanceof LecternBlockEntity lectern && !lectern.getBook().isEmpty();
					case SIGN -> level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.saveWithoutMetadata(level.registryAccess()).toString().contains("sign.mcu.morag.0");
					case ORLONI -> true;
				};
				if (!fine) wrong.append(thing).append(' ');
			}
			return wrong.toString();
		});
		check("what was left there is there, and no stone in it " + things, things.isEmpty());

		check("skulls are seen by whoever is there", there(level -> level.getChunk(-1, -4).getBlockEntities().size()) >= 1);

		// On foot, from the island to the corridor.
		command("gamemode survival @a");
		to(0.5, 66, 68.5, 180, 0);
		ctx.waitTicks(10);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keySprint);
		boolean in = until(500, () -> playerZ() < -10);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keySprint);
		check("one walks down the steps and through the gate without a jump (z " + playerZ() + ")", in && test(p -> !p.isInWater() && Math.abs(p.getY() - Tide.LOW) < 0.1));
		to(0.5, 52, -27.5, 180, 0);
		ctx.waitTicks(10);
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean up = until(300, () -> playerZ() < -56);
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("then up the great stair, to the field, which stops one (z " + playerZ() + ")", up && playerZ() > -60 && test(p -> p.getY() >= 65));
		check("orlonis live there", there(level -> level.getEntities(Phase2Entities.ORLONI, e -> true).size()) >= 3);

		// The light, the stone it obeys, eight seconds.
		check("the field shuts the room of the Orb", !open(FIELD));
		to(14.5, 65, -51.5, 90, 0);
		check("a foot on the stone puts it out", until(40, () -> open(FIELD)));
		to(0.5, 65, -57.5, 180, 0);
		ctx.waitTicks(5);
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean through = until(100, () -> playerZ() < -66);
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("one runs through it", through);
		check("behind one it comes back", until(300, () -> !open(FIELD)));

		// The Orb.
		to(0.5, 65, -69.9, 180, 12);
		ctx.waitTicks(20);
		shot("t1_before_the_orb");
		check("the Orb waits on its stand", holds());
		use();
		check("one takes it with one's hand", until(40, () -> test(p -> p.getInventory().countItem(Phase2Items.POWER_ORB) == 1)) && !holds());
		check("whoever comes for it hears of it, once (" + taken + ")", taken == 1);
		check("the world knows that it was found", found());
		// What comes of it is another scene: korath.
		command("mcu korath beaten");
		shot("t2_taken");
		use();
		check("only one", test(p -> p.getInventory().countItem(Phase2Items.POWER_ORB) == 1));
		// Somebody else, in a world where it was found.
		server(this::reset);
		there(level -> level.setBlockAndUpdate(ORB, Morag.STAND.defaultBlockState()));
		ctx.waitTicks(5);
		use();
		check("whoever comes second finds what it was kept in", until(40, () -> test(p -> p.getInventory().countItem(Phase2Items.CONTAINMENT_ORB) == 1 && p.getInventory().countItem(Phase2Items.POWER_ORB) == 0)));
		check("nobody comes for that (" + taken + ")", taken == 1);
		// Lost for good.
		tick(40);
		check("the stand stays empty as long as the stone is somewhere", !holds());
		command("mcu stones release power");
		tick(40);
		check("it does not come back before somebody's eyes", !holds());

		// The way out, dry whatever the sea does.
		to(15.5, 65, -44.5, -90, 0);
		ctx.waitTicks(10);
		check("the light of the way out is shut", until(40, () -> !open(OUT)));
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean out = until(400, () -> test(p -> p.getX() > 38));
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("one walks out to the shore without a stop", out && test(p -> !p.isInWater() && p.getY() >= 65));
		to(0.5, 66, 92.5, 180, 0);
		ctx.waitTicks(20);
		tick(40);
		check("once nobody is around, it waits there again", holds() && !found());
		// The same by itself, without a tick asked for, then for whoever comes back to the planet after a while.
		// As near as one has to be for its place to be loaded, and still too far to see it.
		to(0.5, 66, ORB.getZ() + 64.5, 180, 0);
		check("its place is loaded from there", until(400, () -> there(level -> level.isLoaded(ORB))));
		there(level -> level.setBlockAndUpdate(ORB, Morag.STAND.defaultBlockState().setValue(OrbStandBlock.HOLDS, false)));
		check("it comes back by itself", until(60, this::holds));
		there(level -> {
			level.setBlockAndUpdate(ORB, Morag.STAND.defaultBlockState().setValue(OrbStandBlock.HOLDS, false));
			for (var player : List.copyOf(level.players())) player.teleportTo(level.getServer().overworld(), 60.5, y, 0.5, Set.of(), 180, 0, true);
			return true;
		});
		check("nobody is left on Morag", until(1200, () -> !there(level -> level.isLoaded(ORB))));
		to(0.5, 66, ORB.getZ() + 64.5, 180, 0);
		check("its place is loaded again", until(400, () -> there(level -> level.isLoaded(ORB))));
		check("whoever comes there later finds it on its stand", until(60, this::holds));

		command("gamemode spectator @a");
		far(12);
		picture(0.5, 72, 78, 180, 8, "t3_low_tide");
		picture(3, 53.5, 34, 172, -14, "t4_causeway");
		picture(-14, 56, 30, 205, -6, "t5_basin");
		picture(4, 54, 12, 170, -22, "t6_front");
		picture(0.5, 54, -5, 180, 0, "t7_corridor");
		picture(7.5, 53, -18, 270, 6, "t8_crypt");
		picture(-6, 53.5, -17.5, 78, -6, "t9_cistern");
		picture(0.5, 68, -43, 180, 2, "t10_hall");
		picture(13, 67, -48.8, 200, 20, "t11_stone");
		picture(-11.5, 66.6, -46, 145, 10, "t12_camp");
		picture(0.5, 68, -62, 180, 4, "t13_room_of_the_orb");
		picture(-6, 71, -68, 225, 18, "t14_room_of_the_orb");
		picture(1.6, 66.4, -71.2, 142, 6, "t15_the_orb");
		picture(14, 65, -44.5, 270, 2, "t16_way_out");
		far(8);
	}

	private boolean found() {
		return sp.getServer().computeOnServer(s -> UniqueStones.isFound(s.overworld(), InfinityStone.POWER));
	}

	/** What time does to the stand. */
	private void tick(int times) {
		there(level -> {
			for (int i = 0; i < times; i++) level.getBlockState(ORB).randomTick(level, ORB, level.getRandom());
			return null;
		});
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ the tide

	/** Places of the basin that are not as the hour says, but for what was built there. */
	private String wrong(Set<BlockPos> built) {
		return there(level -> {
			int surface = Tide.surface(level.getGameTime()), wrong = 0, all = 0, dug = 0;
			String first = "";
			for (int y = Tide.LOW; y < Tide.HIGH; y++) for (DrownedTemple.Cell cell : DrownedTemple.layer(y)) {
				BlockPos pos = new BlockPos(cell.x(), y, cell.z());
				if (built.contains(pos)) continue;
				BlockState state = level.getBlockState(pos);
				boolean wet = state.getFluidState().isSource();
				all++;
				if (cell.open() ? wet == y < surface && (wet || state.getFluidState().isEmpty()) : state.getFluidState().isEmpty()) continue;
				if (!cell.open()) dug++;
				if (wrong++ == 0) first = pos + " " + state;
			}
			return wrong + " of " + all + " (" + dug + " in the rock) " + first;
		});
	}

	private boolean right(Set<BlockPos> built) {
		return wrong(built).startsWith("0 of ");
	}

	private void tide() {
		clock(3000);
		command("gamemode creative @a");
		to(0.5, 67, 66.5, 180, 14);
		check("one is told when the sea draws back", until(200, () -> told().equals("message.mcu.morag_high")));
		check("high: all of the basin is sea (" + wrong(Set.of()) + ")", until(200, () -> right(Set.of())));
		far(10);
		ctx.waitTicks(40);
		shot("s1_high");
		int still = there(level -> level.getFluidTicks().count());

		clock(Tide.EBB_AT - 15);
		check("the ebb is told (" + told() + ")", until(60, () -> told().equals("message.mcu.morag_ebb")));
		int before = there(level -> Tide.into(level.getGameTime()));
		String slow = pace(300);
		McuMod.LOGGER.info("[check] {} ticks of the ebb: {}", there(level -> Tide.into(level.getGameTime())) - before, slow);
		shot("s2_draws_back");
		check("the first layers are gone, those below are not", there(level -> level.getBlockState(new BlockPos(20, Tide.HIGH - 1, 30)).isAir() && level.getBlockState(new BlockPos(20, Tide.LOW + 3, 30)).is(Blocks.WATER)));
		check("no water runs because of it (" + there(level -> level.getFluidTicks().count()) + ", " + still + " before)", there(level -> level.getFluidTicks().count()) <= still + 4);
		check("low at its hour", until(Tide.TURNS + 200, () -> there(level -> Tide.phase(level.getGameTime()) == Tide.Phase.LOW)));
		check("low: nothing is left of it (" + wrong(Set.of()) + ")", until(100, () -> right(Set.of())));
		shot("s3_low");
		check("the open sea has not moved", there(level -> level.getBlockState(new BlockPos(-44, Tide.HIGH - 1, 20)).is(Blocks.WATER) || level.getBlockState(new BlockPos(-60, Tide.HIGH - 1, 30)).is(Blocks.WATER)));

		// What somebody builds there while they can.
		BlockPos wall = new BlockPos(12, 56, 40), stairs = new BlockPos(12, 57, 40), torch = new BlockPos(14, 57, 40), chest = new BlockPos(16, 56, 40), glass = new BlockPos(14, 56, 40);
		Set<BlockPos> built = Set.of(wall, stairs, torch, chest, glass);
		there(level -> {
			level.setBlock(wall, Blocks.OAK_PLANKS.defaultBlockState(), 2);
			level.setBlock(stairs, Blocks.OAK_STAIRS.defaultBlockState(), 2);
			level.setBlock(glass, Blocks.GLASS.defaultBlockState(), 2);
			level.setBlock(torch, Blocks.TORCH.defaultBlockState(), 2);
			level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
			return null;
		});
		// Back, with somebody in the crypt.
		command("gamemode survival @a");
		to(9.5, 52, -17.5, 90, 0);
		clock(Tide.FLOOD_AT - Tide.WARNING - 15);
		check("a warning before it comes back (" + told() + ")", until(60, () -> told().equals("message.mcu.morag_flood_soon")));
		check("then the news of it", until(Tide.WARNING + 60, () -> told().equals("message.mcu.morag_flood")));
		ctx.waitTicks(Tide.PACE);
		shot("s4_comes_back");
		walk(90, () -> test(p -> p.getX() < 0.7));
		walk(180, () -> playerZ() < -45);
		check("whoever walks when they hear it is above it (" + there(level -> Tide.surface(level.getGameTime())) + ")", test(p -> p.getY() >= 65 && !p.isInWater() && p.getHealth() >= p.getMaxHealth()));

		check("high at its hour", until(Tide.TURNS + 200, () -> there(level -> Tide.phase(level.getGameTime()) == Tide.Phase.HIGH)));
		check("high again: all of the basin is sea (" + wrong(built) + ")", until(100, () -> right(built)));
		check("what was built there still stands, under water", stands(wall, stairs, torch, chest, true));

		// Nobody there in the middle of it, then somebody at another hour.
		clock(Tide.FLOOD_AT + 5 * Tide.PACE + 30);
		check("half way up, each place is where the hour says", until(100, () -> right(built) && there(level -> Tide.phase(level.getGameTime())) == Tide.Phase.FLOOD));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		check("nobody left: the basin is put away", until(1200, () -> !there(level -> level.isLoaded(new BlockPos(0, 60, 20)))));
		clock(Tide.LOW_AT + 500);
		to(0.5, 66, 80.5, 180, 0);
		check("found again at low tide, it is dry (" + wrong(built) + ")", until(300, () -> right(built)));
		check("what was built there still stands, dry", stands(wall, stairs, torch, chest, false));
		clock(1000);
		check("time moved by hand: it follows (" + wrong(built) + ")", until(300, () -> right(built)));
		// A hole somebody dug beside it.
		clock(Tide.LOW_AT + 500);
		until(300, () -> right(built));
		DrownedTemple.Cell cell = DrownedTemple.layer(56).stream().filter(c -> !c.open() && c.x() > 20 && c.z() > 8 && c.z() < 45).findFirst().orElseThrow();
		BlockPos dug = new BlockPos(cell.x(), 56, cell.z()), beyond = dug.east();
		there(level -> level.setBlockAndUpdate(dug, Blocks.AIR.defaultBlockState()) && level.setBlockAndUpdate(beyond, Blocks.AIR.defaultBlockState()));
		clock(Tide.FLOOD_AT + 4 * Tide.PACE - 40);
		check("the sea runs into what somebody dug beside it", until(2 * Tide.PACE + 100, () -> there(level -> !level.getFluidState(dug).isEmpty() && !level.getFluidState(beyond).isEmpty())));
		clock(Tide.LOW_AT + 500);
		check("dry when time has gone by at once", until(300, () -> right(built) && there(level -> level.getFluidState(beyond).isEmpty())));
		clock(1000);
		check("and full of sea the same way", until(300, () -> right(Set.of(wall, stairs, torch, chest, glass, dug)) && there(level -> !level.getFluidState(dug).isEmpty() && !level.getFluidState(beyond).isEmpty())));
		clock(Tide.LOW_AT + 500);
		check("and leaves it when it goes (" + wrong(built) + ")", until(300, () -> right(built) && there(level -> level.getFluidState(beyond).isEmpty())));
		command("gamemode spectator @a");
		picture(-20, 57, 52, 215, 4, "s5_low_basin");
		clock(Tide.EBB_AT + 6 * Tide.PACE);
		ctx.waitTicks(100);
		picture(-20, 66, 52, 215, 14, "s6_half");
		far(8);
	}

	private boolean stands(BlockPos wall, BlockPos stairs, BlockPos torch, BlockPos chest, boolean wet) {
		return there(level -> level.getBlockState(wall).is(Blocks.OAK_PLANKS) && level.getBlockState(torch).is(Blocks.TORCH) && level.getBlockState(chest).is(Blocks.CHEST) && level.getBlockState(stairs).is(Blocks.OAK_STAIRS)
				&& level.getFluidState(stairs).isEmpty() != wet && level.getFluidState(chest).isEmpty() != wet);
	}

	private void walk(float yaw, java.util.function.BooleanSupplier there) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(0);
		});
		ctx.getInput().holdKey(options -> options.keyUp);
		until(400, there);
		ctx.getInput().releaseKey(options -> options.keyUp);
	}

	/** So many ticks, and how long the server takes for one. */
	private String pace(int ticks) {
		ctx.waitTicks(ticks);
		return sp.getServer().computeOnServer(s -> {
			long most = 0, sum = 0;
			long[] all = s.getTickTimesNanos();
			for (long one : all) {
				most = Math.max(most, one);
				sum += one;
			}
			return String.format(java.util.Locale.ROOT, "%.1f ms a tick, %.1f at most", sum / 1e6 / all.length, most / 1e6);
		});
	}
}
