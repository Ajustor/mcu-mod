package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.space.AsteroidPlan;
import com.mcumod.phases.phase3.space.Benatar;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The Benatar: found broken, repaired, flown, left, shot down, repaired again. */
final class ShipScenes extends HeroScenes {

	ShipScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	/** In a real world: the ship itself lies in its furrow, on free ground. */
	static void found(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		sp.getServer().runCommand("gamemode spectator @a");
		sp.getServer().runCommand("time set noon");
		for (int i = 0; i < 8; i++) {
			int from = i * 6000;
			var spot = sp.getServer().computeOnServer(s -> {
				var wreck = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
						.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id("benatar_wreck")));
				var found = s.overworld().getChunkSource().getGenerator().findNearestMapStructure(s.overworld(), net.minecraft.core.HolderSet.direct(wreck), new net.minecraft.core.BlockPos(from, 0, from), 100, false);
				if (found == null) return null;
				var middle = new net.minecraft.core.BlockPos((found.getFirst().getX() & ~15) + 8, 0, (found.getFirst().getZ() & ~15) + 8);
				s.overworld().getChunk(middle);
				return s.overworld().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, middle);
			});
			if (spot == null) continue;
			sp.getServer().runCommand("tp @a " + (spot.getX() + 0.5) + " " + (spot.getY() + 7) + " " + (spot.getZ() + 14) + " 180 25");
			String state = "none";
			for (int t = 0; t < 40 && state.equals("none"); t++) {
				ctx.waitTicks(10);
				state = sp.getServer().computeOnServer(s -> {
					var all = s.overworld().getEntities(Phase3Entities.BENATAR, e -> e.distanceToSqr(Vec3.atCenterOf(spot)) < 400);
					if (all.isEmpty() || all.getFirst().tickCount < 5) return "none";
					Benatar ship = all.getFirst();
					return all.size() + (ship.isWreck() ? " wreck" : " whole") + (s.overworld().noCollision(ship) ? " free" : " stuck") + " in " + s.overworld().getBiome(spot).getRegisteredName();
				});
			}
			ctx.waitTicks(30);
			ctx.takeScreenshot("found_" + i);
			McuMod.LOGGER.info("[check] {} a wreck found in the world: {}", state.startsWith("1 wreck free") ? "ok" : "FAIL", state);
		}
	}

	/** What each frame shows, to find out whether anything jumps when the world changes. */
	static final class Watch {
		static volatile boolean on;
		private static boolean sampled;
		static Vec3 last, lastStep;
		static float yaw, pitch;
		static net.minecraft.world.level.Level level;
		static CameraType view;
		static double jump, turn;
		static int frames, alone, loose, screens, crossings;
		static volatile long time;
		static long slowest, atCrossing;
		static String worst = "";

		/** While a frame takes long: what the game is doing. */
		private static void sample() {
			Thread render = Thread.currentThread();
			Thread watcher = new Thread(() -> {
				while (render.isAlive()) {
					try {
						Thread.sleep(60);
					} catch (InterruptedException e) {
						return;
					}
					if (!on || time == 0 || System.nanoTime() - time < 250_000_000L) continue;
					StringBuilder where = new StringBuilder();
					for (StackTraceElement at : render.getStackTrace()) {
						String name = at.getClassName();
						if (name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("net.fabricmc")) continue;
						where.append(name.substring(name.lastIndexOf('.') + 1)).append('.').append(at.getMethodName()).append(':').append(at.getLineNumber()).append(" < ");
						if (where.length() > 600) break;
					}
					McuMod.LOGGER.info("[slow] {} ms: {}", (System.nanoTime() - time) / 1000000, where);
				}
			}, "mcu slow frames");
			watcher.setDaemon(true);
			watcher.start();
		}

		static void register() {
			net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_MAIN.register(context -> {
				var mc = net.minecraft.client.Minecraft.getInstance();
				if (!on || mc.level == null || mc.player == null) return;
				if (!sampled) sample();
				sampled = true;
				var camera = context.levelState().cameraRenderState;
				Vec3 now = com.mcumod.client.render.SpaceView.from(mc.level, camera.pos);
				long clock = System.nanoTime();
				boolean crossed = level != null && level != mc.level;
				// Another view, chosen by the test itself.
				if (view != mc.options.getCameraType() && !crossed) last = lastStep = null;
				view = mc.options.getCameraType();
				if (last != null) {
					Vec3 step = now.subtract(last);
					// Frames do not last the same: what counts is a step far beyond the ones around it, and beyond one tick of flight.
					double off = step.length() - (crossed ? lastStep == null ? 5 : Math.max(lastStep.length() * 2 + 0.5, 2.3) : 5);
					if (off > jump) {
						jump = off;
						worst = String.format(java.util.Locale.ROOT, "%s after %s%s", step, lastStep, crossed ? " at the crossing" : "");
					}
					turn = Math.max(turn, Math.max(Math.abs(net.minecraft.util.Mth.wrapDegrees(camera.yRot - yaw)), Math.abs(camera.xRot - pitch)));
					if (crossed) {
						crossings++;
						atCrossing = Math.max(atCrossing, clock - time);
						McuMod.LOGGER.info("[crossing] step {} after {}, turned {} {}, {} ms", step, lastStep, camera.yRot - yaw, camera.xRot - pitch, (clock - time) / 1000000);
					}
					slowest = Math.max(slowest, clock - time);
					lastStep = step;
				}
				frames++;
				if (mc.player.getVehicle() instanceof Benatar ship) {
					// Where the seat is, compared to who sits in it, as both are drawn.
					float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
					double apart = mc.player.getPosition(part).distanceTo(ship.getPosition(part));
					if (apart > 3) {
						loose++;
						McuMod.LOGGER.info("[seat] {} apart, ship {} from {}, player {} from {}, stand-in {}", apart, ship.position(), new Vec3(ship.xo, ship.yo, ship.zo), mc.player.position(), new Vec3(mc.player.xo, mc.player.yo, mc.player.zo), ship.isStandIn());
					}
				} else if (alone++ == 0) McuMod.LOGGER.info("[seat] none at {}, {} ships here, passengers {}", mc.player.position(),
						java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false).filter(e -> e instanceof Benatar).map(e -> e.getId() + " " + e.position() + e.getPassengers()).toList(),
						mc.level.hasChunkAt(mc.player.blockPosition()));
				if (mc.gui.screen() != null) screens++;
				last = now;
				yaw = camera.yRot;
				pitch = camera.xRot;
				level = mc.level;
				time = clock;
			});
		}

		static void start() {
			last = lastStep = null;
			level = null;
			jump = turn = 0;
			frames = alone = loose = screens = crossings = 0;
			slowest = atCrossing = time = 0;
			worst = "";
			on = true;
		}
	}

	private boolean inSpace() {
		return ctx.computeOnClient(mc -> com.mcumod.phases.phase3.space.Space.isSpace(mc.level));
	}

	private Vec3 mine() {
		return ctx.computeOnClient(mc -> mc.player.getVehicle() == null ? Vec3.ZERO : mc.player.getVehicle().position());
	}

	private double speed() {
		return ctx.computeOnClient(mc -> mc.player.getVehicle() == null ? 0 : mc.player.getVehicle().getDeltaMovement().length());
	}

	private void seam(String which) {
		check(which + ": one world change, no screen (" + Watch.crossings + ", " + Watch.screens + " frames with one)", Watch.crossings == 1 && Watch.screens == 0);
		check(which + ": in one's seat in every frame (" + Watch.alone + " of " + Watch.frames + " without, " + Watch.loose + " beside it)", Watch.alone + Watch.loose == 0);
		check(which + ": nothing jumps (" + Watch.worst + ")", Watch.jump <= 0);
		check(which + ": the look stays (" + Watch.turn + ")", Watch.turn < 1);
		McuMod.LOGGER.info("[check] {} slowest frame {} ms, {} ms at the change, {} ticks in the stand-in", which, Watch.slowest / 1000000, Watch.atCrossing / 1000000, com.mcumod.client.render.ShipCrossing.waited());
		Watch.on = false;
	}

	/** From the ground to space and back, without letting go of the key. */
	void space() {
		Watch.register();
		if (System.getenv("MCU_EXTRA_MODS") != null) ctx.waitTicks(500); // some mods play a film on arrival, and hold the player still
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("time set noon");
		server(this::reset);
		command("gamemode survival @a");
		command("effect give @a minecraft:slow_falling 60 0 true"); // in a real world the ground may be far below
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(p -> {
			Benatar ship = new Benatar(Phase3Entities.BENATAR, p.level());
			ship.snapTo(60.5, 250, -10.5, 180, 0);
			p.level().addFreshEntity(ship);
			var wolf = EntityTypes.WOLF.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			wolf.snapTo(60.5, 250, -10.5);
			wolf.tame(p);
			p.level().addFreshEntity(wolf);
			p.snapTo(60.5, 251, -10.5, 180, 0);
			p.startRiding(ship);
			wolf.startRiding(ship);
		});
		ctx.waitTicks(5);
		check("aboard", aboard());
		camera(CameraType.THIRD_PERSON_BACK);
		look(180, -45);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keyJump);
		int shot = 0;
		double[] at = {330, 400, 450, 550, 650, 690};
		ctx.waitTicks(20);
		look(180, -25);
		ctx.waitTicks(2);
		Watch.start();
		double before = 0;
		for (int t = 0; t < 900 && !inSpace(); t++) {
			if (shot < at.length && mine().y > at[shot]) shot("b1_up_" + (int) at[shot++]);
			before = speed();
			ctx.waitTicks(1);
		}
		check("in space", inSpace());
		ctx.waitTicks(2); // nobody is seated before the first image
		double after = speed();
		shot("b2_space_0");
		check("as fast as before (" + before + ", " + after + ")", after > before * 0.9);
		ctx.waitTicks(30);
		seam("up");
		shot("b2_space_1");
		check("the wolf too", sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getVehicle() instanceof Benatar b && b.getPassengers().size() == 2));
		check("one ship in all", sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (var level : s.getAllLevels()) n += level.getEntities(Phase3Entities.BENATAR, e -> true).size();
			return n;
		}) == 1);
		ctx.getInput().releaseKey(options -> options.keyJump);
		look(180, 0);
		ctx.waitTicks(60);
		look(180, 25);
		shot("b3_away");
		look(0, 20);
		ctx.waitTicks(30);
		shot("b3_back");
		leave();
		check("nobody steps out up there", aboard());
		camera(CameraType.FIRST_PERSON);
		ctx.waitTicks(3);
		shot("b4_cabin");
		// Back, from the side: the ship is led above the planet, then in.
		Watch.start();
		shot = 0;
		double[] down = {690, 640, 580, 520, 430, 400, 370, 330, 260};
		double was = 0, landReady = -1, lowest = -1;
		Vec3 arrived = null;
		for (int t = 0; t < 1500 && (inSpace() || mine().y > 200); t++) {
			Vec3 v = mine();
			boolean out = inSpace();
			if (out) {
				float yaw = (float) Math.toDegrees(Math.atan2(v.x, -v.z)), pitch = Math.hypot(v.x, v.z) > 60 ? 5 : 70;
				ctx.runOnClient(mc -> {
					mc.player.setYRot(net.minecraft.util.Mth.approachDegrees(mc.player.getYRot(), yaw, 0.9f));
					mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), pitch, 0.9f));
				});
				was = speed();
				if (t % 60 == 0) shot("b5_in_" + t);
			} else {
				ctx.runOnClient(mc -> mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), 60, 0.9f)));
				if (arrived == null) arrived = v;
				if (v.y < 540) camera(CameraType.THIRD_PERSON_BACK);
				if (landReady < 0 && ctx.computeOnClient(mc -> com.mcumod.client.render.SpaceView.waited()) >= 0) landReady = v.y;
				if (lowest < 0 && ctx.computeOnClient(mc -> com.mcumod.client.render.SpaceView.hidden()) < 0.99f) lowest = v.y;
			}
			if (!out && shot < down.length && v.y < down[shot]) {
				if (shot == 0) check("as fast as before (" + was + ", " + speed() + ")", speed() > was * 0.6);
				shot("b6_down_" + (int) down[shot++]);
			}
			ctx.waitTicks(1);
		}
		check("home again (" + mine() + ")", !inSpace() && mine().y > 100 && arrived != null && arrived.distanceTo(new Vec3(mine().x, arrived.y, mine().z)) < 400);
		McuMod.LOGGER.info("[check] the ground was ready after {} ms, at {}; it shows from {} down", ctx.computeOnClient(mc -> com.mcumod.client.render.SpaceView.waited()), landReady, lowest);
		check("nothing unfinished is ever seen", lowest > 0 && landReady >= lowest);
		seam("down");
		shot("b7_home");
		ctx.getInput().releaseKey(options -> options.keyUp);
		camera(CameraType.FIRST_PERSON);
	}

	/** Seats the player in a new ship, in space. */
	private void aloft(Vec3 at, float yaw, float pitch) {
		server(p -> {
			var space = p.level().getServer().getLevel(com.mcumod.phases.phase3.space.Space.KEY);
			p.teleport(new net.minecraft.world.level.portal.TeleportTransition(space, at, Vec3.ZERO, yaw, pitch, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
		});
		ctx.waitTicks(30);
		server(p -> {
			Benatar ship = new Benatar(Phase3Entities.BENATAR, p.level());
			ship.snapTo(at.x, at.y, at.z, yaw, 0);
			p.level().addFreshEntity(ship);
			p.startRiding(ship);
		});
		ctx.waitTicks(10);
		look(yaw, pitch);
		ctx.waitTicks(20);
	}

	private static float yawTo(double x, double z) {
		return (float) Math.toDegrees(Math.atan2(-x, z));
	}

	private net.minecraft.resources.Identifier world() {
		return ctx.computeOnClient(mc -> mc.level.dimension().identifier());
	}

	/** Every planet from afar, a jump, then down to one of them and up again. {@code MCU_PART} says which. */
	void planets() {
		String part = System.getenv().getOrDefault("MCU_PART", "vormir");
		var goal = com.mcumod.phases.phase3.space.Planet.valueOf(part.toUpperCase(java.util.Locale.ROOT));
		Watch.register();
		if (System.getenv("MCU_EXTRA_MODS") != null) ctx.waitTicks(500);
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		camera(CameraType.THIRD_PERSON_BACK);
		aloft(new Vec3(-150, 90, -480), yawTo(goal.x + 150, goal.z + 480), 0);
		shot("a0_" + part + "_far");
		// The jump.
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(30);
		shot("a1_dust");
		ctx.getInput().holdKey(options -> options.keySprint);
		Vec3 before = mine();
		ctx.waitTicks(24);
		shot("a2_jump");
		ctx.waitTicks(16);
		shot("a3_jump");
		ctx.getInput().releaseKey(options -> options.keySprint);
		ctx.waitTicks(16);
		shot("a4_out");
		check("jumped (" + before + ", " + mine() + ")", mine().distanceTo(before) > 1500 && aboard());
		ctx.waitTicks(20);
		shot("a5_near");
		// The way in: nose at the planet, then over it and down.
		Watch.start();
		boolean open = !goal.hasAir();
		int shot = 0;
		String there = goal.world == null ? "" : goal.world;
		double[] down = {690, 640, 560, 480, 430, 390, 350, 300, 240, 180};
		for (int t = 0; t < (goal.world == null ? 260 : 1400); t++) {
			Vec3 v = mine();
			boolean out = inSpace();
			double dx = goal.x - v.x, dz = goal.z - v.z;
			if (out) {
				float yaw = yawTo(dx, dz), pitch = open ? (float) Math.clamp((v.y - goal.y - 25) * 0.4, -30, 30) : Math.hypot(dx, dz) > 60 ? 5 : 70;
				ctx.runOnClient(mc -> {
					mc.player.setYRot(net.minecraft.util.Mth.approachDegrees(mc.player.getYRot(), yaw, 0.9f));
					mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), pitch, 0.9f));
				});
				if (t % 50 == 0) shot("b1_in_" + t);
			} else if (open) {
				double far = Math.hypot(v.x, v.z);
				if (shot < 8 && far < 285 - shot * 18) shot("b2_open_" + (int) far + "_" + shot++);
				if (far < 165) break;
			} else {
				ctx.runOnClient(mc -> mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), 40, 0.9f)));
				if (shot < down.length && v.y < down[shot]) shot("b2_down_" + (int) down[shot++]);
				if (v.y < 170) break;
			}
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		if (goal.world == null) {
			double far = goal.from(mine().x, mine().y, mine().z).length();
			check("not into it (" + far + ")", inSpace() && far > 180);
			shot("b3_over");
			camera(CameraType.FIRST_PERSON);
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		check("there (" + world() + " " + mine() + ")", world().toString().equals(there));
		seam("in");
		ctx.waitTicks(40);
		shot("b3_there");
		// And away again.
		look(open ? yawTo(mine().x, mine().z) : 180, open ? 0 : -40);
		Watch.start();
		ctx.getInput().holdKey(options -> options.keyUp);
		if (!open) ctx.getInput().holdKey(options -> options.keyJump);
		for (int t = 0; t < 900 && !inSpace(); t++) {
			if (t % 60 == 0) shot("b4_up_" + t);
			ctx.waitTicks(1);
		}
		ctx.waitTicks(30);
		check("in space again", inSpace());
		seam("out");
		shot("b5_space");
		ctx.getInput().releaseKey(options -> options.keyJump);
		ctx.getInput().releaseKey(options -> options.keyUp);
		camera(CameraType.FIRST_PERSON);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void wear(com.mcumod.core.suit.SuitDefinition suit) {
		server(p -> {
			for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
				p.setItemSlot(slot, ItemStack.EMPTY);
			}
			if (suit != null) for (var piece : suit.pieces()) {
				p.setItemSlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece), new ItemStack(com.mcumod.phases.phase1.item.Phase1Items.piece(suit, piece)));
			}
			p.setHealth(p.getMaxHealth());
			p.setAirSupply(p.getMaxAirSupply());
		});
	}

	private <T> T me(Function<net.minecraft.server.level.ServerPlayer, T> read) {
		return sp.getServer().computeOnServer(s -> read.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	/** So many ticks outside: health and breath lost. */
	private String outside(int ticks) {
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.setAirSupply(p.getMaxAirSupply());
		});
		ctx.waitTicks(ticks);
		return me(p -> (p.getHealth() < p.getMaxHealth() - 0.01f ? "hurt" : p.getAirSupply() < p.getMaxAirSupply() ? "breathless" : "well"));
	}

	private static AsteroidPlan.Rock rock(java.util.function.Predicate<AsteroidPlan.Rock> which) {
		double far = 400;
		return AsteroidPlan.rocks(AsteroidPlan.FIELD_X - far, AsteroidPlan.FIELD_Z - far, AsteroidPlan.FIELD_X + far, AsteroidPlan.FIELD_Z + far).stream()
				.filter(r -> r.boulder() == null && r.radius() > 14 && which.test(r)).min(java.util.Comparator.comparingDouble(AsteroidPlan.Rock::y)).orElseThrow();
	}

	/** Out of the ship: who can breathe, the bottles, the compressor, an asteroid and what one digs out of it. */
	void vacuum() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		server(this::reset);
		command("gamemode survival @a");
		var rock = rock(AsteroidPlan.Rock::vibranium);
		// Beside a rock that holds vibranium, a good way off.
		Vec3 start = new Vec3(rock.x(), rock.y(), rock.z() + rock.radius() + 200);
		while (AsteroidPlan.clear(start.x, start.y, start.z, new com.mcumod.phases.phase3.space.ShipFlight.Motion(0, 0, 1), 9, 20) < 20) start = start.add(0, 0, 12);
		camera(CameraType.THIRD_PERSON_BACK);
		aloft(start, 180, 0);
		ctx.waitTicks(60);
		shot("a0_field");
		int rocks = ctx.computeOnClient(mc -> com.mcumod.client.render.AsteroidSky.count());
		McuMod.LOGGER.info("[check] rocks in the sky: {}", rocks);
		check("the far asteroids are drawn", rocks > 20);
		camera(CameraType.FIRST_PERSON);
		look(200, -5);
		ctx.waitTicks(5);
		shot("a1_field_first");
		// Full speed at it: the ship stops by itself.
		look(180, 0);
		camera(CameraType.THIRD_PERSON_BACK);
		ctx.getInput().holdKey(options -> options.keyUp);
		double nearest = 1e9;
		float hull = me(p -> ((Benatar) p.getVehicle()).hull());
		for (int t = 0; t < 260; t++) {
			Vec3 v = mine();
			nearest = Math.min(nearest, v.distanceTo(new Vec3(rock.x(), rock.y(), rock.z())) - rock.radius());
			if (t % 40 == 0) shot("a2_in_" + t);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(20);
		shot("a3_alongside");
		check("alongside, " + nearest + " from it, slow (" + speed() + ")", nearest < 25);
		check("no scratch", me(p -> ((Benatar) p.getVehicle()).hull()) >= hull);
		// Nothing to breathe with: one stays aboard.
		leave();
		check("nobody steps out without air", aboard());
		shot("b0_no_air");
		// A suit without bottles is no better, then one is plugged in with the real key.
		wear(com.mcumod.phases.phase3.item.Phase3Suits.SPACE_SUIT);
		leave();
		check("nor in a suit without bottles", aboard());
		server(p -> {
			p.getInventory().setItem(0, com.mcumod.phases.phase3.space.Oxygen.bottle(3000));
			p.getInventory().setItem(1, com.mcumod.phases.phase3.space.Oxygen.bottle(6000));
			p.getInventory().setItem(2, new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
		});
		look(180, -60);
		ctx.waitTicks(5);
		press(options -> options.keyUse);
		hold(1);
		ctx.waitTicks(4);
		press(options -> options.keyUse);
		check("both bottles are plugged in (" + tanks() + ")", tanks().size() == 2);
		camera(CameraType.FIRST_PERSON);
		look(180, 5);
		ctx.waitTicks(4);
		shot("b1_oxygen_aboard");
		int was = left();
		ctx.waitTicks(60);
		check("the ship fills them (" + was + ", " + left() + ")", left() > was);
		// Out, afloat, for longer than the game lets anybody hover.
		leave();
		check("out", !aboard());
		camera(CameraType.THIRD_PERSON_FRONT);
		ctx.waitTicks(20);
		shot("b2_out");
		Vec3 rest = me(net.minecraft.world.entity.Entity::position);
		was = left();
		String how = outside(130);
		check("well in the suit (" + how + ")", how.equals("well"));
		Vec3 later = me(net.minecraft.world.entity.Entity::position);
		check("afloat (" + rest + ", " + later + ")", later.distanceTo(rest) < 2 && inSpace());
		check("it uses oxygen (" + was + ", " + left() + ")", was - left() >= 100 && was - left() <= 180);
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(options -> options.keyJump);
		double up = me(net.minecraft.world.entity.Entity::getY) - later.y;
		check("the jets lift one up (" + up + ")", up > 2);
		hold(2);
		var vein = new net.minecraft.core.BlockPos[1];
		// To the vein: the first block of vibranium that shows.
		server(p -> {
			for (int r = (int) rock.radius() + 1; r > 0; r--) for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
				if (Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) != r) continue;
				var pos = net.minecraft.core.BlockPos.containing(rock.x() + x, rock.y() + y, rock.z() + z);
				if (!p.level().getBlockState(pos).is(com.mcumod.phases.phase3.space.SpaceBlocks.VIBRANIUM_ORE)) continue;
				Vec3 out = new Vec3(x, y, z).normalize();
				Vec3 eye = Vec3.atCenterOf(pos).add(out.scale(3));
				for (int step = 1; step < 4; step++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 2; b++) for (int c = -1; c <= 1; c++) {
					var clear = net.minecraft.core.BlockPos.containing(Vec3.atCenterOf(pos).add(out.scale(step))).offset(a, b, c);
					if (!clear.equals(pos)) p.level().removeBlock(clear, false);
				}
				p.teleportTo(eye.x, eye.y - p.getEyeHeight(), eye.z);
				vein[0] = pos;
				return;
			}
		});
		camera(CameraType.FIRST_PERSON);
		ctx.waitTicks(30);
		face(vein[0]);
		ctx.waitTicks(5);
		shot("c0_vein");
		boolean metal = ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).is(com.mcumod.phases.phase3.space.SpaceBlocks.VIBRANIUM_ORE));
		check("vibranium before one's eyes", metal);
		ctx.getInput().holdKey(options -> options.keyAttack);
		boolean dug = false;
		for (int t = 0; t < 700 && !dug; t++) {
			ctx.waitTicks(1);
			dug = me(p -> p.getInventory().contains(s -> s.is(com.mcumod.phases.phase1.item.Phase1Items.RAW_VIBRANIUM))
					|| !p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(8), e -> e.getItem().is(com.mcumod.phases.phase1.item.Phase1Items.RAW_VIBRANIUM)).isEmpty());
		}
		ctx.getInput().releaseKey(options -> options.keyAttack);
		check("vibranium dug out of an asteroid", dug);
		check("what floats does not fall", me(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(12)).stream().allMatch(net.minecraft.world.entity.Entity::isNoGravity)));
		shot("c1_dug");
		// Who else holds out there.
		server(p -> p.getInventory().clearContent());
		for (var suit : List.of(com.mcumod.phases.phase3.item.Phase3Suits.MARK_39, com.mcumod.phases.phase3.item.Phase3Suits.MARK_50)) {
			wear(suit);
			String then = outside(100);
			check(suit.id() + " is airtight (" + then + ")", then.equals("well"));
			camera(CameraType.THIRD_PERSON_FRONT);
			ctx.waitTicks(4);
			shot("d0_" + suit.id());
		}
		wear(com.mcumod.phases.phase1.item.Phase1Suits.MARK_III);
		how = outside(40);
		check("the Mark 3 is not (" + how + ")", how.equals("breathless"));
		wear(null);
		server(p -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.FACE, masked(600)));
		how = outside(40);
		check("the mask is enough (" + how + ")", how.equals("well"));
		shot("d1_mask");
		check("it is used up too", me(p -> com.mcumod.phases.phase3.space.Oxygen.left(com.mcumod.phases.phase3.space.Oxygen.source(p))) < 600);
		// In the screen of the equipment, a right click plugs a bottle into the mask, another takes it out.
		String clicks = me(p -> {
			com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.FACE, masked(0));
			com.mcumod.phases.phase2.gear.Gear.open(p);
			var menu = p.containerMenu;
			int face = com.mcumod.phases.phase2.gear.GearSlot.FACE.ordinal();
			menu.setCarried(com.mcumod.phases.phase3.space.Oxygen.bottle(4000));
			menu.clicked(face, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
			int in = com.mcumod.phases.phase3.space.Oxygen.left(com.mcumod.phases.phase3.space.Oxygen.source(p)), other = menu.getCarried().getOrDefault(com.mcumod.phases.phase3.space.Oxygen.LEFT, -1);
			menu.setCarried(ItemStack.EMPTY);
			menu.clicked(face, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
			int out = menu.getCarried().getOrDefault(com.mcumod.phases.phase3.space.Oxygen.LEFT, -1), after = com.mcumod.phases.phase3.space.Oxygen.left(com.mcumod.phases.phase3.space.Oxygen.source(p));
			menu.setCarried(ItemStack.EMPTY);
			p.closeContainer();
			return in + " " + other + " " + out + " " + after;
		});
		check("bottles go in and out of the mask with a click (" + clicks + ")", clicks.equals("4000 0 4000 0"));
		hold(0);
		// The compressor, in the void: ice first.
		var spot = me(p -> p.blockPosition().offset(0, 0, 2));
		server(p -> {
			com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.FACE, masked(6000));
			p.level().setBlockAndUpdate(spot, com.mcumod.phases.phase3.space.SpaceBlocks.COMPRESSOR.defaultBlockState());
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(spot));
			p.getInventory().setItem(0, com.mcumod.phases.phase3.space.Oxygen.bottle(0));
			p.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.PACKED_ICE, 2));
		});
		camera(CameraType.FIRST_PERSON);
		ctx.waitTicks(10);
		face(spot);
		ctx.waitTicks(4);
		press(options -> options.keyUse);
		ctx.waitTicks(20);
		check("it does nothing without ice", running(spot).equals("1 false"));
		shot("e0_compressor");
		hold(1);
		ctx.waitTicks(4);
		press(options -> options.keyUse);
		ctx.waitTicks(20);
		check("with ice it runs (" + running(spot) + ")", running(spot).equals("1 true"));
		shot("e1_running");
		ctx.waitTicks(610);
		check("and stops once full (" + running(spot) + ")", running(spot).equals("1 false"));
		hold(5);
		ctx.waitTicks(4);
		press(options -> options.keyUse);
		check("a full bottle comes out", me(p -> p.getInventory().contains(s -> s.is(com.mcumod.phases.phase3.item.Phase3Items.OXYGEN_TANK) && s.getOrDefault(com.mcumod.phases.phase3.space.Oxygen.LEFT, 0) == 6000)));
		// Nothing left: it hurts, after a while.
		server(p -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.FACE, ItemStack.EMPTY));
		how = outside(120);
		check("eight seconds of breath (" + how + ")", how.equals("breathless"));
		ctx.waitTicks(70);
		shot("f0_suffocating");
		check("then it kills", me(p -> p.getHealth() < p.getMaxHealth()));
		// Back in the overworld the breath comes back.
		server(p -> p.teleport(new net.minecraft.world.level.portal.TeleportTransition(p.level().getServer().overworld(), new Vec3(60.5, y + 1, 0.5), Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING)));
		ctx.waitTicks(120);
		check("one breathes again, and weighs again", me(p -> p.getAirSupply() == p.getMaxAirSupply() && p.onGround()));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void hold(int slot) {
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
		ctx.waitTicks(3);
	}

	private void face(net.minecraft.core.BlockPos pos) {
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos)));
	}

	private static ItemStack masked(int oxygen) {
		ItemStack mask = new ItemStack(com.mcumod.phases.phase1.item.Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.SPACE_MASK, com.mcumod.core.suit.SuitPiece.HELMET));
		mask.set(com.mcumod.phases.phase3.space.Oxygen.TANKS, List.of(oxygen));
		return mask;
	}

	private String running(net.minecraft.core.BlockPos pos) {
		return me(p -> {
			var state = p.level().getBlockState(pos);
			return state.hasProperty(com.mcumod.phases.phase3.space.OxygenCompressorBlock.BOTTLES)
					? state.getValue(com.mcumod.phases.phase3.space.OxygenCompressorBlock.BOTTLES) + " " + state.getValue(com.mcumod.phases.phase3.space.OxygenCompressorBlock.RUNNING) : "gone";
		});
	}

	private List<Integer> tanks() {
		return me(p -> com.mcumod.phases.phase3.space.Oxygen.tanks(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)));
	}

	private int left() {
		return tanks().stream().mapToInt(i -> i).sum();
	}

	private void press(Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(6);
	}

	private <T> T ship(Function<Benatar, T> read, T none) {
		return sp.getServer().computeOnServer(s -> {
			var all = s.overworld().getEntities(Phase3Entities.BENATAR, e -> true);
			return all.isEmpty() ? none : read.apply(all.getFirst());
		});
	}

	private int ships() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase3Entities.BENATAR, e -> true).size());
	}

	private Vec3 at() {
		return ship(Benatar::position, null);
	}

	private String describe() {
		Vec3 at = at();
		return at == null ? "none" : ship(s -> (s.isWreck() ? "wreck" : "whole") + " " + (int) s.hull() + " with " + s.getPassengers().size(), "") + String.format(java.util.Locale.ROOT, " at %.1f %.1f %.1f", at.x, at.y, at.z);
	}

	private boolean aboard() {
		return test(Benatar::carries);
	}

	/** Stands beside it, looks at it and uses it, with the real key. */
	private void use() {
		Vec3 at = at();
		command("tp @a " + (at.x + 4) + " " + at.y + " " + at.z + " 90 5");
		ctx.waitTicks(6);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(8);
	}

	private void leave() {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
	}

	private void look(float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
		});
	}

	private void camera(CameraType type) {
		ctx.runOnClient(mc -> mc.options.setCameraType(type));
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		server(this::reset);
		command("gamemode survival @a");
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(p -> {
			Benatar ship = Benatar.wreck(p.level());
			ship.snapTo(60.5, y, -10.5, 30, 0);
			p.level().addFreshEntity(ship);
		});
		ctx.waitTicks(30);
		view(CameraType.FIRST_PERSON, 180, 5);
		shot("a1_wreck");
		use();
		check("a wreck takes nobody", !aboard());
		server(p -> {
			p.getInventory().add(new ItemStack(Phase1Items.TITANIUM_INGOT, 20));
			p.getInventory().add(new ItemStack(Phase1Items.PALLADIUM_INGOT, 4));
		});
		use();
		shot("a2_bill");
		check("nothing taken while a part is missing", ship(Benatar::isWreck, false) && test(p -> p.getInventory().countItem(Phase1Items.TITANIUM_INGOT) == 20 && p.getInventory().countItem(Phase1Items.PALLADIUM_INGOT) == 4));
		server(p -> p.getInventory().add(new ItemStack(Phase1Items.ARC_REACTOR)));
		use();
		check("repaired, for what it costs", !ship(Benatar::isWreck, true) && test(p -> p.getInventory().countItem(Phase1Items.TITANIUM_INGOT) == 4
				&& p.getInventory().countItem(Phase1Items.PALLADIUM_INGOT) == 0 && p.getInventory().countItem(Phase1Items.ARC_REACTOR) == 0));
		int n = 0;
		for (int[] from : new int[][]{{0, 11}, {9, 8}, {11, 0}, {8, -10}}) {
			Vec3 at = at();
			float turn = (float) Math.toDegrees(Math.atan2(from[0], -from[1]));
			command("tp @a " + (at.x + from[0]) + " " + (y + 2) + " " + (at.z + from[1]) + " " + turn + " 8");
			ctx.waitTicks(3);
			shot("a3_whole_" + n++);
			ctx.waitTicks(4);
		}

		// Aboard, with one's pets; the one told to sit stays.
		Vec3 park = at();
		command("summon minecraft:wolf " + (park.x + 4) + " " + y + " " + (park.z + 2));
		command("summon minecraft:wolf " + (park.x + 4) + " " + y + " " + (park.z - 3));
		ctx.waitTicks(4);
		server(p -> {
			var wolves = p.level().getEntities(EntityTypes.WOLF, w -> true);
			wolves.forEach(w -> w.tame(p));
			wolves.getLast().setOrderedToSit(true);
		});
		use();
		check("aboard with the wolf that may come (" + describe() + ")", aboard() && ship(s -> s.getPassengers().size(), 0) == 2);
		check("whoever sits down faces the bow", ctx.computeOnClient(mc -> Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - mc.player.getVehicle().getYRot())) < 5));
		float seatedHealth = ownHealth();
		camera(CameraType.FIRST_PERSON);
		look(30, 5);
		ctx.waitTicks(20);
		shot("a4_cabin");
		look(110, 15);
		ctx.waitTicks(3);
		shot("a4_cabin_side");
		look(30, -8);
		server(p -> HeroPowers.grantPath(p, "hulk"));
		tap(InputConstants.KEY_R, 5);
		check("no power from the seat", aboard() && !transformed());

		Vec3 from = at();
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(options -> options.keyJump);
		check("it climbs (" + describe() + ")", at().y > from.y + 6);
		camera(CameraType.THIRD_PERSON_BACK);
		look(180, -12);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(12);
		shot("a5_turning");
		ctx.waitTicks(40);
		shot("a6_flying");
		Vec3 fast = at();
		ctx.waitTicks(20);
		double speed = at().distanceTo(fast) / 20;
		check("fast (" + speed + " blocks a tick)", speed > 1.5);
		check("where one looks", Math.abs(at().x - fast.x) < 3 && at().z < fast.z - 20);
		camera(CameraType.FIRST_PERSON);
		ctx.waitTicks(10);
		shot("a7_pilot");
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(60);
		Vec3 still = at();
		ctx.waitTicks(20);
		check("it hovers (" + still.distanceTo(at()) + ")", still.distanceTo(at()) < 0.3 && at().y > y + 10);
		check("both games agree", ctx.computeOnClient(mc -> mc.player.getVehicle().position()).distanceTo(at()) < 0.2);

		check("nothing hurts whoever is seated", ownHealth() >= seatedHealth);

		// Out in the air: nobody dies, the ship comes down by itself with the wolf, who then gets out.
		double high = at().y;
		float healthy = ownHealth();
		leave();
		check("out in the air", !aboard());
		check("on the ground, unhurt", until(600, () -> test(p -> p.onGround())) && ownHealth() >= healthy);
		check("the ship lands by itself (" + describe() + ")", until(600, () -> ship(s -> s.onGround(), false)) && at().y < high - 5);
		check("the wolf gets out, alive", until(60, () -> ship(s -> s.getPassengers().isEmpty(), false)) && test(p -> p.level().getEntities(EntityTypes.WOLF, w -> w.isAlive() && !w.isPassenger()).size() >= 1));

		// Left far away: it is there when one comes back.
		String before = describe();
		Vec3 left = at();
		for (int round = 0; round < 2; round++) {
			command("tp @a ~3000 ~60 ~");
			boolean gone = until(500, () -> ships() == 0);
			command("tp @a " + (left.x + 4) + " " + (left.y + 1) + " " + left.z + " 90 5");
			until(300, () -> ships() > 0);
			ctx.waitTicks(10);
			check("left (" + gone + ") and found as it was (" + before + ", now " + describe() + ")", gone && ships() == 1 && before.equals(describe()));
		}

		// Its hull.
		server(p -> {
			Benatar ship = p.level().getEntities(Phase3Entities.BENATAR, e -> true).getFirst();
			ship.hurtServer(p.level(), p.level().damageSources().generic(), 100);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.TITANIUM_INGOT, 4));
		});
		use();
		check("an ingot mends it (" + describe() + ")", ship(Benatar::hull, 0f) == 260f && !aboard() && test(p -> p.getMainHandItem().getCount() == 3));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		server(p -> p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(1.7));
		ctx.waitTicks(5);
		use();
		check("a giant does not fit", !aboard());
		server(p -> p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(1));
		ctx.waitTicks(5);
		server(p -> dress(p, Phase1Suits.MARK_III));
		use();
		check("aboard in armour", aboard());
		camera(CameraType.THIRD_PERSON_FRONT);
		ctx.waitTicks(5);
		shot("a8_front");
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(40);
		ctx.getInput().releaseKey(options -> options.keyJump);
		camera(CameraType.FIRST_PERSON);
		server(p -> p.getVehicle().hurtServer(p.level(), p.level().damageSources().generic(), 1000));
		ctx.waitTicks(5);
		check("shot down: a wreck again, empty (" + describe() + ")", ship(Benatar::isWreck, false) && !aboard() && ships() == 1);
		check("it falls to the ground", until(200, () -> ship(s -> s.onGround(), false)));
		check("its pilot lives", until(300, () -> test(p -> p.onGround())) && test(p -> p.isAlive() && p.getHealth() >= healthy - 0.5f));
		use();
		check("still to be repaired", !aboard() && ship(Benatar::isWreck, false));

		// Where it is found.
		command("tp @a 400.5 " + y + " 0.5 180 10");
		ctx.waitTicks(40);
		command("place feature mcu:benatar_wreck 400 " + y + " -14");
		ctx.waitTicks(30);
		shot("a9_found");
		command("tp @a 400.5 " + (y + 18) + " 8.5 180 45");
		command("effect give @a minecraft:levitation 20 255 true");
		ctx.waitTicks(4);
		shot("a9_found_above");
		check("a wreck lies there", ships() >= 1);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}
}
