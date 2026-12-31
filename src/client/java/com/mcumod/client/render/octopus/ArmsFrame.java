package com.mcumod.client.render.octopus;

import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmClaw;
import com.mcumod.phases.octopus.ArmPose;
import org.joml.Quaternionf;

/** Four arms, or as many as a machine has, at one moment, ready to be drawn. Used over and over: nothing is made anew for a picture. */
final class ArmsFrame {

	final int count;
	final ArmChain[] chains;
	final Quaternionf[] hands;
	final float[] first, second, glow, anger;
	/** Not those that are all in the harness. */
	final boolean[] shown;
	/** Those whose claw is going through the harness. */
	final boolean[] goesIn;
	/** Those that end with their claw: a machine may put a tool there. */
	final boolean[] claw;
	/** What the harness is over, or null for the arms alone. */
	HarnessFit fit = HarnessFit.BARE;
	/** Whether their lights have a glow around them: not so close to one's own eyes. */
	boolean halo = true;

	ArmsFrame() {
		this(ArmChain.ARMS);
	}

	ArmsFrame(int count) {
		this.count = count;
		chains = new ArmChain[count];
		hands = new Quaternionf[count];
		first = new float[count];
		second = new float[count];
		glow = new float[count];
		anger = new float[count];
		shown = new boolean[count];
		goesIn = new boolean[count];
		claw = new boolean[count];
		for (int i = 0; i < count; i++) {
			chains[i] = new ArmChain();
			hands[i] = new Quaternionf();
			shown[i] = true;
			claw[i] = true;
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
		for (int i = 0; i < count; i++) if (shown[i] && glow[i] > 0.02f) return true;
		return false;
	}
}
