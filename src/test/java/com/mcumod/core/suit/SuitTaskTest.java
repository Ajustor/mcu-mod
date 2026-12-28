package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitTaskTest {

	@Test
	void itIsStillTheSameOnceSaved() {
		UUID whom = new UUID(3, 5);
		for (SuitTask task : List.of(SuitTask.guard(new Vec3(1, 2, 3)), SuitTask.follow(whom, 4.5), SuitTask.come(whom), SuitTask.go(new Vec3(-8, 70, 2.5)), SuitTask.attack(whom), SuitTask.home(), SuitTask.wear(whom), SuitTask.follow(whom, 4).ordered(1234))) {
			JsonElement saved = SuitTask.CODEC.encodeStart(JsonOps.INSTANCE, task).getOrThrow();
			assertEquals(task, SuitTask.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
		}
	}
}
