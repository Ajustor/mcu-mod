package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitTaskTest {

	@Test
	void itIsStillTheSameOnceSaved() {
		UUID whom = new UUID(3, 5);
		for (SuitTask task : List.of(SuitTask.guard(new Vec3(1, 2, 3)), SuitTask.follow(whom, 4.5), SuitTask.come(whom), SuitTask.go(new Vec3(-8, 70, 2.5)), SuitTask.attack(whom), SuitTask.home(), SuitTask.wear(whom), SuitTask.follow(whom, 4).ordered(1234), SuitTask.follow(whom, 4).called(5678), SuitTask.idle(new Vec3(1, 2, 3)))) {
			JsonElement saved = SuitTask.CODEC.encodeStart(JsonOps.INSTANCE, task).getOrThrow();
			assertEquals(task, SuitTask.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
		}
	}

	/** A suit saved before there was any other way to stand guard was posted there. */
	@Test
	void anOldGuardStaysWhereItIs() {
		SuitTask old = SuitTask.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"kind\":\"guard\",\"place\":[1.0,2.0,3.0]}")).getOrThrow();
		assertEquals(SuitTask.guard(new Vec3(1, 2, 3)), old);
		assertFalse(old.loose() || old.goesHome());
	}

	/** An order given to a suit that was called makes it one that has an order, and the other way round. */
	@Test
	void itIsOrderedOrCalledButNotBoth() {
		SuitTask called = SuitTask.follow(new UUID(3, 5), 4).called(100), ordered = called.ordered(50);
		assertTrue(called.isCalled() && !called.isOrdered() && called.goesHome());
		assertTrue(ordered.isOrdered() && !ordered.isCalled() && ordered.goesHome());
		assertTrue(SuitTask.idle(Vec3.ZERO).loose() && !SuitTask.idle(Vec3.ZERO).goesHome());
	}
}
