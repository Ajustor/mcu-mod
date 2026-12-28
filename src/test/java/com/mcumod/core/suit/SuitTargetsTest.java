package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitTargets.Fighter;
import com.mcumod.core.suit.SuitTargets.Foe;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitTargetsTest {

	private static final int ANY = Integer.MAX_VALUE;

	private static Fighter<String, String> suit(String name, double x, String now) {
		return new Fighter<>(name, new Vec3(x, 0, 0), now);
	}

	private static Foe<String> foe(String name, double x) {
		return new Foe<>(name, new Vec3(x, 0, 0), false, ANY);
	}

	private static Map<String, String> share(List<Fighter<String, String>> suits, List<Foe<String>> foes) {
		return SuitTargets.share(suits, foes, Vec3.ZERO);
	}

	@Test
	void oneEach() {
		List<Fighter<String, String>> suits = new ArrayList<>();
		List<Foe<String>> foes = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			suits.add(suit("s" + i, i, null));
			foes.add(foe("f" + i, 20 - i));
		}
		Map<String, String> shared = share(suits, foes);
		assertEquals(8, shared.size());
		assertEquals(8, new HashSet<>(shared.values()).size());
	}

	@Test
	void theNearestOnesWhenThereAreTooMany() {
		assertEquals(Map.of("a", "near"), share(List.of(suit("a", 0, null)), List.of(foe("far", 30), foe("near", 5))));
	}

	/** They do not change their mind because something comes nearer. */
	@Test
	void aSuitStaysOnTheOneItHas() {
		assertEquals(Map.of("a", "far"), share(List.of(suit("a", 0, "far")), List.of(foe("far", 30), foe("near", 5))));
		assertEquals(Map.of("a", "far", "b", "near"), share(List.of(suit("a", 0, "far"), suit("b", 40, null)), List.of(foe("far", 30), foe("near", 5))));
	}

	/** Whoever threatens an ally comes before what a suit is busy with. */
	@Test
	void aThreatIsNeverLeftAlone() {
		Foe<String> threat = new Foe<>("threat", new Vec3(25, 0, 0), true, ANY);
		assertEquals("threat", share(List.of(suit("a", 0, "near")), List.of(foe("near", 5), threat)).get("a"));
		Map<String, String> shared = share(List.of(suit("a", 0, "one"), suit("b", 24, "two")), List.of(foe("one", 3), foe("two", 6), threat));
		assertTrue(shared.containsValue("threat"));
		assertEquals(2, new HashSet<>(shared.values()).size());
	}

	@Test
	void thoseThatAreLeftHelpTheOthersEvenly() {
		List<Fighter<String, String>> suits = new ArrayList<>();
		for (int i = 0; i < 8; i++) suits.add(suit("s" + i, i, "one"));
		Map<String, String> shared = share(suits, List.of(foe("one", 5), foe("two", 6), foe("three", 7)));
		assertEquals(8, shared.size());
		for (String foe : List.of("one", "two", "three")) assertTrue(Collections.frequency(shared.values(), foe) >= 2, foe + " in " + shared);
	}

	/** Shared out again and again, nothing changes as long as nothing happens. */
	@Test
	void itIsSettledAtOnce() {
		List<Foe<String>> foes = List.of(foe("one", 5), foe("two", -6), foe("three", 7));
		List<Fighter<String, String>> suits = List.of(suit("a", 1, null), suit("b", 2, null), suit("c", -3, null), suit("d", 4, null), suit("e", 9, null));
		Map<String, String> first = share(suits, foes);
		List<Fighter<String, String>> busy = suits.stream().map(s -> new Fighter<>(s.suit(), s.at(), first.get(s.suit()))).toList();
		assertEquals(first, share(busy, foes));
	}

	/** A player gets one of them, never all. */
	@Test
	void noMoreThanAllowed() {
		Foe<String> player = new Foe<>("player", new Vec3(3, 0, 0), true, 1);
		List<Fighter<String, String>> suits = List.of(suit("a", 1, null), suit("b", 2, null), suit("c", 3, null));
		assertEquals(Map.of("c", "player"), share(suits, List.of(player)));
		assertEquals(1, Collections.frequency(share(suits, List.of(player, foe("one", 9))).values(), "player"));
		assertEquals(Map.of(), share(suits, List.of(new Foe<>("player", Vec3.ZERO, true, 0))));
	}

	@Test
	void theyGoAlongEvenlyAllAround() {
		assertEquals(90, SuitTargets.side(List.of(10.0, 200.0), 0));
		assertEquals(270, SuitTargets.side(List.of(10.0, 200.0), 1));
		assertEquals(270, SuitTargets.side(List.of(10.0, -5.0), 1), "the same as 355");
		List<Double> same = Collections.nCopies(8, 40.0);
		assertEquals(8, java.util.stream.IntStream.range(0, 8).mapToObj(i -> SuitTargets.side(same, i)).distinct().count(), "all in the same place");
		for (int i = 0; i < 8; i++) { // once there they stay there
			List<Double> there = java.util.stream.IntStream.range(0, 8).mapToObj(k -> 22.5 + 45 * k).toList();
			assertEquals(there.get(i), SuitTargets.side(there, i));
		}
	}
}
