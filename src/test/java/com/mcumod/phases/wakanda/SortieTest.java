package com.mcumod.phases.wakanda;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.wakanda.WakandaPlan.Post;
import com.mcumod.phases.wakanda.entity.Sortie;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SortieTest {

	private static final BlockPos CITY = new BlockPos(400, 70, -250);

	private static boolean at(double x, double up, double z) {
		return Sortie.reaches(CITY, new Vec3(CITY.getX() + 0.5 + x, CITY.getY() + up, CITY.getZ() + 0.5 + z));
	}

	@Test
	void everyPostIsWithinTheirReach() {
		for (Post post : WakandaPlan.POSTS) assertTrue(at(post.x(), post.y(), post.z()), post.toString());
	}

	@Test
	void theyCrossTheDomeOnAnySide() {
		for (int turn = 0; turn < 360; turn += 15) {
			double x = Math.sin(Math.toRadians(turn)), z = Math.cos(Math.toRadians(turn));
			for (double far = 60; far <= WakandaPlan.RADIUS + Sortie.FAR - 3; far += 0.5) assertTrue(at(x * far, 1, z * far), turn + " degrees, " + far);
			assertFalse(at(x * (WakandaPlan.RADIUS + Sortie.FAR + 1), 1, z * (WakandaPlan.RADIUS + Sortie.FAR + 1)), turn + " degrees");
		}
	}

	@Test
	void whoeverFliesHighAboveTheCityIsLeftToOthers() {
		assertFalse(at(0, WakandaPlan.RADIUS + Sortie.FAR, 0));
	}
}
