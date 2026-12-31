package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

class ArmMotionTest {

	private static final int N = ArmChain.LINKS;

	private static ArmChain[] chains(OctopusPictures.Play play, ArmPose[] poses) {
		ArmChain[] all = new ArmChain[ArmChain.ARMS];
		for (int i = 0; i < all.length; i++) all[i] = play.chain(i, poses[i] = new ArmPose());
		return all;
	}

	/** How deep a joint is in the head or the trunk, in pixels. */
	private static float inside(Vector3f p, boolean crouches) {
		float head = Math.min(Math.min(4f - Math.abs(p.x), 4f - Math.abs(p.z)), Math.min(p.y + 8f, -p.y)), trunk = Math.min(Math.min(4f - Math.abs(p.x), 2f - Math.abs(p.z)), Math.min(p.y, 12f - p.y));
		return Math.max(crouches ? 0f : head, trunk);
	}

	private interface Look {
		void at(int tick, OctopusPictures.Play play, ArmChain[] now, ArmPose[] poses);
	}

	private static void play(String film, int more, Look look) {
		OctopusPictures.Film f = OctopusPictures.FILMS.get(film);
		OctopusPictures.Play play = new OctopusPictures.Play();
		f.before().accept(play);
		ArmPose[] poses = new ArmPose[ArmChain.ARMS];
		for (int t = 0; t < f.ticks() + more; t++) {
			f.each().accept(play, t);
			play.tick();
			look.at(t, play, chains(play, poses), poses);
		}
	}

	@Test
	void noArmGoesThroughItsWearer() {
		for (String film : OctopusPictures.FILMS.keySet()) {
			Vector3f p = new Vector3f(), q = new Vector3f();
			play(film, film.equals("rest") ? 3000 : 0, (t, play, now, poses) -> {
				for (int arm = 0; arm < ArmChain.ARMS; arm++) for (int i = 1; i <= now[arm].links; i++) for (float s = 0f; s < 1f; s += 0.5f) {
					now[arm].joint(i - 1, q).lerp(now[arm].joint(i, p), 1f - s, p);
					if (poses[arm].in > 0f && new Vector3f(p).sub(now[arm].socket).dot(now[arm].exit) <= 0f) continue; // in the harness: nobody sees that
					assertTrue(inside(p, play.body.crouches) < 0.4f, film + " at " + t + ", arm " + arm + ", joint " + i + ": " + p);
				}
			});
		}
	}

	@Test
	void norThroughAnotherWhenNothingHappens() {
		Vector3f p = new Vector3f(), q = new Vector3f();
		for (String film : new String[]{"rest", "crouch"}) play(film, film.equals("rest") ? 3000 : 0, (t, play, now, poses) -> {
			if (film.equals("crouch") && (t < 45 || t > 84)) return;
			for (int a = 0; a < ArmChain.ARMS; a++) for (int b = a + 1; b < ArmChain.ARMS; b++) for (int i = 2; i <= N; i++) for (int j = 2; j <= N; j++) {
				float far = now[a].joint(i, p).distance(now[b].joint(j, q));
				assertTrue(far > 2.4f, film + " at " + t + ": arms " + a + " and " + b + " are " + far + " apart at " + i + ", " + j);
			}
		});
	}

	@Test
	void nothingEverJumps() {
		for (String film : OctopusPictures.FILMS.keySet()) {
			ArmChain[][] before = new ArmChain[1][];
			float[] most = new float[1];
			play(film, 0, (t, play, now, poses) -> {
				if (before[0] != null) for (int arm = 0; arm < ArmChain.ARMS; arm++) for (int i = 0; i <= Math.min(before[0][arm].links, now[arm].links); i++) { // counted from the claw: links come and go at the other end
					most[0] = Math.max(most[0], before[0][arm].joint(before[0][arm].links - i, new Vector3f()).distance(now[arm].joint(now[arm].links - i, new Vector3f())));
				}
				before[0] = now;
			});
			System.out.println(film + ": a joint moves " + most[0] + " pixels in a tick at most");
			assertTrue(most[0] < (film.equals("strike") ? 32f : film.equals("stow") ? 26f : 15f), film + ": " + most[0]);
		}
	}

	@Test
	void aPlantedClawStaysWhereItIs() {
		for (String film : new String[]{"wall", "carry"}) {
			Vector3d[] was = new Vector3d[ArmChain.ARMS];
			long[] since = new long[ArmChain.ARMS];
			int[] seen = new int[1];
			play(film, 0, (t, play, now, poses) -> {
				for (int arm = 0; arm < ArmChain.ARMS; arm++) {
					if (!play.motion.isPlanted(arm) || since[arm] != play.planner.since(arm)) {
						was[arm] = null;
						since[arm] = play.planner.since(arm);
						continue;
					}
					Vector3d here = play.frame().toWorld(now[arm].joint(N, new Vector3f()), new Vector3d());
					if (was[arm] != null) {
						assertEquals(0, here.distance(was[arm]), 0.03, film + " at " + t + ", arm " + arm);
						seen[0]++;
					}
					if (was[arm] == null) was[arm] = here;
					GripPlanner.Spot spot = play.planner.spot(arm);
					double off = (here.x - spot.x()) * spot.nx() + (here.y - spot.y()) * spot.ny() + (here.z - spot.z()) * spot.nz();
					assertEquals(ArmMotion.STANDS_OFF, off, 0.06, film + " at " + t + ", arm " + arm + ": its fingers are not on the surface");
				}
			});
			assertTrue(seen[0] > 150, film + ": only " + seen[0]);
		}
	}

