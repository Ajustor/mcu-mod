package com.mcumod.client.render.octopus;

import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmClaw;
import com.mcumod.phases.octopus.ArmPose;
import org.joml.Quaternionf;

/** Four arms at one moment, ready to be drawn. Used over and over: nothing is made anew for a picture. */
final class ArmsFrame {

	final ArmChain[] chains = new ArmChain[ArmChain.ARMS];
	final Quaternionf[] hands = new Quaternionf[ArmChain.ARMS];
	final float[] first = new float[ArmChain.ARMS], second = new float[ArmChain.ARMS], glow = new float[ArmChain.ARMS], anger = new float[ArmChain.ARMS];
	/** Not those that are all in the harness. */
	final boolean[] shown = new boolean[ArmChain.ARMS];
	/** Those whose claw is going through the harness. */
	final boolean[] goesIn = new boolean[ArmChain.ARMS];
	/** What the harness is over, or null for the arms alone. */
	HarnessFit fit = HarnessFit.BARE;
	/** Whether their lights have a glow around them: not so close to one's own eyes. */
	boolean halo = true;

	ArmsFrame() {
		for (int i = 0; i < ArmChain.ARMS; i++) {
			chains[i] = new ArmChain();
			hands[i] = new Quaternionf();
			shown[i] = true;
		}
	}

	/** Once its chain is solved. */
	void hand(int arm, ArmPose pose) {
		ArmClaw.turned(chains[arm], pose, hands[arm]);
		first[arm] = ArmClaw.first(pose.open);
		second[arm] = ArmClaw.second(pose.open);
		glow[arm] = pose.glow;
		anger[arm] = pose.anger;
		goesIn[arm] = chains[arm].goesIn(pose);
		shown[arm] = pose.in < 1f;
	}

	boolean lit() {
		for (int i = 0; i < ArmChain.ARMS; i++) if (shown[i] && glow[i] > 0.02f) return true;
		return false;
	}
}
