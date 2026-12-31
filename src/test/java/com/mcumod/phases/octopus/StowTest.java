package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.octopus.ArmTasks.Job;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The arms go into the harness and come out of it; and what jumping twice is. */
class StowTest {

	private static int ticks(ArmsStow how, float out) {
		int n = 0;
		for (; out != how.end(); n++) out = how.step(out);
		return n;
	}

	@Test
	void itTakesASecondAndLessWhenTheyAreNeeded() {
		assertEquals(20, ticks(ArmsStow.IN, 1f), 1);
		assertEquals(20, ticks(ArmsStow.OUT, 0f), 1);
		assertEquals(6, ticks(ArmsStow.RUSH, 0f), 1);
		assertEquals(10, ticks(ArmsStow.OUT, 0.5f), 1, "turned back half way, they go on from there");
	}

	@Test
	void theClawsShutBeforeAnyArmMoves() {
		for (float out = 1f; out >= 0f; out -= 0.01f) for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			float in = ArmsStow.drawn(arm, out);
			assertTrue(in <= ArmsStow.shut(out), "arm " + arm + " at " + out);
			if (in > 0.1f) assertTrue(ArmsStow.shut(out) > 0.8f, "arm " + arm + " at " + out);
		}
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			assertEquals(0f, ArmsStow.drawn(arm, 1f));
			assertEquals(1f, ArmsStow.drawn(arm, 0f), 1.0E-4f);
		}
	}

	@Test
	void whoeverIsSeenForTheFirstTimeHasThemInAlready() {
		OctopusPictures.Play play = new OctopusPictures.Play();
		play.body.stow = ArmsStow.IN;
		play.tick();
		assertEquals(0f, play.motion.out(0f));
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			ArmPose pose = new ArmPose();
			play.chain(arm, pose);
			assertEquals(1f, pose.in, 1.0E-4f);
		}
	}

	/** The palm never stops going in, along where the arm was, and ends behind the socket with all its fingers. */
	@Test
	void anArmGoesInAlongItself() {
		OctopusPictures.Play play = new OctopusPictures.Play();
		for (int t = 0; t < 60; t++) play.tick();
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			ArmPose pose = new ArmPose();
			ArmChain whole = play.chain(arm, pose);
			int links = Integer.MAX_VALUE;
			for (int step = 0; step <= 100; step++) {
				pose.in = step / 100f;
				ArmChain chain = new ArmChain().solve(whole.socket, pose, play.time, ArmPoses.own(5, arm), play.motion.floor(1f), ArmChain.Around.BODY);
				assertTrue(chain.links >= 1 && chain.links <= links, "links come back one after the other");
				links = chain.links;
				Vector3f palm = chain.palm(new Vector3f());
				float left = chain.links * ArmChain.PITCH - chain.hidden;
				assertEquals(ArmChain.LENGTH + (ArmChain.STOWED - ArmChain.LENGTH) * pose.in, left, 0.01f);
				if (step == 0) assertEquals(0f, palm.distance(whole.palm(new Vector3f())), 0.01f);
				if (left > 0) assertTrue(near(whole, palm) < 0.1f, "arm " + arm + ", " + step + "%: " + near(whole, palm) + " pixels off where it was");
			}
			float out = new Vector3f(whole(play, arm, 1f).palm(new Vector3f())).sub(whole.socket).dot(whole(play, arm, 1f).exit);
			assertTrue(out + ArmClaw.reach(0f) < 0f, "nothing of the claw is left outside: " + out);
		}
	}

	private static ArmChain whole(OctopusPictures.Play play, int arm, float in) {
		ArmPose pose = new ArmPose();
		play.chain(arm, pose);
		pose.in = in;
		return new ArmChain().solve(ArmChain.socket(arm, play.body.depth, new Vector3f()), pose, play.time, ArmPoses.own(5, arm), play.motion.floor(1f), ArmChain.Around.BODY);
	}

	/** From that place to the line of the arm. */
	private static float near(ArmChain chain, Vector3f p) {
		float best = Float.MAX_VALUE;
		for (int i = 0; i < chain.links; i++) {
			Vector3f a = chain.joint(i, new Vector3f()), way = chain.joint(i + 1, new Vector3f()).sub(a);
			float t = Math.clamp(new Vector3f(p).sub(a).dot(way) / way.lengthSquared(), 0f, 1f);
			best = Math.min(best, a.add(way.mul(t)).distance(p));
		}
		return best;
	}

	@Test
	void inTheHarnessTheyDoNothingAtAll() {
		ArmTasks tasks = new ArmTasks();
		tasks.stow(true);
		for (Job job : Job.values()) {
			assertEquals(0, tasks.available(job, 0));
			assertEquals(ArmTasks.NONE, tasks.take(job, 0, ArmTasks.ALWAYS, 0, 1, 2, 3));
			assertArrayEquals(new int[0], tasks.takeAll(job, 1, 0, ArmTasks.ALWAYS, 0, 1, 2, 3));
		}
		tasks.clear();
		assertEquals(0, tasks.available(Job.STRIKE, 0), "still in there");
		tasks.stow(false);
		assertTrue(tasks.available(Job.STRIKE, 0) > 0);
	}

	// ------------------------------------------------------------------------------------------------ twice

	/** @param keys one letter a tick: x when it is held */
	private static List<Integer> twice(String keys) {
		DoubleJump jump = new DoubleJump();
		List<Integer> at = new ArrayList<>();
		for (int t = 0; t < keys.length(); t++) if (jump.tick(keys.charAt(t) == 'x')) at.add(t);
		return at;
	}

	@Test
	void onlyTwoPressesCloseToEachOtherCount() {
		assertEquals(List.of(2), twice("x.x...."));
		assertEquals(List.of(6), twice("x.....x"), "as late as the game allows");
		assertEquals(List.of(), twice("x......x"), "and not later");
		assertEquals(List.of(), twice("xxxxxxxxxxxxxxxxxxxxx"), "held, one hops on the spot");
		assertEquals(List.of(), twice("xx.........xx.........xx.........xx"), "each time one is back on the ground");
		assertEquals(List.of(2), twice("x.x.x..."), "a third press begins again");
		assertEquals(List.of(2, 6), twice("x.x.x.x"));
		assertFalse(new DoubleJump().tick(true));
	}
}