	/** Longer steps take longer: the next one waits for them. */
	@Test
	void norWhenTheyClimbFast() {
		for (double speed = 0.05; speed < 0.31; speed += 0.05) {
			OctopusPictures.Play play = new OctopusPictures.Play();
			play.world = (x0, y0, z0, x1, y1, z1) -> OctopusPictures.plane(2, -0.35, x0, y0, z0, x1, y1, z1);
			play.body.ground = false;
			play.all(ArmMode.HOLD);
			for (int t = 0; t < 160; t++) {
				if (t > 50) play.body.y += speed;
				play.tick();
				if (t < 50) continue;
				int held = 0;
				for (int arm = 0; arm < ArmChain.ARMS; arm++) if (play.motion.isPlanted(arm)) held++;
				assertTrue(held >= 2, speed + " a tick, at " + t + ": " + held + " hold");
			}
		}
	}

	@Test
	void twoAtMostStepAtOnce() {
		for (String film : new String[]{"wall", "carry"}) {
			int[] steps = new int[1];
			long[] since = new long[ArmChain.ARMS];
			play(film, 0, (t, play, now, poses) -> {
				if (t < 30) return;
				int moving = 0, held = 0;
				for (int arm = 0; arm < ArmChain.ARMS; arm++) {
					if (play.planner.spot(arm) == null) continue;
					held++;
					if (!play.motion.isPlanted(arm)) moving++;
					if (since[arm] != play.planner.since(arm)) steps[0]++;
					since[arm] = play.planner.since(arm);
				}
				assertTrue(moving <= 2, film + " at " + t + ": " + moving + " in the air");
				assertTrue(held >= 3, film + " at " + t + ": " + held + " hold");
			});
			assertTrue(steps[0] >= 10, film + ": " + steps[0] + " steps");
		}
	}

	@Test
	void aStrikeArrivesThenIsOver() {
		OctopusPictures.Play play = new OctopusPictures.Play();
		for (int t = 0; t < 40; t++) play.tick();
		double x = 0.2, y = 1.2, z = -2.2, closest = 10;
		play.tasks[0] = new ArmTask(ArmMode.STRIKE, x, y, z, 0, 0, 0, play.time + 1);
		ArmPose pose = new ArmPose();
		for (int t = 0; t < 60; t++) {
			play.tick();
			Vector3d claw = play.frame().toWorld(play.chain(0, pose).joint(N, new Vector3f()), new Vector3d());
			double far = claw.distance(x, y, z);
			closest = Math.min(closest, far);
			if (t == ArmMotion.DRAWN + ArmMotion.THROWN) {
				assertTrue(far < 0.35, "still " + far + " away");
				assertTrue(pose.anger > 0.7f, "its light is not red");
			}
		}
		assertTrue(closest < 0.3, "never closer than " + closest);
		assertTrue(pose.anger < 0.1f && pose.tip.y < 0f && pose.tip.z > -20f, "it did not come back: " + pose.tip);
	}

	@Test
	void theyHangWithoutEnergy() {
		play("limp", 0, (t, play, now, poses) -> {
			if (t < 45 || t > 105) return;
			for (int arm = 0; arm < ArmChain.ARMS; arm++) {
				assertTrue(poses[arm].glow < 0.1f, "lit at " + t);
				assertTrue(now[arm].joint(N, new Vector3f()).y > 15f, "arm " + arm + " is not on the ground at " + t);
			}
		});
	}

	@Test
	void everybodySeesTheSame() {
		OctopusPictures.Play a = new OctopusPictures.Play(), b = new OctopusPictures.Play();
		for (int t = 0; t < 400; t++) a.tick(); // here for long
		b.time = a.time - 60;                    // came just now
		for (int t = 0; t < 60; t++) b.tick();
		for (int arm = 0; arm < ArmChain.ARMS; arm++) assertEquals(0f, a.chain(arm, new ArmPose()).joint(N, new Vector3f()).distance(b.chain(arm, new ArmPose()).joint(N, new Vector3f())), 0.5f);
	}

	@Test
	void theBodyFrameComesBack() {
		BodyFrame frame = new BodyFrame().set(12.5, 64, -7.25, 137f, 0.8f, true);
		Vector3f at = new Vector3f(3f, -9f, 14f);
		Vector3d world = frame.toWorld(at, new Vector3d());
		assertEquals(0f, frame.toBody(world.x, world.y, world.z, new Vector3f()).distance(at), 1.0E-3f);
		// Looking to +z, what is behind is at -z, and the left at +x.
		assertTrue(new BodyFrame().set(0, 0, 0, 0f, 1f, false).toWorld(new Vector3f(0f, 0f, 16f), new Vector3d()).z < -0.9);
		assertTrue(new BodyFrame().set(0, 0, 0, 0f, 1f, false).toWorld(new Vector3f(16f, 0f, 0f), new Vector3d()).x > 0.9);
	}

	/** For tools/preview_octopus.py, see {@link OctopusPictures}. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_OCTOPUS_PICTURES", matches = "1")
	void pictures() throws IOException {
		OctopusPictures.write(Path.of("build", "octopus"));
	}
}
