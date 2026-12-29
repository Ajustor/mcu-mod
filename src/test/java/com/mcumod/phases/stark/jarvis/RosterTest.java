package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.jarvis.JarvisRules.Claim;
import com.mcumod.phases.stark.jarvis.Roster.Entry;
import com.mcumod.phases.stark.jarvis.Roster.Found;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RosterTest {

	private static final BlockPos A = new BlockPos(1, 0, 0), B = new BlockPos(2, 0, 0), C = new BlockPos(3, 0, 0);
	private final Roster roster = new Roster();

	private static Found relay(String name) {
		return new Found(DeviceKind.RELAY, BlockPos.ZERO, name, 0);
	}

	private Map<BlockPos, String> update(Map<BlockPos, Found> found, boolean maybe) {
		return roster.update(found, entry -> maybe);
	}

	private static Map<BlockPos, Found> of(BlockPos one, Found first, BlockPos other, Found second) {
		Map<BlockPos, Found> all = new LinkedHashMap<>();
		all.put(one, first);
		all.put(other, second);
		return all;
	}

	@Test
	void whatIsCutIsForgotten() {
		update(Map.of(A, relay("Porte")), false);
		update(Map.of(), false);
		assertNull(roster.at(A));
		assertNull(roster.named("Porte"));
	}

	@Test
	void whatIsOutOfSightIsKeptAndSaidToBe() {
		update(Map.of(A, relay("Porte")), false);
		assertTrue(roster.at(A).here());
		update(Map.of(), true);
		assertFalse(roster.at(A).here());
		assertEquals("Porte", roster.at(A).name());
		update(Map.of(A, relay("Porte")), true);
		assertTrue(roster.at(A).here());
	}

	@Test
	void anotherThingInItsPlaceIsNotTheSame() {
		update(Map.of(A, relay("Porte")), true);
		update(Map.of(A, new Found(DeviceKind.SENSOR, BlockPos.ZERO, "", 0)), true);
		assertEquals(DeviceKind.SENSOR, roster.at(A).kind());
		assertEquals("", roster.at(A).name());
	}

	@Test
	void theFirstKeepsItsName() {
		update(Map.of(B, relay("Porte")), false);
		Map<BlockPos, String> renamed = update(of(A, relay("PORTE"), B, relay("Porte")), false);
		assertEquals(Map.of(A, "PORTE 2"), renamed);
		assertEquals(B, roster.named("porte").pos());
		assertEquals(A, roster.named("porte 2").pos());
	}

	@Test
	void aNameOutOfSightIsStillTaken() {
		update(Map.of(A, relay("Porte")), false);
		assertEquals(Map.of(B, "Porte 2"), update(Map.of(B, relay("Porte")), true));
	}

	@Test
	void severalMayHaveNone() {
		assertEquals(Map.of(), update(of(A, relay(""), B, relay("")), false));
		assertEquals(2, roster.entries().size());
		assertNull(roster.named(""));
	}

	@Test
	void thereIsRoomForSixtyFourRelaysAndSensors() {
		Map<BlockPos, Found> all = new LinkedHashMap<>();
		for (int i = 0; i < 70; i++) all.put(new BlockPos(i, 0, 0), new Found(i % 2 == 0 ? DeviceKind.RELAY : DeviceKind.SENSOR, BlockPos.ZERO, "", 0));
		all.put(new BlockPos(100, 0, 0), new Found(DeviceKind.SPEAKER, BlockPos.ZERO, "", 0));
		update(all, false);
		assertEquals(65, roster.entries().size());
		assertEquals(6, roster.left());
		assertNotNull(roster.at(new BlockPos(100, 0, 0)));
		// Those that were there stay, whoever comes nearer.
		Map<BlockPos, Found> nearer = new LinkedHashMap<>(Map.of(new BlockPos(-1, 0, 0), relay("")));
		nearer.putAll(all);
		update(nearer, false);
		assertNull(roster.at(new BlockPos(-1, 0, 0)));
	}

	@Test
	void anOlderServerCountsEvenOutOfSight() {
		Claim self = new Claim(C, 500);
		assertEquals(self, roster.holder(self));
		update(Map.of(A, new Found(DeviceKind.SERVER, A, "", 100)), false);
		assertEquals(new Claim(A, 100), roster.holder(self));
		update(Map.of(), true);
		assertEquals(new Claim(A, 100), roster.holder(self));
		update(Map.of(), false);
		assertEquals(self, roster.holder(self));
	}

	@Test
	void whatWasSavedHasToBeSeenAgain() {
		update(Map.of(A, relay("Porte")), false);
		var json = Entry.CODEC.listOf().encodeStart(com.mojang.serialization.JsonOps.INSTANCE, roster.entries()).getOrThrow();
		Roster other = new Roster();
		other.load(Entry.CODEC.listOf().parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(List.of(new Entry(DeviceKind.RELAY, A, BlockPos.ZERO, "Porte", 0, false)), other.entries());
	}
}
