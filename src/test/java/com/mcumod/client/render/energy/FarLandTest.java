package com.mcumod.client.render.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.energy.DomeGround;
import com.mojang.serialization.JavaOps;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What is seen from far away over a place a dome hides, in cubes of every size. */
class FarLandTest {

	private static final int GROUND = 71;

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static Meadow meadow() {
		return new Meadow(-203.5, 1000.5, 56, GROUND);
	}

	private static Block block(FarLand land, char cube) {
		return land.states().get(FarLand.state(cube)).getBlock();
	}

	/** Whether a cube has a column of the place in it. */
	private static boolean touches(Meadow meadow, int level, int x, int z) {
		for (int i = 0; i < 1 << 2 * level; i++) if (meadow.within((x << level) + (i & (1 << level) - 1), (z << level) + (i >> level))) return true;
		return false;
	}

	@Test
	void theSavannaIsTheOneSeenFromNear() {
		Meadow meadow = meadow();
		FarLand land = FarLand.of(meadow);
		int trees = 0;
		for (int x = -265; x < -140; x++) for (int z = 940; z < 1062; z++) for (int y = GROUND - 25; y < GROUND + 60; y++) {
			char cube = land.at(0, x, y, z);
			if (!meadow.within(x, z)) {
				assertEquals(FarLand.REAL, cube, "around, nothing changes");
				continue;
			}
			if (y < GROUND - 10 - 15) assertEquals(FarLand.REAL, cube, "nor deep under it");
			if (y < GROUND - 10) continue;
			Block seen = block(land, cube);
			if (y <= meadow.top(x, z)) assertEquals(meadow.at(x, y, z).getBlock(), seen);
			else if (seen == Blocks.ACACIA_LOG || seen == Blocks.ACACIA_LEAVES) trees++;
			else assertEquals(meadow.at(x, y, z).getBlock(), seen);
			assertEquals(seen == Blocks.DIRT || seen == Blocks.GRASS_BLOCK || seen == Blocks.ACACIA_LOG ? 0 : 15, FarLand.light(cube));
		}
		assertTrue(trees > 200, "with its trees (" + trees + ")");
	}

	/** A tower that stood on the edge would be seen in a big cube that is half outside. */
	@Test
	void noCubeThatTouchesTheCityIsReal() {
		Meadow meadow = meadow();
		FarLand land = FarLand.of(meadow);
		for (int level = 0; level < FarLand.LEVELS; level++) {
			int size = 1 << level;
			for (int x = -300 >> level; x <= -100 >> level; x++) for (int z = 900 >> level; z <= 1100 >> level; z++) {
				boolean touches = touches(meadow, level, x, z);
				for (int y = GROUND - 7 >> level; y <= 319 >> level; y++) assertEquals(touches, land.at(level, x, y, z) != FarLand.REAL, level + ": " + x + " " + y + " " + z);
				if (!touches) continue;
				Block above = block(land, land.at(level, x, GROUND + 60 + size >> level, z));
				assertEquals(Blocks.AIR, above, "nothing stands above");
				assertNotEquals(Blocks.AIR, block(land, land.at(level, x, GROUND - 1 >> level, z)), "there is ground everywhere");
			}
		}
	}

	/** From above it is green: of the blocks in a cube the highest is seen, not the dirt under it. */
	@Test
	void fromFarAboveItIsGreen() {
		Meadow meadow = meadow();
		FarLand land = FarLand.of(meadow);
		for (int level = 1; level < FarLand.LEVELS; level++) for (int x = -240 >> level; x < -170 >> level; x++) for (int z = 960 >> level; z < 1040 >> level; z++) {
			int y = 319 >> level;
			while (block(land, land.at(level, x, y, z)) == Blocks.AIR) y--;
			assertTrue(Set.of(Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.ACACIA_LEAVES, Blocks.ACACIA_LOG).contains(block(land, land.at(level, x, y, z))));
		}
	}

	@Test
	void onlyThePiecesItIsIn() {
		FarLand land = FarLand.of(meadow());
		for (int level = 0; level < FarLand.LEVELS; level++) for (int x = -20; x < 20; x++) for (int z = -5; z < 60; z++) for (int y = -3; y < 6; y++) {
			boolean any = false;
			int side = 32 >> Math.min(level, 2), step = 32 / side;
			for (int i = 0; i < side * side && !any; i++) for (int j = 0; j < side && !any; j++)
				any = land.at(level, x * 32 + i % side * step, y * 32 + j * step + step - 1, z * 32 + i / side * step) != FarLand.REAL;
			if (any) assertTrue(land.reaches(level, 32, x, y, z), level + ": " + x + " " + y + " " + z);
			if (Math.abs(x * (32 << level) + 200) > 1200) assertTrue(!land.reaches(level, 32, x, y, z));
		}
	}

	/** A dome of 16 blocks around (0, 70, 0), over a plain whose highest block is at 64: under its foot the ground is not touched. */
	private static DomeGround plain() {
		int size = 37, count = size * size;
		ByteBuffer columns = ByteBuffer.allocate(count * 7);
		for (int height : new int[] {64, Short.MIN_VALUE, 200}) for (int i = 0; i < count; i++) columns.putShort((short) height);
		for (int i = 0; i < count; i++) columns.put((byte) 0);
		Map<String, Object> look = Map.of("top", Map.of("id", "minecraft:grass_block"), "under", Map.of("id", "minecraft:dirt"));
		Map<String, Object> raw = Map.of("centre", List.of(0.5, 70.5, 0.5), "radius", 16f, "stamp", 1L, "size", size, "looks", List.of(look), "columns", new ByteArrayList(columns.array()));
		return DomeGround.CODEC.parse(JavaOps.INSTANCE, raw).getOrThrow();
	}

	@Test
	void aBaseLeavesPlainGround() {
		DomeGround ground = plain();
		FarLand land = FarLand.of(ground, true);
		for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) for (int y = 40; y < 100; y++) {
			var seen = ground.seen(ground.at(x, z), y, true);
			char cube = land.at(0, x, y, z);
			if (seen == null) assertEquals(FarLand.REAL, cube);
			else assertEquals(seen.getBlock(), block(land, cube));
		}
		assertEquals(Blocks.GRASS_BLOCK, block(land, land.at(0, 0, 64, 0)));
		assertEquals(Blocks.AIR, block(land, land.at(0, 0, 65, 0)));
	}

	/** Where the dome leaves the ground there is no hole in it, though nothing of that ground is hidden. */
	@Test
	void norAnyHoleAroundIt() {
		DomeGround ground = plain();
		FarLand land = FarLand.of(ground, true);
		for (int level = 1; level < FarLand.LEVELS; level++) for (int x = -32 >> level; x <= 32 >> level; x++) for (int z = -32 >> level; z <= 32 >> level; z++) {
			char cube = land.at(level, x, 64 >> level, z);
			if (cube != FarLand.REAL && touchesGround(ground, level, x, z)) assertEquals(Blocks.GRASS_BLOCK, block(land, cube), level + ": " + x + " " + z);
			assertEquals(FarLand.REAL, land.at(level, x, 40 >> level, z), "deep under it all is as it is");
		}
	}

	private static boolean touchesGround(DomeGround ground, int level, int x, int z) {
		for (int i = 0; i < 1 << 2 * level; i++) if (ground.changes(ground.at((x << level) + (i & (1 << level) - 1), (z << level) + (i >> level)))) return true;
		return false;
	}
}
