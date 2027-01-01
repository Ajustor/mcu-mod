package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.core.suit.SuitDefinition;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The sprint key held in the air: faster and faster, dearer and dearer, by the real keys. */
final class FlightBoostScenes extends HeroScenes {

	private FlightBoostScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("pace".equals(Played.part())) {
			try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("story")).create()) {
				new FlightBoostScenes(ctx, sp, 200).pace85();
			}
			return;
		}
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			FlightBoostScenes scenes = new FlightBoostScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.boosts();
			scenes.nanites();
			scenes.film();
			scenes.filmNanites(Phase3Suits.MARK_50);
			scenes.filmNanites(Phase3Suits.MARK_85);
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static final int SEEN_FROM = 12, FOR = 220;

	/** What flying as fast as one can costs the game and the server, over land nobody saw and over the same again; and the same speed without a suit. */
	private void pace85() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(SEEN_FROM);
			mc.options.broadcastOptions();
		});
		sp.getServer().runOnServer(s -> {
			s.getPlayerList().setViewDistance(SEEN_FROM);
			s.getPlayerList().setSimulationDistance(SEEN_FROM);
		});
		command("gamemode spectator @a");
		command("tp @a 0.5 200 0.5 180 15");
		ctx.waitTicks(400);
		measured("still", false);
		measured("without a suit, new land", true);
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			dress(p, Phase3Suits.MARK_85);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			fill(p);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		for (String land : new String[] {"new land", "the same again"}) {
			command("tp @a 3000.5 200 0.5 180 0");
			ctx.waitTicks(200);
			server(p -> {
				fill(p);
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			});
			ctx.getInput().holdKey(o -> o.keyUp);
			ctx.getInput().holdKey(o -> o.keySprint);
			ctx.waitTicks(80);
			double ahead = measured("Mark 85, " + land, false);
			check(land + ": the land is there before one is (" + ahead + " chunks ahead)", ahead > 5);
			ctx.getInput().releaseKey(o -> o.keySprint);
			ctx.getInput().releaseKey(o -> o.keyUp);
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** As long as in a real game: a tick does not begin before its time. */
	private double measured(String what, boolean carried) {
		long[] frames = new long[FOR], ticks = new long[FOR], ahead = new long[FOR], waiting = new long[FOR];
		double from = ctx.computeOnClient(mc -> mc.player.getZ());
		long first = ctx.computeOnClient(mc -> mc.level.getGameTime()), start = System.nanoTime();
		for (int i = 0; i < FOR; i++) {
			if (i % 40 == 0 && !carried) server(this::fill);
			int at = i;
			ctx.runOnClient(mc -> {
				if (carried) mc.player.setDeltaMovement(0, 0, -4.5);
				frames[at] = mc.getFrameTimeNs() / 1000;
				int x = mc.player.getBlockX() >> 4, z = mc.player.getBlockZ() >> 4, far = 0;
				while (far < SEEN_FROM && mc.level.getChunkSource().hasChunk(x, z - far - 1)) far++;
				ahead[at] = far;
				var compiler = mc.levelRenderer.sectionRenderDispatcher();
				waiting[at] = compiler == null ? 0 : compiler.getCompileQueueSize();
			});
			ticks[at] = sp.getServer().computeOnServer(s -> s.getTickTimesNanos()[Math.floorMod(s.getTickCount() - 1, 100)] / 1000);
			ctx.waitTicks(1);
			// What is asked of the game takes ticks of its own: all of them count.
			long left = (ctx.computeOnClient(mc -> mc.level.getGameTime()) - first) * 50_000_000L - (System.nanoTime() - start);
			if (left > 0) java.util.concurrent.locks.LockSupport.parkNanos(left);
		}
		double covered = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - from) / (ctx.computeOnClient(mc -> mc.level.getGameTime()) - first);
		McuMod.LOGGER.info("[check] pace | {} | {} blocks a tick, {} ms a tick | frame us {} | server tick us {} | chunks ahead, least {} | sections waiting {}", what, Math.round(covered * 10) / 10.0, (System.nanoTime() - start) / 1_000_000 / Math.max(1, ctx.computeOnClient(mc -> mc.level.getGameTime()) - first), spread(frames), spread(ticks), java.util.Arrays.stream(ahead).min().orElse(0) + ", mean " + Math.round(java.util.Arrays.stream(ahead).average().orElse(0) * 10) / 10.0, spread(waiting));
		return java.util.Arrays.stream(ahead).average().orElse(0);
	}

	private static String spread(long[] all) {
		long[] sorted = all.clone();
		java.util.Arrays.sort(sorted);
		return "half " + sorted[sorted.length / 2] + ", 95% " + sorted[sorted.length * 95 / 100] + ", worst " + sorted[sorted.length - 1];
	}

	private void boosts() {
		command("gamerule spawn_mobs false");
		suit(Phase1Suits.MARK_III);
		double sprint = HoverFlight.full(0.05f);

		// A sprint as before: the key is let go once one runs.
		go();
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(o -> o.keySprint);
		check("the key let go, one sprints as before (" + pace() + ")", until(60, () -> pace() > sprint * 0.9) && until(20, () -> push() == 0) && pace() < sprint * 1.1);
		refill();
		float plain = spent(40);
		shot("a_sprint");

		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.waitTicks(20);
		double early = pace();
		check("held, one gathers speed (" + early + ")", early > sprint * 1.05 && early < sprint * 2);
		check("up to two and a half times as fast (" + pace() + ")", until(120, () -> pace() > sprint * 2.3) && pace() < sprint * 2.6);
		check("the server follows (" + test(p -> FlightBoost.push(p) == 1) + ")", until(20, () -> test(p -> FlightBoost.push(p) == 1)));
		refill();
		float full = spent(40);
		check("and it costs far more (" + full + " and not " + plain + ")", full > plain * 4 && plain > 0);
		shot("b_full");
		double at = ctx.computeOnClient(mc -> mc.player.getZ());
		ctx.waitTicks(20); // on purpose: a second of it
		double covered = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - at);
		check("nobody is pulled back (" + covered + " blocks in a second)", covered > 20 * sprint * 2);

		ctx.getInput().releaseKey(o -> o.keySprint);
		check("let go, one is back to a sprint", until(60, () -> push() == 0 && pace() < sprint * 1.15) && flying());
		check("for the server too", until(40, () -> test(p -> FlightBoost.push(p) == 0)));

		// Never to the last drop.
		ctx.getInput().holdKey(o -> o.keySprint);
		until(80, () -> push() > 0.9);
		energy(200);
		check("with little left it no longer pushes, and still flies", until(200, () -> push() == 0) && flying());
		float left = energy();
		check("something is left (" + left + ")", left > 100);
		energy(1000);
		check("it pushes again once there is enough", until(60, () -> push() > 0.3));
		ctx.getInput().releaseKey(o -> o.keySprint);
		stop();

		// The quickest: the land follows, and it stays ahead of the others.
		suit(Phase3Suits.MARK_39);
		go();
		ctx.getInput().holdKey(o -> o.keySprint);
		double quick = HoverFlight.full(0.13f);
		check("the quickest suit goes faster still (" + pace() + ")", until(160, () -> pace() > quick * 1.35) && pace() < 4.6);
		at = ctx.computeOnClient(mc -> mc.player.getZ());
		ctx.waitTicks(20); // on purpose: a second of it
		covered = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - at);
		check("without being pulled back (" + covered + ")", covered > 20 * quick * 1.2);
		stop();

		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, ThorAbilities.PATH);
			maxOut(p, ThorAbilities.PATH);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
			fill(p);
		});
		home();
		go();
		ctx.getInput().holdKey(o -> o.keySprint);
		check("Thor too (" + pace() + ")", until(120, () -> push() > 0.95 && pace() > sprint * 1.55));
		check("he does not fall out of the sky", until(400, () -> push() == 0) && flying() && test(p -> PlayerCaster.resources(p).get(ResourceType.STAMINA) > 0));
		stop();

		// On foot the key is only the key.
		server(p -> p.getAbilities().flying = false);
		home();
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.waitTicks(30); // on purpose: nothing may happen
		check("on foot it does nothing", push() == 0 && pace() < 0.5);
		stop();
	}

	/** Those of the Mark 50 and of the Mark 85 make bigger thrusters of the boots and of the back, and nothing goes as fast. */
	private void nanites() {
		for (SuitDefinition suit : new SuitDefinition[]{Phase3Suits.MARK_50, Phase3Suits.MARK_85}) {
			suit(suit);
			server(p -> p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal()));
			go();
			check(suit.id() + ": a sprint leaves the boots as they are", until(60, () -> ctx.computeOnClient(mc -> mc.player.isSprinting()) || press()) && jets() == 0);
			ctx.getInput().holdKey(o -> o.keySprint);
			double least = HoverFlight.full(0.13f) * 1.6;
			check(suit.id() + ": the boots are one thruster, two more in the back", until(60, () -> jets() == 1 && ctx.computeOnClient(mc -> BodyAnim.thrusters(mc.player, 1f)) == 1));
			check(suit.id() + ": faster than any other (" + pace() + ")", until(160, () -> pace() > least) && pace() < 5.1);
			double at = ctx.computeOnClient(mc -> mc.player.getZ());
			ctx.waitTicks(20); // on purpose: a second of it
			double covered = Math.abs(ctx.computeOnClient(mc -> mc.player.getZ()) - at);
			check(suit.id() + ": without being pulled back (" + covered + ")", covered > 20 * least * 0.95);
			refill();
			float full = spent(40);
			check(suit.id() + ": not even its reactor makes up for it (" + full + ")", full > 5);
			check(suit.id() + ": others are told", test(p -> (p.getAttachedOrElse(McuAttachments.HERO_FLIGHT, 0) & 32) != 0));
			shot(suit.id() + "_back");
			for (double[] eye : new double[][]{{2.6, 1.2, 3.4}, {4, 0.6, -0.6}, {1.6, -0.6, 4}}) {
				ctx.runOnClient(mc -> {
					Vec3 middle = mc.player.position().add(0, 0.9, 0);
					FixedCamera.put(mc, middle.add(eye[0], eye[1], eye[2]), middle, 50);
				});
				shot(suit.id() + "_" + eye[0]);
			}
			FixedCamera.leave(ctx);
			ctx.getInput().releaseKey(o -> o.keySprint);
			check(suit.id() + ": and they are boots again", until(60, () -> jets() == 0));
			stop();
		}
	}

	/** From the side and from behind, while the boots and the back change. */
	private void filmNanites(SuitDefinition suit) {
		suit(suit);
		server(p -> p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal()));
		go();
		until(60, () -> ctx.computeOnClient(mc -> mc.player.isSprinting()) || press());
		ctx.waitTicks(15);
		beside();
		Film film = Film.start(ctx, "nanites_" + suit.id());
		for (int i = 0; i < 110; i++) {
			if (i == 15) ctx.getInput().holdKey(o -> o.keySprint);
			if (i == 85) ctx.getInput().releaseKey(o -> o.keySprint);
			beside();
			film.roll(1);
		}
		film.stop();
		FixedCamera.leave(ctx);
		stop();
	}

	/** Where they will be when the picture is drawn. */
	private void beside() {
		ctx.runOnClient(mc -> {
			Vec3 middle = mc.player.position().add(mc.player.getDeltaMovement().scale(1 / HoverFlight.DRAG)).add(0, 0.8, 0);
			FixedCamera.put(mc, middle.add(2.4, 1.3, 3.2), middle.add(0, 0, 0.3), 55);
		});
	}

	private boolean press() {
		ctx.getInput().holdKeyFor(o -> o.keySprint, 1);
		return false;
	}

	private float jets() {
		return ctx.computeOnClient(mc -> BodyAnim.jets(mc.player, 1f));
	}

	/** Low, between two rows of posts that tell how fast it goes: a sprint, then the key held, then let go. */
	private void film() {
		suit(Phase1Suits.MARK_III);
		server(p -> {
			for (int z = -10; z > -420; z -= 12) for (int side : new int[]{-7, 7}) for (int up = 0; up < 9; up++)
				p.level().setBlock(new BlockPos(side, y + up, z), (up == 8 ? Blocks.SEA_LANTERN : Blocks.QUARTZ_BLOCK).defaultBlockState(), 2);
		});
		ctx.waitTicks(20);
		jumpTwice();
		ctx.getInput().holdKey(o -> o.keyJump);
		until(40, () -> playerY() > y + 3);
		ctx.getInput().releaseKey(o -> o.keyJump);
		ctx.getInput().holdKey(o -> o.keyUp);
		Film film = Film.start(ctx, "boost").roll(25);
		ctx.getInput().holdKey(o -> o.keySprint);
		film.roll(95);
		check("filmed at full speed", push() == 1 && flying());
		ctx.getInput().releaseKey(o -> o.keySprint);
		film.roll(25);
		film.stop();
		stop();
	}

	private void suit(SuitDefinition suit) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			p.removeAttached(McuAttachments.REACTOR_CELLS);
			dress(p, suit);
			fill(p);
		});
		home();
	}

	private void home() {
		command("tp @a 0.5 " + y + " 0.5 180 0");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.waitTicks(25);
	}

	/** Up, then straight on. */
	private void go() {
		jumpTwice();
		ctx.getInput().holdKey(o -> o.keyJump);
		until(60, () -> playerY() > y + 25);
		ctx.getInput().releaseKey(o -> o.keyJump);
		check("in the air", flying());
		ctx.getInput().holdKey(o -> o.keyUp);
	}

	private void stop() {
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.getInput().releaseKey(o -> o.keyUp);
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(10);
	}

	private boolean flying() {
		return test(p -> p.getAbilities().flying) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	private double pace() {
		return ctx.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance() / HoverFlight.DRAG);
	}

	private float push() {
		return ctx.computeOnClient(mc -> FlightBoost.push(mc.player));
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> PlayerCaster.resources(s.getPlayerList().getPlayers().getFirst()).get(ResourceType.ARC_ENERGY));
	}

	private void energy(float much) {
		server(p -> {
			var pool = p.getAttachedOrCreate(McuAttachments.RESOURCES);
			p.setAttached(McuAttachments.RESOURCES, pool.add(ResourceType.ARC_ENERGY, much - pool.get(ResourceType.ARC_ENERGY)).add(ResourceType.OVERHEAT, -100000f));
		});
	}

	private float spent(int ticks) {
		float before = energy();
		ctx.waitTicks(ticks);
		return before - energy();
	}
}
