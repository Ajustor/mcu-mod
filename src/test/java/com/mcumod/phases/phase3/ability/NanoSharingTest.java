package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.matter.MovingMatter;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase3.ability.NanoSharing.Need;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Where the nanites go, for each thing their wearer does. */
class NanoSharingTest {

	private static final int ALL = SuitPart.mask(SuitPart.ALL);

	/** Once they have flowed. */
	private static Map<SuitPart, Float> covers(float left, Need... needs) {
		int bits = 0;
		for (Need need : needs) bits |= need.bit();
		MovingMatter matter = NanoSharing.matter();
		matter.tick(left, NanoSharing.wanted(bits), ALL);
		Map<SuitPart, Float> all = new EnumMap<>(SuitPart.class);
		for (SuitPart part : SuitPart.values()) all.put(part, matter.cover(part.ordinal(), 1f));
		return all;
	}

	private static void served(Need need, SuitPart... parts) {
		Map<SuitPart, Float> rest = covers(0.5f), now = covers(0.5f, need);
		for (SuitPart part : SuitPart.values()) {
			if (java.util.List.of(parts).contains(part)) assertTrue(now.get(part) > 0.75f, need + " covers " + part + ": " + now);
			else assertTrue(now.get(part) < rest.get(part), need + " takes from " + part + ": " + now);
		}
	}

	@Test
	void eachSituationHasItsParts() {
		for (float cover : covers(0.5f).values()) assertEquals(0.5f, cover, 1e-4f, "at rest");
		served(Need.FLIGHT, SuitPart.BOOTS, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);
		served(Need.FALL, SuitPart.BOOTS, SuitPart.LEGS);
		served(Need.RIGHT_ARM, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);
		served(Need.LEFT_ARM, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE);
		served(Need.RIGHT_SHIELD, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.TORSO);
		served(Need.LEFT_SHIELD, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE, SuitPart.TORSO);
		served(Need.SEALED, SuitPart.HELMET);
	}

	@Test
	void aFallGoesFirst() {
		Map<SuitPart, Float> now = covers(0.35f, Need.FALL, Need.RIGHT_ARM);
		assertTrue(now.get(SuitPart.LEGS) > now.get(SuitPart.RIGHT_ARM) && now.get(SuitPart.RIGHT_ARM) > now.get(SuitPart.LEFT_ARM), now.toString());
	}

	@Test
	void theHeadAndTheChestAreNeverBare() {
		for (float left = NanoSharing.left(NanoSharing.missing(1f, 0f)); left < 1f; left += 0.05f) {
			for (int bits = 0; bits < 1 << Need.values().length; bits++) {
				float[] cover = MovingMatter.share(sizes(), new float[]{0, 0, 0.25f, 0, 0, 0, 0, 0.25f}, left, NanoSharing.wanted(bits), ALL);
				MovingMatter matter = NanoSharing.matter();
				matter.tick(left, NanoSharing.wanted(bits), ALL);
				for (SuitPart part : new SuitPart[]{SuitPart.HELMET, SuitPart.TORSO}) {
					assertTrue(matter.cover(part.ordinal(), 1f) >= 0.2499f, part + " with " + left + " and " + bits);
					assertEquals(cover[part.ordinal()], matter.cover(part.ordinal(), 1f), 1e-6f);
				}
			}
		}
	}

	private static float[] sizes() {
		float[] sizes = new float[SuitPart.values().length];
		for (SuitPart part : SuitPart.values()) sizes[part.ordinal()] = NanoSharing.size(part);
		return sizes;
	}

	@Test
	void asGoodAsNewItIsWholeWhateverIsInTheStore() {
		for (float store = 0f; store <= 1f; store += 0.1f) assertEquals(0, NanoSharing.missing(0f, store));
		assertEquals(0, NanoSharing.missing(0.03f, 0f), "a scratch");
		assertEquals(1f, NanoSharing.left(0), 0f);
	}

	@Test
	void theMoreItIsWornTheMoreHoles() {
		int before = 0;
		for (float wear = 0.1f; wear <= 1f; wear += 0.1f) {
			int missing = NanoSharing.missing(wear, 0.5f);
			assertTrue(missing >= before && missing > 0);
			assertTrue(NanoSharing.missing(wear, 0f) > NanoSharing.missing(wear, 1f), "the store makes up for some of them");
			before = missing;
		}
		assertTrue(NanoSharing.left(NanoSharing.missing(1f, 0f)) >= 0.25f);
	}

	@Test
	void theWearIsThatOfWhatIsWorn() {
		float[] wear = new float[SuitPart.values().length];
		wear[SuitPart.HELMET.ordinal()] = 0.5f;
		assertEquals(0.5f, NanoSharing.wear(wear, 1 << SuitPart.HELMET.ordinal()), 1e-5f);
		assertEquals(0.5f * NanoSharing.size(SuitPart.HELMET) / 1600f, NanoSharing.wear(wear, ALL), 1e-5f);
		assertEquals(0f, NanoSharing.wear(wear, 0));
	}

	@Test
	void legsTakePartOfAFallOnceTheyHaveTheirNanites() {
		assertEquals(0f, NanoSharing.softened(10f, 0, 1f, 100f), "no time to get there");
		float half = NanoSharing.softened(10f, NanoSharing.FLOW / 2, 1f, 100f), all = NanoSharing.softened(10f, 40, 1f, 100f);
		assertTrue(half > 0f && half < all);
		assertTrue(all < 10f, "never the whole of it: " + all);
		assertTrue(NanoSharing.softened(10f, 40, 0.4f, 100f) < all, "legs full of holes take less");
		assertEquals(0f, NanoSharing.softened(10f, 40, 1f, 0f), "an empty store takes nothing");
		assertTrue(NanoSharing.price(NanoSharing.softened(50f, 40, 1f, 12f)) <= 12.001f, "nor more than there is");
	}

	/** Each stitch costs the store some of what it gives the suit: as many times as it takes, the holes only ever close. */
	@Test
	void aSuitThatMendsItselfNeverOpensItsHolesAgain() {
		int told = NanoSharing.missing(0.65f, 1f), changes = 0;
		float wear = 0.65f;
		for (int stitch = 0; wear > 0f; stitch++, wear -= 0.0015f) {
			for (float store : new float[]{1f, 0.992f, 0.996f}) {
				int now = NanoSharing.missing(wear, store, told);
				assertTrue(now <= told, "at " + wear + ", " + told + " then " + now);
				if (now != told) changes++;
				told = now;
			}
		}
		assertTrue(changes > 20, "it is told as it goes: " + changes);
		assertEquals(0, NanoSharing.missing(0.03f, 0.5f, told), "as good as new in the end");
		assertEquals(0, NanoSharing.missing(0f, 1f, 1), "to the very last of them");
		assertEquals(NanoSharing.missing(0.9f, 0f), NanoSharing.missing(0.9f, 0f, 3), "a blow is told at once");
	}
}
