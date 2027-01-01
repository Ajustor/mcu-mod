package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.render.SpaceView;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** To space and back in a suit, by the real keys and without a ship. */
final class FarerScenes extends HeroScenes {

	/** What one sees from tick to tick, told in the same measure on both sides. */
	private static final class Watch {
		static boolean on;
		static int crossings, screens;
		static double fastest, slowest, pace;
		/** Ticks still looked at after a crossing. */
		static int after;
		private static Level level;
		private static Vec3 last;

		static void start() {
			on = true;
			crossings = screens = after = 0;
			fastest = 0;
			slowest = 99;
			level = null;
		}

		static void register() {
			ClientTickEvents.END_CLIENT_TICK.register(mc -> {
				if (!on || mc.player == null || mc.level == null) return;
				if (mc.gui.screen() != null) screens++;
				Vec3 now = SpaceView.from(mc.level, mc.player.position());
				if (level != null) {
					double step = Math.abs(now.y - last.y);
					if (level != mc.level) {
						crossings++;
						after = 6;
						McuMod.LOGGER.info("[farer] across: {} after {} a tick", step, pace);
					}
					if (after > 0) {
						after--;
						fastest = Math.max(fastest, step / pace);
						slowest = Math.min(slowest, step / pace);
					} else pace = step;
				}
				level = mc.level;
				last = now;
			});
		}
	}

