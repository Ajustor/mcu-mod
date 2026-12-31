package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Arms that carry their wearer 4, 8, 12 and 16 blocks over the ground: more links, never longer ones, and nothing that jumps as they come. */
class LongArmsTest {

	private static final int[] HEIGHTS = {4, 8, 12, 16};

	/** One of them planted at that distance under its wearer. */
	private static ArmChain leg(ArmChain chain, int arm, float far, float length, Vector3f socket, ArmPose pose) {
		int side = ArmChain.side(arm), ahead = ArmChain.isUpper(arm) ? -1 : 1;
		ArmChain.socket(arm, ArmChain.SOCKET_BARE, socket);
		pose.tip.set(side * 0.25f, 0.94f, ahead * 0.22f).normalize(far).add(socket);
		pose.aim.set(0f, 1f, 0f);
		pose.out.set(side * 0.6f, 0.55f, 0.35f);
		pose.bend.set(side * 0.35f, 0f, ahead * 0.25f);
		pose.length = length;
		return chain.solve(socket, pose, 40f, 1f, ArmBody.NO_FLOOR, ArmChain.Around.BODY);
	}

	@Test
	void theLinksKeepTheirLengthHoweverManyThereAre() {
		ArmChain chain = new ArmChain();
		ArmPose pose = new ArmPose();
		Vector3f socket = new Vector3f(), a = new Vector3f(), b = new Vector3f();
		for (int arm = 0; arm < ArmChain.ARMS; arm++) for (float length = ArmChain.LENGTH; length <= ArmChain.LONGEST; length += 0.7f) {
			leg(chain, arm, length / 1.025f, length, socket, pose);
			for (int i = 0; i < chain.links; i++) assertEquals(ArmChain.PITCH, chain.joint(i, a).distance(chain.joint(i + 1, b)), 0.01f, "link " + i + " of " + chain.links);
			assertTrue(chain.hidden >= 0f && chain.hidden < ArmChain.PITCH, "hidden " + chain.hidden);
			assertEquals(length, chain.links * ArmChain.PITCH - chain.hidden, 0.01f);
			chain.joint(0, a).lerp(chain.joint(1, b), chain.hidden / ArmChain.PITCH);
			assertEquals(0f, a.distance(socket), 0.01f, "the first one goes through the socket");
			assertEquals(0f, chain.palm(b).distance(pose.tip), 0.4f, "the palm is where it is wanted, at " + length);
		}
	}

	@Test
	void nothingJumpsWhileTheyGetLonger() {
		ArmPose pose = new ArmPose();
		Vector3f socket = new Vector3f(), a = new Vector3f(), b = new Vector3f();
		Quaternionf p = new Quaternionf(), q = new Quaternionf();
		float worst = 0f, turned = 0f, step = 0.25f;
		for (int arm = 0; arm < ArmChain.ARMS; arm++) {
			ArmChain before = null;
			for (float length = ArmChain.LENGTH; length <= ArmChain.LONGEST; length += step) {
				ArmChain chain = leg(new ArmChain(), arm, length / 1.025f, length, socket, pose);
				if (before != null) for (int fromClaw = 0; fromClaw < before.links; fromClaw++) {
					worst = Math.max(worst, chain.joint(chain.links - fromClaw, a).distance(before.joint(before.links - fromClaw, b)));
					float dot = Math.abs(chain.turned(chain.links - 1 - fromClaw, p).dot(before.turned(before.links - 1 - fromClaw, q)));
					turned = Math.max(turned, (float) Math.toDegrees(2 * Math.acos(Math.min(1f, dot))));
				}
				before = chain;
			}
		}
		System.out.println("a quarter of a pixel longer: a joint moves " + worst + " pixels at most, a link turns by " + turned + " degrees");
		assertTrue(worst < 1.2f, "a joint moves by " + worst);
		assertTrue(turned < 4f, "a link turns by " + turned);
	}

