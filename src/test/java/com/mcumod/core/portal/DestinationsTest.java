package com.mcumod.core.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DestinationsTest {

	@BeforeAll
	static void startRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static PortalMark at(int x) {
		return new PortalMark(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld")), new BlockPos(x, 64, -5)), 0f);
	}

	private final Destinations three = Destinations.NONE.add("Home", at(1)).add("  ", at(2)).add("Mine", at(3));

	@Test
	void aRealmIsForTheBifrostOnly() {
		PortalMark mark = new PortalMark(net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO), 0f);
		Destinations towards = Destinations.NONE.add("Home", mark).towards(net.minecraft.resources.Identifier.fromNamespaceAndPath("mcu", "midgard"));
		assertEquals(java.util.Optional.of(mark), towards.target(), "portals still open to the chosen place");
		assertTrue(towards.realm().isPresent());
		assertTrue(towards.choose(0).realm().isEmpty());
	}

	@Test
	void aNewPlaceIsChosenAndNamed() {
		assertEquals(Optional.of(at(3)), three.target());
		assertEquals("2 -5", three.places().get(1).name());
	}

	@Test
	void removingKeepsTheSameChoice() {
		assertEquals(Optional.of(at(3)), three.remove(0).target());
		assertEquals(Optional.of(at(1)), three.choose(0).remove(2).target());
		assertEquals(Optional.empty(), three.remove(2).target());
		assertSame(three, three.remove(7));
		assertSame(three, three.choose(-3));
	}

	@Test
	void coordinatesReplaceTheChoiceUntilAnother() {
		Destinations aimed = three.aim(at(900));
		assertEquals(Optional.of(at(900)), aimed.target());
		assertEquals(Optional.of(at(1)), aimed.choose(0).target());
	}

	@Test
	void theLastPortalIsReplacedByTheNext() {
		assertSame(three, three.choose(Destinations.LAST));
		Destinations opened = three.openedFrom(at(50));
		assertEquals(Optional.of(at(3)), opened.target(), "the choice stays");
		assertEquals(3, opened.places().size());
		Destinations back = opened.choose(Destinations.LAST);
		assertEquals(Optional.of(at(50)), back.target());
		assertEquals(Optional.of(at(60)), back.openedFrom(at(60)).target());
		assertEquals(Optional.empty(), back.remove(Destinations.LAST).target());
		assertEquals(Optional.of(at(3)), opened.remove(Destinations.LAST).target());
	}

	@Test
	void theListIsBounded() {
		Destinations all = Destinations.NONE;
		for (int i = 0; i < 60; i++) all = all.add("a name that is much too long to fit in the list", at(i));
		assertEquals(Destinations.MAX_PLACES, all.places().size());
		assertEquals(Destinations.MAX_NAME, all.places().getFirst().name().length());
	}

	@Test
	void viewsDoNotListAChunkTwice() {
		var center = new net.minecraft.world.level.ChunkPos(0, 0);
		var near = net.minecraft.server.level.ChunkTrackingView.of(center, 5);
		var view = new PortalSight.View(center, near, List.of(new net.minecraft.world.level.ChunkPos(8, 0), new net.minecraft.world.level.ChunkPos(12, 3)));
		java.util.Set<net.minecraft.world.level.ChunkPos> seen = new java.util.HashSet<>();
		view.forEach(pos -> assertEquals(true, seen.add(pos) && view.contains(pos), pos::toString));
		int contained = 0;
		for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) if (view.contains(x, z)) contained++;
		assertEquals(contained, seen.size());
	}
}