	private FarerScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			FarerScenes scenes = new FarerScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			Watch.register();
			scenes.command("gamerule spawn_mobs false");
			if ("others".equals(Played.part(""))) {
				scenes.leftBehind();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			if ("synth".equals(Played.part(""))) {
				scenes.synthetic("Vision", com.mcumod.core.progression.SyntheticBody.VISION);
				scenes.synthetic("Ultron", com.mcumod.core.progression.SyntheticBody.ULTRON);
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			if ("film".equals(Played.part(""))) {
				scenes.film();
				return;
			}
			if ("side".equals(Played.part(""))) {
				scenes.fromTheSide();
				scenes.open();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			if ("open".equals(Played.part(""))) {
				scenes.open();
				McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
				return;
			}
			scenes.upAndDown();
			scenes.fromTheSide();
			scenes.open();
			scenes.adrift();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	/** Airtight, pushed as hard as it goes, from beside the middle of the world. */
	private void upAndDown() {
		suit(Phase3Suits.MARK_85, 240.5);
		lift(560);
		look(-88);
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(15);
		shot("a0_rising");
		Watch.start();
		check("in space", until(300, this::inSpace));
		ctx.waitTicks(8);
		seam("up");
		shot("a1_space");
		double high = ctx.computeOnClient(mc -> Space.altitude(mc.level, mc.player.getY()));
		check("the altimeter goes on from there (" + high + ")", high > Orbit.EDGE - 5 && high < Orbit.EDGE + 40);
		check("still flying, in the same suit", flying() && test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(com.mcumod.phases.phase1.item.Phase1Items.piece(Phase3Suits.MARK_85, com.mcumod.core.suit.SuitPiece.CHEST))));
		ctx.getInput().releaseKey(o -> o.keyJump);
		ctx.waitTicks(20);
		float life = ownHealth(), air = air();
		ctx.waitTicks(200); // on purpose: longer than a breath lasts
		check("one breathes in an airtight suit (" + air() + ")", air() >= air && ownHealth() >= life);
		look(60);
		ctx.waitTicks(5);
		shot("a2_earth");
		Watch.start();
		ctx.getInput().holdKey(o -> o.keyShift);
		check("home again", until(500, () -> !inSpace()));
		ctx.waitTicks(8);
		seam("down");
		Vec3 back = at();
		check("above where one left (" + back + ")", Math.hypot(back.x - 240.5, back.z - 0.5) < 40 && back.y < Orbit.EDGE + 20 && back.y > 300);
		check("the ground comes back", until(900, () -> ctx.computeOnClient(mc -> (double) SpaceView.hidden()) == 0 && at().y < Orbit.HAZE));
		shot("a3_home");
		ctx.getInput().releaseKey(o -> o.keyShift);
		check("still flying", flying());
	}

	/** A machine needs neither air nor ship. */
	private void synthetic(String who, int kind) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.SYNTHETIC, kind);
			fill(p);
		});
		ctx.waitTicks(10);
		lift(560);
		look(0);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.getInput().holdKey(o -> o.keySprint);
		ctx.waitTicks(90); // on purpose: the push builds up
		Vec3 from = at();
		ctx.waitTicks(10);
		double pace = from.distanceTo(at()) / 10;
		ctx.getInput().releaseKey(o -> o.keySprint);
		ctx.getInput().releaseKey(o -> o.keyUp);
		check(String.format(Locale.ROOT, "%s is as fast as the best suits (%.2f blocks a tick)", who, pace), pace > 3.3 && flying());
		look(-88);
		ctx.getInput().holdKey(o -> o.keyJump);
		check(who + " flies up to space", until(600, this::inSpace));
		ctx.getInput().releaseKey(o -> o.keyJump);
		float life = ownHealth();
		ctx.waitTicks(300); // on purpose: longer than a breath lasts
		check(who + " needs no air there (" + ownHealth() + ", " + air() + ")", inSpace() && ownHealth() >= life && air() >= 300);
		shot("e_" + who.toLowerCase(Locale.ROOT));
		ctx.getInput().holdKey(o -> o.keyShift);
		check(who + " comes home, still flying", until(700, () -> !inSpace()) && flying());
		ctx.getInput().releaseKey(o -> o.keyShift);
		server(p -> p.removeAttached(McuAttachments.SYNTHETIC));
	}

	/** For the README and the release: from the sky to space without a break. */
	private void film() {
		suit(Phase3Suits.MARK_85, 0.5);
		lift(560);
		behind(180, 25);
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(10);
		Film.start(ctx, "farer").until(400, this::inSpace).roll(40).stop();
		ctx.getInput().releaseKey(o -> o.keyJump);
	}

	/** Whoever is left on Earth goes on changing, and the server tells those who look: with the mods of others beside ours, that may not bring it down. */
	private void leftBehind() {
		if (System.getenv("MCU_EXTRA_MODS") != null) {
			ctx.waitTicks(500); // some of them play a film on arrival
			for (int i = 0; i < 100 && ctx.computeOnClient(mc -> mc.gui.screen() != null); i++) { // and some ask who one is
				ctx.setScreen(() -> null);
				ctx.waitTicks(5);
			}
		}
		suit(Phase3Suits.MARK_85, 0.5);
		for (int i = 0; i < 12; i++) command("summon minecraft:pig " + (i - 6) + " " + y + " 8 {NoAI:1b,Tags:[\"left\"]}");
		until(100, () -> pigs(false) == 12);
		lift(640);
		ctx.getInput().holdKey(o -> o.keyJump);
		int away = 0;
		for (int i = 0; i < 400 && away < 100; i++) {
			boolean lit = i % 2 == 0;
			sp.getServer().runOnServer(server -> server.overworld().getEntities(EntityTypes.PIG, e -> true).forEach(pig -> pig.setGlowingTag(lit)));
			ctx.waitTick();
			if (inSpace()) away++;
		}
		ctx.getInput().releaseKey(o -> o.keyJump);
		shot("d0_away");
		check("in space, and the server still runs (" + away + ", " + at() + ", flying " + flying() + ", screen " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen())) + ", shown " + sp.getServer().computeOnServer(server -> java.util.Arrays.toString(com.mcumod.core.portal.PortalWorlds.shown(server.getPlayerList().getPlayers().getFirst()))) + ")", away == 100 && sp.getServer().computeOnServer(server -> server.isRunning()));
		check("Earth is still shown from there", until(100, () -> test(p -> com.mcumod.core.portal.PortalWorlds.shown(p)[1] >= 12)));
		sp.getServer().runOnServer(server -> server.overworld().getEntities(EntityTypes.PIG, e -> true).forEach(pig -> pig.setGlowingTag(true)));
		check("and they are seen as they are now", until(100, () -> pigs(true) == 12));
	}

	/** Those the player's game knows of on Earth. */
	private long pigs(boolean lit) {
		return ctx.computeOnClient(mc -> {
			var earth = com.mcumod.client.render.portal.ForeignWorlds.find(Level.OVERWORLD.identifier());
			return earth == null ? 0L : java.util.stream.StreamSupport.stream(earth.entitiesForRendering().spliterator(), false).filter(e -> e.getType() == EntityTypes.PIG && (!lit || e.isCurrentlyGlowing())).count();
		});
	}

	/** Straight at the planet: led above it, then down. */
	private void fromTheSide() {
		suit(Phase3Suits.MARK_85, 0.5);
		toSpace(new Vec3(-330, Orbit.MIDDLE_Y + 20, 0));
		fly();
		behind(-90, 0);
		ctx.getInput().holdKey(o -> o.keyUp);
		double near = 999;
		for (int i = 0; i < 700 && inSpace(); i++) {
			near = Math.min(near, Planet.EARTH.from(at().x, at().y, at().z).length());
			// Once above it, down by the key: a suit flies level, wherever one looks.
			if (at().y > Orbit.MIDDLE_Y + Orbit.RADIUS + 24 && Math.abs(at().x) < 60) {
				ctx.getInput().releaseKey(o -> o.keyUp);
				ctx.getInput().holdKey(o -> o.keyShift);
			}
			ctx.waitTick();
		}
		ctx.getInput().releaseKey(o -> o.keyUp);
		ctx.getInput().releaseKey(o -> o.keyShift);
		check(String.format(Locale.ROOT, "never inside the planet (%.0f from its middle)", near), near > Orbit.RADIUS + 5);
		check("led to where one goes down (" + at() + ")", !inSpace());
	}

	/** Not airtight: it goes there all the same, and does not stay for long. */
	private void open() {
		suit(Phase1Suits.MARK_III, 0.5);
		lift(470);
		look(-88);
		ctx.getInput().holdKey(o -> o.keyJump);
		check("one is told", until(200, () -> ctx.computeOnClient(mc -> String.valueOf(com.mcumod.client.assistant.AssistantHud.last()).contains("airtight"))) && !inSpace());
		shot("b0_told");
		check("any suit goes there", until(900, this::inSpace));
		Vec3 out = at();
		check("right above the middle, wherever one came in the last time (" + out + ")", Math.abs(out.x) < 10 && Math.abs(out.z) < 10);
		ctx.getInput().releaseKey(o -> o.keyJump);
		float air = air(), life = ownHealth();
		check("without air", until(60, () -> air() < air - 40));
		check("it hurts in the end", until(300, () -> ownHealth() < life));
		full();
		ctx.getInput().holdKey(o -> o.keyShift);
		boolean back = until(200, () -> !inSpace());
		String how = sp.getServer().computeOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
			return p.position() + ", flying " + p.getAbilities().flying + ", may " + p.getAbilities().mayfly + ", energy " + com.mcumod.assistant.Suits.energy(p) + ", health " + p.getHealth() + ", moves " + p.getDeltaMovement() + ", ready " + com.mcumod.core.portal.PortalWorlds.isReady(p, server.overworld());
		});
		check("back in time (" + how + ")", back && test(p -> p.isAlive()));
		check("one breathes again", until(200, () -> air() > 100));
		ctx.getInput().releaseKey(o -> o.keyShift);
	}

	/** Nothing to fly with: one does not fall out of space. */
	private void adrift() {
		server(p -> {
			reset(p);
			dress(p, Phase3Suits.SPACE_SUIT);
		});
		toSpace(new Vec3(0, Orbit.MIDDLE_Y + Orbit.RADIUS + 70, 0));
		ctx.getInput().holdKey(o -> o.keyShift);
		ctx.waitTicks(200); // on purpose: nothing may happen
		double far = Planet.EARTH.from(at().x, at().y, at().z).length();
		check(String.format(Locale.ROOT, "kept above the planet (%.0f)", far), inSpace() && far > Orbit.RADIUS + 40);
		ctx.getInput().releaseKey(o -> o.keyShift);
		shot("c0_adrift");
	}

	private void seam(String way) {
		Watch.on = false;
		check(way + ": one change of world, no screen (" + Watch.crossings + ", " + Watch.screens + ")", Watch.crossings == 1 && Watch.screens == 0);
		check(String.format(Locale.ROOT, "%s: as fast as before, without a jump nor a stop (%.2f to %.2f of %.2f a tick)", way, Watch.slowest, Watch.fastest, Watch.pace), Watch.fastest < 1.8 && Watch.slowest > 0.4 && Watch.pace > 0.3);
	}

	private void suit(SuitDefinition suit, double x) {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			p.removeAttached(McuAttachments.REACTOR_CELLS);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			dress(p, suit);
			fill(p);
		});
		command("tp @a " + x + " " + y + " 0.5 180 0");
		ctx.waitTicks(30);
		behind(180, 5);
	}

	private void full() {
		server(p -> {
			fill(p);
			p.setHealth(p.getMaxHealth());
		});
	}

	/** Flying at that height, above where they are. */
	private void lift(int high) {
		command("execute as @a at @s run tp @s ~ " + high + " ~");
		ctx.waitTicks(3);
		fly();
	}

	private void fly() {
		server(p -> {
			p.getAbilities().mayfly = true;
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		check("in the air", until(20, this::flying));
	}

	private void toSpace(Vec3 to) {
		server(p -> p.teleport(new TeleportTransition(p.level().getServer().getLevel(Space.KEY), to, Vec3.ZERO, 180, 0, TeleportTransition.DO_NOTHING)));
		check("taken to space", until(100, this::inSpace));
		ctx.waitTicks(30);
	}

	private void behind(float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
		});
	}

	private void look(float pitch) {
		ctx.runOnClient(mc -> mc.player.setXRot(pitch));
	}

	private boolean inSpace() {
		return ctx.computeOnClient(mc -> Space.isSpace(mc.level));
	}

	private Vec3 at() {
		return ctx.computeOnClient(mc -> mc.player.position());
	}

	private float air() {
		return ctx.computeOnClient(mc -> (float) mc.player.getAirSupply());
	}

	private boolean flying() {
		return test(p -> p.getAbilities().flying) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}
}