	@Test
	void atEveryHeightTheClawsReachTheGroundStandingAndWalking() {
		for (int height : HEIGHTS) for (double speed : new double[]{0, 0.13, 0.216, 0.28}) {
			OctopusPictures.Play play = up(height);
			int fewest = 4, most = 0, steps = 0, up = 30 + Math.round(height / 0.3f);
			long[] since = new long[ArmChain.ARMS];
			float jump = 0f;
			Vector3f[][] before = new Vector3f[ArmChain.ARMS][];
			Vector3f a = new Vector3f();
			for (int t = 0; t < up + 260; t++) {
				if (t > 5) play.body.y = Math.min(height, play.body.y + 0.3);
				if (t > up + 40) play.walk(speed);
				play.tick();
				int held = 0;
				for (int arm = 0; arm < ArmChain.ARMS; arm++) {
					ArmPose pose = new ArmPose();
					ArmChain chain = play.chain(arm, pose);
					Vector3f[] now = new Vector3f[chain.links + 1];
					for (int i = 0; i <= chain.links; i++) {
						var world = play.frame().toWorld(chain.joint(chain.links - i, a), new org.joml.Vector3d());
						now[i] = new Vector3f((float) (world.x - play.body.x), (float) (world.y - play.body.y), (float) (world.z - play.body.z)).div(BodyFrame.PIXEL);
						if (before[arm] != null && i < before[arm].length) jump = Math.max(jump, now[i].distance(before[arm][i]));
					}
					before[arm] = now;
					if (t < up + 40) continue;
					assertTrue(play.planner.spot(arm) != null, height + " high at " + speed + ", tick " + t + ": arm " + arm + " holds nothing");
					if (since[arm] != play.planner.since(arm)) steps++;
					since[arm] = play.planner.since(arm);
					if (!play.motion.isPlanted(arm)) continue;
					held++;
					double palm = play.frame().toWorld(chain.palm(a), new org.joml.Vector3d()).y;
					assertEquals(ArmMotion.STANDS_OFF, palm, 0.05, height + " high at " + speed + ", tick " + t + ": the palm of arm " + arm + " is not over the ground");
					assertTrue(pose.length > ArmChain.LENGTH && pose.length < ArmChain.LONGEST, "as long as it can be: " + pose.length);
				}
				if (t < up + 40) continue;
				fewest = Math.min(fewest, held);
				most = Math.max(most, (int) Math.ceil(play.motion.longest() / ArmChain.PITCH));
			}
			System.out.println(height + " high at " + speed + ": " + fewest + " claws hold at least, " + (steps - 4) + " steps, " + most + " links at most, a joint moves " + jump + " pixels in a tick at most");
			assertTrue(fewest >= (speed == 0 ? 4 : 2), height + " high at " + speed + ": only " + fewest + " hold");
			assertTrue(jump < 34f, height + " high at " + speed + ": a joint jumps by " + jump);
		}
	}

	/** The server hears nothing of whoever walks up there for a while, then of all their steps at once. */
	@Test
	void aLineThatHoldsItsBreathDoesNotMakeThemLetGo() {
		for (int height : HEIGHTS) for (int silent : new int[]{10, 19, 30}) {
			OctopusPictures.Play play = up(height);
			for (int t = 0; t < 120; t++) {
				play.body.y = Math.min(height, play.body.y + 0.3);
				play.tick();
			}
			for (int t = 0; t < 30; t++) {
				play.walk(0.217);
				play.tick();
			}
			for (int t = 0; t < silent; t++) play.tick();
			play.walk(0.217 * silent);
			for (int t = 0; t < 60; t++) {
				play.tick();
				for (int arm = 0; arm < ArmChain.ARMS; arm++) assertTrue(play.planner.spot(arm) != null, height + " high, silent for " + silent + ", " + t + " ticks after: arm " + arm + " holds nothing");
				play.walk(0.217);
			}
		}
	}

	@Test
	void elsewhereTheyHoldNothingOfWhereTheyWere() {
		OctopusPictures.Play play = up(8);
		for (int t = 0; t < 120; t++) {
			play.body.y = Math.min(8, play.body.y + 0.3);
			play.tick();
		}
		play.body.x += 60;
		for (int t = 0; t < 60; t++) {
			play.tick();
			for (int arm = 0; arm < ArmChain.ARMS; arm++) assertTrue(play.planner.spot(arm) == null || play.planner.spot(arm).x() > 40, "arm " + arm + " still holds what is 60 blocks away");
		}
		for (int arm = 0; arm < ArmChain.ARMS; arm++) assertTrue(play.planner.spot(arm) != null, "and there they stand again");
	}

	/** Back to what they are at rest, at their own pace. */
	@Test
	void letGoTheySlideBackIn() {
		for (int height : HEIGHTS) {
			OctopusPictures.Play play = up(height);
			for (int t = 0; t < 120; t++) {
				play.body.y = Math.min(height, play.body.y + 0.3);
				play.tick();
			}
			float before = play.motion.longest();
			assertTrue(before > height / BodyFrame.PIXEL, "long to begin with: " + before);
			play.all(ArmMode.REST);
			play.body.length = ArmChain.LENGTH;
			int took = 0;
			for (; play.motion.longest() > ArmChain.LENGTH && took < 200; took++) {
				play.tick();
				float now = play.motion.longest();
				assertTrue(before - now < 14.1f && now <= before + 0.01f, "from " + before + " to " + now);
				before = now;
			}
			System.out.println(height + " high: back in after " + took + " ticks");
			assertTrue(took < 60, "still long after " + took);
		}
	}

	private static OctopusPictures.Play up(int height) {
		OctopusPictures.Play play = new OctopusPictures.Play();
		play.all(ArmMode.CARRY);
		play.body.ground = false;
		play.body.length = GripPlanner.length(height);
		return play;
	}
}
