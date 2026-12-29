package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.jarvis.JarvisRules.Claim;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class JarvisRulesTest {

	private static final UUID OWNER = new UUID(1, 1), FRIEND = new UUID(2, 2), STRANGER = new UUID(3, 3);
	private static final List<Friend> FRIENDS = List.of(new Friend(FRIEND, "Pepper"));

	@Test
	void eachHasTheirRights() {
		assertEquals(Right.MANAGE, JarvisRules.right(OWNER, FRIENDS, OWNER, false));
		assertEquals(Right.COMMAND, JarvisRules.right(OWNER, FRIENDS, FRIEND, false));
		assertEquals(Right.NONE, JarvisRules.right(OWNER, FRIENDS, STRANGER, false));
		assertEquals(Right.MANAGE, JarvisRules.right(OWNER, FRIENDS, STRANGER, true));
		assertTrue(Right.COMMAND.mayCommand() && !Right.COMMAND.mayManage() && !Right.NONE.mayCommand());
	}

	@Test
	void theSuitsOnlyListenToTheOwner() {
		assertTrue(JarvisRules.commandsSuits(OWNER, OWNER));
		assertFalse(JarvisRules.commandsSuits(OWNER, FRIEND));
		assertFalse(JarvisRules.commandsSuits(OWNER, STRANGER));
	}

	@Test
	void aSpeakerHearsTwelveBlocksAround() {
		assertTrue(JarvisRules.hears(Vec3.ZERO, new Vec3(12, 0, 0)));
		assertFalse(JarvisRules.hears(Vec3.ZERO, new Vec3(12.01, 0, 0)));
		assertFalse(JarvisRules.hears(Vec3.ZERO, new Vec3(9, 9, 0)));
	}

	@Test
	void theOldestServerHasTheNetwork() {
		Claim first = new Claim(new BlockPos(9, 0, 0), 100), second = new Claim(new BlockPos(0, 0, 0), 200);
		assertEquals(first, JarvisRules.oldest(List.of(second, first)));
		assertNull(JarvisRules.oldest(List.of()));
	}

	@Test
	void twoOfTheSameTickAgreeOnOne() {
		Claim one = new Claim(new BlockPos(1, 2, 3), 100), other = new Claim(new BlockPos(4, 5, 6), 100);
		assertEquals(JarvisRules.oldest(List.of(one, other)), JarvisRules.oldest(List.of(other, one)));
	}
}
