package com.mcumod.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SketchTest {

	private static final Ground SLOPE = Ground.measure((x, z) -> x / 4 + z / 8, Ground.Cover.GRASS);

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void whateverTheWayItIsTurnedOneDrawsAsIfItWereNot() {
		for (Rotation turn : Rotation.values()) for (Mirror mirror : new Mirror[] {Mirror.NONE, Mirror.FRONT_BACK}) {
			Sketch s = new Sketch(SLOPE, 1, turn, mirror);
			BlockState east = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
			s.put(5, 1, 2, east);
			assertEquals(east, s.get(5, 1, 2), turn + " " + mirror);
			assertNull(s.get(2, 1, 5));
			BlockPos at = s.turned(5, 1, 2), ahead = s.turned(6, 1, 2);
			Direction way = s.blocks().get(at.asLong()).getValue(StairBlock.FACING);
			assertEquals(ahead, at.relative(way), "a stair still climbs the way it was drawn");
			assertEquals(SLOPE.at(at.getX(), at.getZ()), s.before(5, 2), 1e-9);
		}
	}

	@Test
	void theLandIsMovedAsMuchAsAsked() {
		Sketch s = new Sketch(SLOPE, 1, Rotation.NONE, Mirror.NONE);
		assertEquals(4, s.feet(16, 0));
		s.land(16, 0, 0, 1);
		assertEquals(0, s.feet(16, 0));
		s.land(16, 0, 10, 0.5);
		assertEquals(5, s.feet(16, 0));
		s.land(8, 0, 6, 0.5);
		assertEquals(4, s.feet(8, 0), "half way from what was there");
	}
}
