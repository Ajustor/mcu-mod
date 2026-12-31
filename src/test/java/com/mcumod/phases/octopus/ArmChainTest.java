package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ArmChainTest {

	private static ArmPose pose(float x, float y, float z) {
		ArmPose pose = new ArmPose();
		pose.tip.set(x, y, z);
		pose.out.set(0.5f, -0.6f, 0.6f);
		pose.bend.set(0.2f, -0.3f, 0.1f);
		return pose;
	}

	private static ArmChain solve(int arm, ArmPose pose, float time, ArmChain.Around around) {
		return new ArmChain().solve(ArmChain.socket(arm, ArmChain.SOCKET_BARE, new Vector3f()), pose, time, 1f, BodyFrame.NECK, around);
	}

	/** Every link as long as the others, from the socket, each turned the way it goes. */
	private static void whole(ArmChain chain, int arm, String when) {
		Vector3f a = new Vector3f(), b = new Vector3f(), along = new Vector3f();
		assertEquals(0f, chain.joint(0, a).distance(ArmChain.socket(arm, ArmChain.SOCKET_BARE, b)), 1.0E-3f, when);
		for (int i = 0; i < ArmChain.LINKS; i++) {
			chain.joint(i, a);
			chain.joint(i + 1, b);
			assertTrue(b.isFinite(), when);
			assertEquals(ArmChain.PITCH, a.distance(b), 0.01f, when + ", link " + i);
			chain.turned(i, new Quaternionf()).transform(along.set(0f, ArmChain.PITCH, 0f)).add(a);
			assertEquals(0f, along.distance(b), 0.02f, when + ", turn " + i);
		}
	}

	@Test
	void keepsItsLengthWhereverItGoes() {
		Random random = new Random(4);
		for (int n = 0; n < 4000; n++) {
			int arm = n % ArmChain.ARMS;
			ArmPose pose = pose(random.nextFloat(-70, 70), random.nextFloat(-70, 70), random.nextFloat(-70, 70));
			pose.aim.set(random.nextFloat(-1, 1), random.nextFloat(-1, 1), random.nextFloat(-1, 1)).normalize();
			pose.coil = n % 5 == 0 ? random.nextFloat() : 0f;
			whole(solve(arm, pose, n, n % 2 == 0 ? ArmChain.Around.BODY : ArmChain.Around.NOTHING), arm, "to " + pose.tip);
		}
	}

	@Test
	void standsWhatMakesNoSense() {
		Vector3f socket = ArmChain.socket(0, ArmChain.SOCKET_BARE, new Vector3f());
		for (Vector3f tip : new Vector3f[]{new Vector3f(socket), new Vector3f(socket).add(0f, 0f, 0.01f), new Vector3f(0f, -3000f, 0f), new Vector3f(0f, 0f, 0f)}) {
			for (Vector3f way : new Vector3f[]{new Vector3f(0f, 0f, 1f), new Vector3f(0f, 0f, -1f), new Vector3f(0f, -1f, 0f)}) {
				ArmPose pose = pose(tip.x, tip.y, tip.z);
				pose.aim.set(way);
				pose.out.set(way);
				pose.bend.zero();
				whole(solve(0, pose, 0f, ArmChain.Around.BODY), 0, tip + " " + way);
			}
		}
	}

	@Test
	void comesToWhatIsWithinReach() {
		Random random = new Random(9);
		Vector3f end = new Vector3f(), way = new Vector3f();
		for (int n = 0; n < 1000; n++) {
			int arm = n % ArmChain.ARMS;
			Vector3f socket = ArmChain.socket(arm, ArmChain.SOCKET_BARE, new Vector3f());
			way.set(random.nextFloat(-1, 1), random.nextFloat(-1, 1), random.nextFloat(-1, 1)).normalize(random.nextFloat(8, ArmChain.LENGTH * 0.93f)).add(socket);
			ArmChain chain = solve(arm, pose(way.x, way.y, way.z), n, ArmChain.Around.NOTHING);
			assertEquals(0f, chain.palm(end).distance(way), 1f, "to " + way);
		}
	}

	@Test
	void neverJumpsWhenItsPalmGlides() {
		ArmChain before = null;
		for (int t = 0; t < 2000; t++) {
			float a = t * 0.011f;
			ArmPose pose = pose(14f + 20f * (float) Math.sin(a), -8f + 18f * (float) Math.sin(a * 1.7f), -4f + 26f * (float) Math.cos(a * 0.6f));
			ArmChain now = solve(2, pose, t * 0.25f, ArmChain.Around.BODY);
			if (before != null) for (int i = 0; i <= ArmChain.LINKS; i++) {
				float moved = before.joint(i, new Vector3f()).distance(now.joint(i, new Vector3f()));
				assertTrue(moved < 4f, "joint " + i + " moved " + moved + " at " + t);
			}
			before = now;
		}
	}

	@Test
	void theLeftIsTheRightInAMirror() {
		ArmPose right = pose(-15f, -12f, -6f), left = pose(15f, -12f, -6f);
		right.out.x *= -1;
		right.bend.x *= -1;
		ArmChain a = new ArmChain().solve(ArmChain.socket(0, 4f, new Vector3f()), right, 0f, 0f, 24f, ArmChain.Around.BODY), b = new ArmChain().solve(ArmChain.socket(2, 4f, new Vector3f()), left, 0f, 0f, 24f, ArmChain.Around.BODY);
		// The slow wave is not a mirror: a pixel or two.
		for (int i = 0; i <= ArmChain.LINKS; i++) assertEquals(0f, a.joint(i, new Vector3f()).mul(-1f, 1f, 1f).distance(b.joint(i, new Vector3f())), 2.5f, "joint " + i);
	}
}
