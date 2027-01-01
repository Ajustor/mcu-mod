package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.space.AsteroidPlan;
import com.mcumod.phases.phase3.space.Benatar;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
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
		/**
		 * How fast the view went on while the world changed, against the pace the ship had: from the last image of the one to the first of the other that is a
		 * tick or more later. A hitch there is over in one image, and the ship itself shows nothing of it.
		 */
		static double onward;
		/** The ticks between those two images, and in how many of them the ship they were in no longer flew: that one carries the view until the other is shown. */
		static int between, moored;
		private static Benatar flown;
		private static int flownAt;
		private static final java.util.ArrayDeque<Vec3> STEPS = new java.util.ArrayDeque<>();
		private static Vec3 heading;
		private static double covered, during;
		private static boolean upright;
		/** In ticks of the game: when the last frame was, and how long it lasted. */
		private static double then, lastLasted;
		/** What a tick covered lately, up to the frame before the last. */
		private static double pace;
		/** Ticks in which the ship is followed after it has changed worlds: whoever flies it does not slow down before that. */
		private static final int FOLLOWED = 10;
		/** What the ship covered in each tick: the last ones before it changes worlds, then the first ones after. */
		private static final java.util.ArrayDeque<Vec3> MOVES = new java.util.ArrayDeque<>();
		/** Where it was at the end of the last tick; nothing as long as no image has shown it in the new world: it is put in its place just before the first one. */
		private static Vec3 shipAt;
		private static net.minecraft.world.level.Level shipIn;
		private static int followed;
		/** The way it went just before. */
		private static Vec3 way;
		private static int slow;
		/**
		 * How fast it went just before, the most ticks in a row around the change in which it all but stood still, how many went backwards, and what
		 * it covered in each. One slow tick is allowed: a passenger's ship goes on by itself until the server says where it is, and when it went a little further
		 * than that, it waits for the server to catch up. Two in a row are a ship that stops, and leaps afterwards.
		 */
		static double fast;
		static int still, back;
		static String moves = "";
		private static int ticks;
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

		private static boolean watching;

		static void register() {
			if (watching) return;
			watching = true;
			net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
				ticks++;
				if (on && flown != null && level == flown.level() && mc.level != level) {
					between++;
					if (flown.tickCount == flownAt) moored++;
				}
				if (on && mc.level == level && mc.player != null && mc.player.getVehicle() instanceof Benatar ship) flown = ship;
				if (flown != null) flownAt = flown.tickCount;
				if (on && mc.player != null && mc.player.getVehicle() instanceof Benatar ship) follow(ship);
			});
			net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_MAIN.register(context -> {
				var mc = net.minecraft.client.Minecraft.getInstance();
				if (!on || mc.level == null || mc.player == null) return;
				if (!sampled) sample();
				sampled = true;
				var camera = context.levelState().cameraRenderState;
				Vec3 now = com.mcumod.client.render.SpaceView.from(mc.level, camera.pos);
				long clock = System.nanoTime();
				double moment = ticks + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
				boolean crossed = level != null && level != mc.level;
				// Another view, chosen by the test itself.
				if (view != mc.options.getCameraType() && !crossed) last = lastStep = null;
				view = mc.options.getCameraType();
				if (last != null) {
					Vec3 step = now.subtract(last);
					// Frames do not last the same: what counts is a step far beyond the ones around it, and beyond one tick of flight.
					// A frame that lasted several ticks shows as many of them at once.
					double lasted = moment - then, longer = Math.max(1, lasted);
					double most = crossed && lastStep != null ? Math.max(lastStep.length() * Math.max(1, lasted / Math.max(lastLasted, 0.05)) * 2 + 0.5, 2.3 * longer) : 5 * longer;
					// Somebody else steers, and word of it came late: this frame makes up for what the one before it lacked, and for no more.
					if (lastStep != null) most += Math.max(0, pace * lastLasted - lastStep.length());
					double off = step.length() - most;
					if (off > jump) {
						jump = off;
						worst = String.format(java.util.Locale.ROOT, "%s in %.2f ticks after %s in %.2f, at %.1f a tick%s", step, lasted, lastStep, lastLasted, pace, crossed ? " at the crossing" : "");
					}
					turn = Math.max(turn, Math.max(Math.abs(net.minecraft.util.Mth.wrapDegrees(camera.yRot - yaw)), Math.abs(camera.xRot - pitch)));
					if (crossed) {
						heading = STEPS.stream().reduce(Vec3.ZERO, Vec3::add).normalize();
						// Above a planet with air, the view from space only follows the height of the ship: where it goes over the ground is not to be seen from there.
						upright = com.mcumod.phases.phase3.space.Space.hasAir(level) || com.mcumod.phases.phase3.space.Space.hasAir(mc.level);
						// Coming in it is the other way round: one goes on towards the planet, from wherever that was.
						upright &= com.mcumod.phases.phase3.space.Space.isSpace(mc.level);
						if (upright) heading = new Vec3(0, Math.signum(heading.y), 0);
						covered = during = 0;
					}
					if (heading != null) {
						covered += step.dot(heading);
						during += lasted;
						if (during >= 1) {
							double before = MOVES.stream().mapToDouble(one -> upright ? Math.abs(one.y) : one.length()).max().orElse(1);
							// A ship that arrives all but level goes down by less than the camera sways: its height says nothing of a hitch.
							onward = upright && before < 1 ? Double.NaN : covered / during / before;
							McuMod.LOGGER.info("[crossing] the view goes on by {} in {} ticks, {} of the pace", covered, during, onward);
							heading = null;
						}
					}
					STEPS.addLast(step);
					if (STEPS.size() > 6) STEPS.removeFirst();
					if (crossed) {
						crossings++;
						atCrossing = Math.max(atCrossing, clock - time);
						McuMod.LOGGER.info("[crossing] step {} after {}, turned {} {}, {} ms", step, lastStep, camera.yRot - yaw, camera.xRot - pitch, (clock - time) / 1000000);
					}
					slowest = Math.max(slowest, clock - time);
					if (lastStep != null && lastLasted > 0.05) pace += (lastStep.length() / lastLasted - pace) * 0.2;
					lastStep = step;
					lastLasted = lasted;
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
				then = moment;
				yaw = camera.yRot;
				pitch = camera.xRot;
				level = mc.level;
				time = clock;
			});
		}

		/** Once a tick: whether the ship goes on while it changes worlds, for whoever is aboard. */
		private static void follow(Benatar ship) {
			boolean changed = shipIn != null && shipIn != ship.level();
			if (changed) {
				// What it did just before counts too: it may have stopped before it left.
				for (Vec3 one : MOVES) if (one.length() > fast) {
					fast = one.length();
					way = one;
				}
				for (Vec3 one : MOVES) stood(one);
				moves += " |";
				followed = FOLLOWED;
			} else if (shipAt != null) {
				Vec3 moved = ship.position().subtract(shipAt);
				if (followed > 0) {
					followed--;
					stood(moved);
				}
				MOVES.addLast(moved);
				if (MOVES.size() > 4) MOVES.removeFirst();
			}
			shipIn = ship.level();
			shipAt = level == null || level == shipIn ? ship.position() : null;
		}

		private static void stood(Vec3 moved) {
			boolean backwards = way != null && moved.dot(way) < 0;
			slow = moved.length() < fast * 0.1 ? slow + 1 : 0;
			still = Math.max(still, slow);
			if (backwards) back++;
			moves += String.format(java.util.Locale.ROOT, " %.1f", backwards ? -moved.length() : moved.length());
		}

		/** Whether it went on through the change of world, and was going fast enough for that to mean something. */
		static boolean wentOn() {
			return wentOn(1);
		}

		static boolean wentOn(double pace) {
			return fast > pace && still < 2 && back == 0;
		}

		/** Whether the view did too. There may be no pace to compare with: a passenger's ship may have stopped before that, on a bad line, or its height hardly changes. */
		static boolean carried() {
			return moored == 0 && !(onward <= 0);
		}

		static String carrying() {
			return String.format(java.util.Locale.ROOT, "%.2f of its pace, the ship stood still in %d ticks of %d", onward, moored, between);
		}

		static void start() {
			MOVES.clear();
			STEPS.clear();
			heading = null;
			onward = between = moored = 0;
			flown = null;
			shipAt = null;
			shipIn = null;
			way = null;
			followed = still = slow = back = 0;
			fast = 0;
			moves = "";
			last = lastStep = null;
			level = null;
			jump = turn = pace = 0;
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
		seam(which, 1);
	}

	/** @param pace it has to have had just before, in blocks a tick: less where it slows down on purpose until the other world is ready */
	private void seam(String which, double pace) {
		check(which + ": one world change, no screen (" + Watch.crossings + ", " + Watch.screens + " frames with one)", Watch.crossings == 1 && Watch.screens == 0);
		check(which + ": in one's seat in every frame (" + Watch.alone + " of " + Watch.frames + " without, " + Watch.loose + " beside it)", Watch.alone + Watch.loose == 0);
		check(which + ": nothing jumps (" + Watch.worst + ")", Watch.jump <= 0);
		check(which + ": the ship goes on, without a stop or a step back (" + Watch.still + " slow in a row, " + Watch.back + " backwards;" + Watch.moves + ")", Watch.wentOn(pace));
		check(which + ": the view goes on through it (" + Watch.carrying() + ")", Watch.carried());
		check(which + ": the look stays (" + Watch.turn + ")", Watch.turn < 1);
		McuMod.LOGGER.info("[check] {} slowest frame {} ms, {} ms at the change, {} ticks in the stand-in", which, Watch.slowest / 1000000, Watch.atCrossing / 1000000, com.mcumod.client.render.ShipCrossing.waited());
		Watch.on = false;
	}

	/** While true, the land of the other world is never quite there, as when the server is slow: nobody changes worlds yet. */
	private static volatile boolean unready;
	private static boolean delaying;

	private static void delayReady() {
		if (delaying) return;
		delaying = true;
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (unready) server.getPlayerList().getPlayers().forEach(com.mcumod.core.portal.PortalWorlds::missesOne);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> unready = false);
	}

	/** While true, the server keeps the land that it has yet to send, as one that is far away or slow does. */
	private static volatile boolean withheld;
	private static boolean holding, tracing;
	/**
	 * What each tick of the player's game has shown of the ship since {@link #TRACE} was last emptied: where it was, whether the land under it was there,
	 * whether it was alive, and by how much the look of those aboard was behind the one they have turned to.
	 */
	record Step(Vec3 at, boolean land, boolean ticked, float behind) {
	}

	static final java.util.List<Step> TRACE = new java.util.ArrayList<>();
	private static int aliveAt;
	/** Degrees a tick by which whoever looks around does so. */
	static final float TURNS = 0.8f;

	private static void holdLand() {
		trace();
		if (holding) return;
		holding = true;
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (withheld) for (ServerPlayer p : server.getPlayerList().getPlayers()) quota(p, -1000f);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> withheld = false);
	}

	static void trace() {
		if (tracing) return;
		tracing = true;
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null || !(mc.player.getVehicle() instanceof Benatar ship)) return;
			TRACE.add(new Step(ship.position(), hasLand(ship.getBoundingBox()), ship.tickCount != aliveAt, Math.abs(mc.player.getXRot() - mc.player.xRotO)));
			aliveAt = ship.tickCount;
		});
	}

	/** @param left how many pieces of land it may send them now; far below 0, none for a while */
	static void quota(ServerPlayer p, float left) {
		try {
			var field = p.connection.chunkSender.getClass().getDeclaredField("batchQuota");
			field.setAccessible(true);
			field.setFloat(p.connection.chunkSender, left);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	static boolean hasLand(net.minecraft.world.phys.AABB box) {
		var chunks = net.minecraft.client.Minecraft.getInstance().level.getChunkSource();
		for (int x = net.minecraft.util.Mth.floor(box.minX) >> 4; x <= net.minecraft.util.Mth.floor(box.maxX) >> 4; x++) {
			for (int z = net.minecraft.util.Mth.floor(box.minZ) >> 4; z <= net.minecraft.util.Mth.floor(box.maxZ) >> 4; z++) if (!chunks.hasChunk(x, z)) return false;
		}
		return true;
	}

	private java.util.List<Step> traced() {
		return ctx.computeOnClient(mc -> java.util.List.copyOf(TRACE));
	}

	private boolean agreed() {
		return test(p -> p.getVehicle() != null) && sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getVehicle().position()).distanceTo(mine()) < 0.1;
	}

	/** Every tick of it alive, and never a step back nor one that is longer than it can fly. */
	private void steady(String what, java.util.List<Step> steps, Vec3 way) {
		int dead = 0;
		double back = 0, most = 0, behind = 0;
		for (int i = 0; i < steps.size(); i++) {
			if (!steps.get(i).ticked()) dead++;
			behind = Math.max(behind, steps.get(i).behind());
			if (i == 0) continue;
			Vec3 moved = steps.get(i).at().subtract(steps.get(i - 1).at());
			back = Math.min(back, moved.dot(way));
			most = Math.max(most, moved.length());
		}
		check(String.format(java.util.Locale.ROOT, "%s: nobody is stuck in it (%d ticks of %d), nor in the look they had (%.1f behind)", what, dead, steps.size(), behind), dead == 0 && behind < TURNS * 1.5);
		check(String.format(java.util.Locale.ROOT, "%s: never thrown back, nor ahead (%.2f back, %.2f at once)", what, -back, most),
				back > -0.05 && most < com.mcumod.phases.phase3.space.ShipFlight.SPACE_CRUISE * 1.3);
	}

	/**
	 * The land comes late: after a jump there is none at all under the ship, and further on it flies faster than it is sent. It waits for it, for there
	 * may be a rock on it, but the pilot goes on looking around, and nothing throws them back once it is there.
	 */
	private void lateLand() {
		holdLand();
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		camera(CameraType.THIRD_PERSON_BACK);
		var goal = com.mcumod.phases.phase3.space.Planet.VORMIR;
		aloft(new Vec3(-150, 90, -480), yawTo(goal.x + 150, goal.z + 480), 0);
		Vec3 before = mine();
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keySprint);
		check("the jump begins", until(60, () -> test(p -> p.getVehicle() instanceof Benatar ship && ship.jumping() > 0)));
		withheld = true;
		check("out of the jump, before the land", soon(200, () -> mine().distanceTo(before) > 1500 && ctx.computeOnClient(mc -> !hasLand(mc.player.getVehicle().getBoundingBox()))));
		ctx.getInput().releaseKey(options -> options.keySprint);
		check("where the server has put it", soon(60, this::agreed));
		Vec3 out = mine();
		ctx.runOnClient(mc -> TRACE.clear());
		for (int t = 0; t < 30; t++) {
			ctx.runOnClient(mc -> mc.player.setXRot(mc.player.getXRot() - TURNS));
			ctx.waitTicks(1);
		}
		steady("without land", traced(), Vec3.ZERO);
		ctx.runOnClient(mc -> mc.player.setXRot(mc.player.xRotO = 0));
		check("the ship waits where it came out (" + out.distanceTo(mine()) + ")", out.distanceTo(mine()) < 0.01 && traced().stream().noneMatch(Step::land));
		shot("c0_no_land");
		ctx.runOnClient(mc -> TRACE.clear());
		withheld = false;
		check("and goes on once the land is there", soon(200, () -> out.distanceTo(mine()) > 60));
		Vec3 way = mine().subtract(out).normalize();
		steady("out of the jump", traced(), way);

		// On, faster than the land: with a rock on the first of it that is missing.
		check("at full speed", soon(200, () -> speed() > com.mcumod.phases.phase3.space.ShipFlight.SPACE_CRUISE * 0.9));
		withheld = true;
		ctx.runOnClient(mc -> TRACE.clear());
		check("it stops", soon(300, () -> speed() < 0.02));
		var steps = traced();
		double jolt = 0;
		for (int i = 2; i < steps.size(); i++) {
			jolt = Math.max(jolt, steps.get(i - 1).at().distanceTo(steps.get(i - 2).at()) - steps.get(i).at().distanceTo(steps.get(i - 1).at()));
		}
		check("short of the land that is missing (" + steps.size() + " ticks)", steps.stream().allMatch(Step::land) && ctx.computeOnClient(mc -> !hasLand(mc.player.getVehicle().getBoundingBox().move(way.scale(4)))));
		check(String.format(java.util.Locale.ROOT, "without a jolt (%.2f slower in a tick)", jolt), jolt < 0.7);
		ctx.runOnClient(mc -> TRACE.clear());
		for (int t = 0; t < 20; t++) {
			ctx.runOnClient(mc -> mc.player.setXRot(mc.player.getXRot() + TURNS));
			ctx.waitTicks(1);
		}
		steady("before the land that is missing", traced(), Vec3.ZERO);
		ctx.runOnClient(mc -> mc.player.setXRot(mc.player.xRotO = 0));
		shot("c1_waits");
		Vec3 stopped = mine();
		BlockPos rock = BlockPos.containing(stopped.add(way.scale(14)));
		server(p -> {
			for (BlockPos at : BlockPos.betweenClosed(rock.offset(-9, -9, -2), rock.offset(9, 12, 2))) p.level().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
		});
		ctx.runOnClient(mc -> TRACE.clear());
		withheld = false;
		check("it comes up to the rock", soon(200, () -> mine().distanceTo(stopped) > 5) && soon(200, () -> speed() < 0.05));
		check("and is not in it", test(p -> p.getVehicle() != null && p.level().noCollision(p.getVehicle())) && ctx.computeOnClient(mc -> mc.level.noCollision(mc.player.getVehicle())));
		check("both sides agree on where", soon(60, this::agreed));
		steady("up to the rock", traced(), way);
		shot("c2_rock");
		ctx.getInput().releaseKey(options -> options.keyUp);
		camera(CameraType.FIRST_PERSON);
		aPassengersShip(way);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/**
	 * Somebody else flies, and word of it stops coming: the ship goes on for a moment, but neither into a rock nor for good, and whatever stands in between
	 * by then does not keep it from coming back.
	 */
	private void aPassengersShip(Vec3 way) {
		Vec3 here = mine();
		var free = ctx.computeOnClient(mc -> silence(mc, here, way.scale(-2), false));
		double most = furthest(free), off = free.getLast().distanceTo(free.getFirst());
		check(String.format(java.util.Locale.ROOT, "without a word, a passenger's ship goes on for a moment (%.1f), then comes back (%.2f off)", most, off), most > 8 && most < 30 && off < 0.2);
		var rock = ctx.computeOnClient(mc -> silence(mc, here.subtract(way.scale(45)), way.scale(2), false));
		double near = furthest(rock), left = rock.getLast().distanceTo(rock.getFirst());
		boolean clear = ctx.computeOnClient(mc -> rock.stream().allMatch(at -> mc.level.noCollision(Phase3Entities.BENATAR.getDimensions().makeBoundingBox(at))));
		check(String.format(java.util.Locale.ROOT, "not into the rock before it (%.1f further, %.2f off at the end)", near, left), near > 4 && near < most - 2 && left < 0.2 && clear);
		// Towards the end of the land that this game has, wherever that is behind it: the last word comes nine blocks before.
		double land = ctx.computeOnClient(mc -> {
			double far = 0;
			while (far < 1000 && hasLand(Phase3Entities.BENATAR.getDimensions().makeBoundingBox(here.subtract(way.scale(far + 1))))) far++;
			return far;
		});
		var edge = ctx.computeOnClient(mc -> silence(mc, here.subtract(way.scale(land - 9 - 38)), way.scale(-2), false));
		double before = furthest(edge), away = edge.getLast().distanceTo(edge.getFirst());
		boolean over = ctx.computeOnClient(mc -> edge.stream().allMatch(at -> hasLand(Phase3Entities.BENATAR.getDimensions().makeBoundingBox(at))));
		check(String.format(java.util.Locale.ROOT, "nor onto land that is missing, %.0f blocks away (%.1f further, %.2f off at the end)", land, before, away), land < 1000 && before > 4 && before < most - 2 && away < 0.2 && over);
		var back = ctx.computeOnClient(mc -> silence(mc, here, way.scale(-2), true));
		double apart = back.getLast().distanceTo(back.getFirst());
		check(String.format(java.util.Locale.ROOT, "what has come in between does not keep it from its place (%.2f off)", apart), apart < 0.2);
	}

	private static double furthest(java.util.List<Vec3> seen) {
		return seen.stream().mapToDouble(at -> at.distanceTo(seen.getFirst())).max().orElse(0);
	}

	/** Twenty words of a ship that flies at that pace, then none for a hundred ticks. First where the last word had it, then where it is shown after each of those. */
	private static java.util.List<Vec3> silence(net.minecraft.client.Minecraft mc, Vec3 from, Vec3 pace, boolean wall) {
		Benatar ship = new Benatar(Phase3Entities.BENATAR, mc.level);
		ship.setId(-7001);
		ship.setPos(from);
		var pilot = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pilot"));
		pilot.setId(-7002);
		pilot.setPos(from);
		pilot.startRiding(ship, true, false);
		var before = mc.player.getVehicle();
		mc.player.startRiding(ship, true, false);
		java.util.List<Vec3> seen = new java.util.ArrayList<>();
		Vec3 word = from;
		BlockPos between = null;
		for (int t = 0; t < 120; t++) {
			if (t < 20) word = from.add(pace.scale(t));
			if (t == 20) seen.add(word);
			ship.getPositionCodec().setBase(word);
			ship.setOldPosAndRot();
			ship.tick();
			if (t >= 20) seen.add(ship.position());
			if (wall && t == 32) {
				between = BlockPos.containing(word.add(ship.position()).scale(0.5));
				mc.level.setBlock(between, Blocks.STONE.defaultBlockState(), 0);
			}
		}
		if (between != null) mc.level.setBlock(between, Blocks.AIR.defaultBlockState(), 0);
		pilot.stopRiding();
		if (before != null) mc.player.startRiding(before, true, false);
		return seen;
	}

	/** From the ground to space and back, without letting go of the key. */
	void space() {
		if ("late".equals(Played.part(""))) {
			lateLand();
			return;
		}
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
		for (int t = 0; t < 20 && Watch.crossings == 0; t++) ctx.waitTick(); // which takes longer where the processor draws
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
		check("nobody steps out up there", triesToLeave() && aboard());
		camera(CameraType.FIRST_PERSON);
		ctx.waitTicks(3);
		shot("b4_cabin");
		// Back, from the side: the ship is led above the planet, then in.
		Watch.start();
		shot = 0;
		double[] down = {690, 640, 580, 520, 430, 400, 370, 330, 260};
		double was = 0, landReady = -1, lowest = -1;
		Vec3 arrived = null;
		for (int t = 0; t < 1500 && (inSpace() || Watch.crossings == 0 || mine().y > 200); t++) {
			if (!inSpace() && Watch.crossings == 0) { // nobody is seated before the first image
				ctx.waitTicks(1);
				continue;
			}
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
		String part = Played.part("vormir");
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
		// The way in: straight at the planet from the side, and on.
		Watch.start();
		boolean open = !goal.hasAir();
		int shot = 0;
		double[] down = {690, 640, 560, 480, 430, 390, 350, 300, 240, 180};
		double height = 0;
		delayReady();
		for (int t = 0; t < 1400; t++) {
			Vec3 v = mine();
			boolean out = inSpace();
			if (!out && Watch.crossings == 0) { // nobody is seated before the first image
				ctx.waitTicks(1);
				continue;
			}
			double dx = goal.x - v.x, dz = goal.z - v.z;
			if (out) {
				float yaw = yawTo(dx, dz), pitch = open ? (float) Math.clamp((v.y - goal.y - 25) * 0.4, -30, 30) : (float) Math.toDegrees(Math.atan2(v.y - goal.y, Math.hypot(dx, dz)));
				if (!open) height = (v.y - goal.y) / goal.from(v.x, v.y, v.z).length();
				ctx.runOnClient(mc -> {
					mc.player.setYRot(net.minecraft.util.Mth.approachDegrees(mc.player.getYRot(), yaw, 0.9f));
					mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), pitch, 0.9f));
				});
				if (t % 50 == 0) shot("b1_in_" + t);
				// A slow server: the ship goes on well below the edge before the worlds change, and nothing may leap then.
				if (!open) unready = goal.from(v.x, v.y, v.z).length() > com.mcumod.phases.phase3.space.Orbit.RADIUS + com.mcumod.phases.phase3.space.Orbit.HEIGHT - 16;
			} else if (open) {
				double far = Math.hypot(v.x, v.z);
				if (shot < 8 && far < 285 - shot * 18) shot("b2_open_" + (int) far + "_" + shot++);
				if (far < 165) break;
			} else {
				// Nobody looks down before there is a ground to see.
				if (v.y < com.mcumod.phases.phase3.space.Orbit.HIDDEN) ctx.runOnClient(mc -> mc.player.setXRot(net.minecraft.util.Mth.approach(mc.player.getXRot(), 40, 0.9f)));
				if (shot < down.length && v.y < down[shot]) shot("b2_down_" + (int) down[shot++]);
				if (v.y < 170) break;
			}
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("there (" + world() + " " + mine() + ")", world().toString().equals(goal.world));
		if (!open) check("from the side, not from above (" + height + ")", height < 0.75);
		seam("in", open ? 0.1 : 1);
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

	/** How high one jumps, in blocks. */
	private double jump() {
		ctx.waitTicks(20);
		until(200, () -> test(p -> p.onGround()));
		double from = ctx.computeOnClient(mc -> mc.player.getY()), high = from;
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyJump);
		for (int t = 0; t < 60; t++) {
			high = Math.max(high, ctx.computeOnClient(mc -> mc.player.getY()));
			ctx.waitTicks(1);
		}
		return high - from;
	}

	/** Health lost by the player and by a pig that fall twenty blocks, then the ticks the pig took. */
	private double[] fall(String world, double x, int y, double z) {
		server(p -> p.setHealth(p.getMaxHealth()));
		command("kill @e[type=pig]");
		command("execute in " + world + " run summon minecraft:pig " + (x + 2) + " " + (y + 20) + " " + z);
		command("execute in " + world + " run tp @a " + x + " " + (y + 20) + " " + z + " 180 0");
		int ticks = 0;
		ctx.waitTicks(1);
		while (ticks < 200 && !test(p -> p.level().getEntities(EntityTypes.PIG, e -> true).stream().allMatch(e -> e.onGround()))) {
			ctx.waitTicks(1);
			ticks++;
		}
		ctx.waitTicks(30);
		return new double[]{me(p -> (double) p.getMaxHealth() - p.getHealth()), me(p -> p.level().getEntities(EntityTypes.PIG, e -> true).stream().mapToDouble(e -> e.getMaxHealth() - e.getHealth()).findFirst().orElse(99)), ticks};
	}

	private void over(double x, double y, double z, float yaw, float pitch, String name) {
		command("execute in mcu:titan run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(140);
		shot(name);
	}

	/** Down to Titan, out of the ship and about on foot, then home. {@code MCU_PART=views}: the pictures instead. */
	void titan() {
		Watch.register();
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		server(this::reset);
		boolean views = "views".equals(Played.part());
		if (!views) {
			titanOnFoot();
			titanAndBack();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		command("gamemode spectator @a");
		camera(CameraType.FIRST_PERSON);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(16);
			mc.options.broadcastOptions();
		});
		over(40, 175, 190, 190, 32, "v1_from_above");
		ctx.waitTicks(60);
		over(0.5, 67, 86, 180, -6, "v2_landing");
		over(0.5, 90, 46, 180, 22, "v3_sundial");
		over(-20, 72, -47, 166, -22, "v4_mill");
		over(-80, 92, -48, 219, 8, "v5_mill_side");
		over(62, 100, -70, 160, 6, "v6_city");
		over(30, 82, -112, 172, 4, "v7_street");
		over(74, 100, 62, 232, 20, "v8_fallen_mill");
		over(-44, 84, 104, 129, 20, "v9_wreck");
		over(-60, 67, 74, 80, -4, "v10_wreck_door");
		over(-65.5, 68, 62, 160, 0, "v11_wreck_inside");
		over(-20, 96, 10, 60, -34, "v12_moon");
		over(30, 72, 40, 245, -14, "v13_aqueduct");
		over(200, 130, -260, 40, 12, "v14_far_side");
		ctx.runOnClient(mc -> mc.options.renderDistance().set(8));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private static final String EARTH = "minecraft:overworld", TITAN = "mcu:titan";
	private double highAtHome;
	private double[] fallAtHome;

	private void titanOnFoot() {
		var goal = com.mcumod.phases.phase3.space.Planet.TITAN;
		command("gamemode survival @a");
		command("tp @a 60.5 " + y + " 0.5 180 0");
		highAtHome = jump();
		fallAtHome = fall(EARTH, 60.5, y, 0.5);
		command("kill @e[type=minecraft:item]"); // the pig did not live through it
		command("clear @a");
		server(p -> p.setHealth(p.getMaxHealth()));
		camera(CameraType.THIRD_PERSON_BACK);
		aloft(new Vec3(goal.x + 20, 175, goal.z + 20), 135, 40);
		shot("a1_above");
		look(180, 90);
		ctx.getInput().holdKey(options -> options.keyUp);
		Watch.start();
		int shot = 0;
		double[] down = {600, 420, 340, 260, 180, 120};
		for (int t = 0; t < 1400 && (inSpace() || Watch.crossings == 0 || mine().y > 68); t++) { // nobody is seated before the first image
			if (!inSpace() && Watch.crossings > 0 && shot < down.length && mine().y < down[shot]) shot("a2_down_" + (int) down[shot++]);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		Vec3 landed = mine();
		check("on the landing place (" + world() + " " + landed + ")", world().toString().equals(TITAN) && Math.hypot(landed.x - goal.landX, landed.z - goal.landZ) < 12
				&& Math.abs(landed.y - com.mcumod.phases.phase3.titan.TitanPlan.GROUND) < 5);
		seam("landing");
		McuMod.LOGGER.info("[check] the ground was ready after {} ms", (Object) ctx.computeOnClient(mc -> com.mcumod.client.render.SpaceView.waited()));
		check("no advancement for a landing alone", !advanced("titan"));
		shot("a3_landed");
		leave();
		check("out of the ship, on one's feet", until(60, () -> !aboard() && test(p -> p.onGround())));
		check("the advancement for a foot on the ground", until(60, () -> advanced("titan")));
		camera(CameraType.FIRST_PERSON);
		String how = outside(640); // and by then whoever got out in the air falls like anybody else
		check("the ship settles on the ground", sp.getServer().computeOnServer(s -> s.getLevel(com.mcumod.phases.phase3.titan.Titan.KEY).getEntities(Phase3Entities.BENATAR, e -> e.onGround()).size()) == 1);
		check("one breathes, with nothing on (" + how + ")", how.equals("well") && test(p -> p.getInventory().isEmpty()));
		double z = playerZ();
		look(180, 0);
		ctx.getInput().holdKeyFor(options -> options.keyUp, 40);
		check("one walks (" + (z - playerZ()) + ")", z - playerZ() > 5);
		command("execute in mcu:titan run tp @a 0.5 64 10.5 180 0");
		double high = jump();
		check("one jumps higher (" + high + " blocks, " + highAtHome + " on Earth)", high > 2.3 && high < 3.2 && highAtHome < 1.3);
		double[] fall = fall(TITAN, 0.5, 64, 10.5);
		check("one falls softly: " + fall[0] + " of health for twenty blocks, " + fallAtHome[0] + " on Earth", fall[0] > 0 && fall[0] < fallAtHome[0] * 0.4);
		check("a pig too: " + fall[1] + " in " + fall[2] + " ticks, " + fallAtHome[1] + " in " + fallAtHome[2] + " on Earth", fall[1] < fallAtHome[1] && fall[2] > fallAtHome[2] * 1.3);
		// The wreck.
		var chests = com.mcumod.phases.phase3.titan.TitanPlan.Wreck.chests();
		String found = sp.getServer().computeOnServer(s -> {
			var level = s.getLevel(com.mcumod.phases.phase3.titan.Titan.KEY);
			StringBuilder all = new StringBuilder();
			for (int[] at : chests) {
				var pos = new net.minecraft.core.BlockPos(at[0], at[1], at[2]);
				level.getChunk(pos);
				if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)) return "no chest at " + pos;
				chest.unpackLootTable(null);
				boolean air = false;
				int stacks = 0;
				for (int i = 0; i < chest.getContainerSize(); i++) {
					ItemStack stack = chest.getItem(i);
					if (stack.isEmpty()) continue;
					stacks++;
					air |= stack.getOrDefault(com.mcumod.phases.phase3.space.Oxygen.LEFT, 0) >= 3000;
					all.append(stack).append(' ').append(stack.getOrDefault(com.mcumod.phases.phase3.space.Oxygen.LEFT, 0)).append(", ");
				}
				if (!air || stacks < 4) return "a poor chest at " + pos + ": " + all;
				all.append("| ");
			}
			return "ok " + all;
		});
		check(chests.size() + " chests in the wreck, all with oxygen: " + found, found.startsWith("ok"));
		check("no Infinity Stone in them", !found.contains("_stone") && !found.contains("orb") && !found.contains("tesseract"));
		String cost = sp.getServer().computeOnServer(s -> {
			var level = s.getLevel(com.mcumod.phases.phase3.titan.Titan.KEY);
			long start = System.nanoTime();
			for (int i = 0; i < 64; i++) level.getChunk(200 + i % 8, 200 + i / 8);
			return String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - start) / 64e6);
		});
		McuMod.LOGGER.info("[check] a new chunk in {} ms, all steps included", cost);
	}

	/** Straight down to that planet and out on one's feet: null, or what went wrong. Pictures on the way, {@code name} first. */
	String down(com.mcumod.phases.phase3.space.Planet goal, double ground, String name) {
		camera(CameraType.THIRD_PERSON_BACK);
		aloft(new Vec3(goal.x + 20, 175, goal.z + 20), 135, 40);
		shot(name + "_above");
		look(180, 90);
		ctx.getInput().holdKey(options -> options.keyUp);
		int shot = 0;
		double[] down = {600, 420, 260, 150, 100};
		for (int t = 0; t < 1400 && (inSpace() || mine() == Vec3.ZERO || mine().y > ground + 4); t++) {
			if (!inSpace() && mine() != Vec3.ZERO && shot < down.length && mine().y < down[shot]) shot(name + "_down_" + (int) down[shot++]);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		Vec3 landed = mine();
		String place = world() + " " + landed;
		shot(name + "_landed");
		if (!world().toString().equals(goal.world) || Math.hypot(landed.x - goal.landX, landed.z - goal.landZ) > 12 || Math.abs(landed.y - ground) > 5) return "not on the landing place: " + place;
		leave();
		camera(CameraType.FIRST_PERSON);
		return until(80, () -> !aboard() && test(p -> p.onGround() && !p.isInWater())) ? null : "not on one's feet: " + place;
	}

	boolean advanced(String id) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAdvancements().getOrStartProgress(s.getAdvancements().get(McuMod.id(id))).isDone());
	}

	/** Into the ship again and away; elsewhere everything weighs what it did. */
	private void titanAndBack() {
		command("execute in mcu:titan run tp @a 4.5 65 64.5 90 5");
		ctx.waitTicks(40);
		Vec3 ship = ctx.computeOnClient(mc -> java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false).filter(e -> e instanceof Benatar).map(e -> e.position()).findFirst().orElse(Vec3.ZERO));
		command("execute in mcu:titan run tp @a " + (ship.x + 4) + " " + ship.y + " " + ship.z + " 90 5");
		ctx.waitTicks(10);
		press(options -> options.keyUse);
		check("the ship is where one left it (" + ship + ")", until(20, this::aboard));
		camera(CameraType.THIRD_PERSON_BACK);
		look(180, -40);
		Watch.start();
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keyJump);
		for (int t = 0; t < 1200 && !inSpace(); t++) {
			if (t % 60 == 30) shot("c1_up_" + t);
			ctx.waitTicks(1);
		}
		ctx.waitTicks(30);
		check("in space again", inSpace());
		seam("taking off");
		ctx.getInput().releaseKey(options -> options.keyJump);
		ctx.getInput().releaseKey(options -> options.keyUp);
		shot("c2_space");
		camera(CameraType.FIRST_PERSON);
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(40);
		ctx.waitTicks(620); // as above
		double high = jump();
		double[] fall = fall(EARTH, 60.5, y, 0.5);
		check("on Earth one weighs what one did (" + high + " blocks, " + fall[0] + " of health)", Math.abs(high - highAtHome) < 0.05 && Math.abs(fall[0] - fallAtHome[0]) < 1.5);
		// A creature that comes along, too.
		command("execute in mcu:titan run forceload add 0 60");
		ctx.waitTicks(40);
		command("execute in mcu:titan run summon minecraft:pig 0.5 65 60.5 {Tags:[\"home\"]}");
		ctx.waitTicks(5);
		check("a pig weighs less there", sp.getServer().computeOnServer(s -> s.getLevel(com.mcumod.phases.phase3.titan.Titan.KEY).getEntities(EntityTypes.PIG, e -> e.entityTags().contains("home")).stream()
				.anyMatch(e -> e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) < 0.04)));
		command("execute in minecraft:overworld run tp @e[tag=home] 62.5 " + y + " 0.5");
		ctx.waitTicks(5);
		check("so does a pig brought back", test(p -> p.level().getEntities(EntityTypes.PIG, e -> e.entityTags().contains("home")).stream()
				.anyMatch(e -> e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY) == e.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY))));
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
		check("nobody steps out without air", triesToLeave() && aboard());
		shot("b0_no_air");
		// A suit without bottles is no better, then one is plugged in with the real key.
		wear(com.mcumod.phases.phase3.item.Phase3Suits.SPACE_SUIT);
		check("nor in a suit without bottles", triesToLeave() && aboard());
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
			TestPower.fill(p.level(), spot);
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
		for (int i = 0; i < 5; i++) { // a bottle takes three times what it holds
			server(p -> TestPower.fill(p.level(), spot));
			ctx.waitTicks(122);
		}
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

	/**
	 * Stands beside it, looks at it and uses it, with the real key. Not before it is there to be seen: on a slow line, it comes to whoever is back from far
	 * away some time after them. A server that hangs hears of the click later: it is given its eight ticks too.
	 */
	private void use() {
		Vec3 at = at();
		command("tp @a " + (at.x + 4) + " " + at.y + " " + at.z + " 90 5");
		ctx.waitTicks(6);
		until(100, () -> ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof Benatar));
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		int[] then = new int[1];
		server(p -> then[0] = p.level().getServer().getTickCount());
		ctx.waitTicks(8);
		until(200, () -> test(p -> p.level().getServer().getTickCount() >= then[0] + 8));
	}

	private void leave() {
		ctx.getInput().holdKey(options -> options.keyShift);
		until(40, () -> !aboard()); // pressed and let go between two ticks of a server that hangs, it would not be seen
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
	}

	/** Where nobody is to get out: the key is held until the server has seen it for three of its ticks. Whether it has. */
	private boolean triesToLeave() {
		ctx.getInput().holdKey(options -> options.keyShift);
		boolean seen = until(60, () -> test(p -> p.isShiftKeyDown()));
		int[] then = new int[1];
		server(p -> then[0] = p.level().getServer().getTickCount());
		seen &= until(60, () -> test(p -> p.level().getServer().getTickCount() >= then[0] + 3));
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
		return seen;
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
		tap(Keys.PRIMARY, 5);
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
