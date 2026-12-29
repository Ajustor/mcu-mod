package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mcumod.phases.stark.jarvis.Fixing.Joint;
import com.mcumod.phases.stark.jarvis.Fixing.Kind;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** A device that looks north, on the block south of it. */
class FixingTest {

	private static final BlockPos DEVICE = new BlockPos(0, 64, 0), SUPPORT = DEVICE.south();

	private final Set<BlockPos> cables = new HashSet<>(), servers = new HashSet<>(), away = new HashSet<>();
	private final Map<BlockPos, Set<Direction>> sockets = new HashMap<>();
	private final Map<BlockPos, BlockPos> feet = new HashMap<>();

	private Joint joint() {
		return Fixing.of(DEVICE, Direction.NORTH, new Fixing.Place() {

			@Override
			public boolean isThere(BlockPos pos) {
				return !away.contains(pos);
			}

			@Override
			public boolean isCable(BlockPos pos) {
				return cables.contains(pos);
			}

			@Override
			public boolean isServer(BlockPos pos) {
				return servers.contains(pos);
			}

			@Override
			public BlockPos foot(BlockPos pos) {
				return feet.getOrDefault(pos, pos);
			}

			@Override
			public boolean takes(BlockPos pos, Direction side) {
				return sockets.getOrDefault(pos, Set.of()).contains(side);
			}
		});
	}

	private void wall() {
		sockets.put(SUPPORT, EnumSet.allOf(Direction.class));
	}

	@Test
	void onACable() {
		cables.add(SUPPORT);
		assertEquals(new Joint(Kind.CABLE, SUPPORT), joint());
	}

	@Test
	void onTheServerWithoutAnyCable() {
		servers.add(SUPPORT);
		assertEquals(new Joint(Kind.SERVER, SUPPORT), joint());
	}

	@Test
	void onTheTopOfTheServer() {
		feet.put(SUPPORT, SUPPORT.below());
		servers.add(SUPPORT.below());
		assertEquals(new Joint(Kind.SERVER, SUPPORT.below()), joint());
	}

	@Test
	void throughTheWall() {
		wall();
		cables.add(SUPPORT.south());
		assertEquals(new Joint(Kind.CABLE, SUPPORT.south()), joint());
		cables.clear();
		cables.add(SUPPORT.above());
		assertEquals(new Joint(Kind.CABLE, SUPPORT.above()), joint());
	}

	@Test
	void aCableThatPassesBesideItDoesNotCount() {
		wall();
		for (Direction side : Direction.values()) if (side != Direction.SOUTH) cables.add(DEVICE.relative(side));
		assertSame(Fixing.NONE, joint());
	}

	@Test
	void onlyBySomethingThatCarriesIt() {
		cables.add(SUPPORT.south());
		assertSame(Fixing.NONE, joint());
	}

	@Test
	void aMachineOnlyByItsSockets() {
		sockets.put(SUPPORT, EnumSet.of(Direction.SOUTH, Direction.EAST));
		cables.add(SUPPORT.above());
		assertSame(Fixing.NONE, joint());
		cables.add(SUPPORT.east());
		assertEquals(new Joint(Kind.CABLE, SUPPORT.east()), joint());
	}

	@Test
	void theOneStraightBehindWins() {
		wall();
		cables.addAll(Set.of(SUPPORT.below(), SUPPORT.above(), SUPPORT.west(), SUPPORT.east(), SUPPORT.south()));
		assertEquals(SUPPORT.south(), joint().at());
	}

	@Test
	void elseTheFirstInTheOrderOfTheDirections() {
		wall();
		cables.addAll(Set.of(SUPPORT.east(), SUPPORT.west(), SUPPORT.above()));
		assertEquals(SUPPORT.above(), joint().at());
		cables.remove(SUPPORT.above());
		assertEquals(SUPPORT.west(), joint().at());
	}

	@Test
	void nothingIsMadeUpOfWhatIsNotLoaded() {
		away.add(SUPPORT);
		assertSame(Fixing.UNSURE, joint());
		away.clear();
		wall();
		cables.add(SUPPORT.east());
		away.add(SUPPORT.south()); // another cable may be there, and it would win
		assertSame(Fixing.UNSURE, joint());
		away.clear();
		away.add(SUPPORT.south().south());
		assertEquals(SUPPORT.east(), joint().at());
	}
}
