package com.mcumod.phases.phase2.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import net.minecraft.world.entity.EntitySpawnReason;
import org.junit.jupiter.api.Test;

class MirrorLifeTest {

	/** What the game does by itself. */
	private static final Set<EntitySpawnReason> UNASKED = EnumSet.of(EntitySpawnReason.NATURAL, EntitySpawnReason.CHUNK_GENERATION, EntitySpawnReason.PATROL,
			EntitySpawnReason.STRUCTURE, EntitySpawnReason.REINFORCEMENT);

	@Test
	void nobodyIsBornThereByThemselves() {
		for (EntitySpawnReason reason : UNASKED) for (boolean ours : new boolean[]{false, true}) assertFalse(MirrorLife.arrives(reason, ours, false, false), reason.name());
		assertFalse(MirrorLife.arrives(EntitySpawnReason.EVENT, false, false, false));
	}

	@Test
	void whatPeopleDoThereStillWorks() {
		for (EntitySpawnReason reason : EntitySpawnReason.values()) {
			boolean asked = !UNASKED.contains(reason) && reason != EntitySpawnReason.EVENT;
			assertEquals(asked, MirrorLife.arrives(reason, false, false, false), reason.name());
		}
		assertTrue(MirrorLife.arrives(null, true, false, false));
	}

	@Test
	void kaeciliusStillCallsHisOwn() {
		assertTrue(MirrorLife.arrives(EntitySpawnReason.EVENT, true, false, false));
	}

	@Test
	void noBaseIsMannedThere() {
		for (EntitySpawnReason reason : EntitySpawnReason.values()) assertEquals(reason == EntitySpawnReason.DIMENSION_TRAVEL, MirrorLife.arrives(reason, true, true, false), reason.name());
		assertFalse(MirrorLife.arrives(null, true, true, false));
	}

	@Test
	void aReflectionHatchesNobody() {
		for (EntitySpawnReason reason : new EntitySpawnReason[]{EntitySpawnReason.BREEDING, EntitySpawnReason.TRIGGERED}) {
			assertFalse(MirrorLife.arrives(reason, false, false, true));
			assertTrue(MirrorLife.arrives(reason, false, false, false));
		}
		// A bucket poured or an egg used where reflected grass has just gone is somebody's doing.
		for (EntitySpawnReason reason : new EntitySpawnReason[]{EntitySpawnReason.BUCKET, EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.COMMAND}) assertTrue(MirrorLife.arrives(reason, false, false, true));
	}

	@Test
	void oldOnesGoUnlessTheyAreSomebodys() {
		assertFalse(MirrorLife.stays(true, false, false));
		assertFalse(MirrorLife.stays(false, true, false));
		assertFalse(MirrorLife.stays(true, true, false));
		assertTrue(MirrorLife.stays(false, false, false));
		for (boolean hostile : new boolean[]{false, true}) for (boolean based : new boolean[]{false, true}) assertTrue(MirrorLife.stays(hostile, based, true));
	}
}
