package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ArmSightTest {

	private static final float WIDE = 16f / 9f;

	/** What the hands' lens shows of an arm: its joints, and the ends of its fingers. */
	private static ArmChain own(int arm, ArmPose pose, float time) {
		return new ArmChain().solve(ArmChain.socket(arm, ArmChain.SOCKET_BARE, new Vector3f()), ArmSight.edge(arm, pose, WIDE), time, 1f, 200f, ArmChain.Around.NOTHING);
	}

	@Test
	void atRestTheClawsAreAtBothEdgesAndNothingIsInTheMiddle() {
		ArmPoses poses = new ArmPoses();
		for (float time = 0; time < 4000; time += 7) for (int arm = 0; arm < ArmChain.ARMS; arm += 2) {
			ArmPose pose = poses.at(arm, new ArmBody(), ArmMode.REST, time, 5, 0f, 0f, 0f, new ArmPose());
			ArmChain chain = own(arm, pose, time);
			boolean seen = false;
			for (int i = 0; i <= ArmChain.LINKS + 1; i++) {
				Vector3f at = i <= ArmChain.LINKS ? chain.joint(i, new Vector3f()) : ArmClaw.turned(chain, pose, new Quaternionf()).transform(new Vector3f(0f, ArmClaw.reach(pose.open), 0f)).add(chain.joint(ArmChain.LINKS, new Vector3f()));
				float[] on = ArmSight.screen(at);
				if (on == null) continue;
				assertTrue(Math.abs(on[0]) > 0.72f * WIDE || Math.abs(on[1]) > 1f, "arm " + arm + " at " + time + ": joint " + i + " is at " + on[0] + ", " + on[1]);
				assertTrue(on[0] * -ArmChain.side(arm) > 0f, "on the wrong side");
				if (i >= ArmChain.LINKS && Math.abs(on[0]) < WIDE + 0.12f && Math.abs(on[1]) < 1f) seen = true;
			}
			assertTrue(seen, "arm " + arm + " is not seen at all at " + time);
		}
	}

	@Test
	void runningTheyLeaveTheScreen() {
		ArmPose pose = new ArmPoses().at(0, new ArmBody(), ArmMode.REST, 100f, 5, 0f, 0f, -6f, new ArmPose());
		ArmChain chain = own(0, pose, 100f);
		for (int i = 0; i <= ArmChain.LINKS; i++) {
			float[] on = ArmSight.screen(chain.joint(i, new Vector3f()));
			assertTrue(on == null || Math.abs(on[0]) > WIDE || Math.abs(on[1]) > 1f, "joint " + i);
		}
	}
}
