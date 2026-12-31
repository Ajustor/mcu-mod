package com.mcumod.gametest;

import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.morag.DrownedTemple;
import com.mcumod.phases.phase3.morag.HuntState;
import com.mcumod.phases.phase3.morag.Korath;
import com.mcumod.phases.phase3.morag.KorathHunt;
import com.mcumod.phases.phase3.morag.KorathRules;
import com.mcumod.phases.phase3.morag.KorathRules.Stage;
import com.mcumod.phases.phase3.morag.Morag;
import com.mcumod.phases.phase3.morag.MoragEntities;
import com.mcumod.phases.phase3.morag.OrbStandBlock;
import com.mcumod.phases.phase3.morag.OrbTaken;
import com.mcumod.phases.phase3.morag.Sakaaran;
import com.mcumod.phases.phase3.morag.Tide;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Korath after the Orb. Parts: arrival, fight, half, defeat, leave, lost, ways, tide; look, for the pictures alone. */
final class KorathScenes extends HydraFights {

	private static final double[] HALL = {0.5, 65, -47.5}, ROOM = {0.5, 65, -69.9};

	/** What went on since {@link #watch}, tick by tick. */
	private static boolean watching, listens;
	private static final List<String> popped = new ArrayList<>();
	private static final Set<Integer> did = new TreeSet<>();
	private static double jumped, shotFrom;
	private static String how = "";
	private static int fired;
	private static float hit;
	private static Vec3 last;
	private static float health;

	private KorathScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!listens) listen();
		listens = true;
		switch (Played.part("arrival")) {
			case "look" -> twice(ctx, KorathScenes::new, KorathScenes::look, null);
			case "fight" -> twice(ctx, KorathScenes::new, KorathScenes::fight, null);
			case "half" -> twice(ctx, KorathScenes::new, KorathScenes::half, KorathScenes::halfAgain);
			case "defeat" -> twice(ctx, KorathScenes::new, KorathScenes::defeat, KorathScenes::defeatAgain);
			case "leave" -> twice(ctx, KorathScenes::new, KorathScenes::leave, null);
			case "lost" -> twice(ctx, KorathScenes::new, KorathScenes::lost, null);
			case "ways" -> twice(ctx, KorathScenes::new, KorathScenes::ways, null);
			case "tide" -> twice(ctx, KorathScenes::new, KorathScenes::tide, null);
			default -> twice(ctx, KorathScenes::new, KorathScenes::arrival, null);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private static void listen() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (watching && isTheirs(entity) && isInSight(level, entity)) popped.add("came " + entity.position());
			if (watching && entity instanceof EnergyBolt bolt && bolt.getOwner() instanceof Korath him) {
				fired++;
				shotFrom = Math.max(shotFrom, bolt.position().distanceTo(him.muzzle()));
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (watching && isTheirs(entity) && entity instanceof Trooper one && !one.isDeadOrDying() && isInSight(level, entity)) popped.add("went " + entity.position());
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!watching || !Morag.isMorag(level)) return;
			Korath him = him(level);
			if (him == null) last = null;
			else {
				did.add(him.action());
				if (last != null && last.distanceTo(him.position()) > jumped) {
					jumped = last.distanceTo(him.position());
					how = him.action() + " after " + him.actionTime() + ", " + last + " to " + him.position() + (isInSight(level, him) ? ", in sight" : "") + ", after " + level.players().stream().map(p -> p.position() + (p.isInWall() ? " in a wall" : "")).toList();
				}
				last = him.position();
			}
			for (ServerPlayer player : level.players()) {
				hit = Math.max(hit, health - player.getHealth());
				health = player.getHealth();
			}
		});
	}

	private static boolean isTheirs(Entity one) {
		return one instanceof Korath || one instanceof Sakaaran;
	}

	/** Whether anything of them shows from the eyes of anybody, whichever way these look. */
	private static boolean isInSight(ServerLevel level, Entity one) {
		for (ServerPlayer player : level.players()) for (double up : new double[]{0.3, 1, 1.9}) {
			if (level.clip(new ClipContext(player.getEyePosition(), one.position().add(0, up, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	private void watch() {
		sp.getServer().runOnServer(s -> {
			popped.clear();
			did.clear();
			jumped = shotFrom = hit = 0;
			fired = 0;
			last = null;
			health = 0;
			watching = true;
		});
	}

	private static Korath him(ServerLevel level) {
		return level.getEntities(MoragEntities.KORATH, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private <T> T there(Function<ServerLevel, T> read) {
		return sp.getServer().computeOnServer(s -> read.apply(s.getLevel(Morag.KEY)));
	}

	private HuntState state() {
		return there(level -> level.getAttachedOrElse(KorathHunt.STATE, HuntState.NONE));
	}

	private boolean stage(int ticks, Stage stage) {
		return until(ticks, () -> state().stage() == stage);
	}

	private int korath() {
		return there(level -> level.getEntities(MoragEntities.KORATH, Entity::isAlive).size());
	}

	private int soldiers() {
		return there(level -> level.getEntities(MoragEntities.SAKAARAN, Entity::isAlive).size());
	}

	private void clock(int into) {
		sp.getServer().runOnServer(s -> {
			long now = s.overworld().getGameTime();
			((ServerLevelData) s.overworld().getLevelData()).setGameTime(now + Math.floorMod(into - Tide.into(now), Tide.PERIOD));
		});
		ctx.waitTicks(3);
	}

	private void to(double[] at, float yaw, float pitch) {
		command("execute in mcu:morag run tp @a " + at[0] + " " + at[1] + " " + at[2] + " " + yaw + " " + pitch);
		ctx.waitTicks(3);
	}

	private void begins(int into) {
		clock(into);
		command("gamerule send_command_feedback false");
		command("gamerule natural_health_regeneration false");
		arm();
		command("gamemode survival @a");
		command("effect give @a minecraft:resistance infinite 4 true");
	}

	/** On with it, somebody in the hall. They are looked for until they are there. */
	private void started(double[] at) {
		to(at, 0, 0);
		until(200, () -> there(level -> level.isPositionEntityTicking(new BlockPos(24, 72, 10)) && level.isPositionEntityTicking(new BlockPos(0, 52, 8))));
		watch();
		command("mcu korath start");
		check("they come", stage(400, Stage.COMES) && korath() == 1 && soldiers() == KorathRules.SOLDIERS);
	}

	private boolean barShows() {
		return ctx.computeOnClient(mc -> {
			try {
				var field = mc.gui.hud.getBossOverlay().getClass().getDeclaredField("events");
				field.setAccessible(true);
				return !((java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay())).isEmpty();
			} catch (ReflectiveOperationException e) {
				return false;
			}
		});
	}

	private void lookAt(Class<? extends Trooper> who) {
		Vec3 at = there(level -> {
			ServerPlayer p = level.players().isEmpty() ? null : level.players().getFirst();
			return p == null ? null : level.getEntities(EntityTypeTest.forClass(who), Entity::isAlive).stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).map(e -> e.getBoundingBox().getCenter()).orElse(null);
		});
		if (at != null) face(at);
	}

	/** A picture as soon as he does that, so many ticks into it. */
	private boolean shotOf(int action, int into, int ticks, String name) {
		boolean seen = until(ticks, () -> there(level -> him(level) != null && him(level).action() == action));
		if (!seen) return false;
		until(into + 2, () -> there(level -> him(level) == null || him(level).action() != action || him(level).actionTime() >= into));
		lookAt(Korath.class);
		shot(name);
		return true;
	}

	private void calm() {
		check("nobody came nor went before one's eyes " + popped, sp.getServer().computeOnServer(s -> popped.isEmpty()));
	}

	private String where() {
		return there(level -> {
			StringBuilder all = new StringBuilder();
			for (Trooper one : level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs)) all.append(String.format(Locale.ROOT, "%s %.0f %.0f %.0f, ", one instanceof Korath ? "K" : "s", one.getX(), one.getY(), one.getZ()));
			return all.toString();
		});
	}

	// ------------------------------------------------------------------------------------------------ they come

	private void arrival() {
		begins(Tide.LOW_AT + 200);
		to(ROOM, 180, 12);
		ctx.waitTicks(30);
		until(200, () -> there(level -> level.isPositionEntityTicking(new BlockPos(0, 52, 8))));
		check("nobody is there before", state().stage() == Stage.AWAY && korath() + soldiers() == 0);
		command("gamemode creative @a");
		server(p -> OrbTaken.EVENT.invoker().taken((ServerLevel) p.level(), p, new BlockPos(DrownedTemple.ORB[0], DrownedTemple.ORB[1], DrownedTemple.ORB[2])));
		check("whoever builds is left alone", state().stage() == Stage.AWAY && !state().sought());
		command("gamemode survival @a");
		watch();
		use();
		check("the Orb is taken", until(40, () -> has(Phase2Items.POWER_ORB)));
		check("then a ship comes down", stage(20, Stage.LANDS) && state().sought() && korath() == 0);
		until(70, () -> state().clock() > 60 || state().stage() != Stage.LANDS);
		ctx.waitTicks(14);
		shot("a1_somebody_has_landed");
		check("they come, and never more", stage(300, Stage.COMES) && korath() == 1 && soldiers() == KorathRules.SOLDIERS);
		String where = where();
		check("from outside, on dry ground (" + where + ")", there(level -> level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().allMatch(e -> !e.isInWater() && e.getZ() > -4 && level.getFluidState(e.blockPosition()).isEmpty())));
		calm();
		check("on their way they fight nobody", there(level -> him(level).action() == Trooper.NONE && !him(level).hasFightBar()));
		// Seen from the hall, where they come through.
		to(new double[]{0.5, 65, -44.5}, 0, 20);
		boolean seen = until(900, () -> there(level -> level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().anyMatch(e -> level.players().getFirst().hasLineOfSight(e) && e.distanceTo(level.players().getFirst()) < 24)));
		lookAt(Trooper.class);
		shot("a2_they_walk_in");
		check("one sees them walk in (" + where() + ")", seen);
		check("and he speaks: the fight begins", stage(400, Stage.FIGHT) && until(20, () -> there(level -> him(level).hasFightBar())));
		lookAt(Korath.class);
		ctx.waitTicks(10);
		shot("a3_his_line");
		// Behind the field again: it stops the player, not them.
		to(ROOM, 0, 0);
		check("the light that shuts the room of the Orb does not keep them out (" + where() + ")", until(700, () -> there(level -> him(level) != null && him(level).getZ() < -59)));
		calm();
		check("the world is as it was: the Orb once, in one's hands", test(p -> p.getInventory().countItem(Phase2Items.POWER_ORB) == 1));
		sp.getServer().runOnServer(s -> watching = false);
	}

	// ------------------------------------------------------------------------------------------------ the fight

	/** Of the temple, without what the sea and the light do. */
	private java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> walls() {
		return there(level -> {
			java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> all = new java.util.HashMap<>();
			for (BlockPos pos : BlockPos.betweenClosed(-20, 50, -84, 30, 80, 4)) {
				var state = level.getBlockState(pos);
				if (state.getFluidState().isEmpty() && !state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN) && !state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)) all.put(pos.immutable(), state);
			}
			return all;
		});
	}

	/** Up in the hall, where there is room to see him. */
	private void inTheHall() {
		until(900, () -> there(level -> him(level) != null && him(level).getY() > 64.9 && him(level).getZ() < -42 && him(level).action() == Trooper.NONE));
	}

	/** His men dead, him alone. */
	private void alone() {
		sp.getServer().runOnServer(s -> s.getLevel(Morag.KEY).getEntities(MoragEntities.SAKAARAN, Entity::isAlive).forEach(e -> e.kill(s.getLevel(Morag.KEY))));
	}

	/** In the hall, that far from him, where there is room for one and where he sees one. */
	private void near(double away) {
		server(p -> {
			Korath him = him(p.level());
			if (him == null) return;
			Vec3 best = null;
			for (int x = -7; x <= 7; x++) for (int z = -56; z <= -42; z++) {
				Vec3 at = new Vec3(x + 0.5, 65, z + 0.5);
				if (!p.level().noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(at))
						|| p.level().clip(new ClipContext(him.getEyePosition(), at.add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, him)).getType() != HitResult.Type.MISS) continue;
				if (best == null || Math.abs(at.distanceTo(him.position()) - away) < Math.abs(best.distanceTo(him.position()) - away)) best = at;
			}
			if (best != null) p.teleportTo(p.level(), best.x, best.y, best.z, Set.of(), p.getYRot(), 0, false);
		});
		ctx.waitTicks(2);
	}

	private void fight() {
		begins(Tide.LOW_AT + 100);
		started(HALL);
		var before = walls();
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		ctx.waitTicks(20);
		lookAt(Korath.class);
		shot("b0_with_his_men");
		check("his men shoot at one (" + where() + ")", until(400, () -> there(level -> level.getEntities(MoragEntities.SAKAARAN, e -> e.action() == Trooper.AIM).size() > 0)));
		lookAt(Sakaaran.class);
		shot("b1_a_soldier_aims");
		alone();
		check("they fall and are counted", until(60, () -> state().soldiers().isEmpty()));
		command("effect clear @a minecraft:resistance");
		command("effect give @a minecraft:regeneration infinite 4 true");
		watch();
		near(11);
		until(60, () -> there(level -> level.getEntities(MoragEntities.SAKAARAN, e -> true).isEmpty()));
		check("from afar he aims, and his barrel shines", until(600, () -> there(level -> him(level).action() == Trooper.AIM)));
		near(5);
		shotOf(Trooper.AIM, 22, 60, "b2_the_barrel_shines");
		check("he fires", until(100, () -> fired > 0));
		shot("b3_the_burst");
		check("then the rifle goes to his back", until(900, () -> there(level -> him(level).action() == KorathRules.DRAW)));
		near(4);
		shotOf(KorathRules.DRAW, 5, 60, "b4_puts_the_rifle_away");
		check("and the blades come out", until(40, () -> there(level -> him(level).hasBlades() && him(level).action() != KorathRules.DRAW)));
		shot("b5_two_blades");
		check("he comes and cuts", shotOf(KorathRules.SLASH, 7, 600, "b6_cuts"));
		check("then crouches: the ground shows where he lands", until(900, () -> {
			if (there(level -> him(level).action() == KorathRules.SLASH)) near(7);
			return there(level -> him(level).action() == KorathRules.CROUCH);
		}));
		ctx.waitTicks(4);
		lookAt(Korath.class);
		shot("b7_the_ring");
		check("he leaps", shotOf(KorathRules.LEAP, 5, 60, "b8_in_the_air"));
		check("and is open", shotOf(KorathRules.OPEN, 12, 60, "b9_on_one_knee"));
		float open = there(level -> strikes(level, 10, false));
		check("whoever strikes him then hurts him more (" + open + ")", open > 0);
		int lasted = 0;
		while (lasted < 80 && there(level -> him(level).action() == KorathRules.OPEN)) {
			ctx.waitTick();
			lasted++;
		}
		check("he takes his rifle again after a while", until(1500, () -> {
			if (test(p -> p.distanceTo(him(p.level())) < 6)) near(9);
			return did.contains(KorathRules.SLING);
		}));
		until(400, () -> there(level -> him(level).action() == Trooper.AIM));
		check("he did all of it " + did, did.containsAll(Set.of(Trooper.AIM, KorathRules.DRAW, KorathRules.CHASE, KorathRules.SLASH, KorathRules.CROUCH, KorathRules.LEAP, KorathRules.OPEN)));
		check(String.format(Locale.ROOT, "he is never suddenly somewhere else (%.2f blocks in a tick at most: %s)", jumped, how), jumped < 1.7);
		check(String.format(Locale.ROOT, "what he fires leaves the end of his barrel (%.2f)", shotFrom), shotFrom < 1.7);
		check(String.format(Locale.ROOT, "in netherite one takes %.1f at most from one blow", hit), hit > 0 && hit < 8);
		var after = walls();
		List<String> changed = before.entrySet().stream().filter(e -> after.get(e.getKey()) != e.getValue()).map(e -> e + " -> " + after.get(e.getKey())).limit(4).toList();
		check("no block is broken " + changed, changed.isEmpty() && before.size() == after.size());
		check("nothing lies around but what fell from his men", there(level -> level.getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Phase2Items.POWER_ORB)).isEmpty()));
		sp.getServer().runOnServer(s -> watching = false);
	}

	/** What he loses to one blow of the player, from behind him or from before him. */
	private static float strikes(ServerLevel level, float amount, boolean behind) {
		Korath him = him(level);
		ServerPlayer p = level.players().getFirst();
		Vec3 way = Vec3.directionFromRotation(0, him.yBodyRot).scale(behind ? -2 : 2);
		p.teleportTo(level, him.getX() + way.x, him.getY(), him.getZ() + way.z, Set.of(), him.yBodyRot + (behind ? 0 : 180), 0, false);
		him.damageCooldownTime = 0;
		float before = him.getHealth();
		him.hurtServer(level, level.damageSources().playerAttack(p), amount);
		return before - him.getHealth();
	}

	// ------------------------------------------------------------------------------------------------ half beaten

	private void half() {
		begins(Tide.LOW_AT + 100);
		started(HALL);
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		alone();
		until(60, () -> state().soldiers().isEmpty());
		inTheHall();
		near(4);
		sp.getServer().runOnServer(s -> him(s.getLevel(Morag.KEY)).setHealth((float) KorathRules.HEALTH * 0.49f));
		watch();
		check("half beaten, he changes", until(100, () -> there(level -> him(level).action() == Trooper.AWAKEN && him(level).isLit())));
		lookAt(Korath.class);
		until(30, () -> there(level -> him(level).actionTime() > 24));
		shot("c1_strains");
		until(30, () -> there(level -> him(level).actionTime() > 49));
		shot("c2_lights_up");
		check("nothing reaches him meanwhile", there(level -> strikes(level, 10, false)) == 0);
		check("he calls the rest of them, once", state().second());
		check("three, not more", until(400, () -> state().owed() == 0 && soldiers() == KorathRules.SECOND_GROUP));
		calm();
		// In reach and out of it, until something covers his back while he does nothing else.
		check("a shield covers his back", until(900, () -> there(level -> EnergyShields.up(him(level)) && him(level).action() == Trooper.NONE)));
		float[] took = there(level -> {
			float behind = strikes(level, 6, true), front = strikes(level, 6, false);
			strikes(level, 0.01f, true);
			return new float[]{behind, front};
		});
		check(java.util.Arrays.toString(took) + ": it stops what comes from behind, not from before", took[0] == 0 && took[1] > 0);
		server(p -> {
			Korath him = him(p.level());
			Vec3 way = Vec3.directionFromRotation(0, him.yBodyRot + 40).scale(-3.4);
			p.teleportTo(p.level(), him.getX() + way.x, him.getY(), him.getZ() + way.z, Set.of(), 0, 0, false);
		});
		lookAt(Korath.class);
		shot("c3_the_shield");
		check("it goes down by itself", until(200, () -> there(level -> !EnergyShields.up(him(level)))));
		check("the soldiers go on", soldiers() > 0);
		sp.getServer().runOnServer(s -> watching = false);
	}

	private void halfAgain() {
		check("after a restart he is there, once, with his (" + where() + ")", until(200, () -> korath() == 1 && soldiers() == state().soldiers().size()) && soldiers() == KorathRules.SECOND_GROUP);
		check("the fight goes on where it was", state().stage() == Stage.FIGHT && there(level -> him(level).isLit() && him(level).getHealth() < KorathRules.HEALTH * 0.5));
		check("he fights", until(400, () -> there(level -> him(level).action() != Trooper.NONE)));
		ctx.waitTicks(100); // on purpose: time for another group, if one were owed twice
		check("nobody more comes", soldiers() <= KorathRules.SECOND_GROUP && korath() == 1);
	}

	// ------------------------------------------------------------------------------------------------ beaten

	private int learnt() {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()).xp("thor"));
	}

	private void beat() {
		sp.getServer().runOnServer(s -> him(s.getLevel(Morag.KEY)).setHealth(2));
		until(200, () -> {
			there(level -> him(level) == null ? 0 : strikes(level, 20, false));
			return korath() == 0;
		});
	}

	private void defeat() {
		begins(Tide.LOW_AT + 100);
		started(HALL);
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		server(p -> HeroPowers.grantPath(p, "thor"));
		int before = learnt();
		watch();
		// Past half at once: he changes first.
		sp.getServer().runOnServer(s -> him(s.getLevel(Morag.KEY)).setHealth((float) KorathRules.HEALTH * 0.3f));
		until(200, () -> there(level -> him(level).isLit() && him(level).action() != Trooper.AWAKEN));
		// As many of them as there are up there too, to see them run.
		inTheHall();
		until(300, () -> there(level -> level.getEntities(MoragEntities.SAKAARAN, e -> e.isAlive() && e.getY() > 64.9).size() > 1));
		int left = soldiers();
		beat();
		lookAt(Korath.class);
		ctx.waitTicks(8);
		shot("d1_he_falls");
		check("he falls, and that is known", korath() == 0 && state().beaten());
		check("the advancement", until(60, () -> new ShipScenes(ctx, sp, y).advanced("korath")));
		check("it is worth something for a hero (" + before + ", then " + learnt() + ")", learnt() >= before + HeroExperience.BOSS);
		check("he leaves something", until(60, () -> has(net.minecraft.world.item.Items.DIAMOND) || there(level -> !level.getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND)).isEmpty())));
		check("his men run (" + left + " of them, " + where() + ")", state().stage() == Stage.LEAVES || state().stage() == Stage.AWAY);
		ctx.waitTicks(15);
		lookAt(Sakaaran.class);
		shot("d2_his_men_run");
		check("out of sight (" + where() + ")", until(1200, () -> soldiers() == 0 && state().stage() == Stage.AWAY));
		calm();
		sp.getServer().runOnServer(s -> watching = false);
	}

	private void defeatAgain() {
		check("the world remembers", state().beaten());
		to(ROOM, 180, 12);
		until(100, () -> there(level -> level.isPositionEntityTicking(new BlockPos(0, 52, 8))));
		use();
		check("the Orb is taken once more", until(60, () -> has(Phase2Items.POWER_ORB)));
		ctx.waitTicks(260); // on purpose: longer than they take to come
		check("and nobody comes", state().stage() == Stage.AWAY && korath() + soldiers() == 0);
	}

	// ------------------------------------------------------------------------------------------------ one leaves

	private void leave() {
		begins(Tide.LOW_AT + 100);
		server(p -> p.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(Phase2Items.POWER_ORB)));
		started(new double[]{0.5, 52, -16.5});
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		// To where the ships come down, no quicker than one runs: he goes after one, the same fight all along.
		String same = state().korath().toString();
		for (double[] at : new double[][]{{0.5, 52, 12.5}, {0.5, 53, 40.5}, {0.5, 66, 72.5}, {0.5, 66, 92.5}}) {
			to(at, 180, 0);
			check("he follows to " + (int) at[2] + " (" + where() + ")", until(1500, () -> there(level -> him(level) != null && him(level).distanceTo(level.players().getFirst()) < 20)));
		}
		check("he never began again", state().korath().toString().equals(same) && state().stage() == Stage.FIGHT);
		check("one still sees how he fares (" + state() + ")", until(100, () -> there(level -> him(level).hasFightBar())) && until(40, this::barShows));
		until(200, () -> there(level -> him(level).distanceTo(level.players().getFirst()) < 14));
		lookAt(Korath.class);
		shot("e1_on_the_shore");
		command("execute in mcu:morag run tp @a 0.5 70 170.5 180 0");
		watch();
		int[] far = {0};
		until(190, () -> {
			far[0] = Math.max(far[0], there(level -> him(level) == null ? 0 : (int) him(level).getZ()));
			return false;
		});
		check("not beyond (" + far[0] + ")", far[0] < 122);
		check("nobody there any more: they go", until(60, () -> state().stage() == Stage.LEAVES || state().stage() == Stage.AWAY));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		check("and are gone", until(300, () -> state().stage() == Stage.AWAY && korath() + soldiers() == 0));
		check("but he still looks for it", state().sought() && !state().beaten());
		to(HALL, 0, 0);
		check("with the Orb again in the temple: he comes again, with all of his", stage(200, Stage.LANDS) && stage(500, Stage.COMES) && korath() == 1 && soldiers() == KorathRules.SOLDIERS);
		server(p -> p.getInventory().clearContent());
		command("mcu korath stop");
		check("somebody may send them away", until(40, () -> korath() + soldiers() == 0));
		ctx.waitTicks(60); // on purpose: they would be asked for again by now
		check("without the Orb nobody comes", state().stage() == Stage.AWAY);
		sp.getServer().runOnServer(s -> watching = false);
	}

	/** The Orbs there are, in the inventory, on the ground of Morag and on its stand, as far as it is loaded. */
	private int orbs() {
		return sp.getServer().computeOnServer(s -> (s.getLevel(Morag.KEY).getBlockState(MoragScenes.ORB).getOptionalValue(OrbStandBlock.HOLDS).orElse(false) ? 1 : 0)
				+ s.getPlayerList().getPlayers().getFirst().getInventory().countItem(Phase2Items.POWER_ORB)
				+ s.getLevel(Morag.KEY).getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Phase2Items.POWER_ORB)).stream().mapToInt(e -> e.getItem().getCount()).sum());
	}

	/** Somebody watches the way in, then dies with the Orb, and comes back for it. */
	private void lost() {
		begins(Tide.LOW_AT + 100);
		command("gamerule immediate_respawn true");
		to(ROOM, 180, 12);
		ctx.waitTicks(20);
		use();
		check("the Orb is taken", until(40, () -> orbs() == 1 && has(Phase2Items.POWER_ORB)));
		command("mcu korath stop");
		// On the steps, with the gate and the whole way to it before one's eyes.
		started(new double[]{0.5, 66, 68.5});
		calm();
		check("they come from where nobody looks (" + where() + ")", there(level -> level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().noneMatch(e -> isInSight(level, e))));
		to(HALL, 0, 0);
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		inTheHall();
		command("effect clear @a");
		command("kill @a");
		check("whoever dies there no longer has the Orb", until(100, () -> test(p -> p.isAlive() && !Morag.isMorag(p.level()))) && !has(Phase2Items.POWER_ORB));
		check("then they go", until(400, () -> state().stage() == Stage.AWAY && korath() + soldiers() == 0));
		arm();
		command("effect give @a minecraft:resistance infinite 4 true");
		to(new double[]{0.5, 65, -57.5}, 0, 0);
		check("it still lies there, once", until(200, () -> orbs() == 1));
		check("whoever comes back for it is not alone for long", stage(200, Stage.LANDS) && stage(500, Stage.COMES) && korath() == 1);
		calm();
		to(HALL, 0, 0);
		server(p -> p.level().getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Phase2Items.POWER_ORB)).forEach(e -> p.teleportTo(e.getX(), e.getY(), e.getZ())));
		check("one picks it up, and there is only that one", until(200, () -> has(Phase2Items.POWER_ORB)) && orbs() == 1);
		sp.getServer().runOnServer(s -> watching = false);
	}

	// ------------------------------------------------------------------------------------------------ his ways

	/** Where one can stand on the upper storey, walked from the hall. */
	private static List<BlockPos> cells(ServerLevel level) {
		Set<BlockPos> seen = new LinkedHashSet<>(List.of(BlockPos.containing(HALL[0], HALL[1], HALL[2])));
		ArrayDeque<BlockPos> next = new ArrayDeque<>(seen);
		while (!next.isEmpty()) {
			BlockPos at = next.poll();
			for (Direction way : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -1; up--) {
				BlockPos to = at.relative(way).above(up);
				if (to.getX() < -18 || to.getX() > 30 || to.getZ() < -58 || to.getZ() > -38 || to.getY() < 65 || seen.contains(to)) continue;
				Vec3 foot = Vec3.atBottomCenterOf(to);
				if (!level.noCollision(MoragEntities.KORATH.getDimensions().makeBoundingBox(foot)) || level.noCollision(MoragEntities.KORATH.getDimensions().makeBoundingBox(foot.add(0, -0.2, 0)))) continue;
				if (up == 1 && !level.noCollision(MoragEntities.KORATH.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at).add(0, 1, 0)))) continue;
				seen.add(to);
				next.add(to);
				break;
			}
		}
		return List.copyOf(seen);
	}

	/** From wherever he may be to whoever may be anywhere, behind a wall or not: he always gets there on foot. */
	private void ways() {
		begins(Tide.LOW_AT + 100);
		started(HALL);
		check("they find whoever has it", stage(1700, Stage.FIGHT));
		inTheHall();
		alone();
		command("effect give @a minecraft:regeneration infinite 4 true");
		List<BlockPos> cells = there(KorathScenes::cells);
		check("there is room to walk (" + cells.size() + ")", cells.size() > 300);
		Random random = new Random(11);
		List<String> stays = new ArrayList<>();
		int tried = 0;
		for (int i = 0; i < 60; i++) {
			until(200, () -> there(level -> him(level).action() == Trooper.NONE));
			Vec3 from = i % 12 == 0 ? new Vec3(7.6, 66, -46.39) : i % 12 == 6 ? new Vec3(-13.13, 65, -45.45) : Vec3.atBottomCenterOf(cells.get(random.nextInt(cells.size())));
			// Out of sight of there, and not next to it.
			Vec3 to = there(level -> {
				for (int n = 0; n < 200; n++) {
					Vec3 at = Vec3.atBottomCenterOf(cells.get(random.nextInt(cells.size())));
					if (at.distanceTo(from) > 6 && level.clip(new ClipContext(from.add(0, 1.8, 0), at.add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, him(level))).getType() != HitResult.Type.MISS) return at;
				}
				return null;
			});
			if (to == null) continue;
			tried++;
			there(level -> {
				him(level).teleportTo(from.x, from.y, from.z);
				him(level).getNavigation().stop();
				return 0;
			});
			to(new double[]{to.x, to.y, to.z}, 0, 0);
			boolean there = until(190, () -> there(level -> him(level).hasLineOfSight(level.players().getFirst())));
			if (!there) stays.add(from + " to " + to + ": " + there(level -> him(level).position()));
		}
		check("he always gets on foot to where one is (" + tried + " times) " + stays, tried > 50 && stays.isEmpty());
		sp.getServer().runOnServer(s -> watching = false);
	}

	// ------------------------------------------------------------------------------------------------ the sea

	private void tide() {
		begins(2000);
		command("effect give @a minecraft:water_breathing infinite 0 true");
		command("effect give @a minecraft:night_vision infinite 0 true");
		started(HALL);
		check("while the sea covers the gate they come by the dry way (" + where() + ")", there(level -> level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().allMatch(e -> !e.isInWater() && e.getX() > 10)));
		calm();
		check("and find whoever has it", stage(1700, Stage.FIGHT));
		check("he fights as on dry land", until(600, () -> did.contains(Trooper.AIM)));
		lookAt(Korath.class);
		shot("f1_by_the_tunnel");
		// Into the drowned hall.
		to(new double[]{0.5, 52, -16.5}, 180, 0);
		check("whoever hides under water is looked for there (" + where() + ")", until(1500, () -> there(level -> him(level) != null && him(level).isInWater() && him(level).distanceTo(level.players().getFirst()) < 12)));
		lookAt(Korath.class);
		shot("f2_under_water");
		float before = there(level -> him(level).getHealth());
		sp.getServer().runOnServer(s -> did.clear());
		check("he fights there too " + did, until(900, () -> did.contains(Trooper.AIM) || did.contains(KorathRules.SLASH)));
		check("nobody drowns", there(level -> him(level).getHealth() >= before && level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().allMatch(e -> e.getAirSupply() == e.getMaxAirSupply())));
		// And up again, on foot.
		to(HALL, 0, 0);
		check("they come up again (" + where() + ")", until(1500, () -> there(level -> him(level) != null && !him(level).isInWater() && him(level).getY() > 64)));
		check("all of them (" + where() + ")", until(900, () -> there(level -> level.getEntities(EntityTypeTest.forClass(Trooper.class), KorathScenes::isTheirs).stream().noneMatch(Entity::isInWater))));
		sp.getServer().runOnServer(s -> watching = false);
	}

	// ------------------------------------------------------------------------------------------------ how he looks

	private void look() {
		ground(0, 0, 30);
		command("gamemode spectator @a");
		ctx.runOnClient(mc -> {
			mc.gui.hud.toggle();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(45);
		});
		int[][] all = {{KorathRules.DRAW, KorathRules.GESTURE}, {KorathRules.SLING, KorathRules.GESTURE}, {KorathRules.SLASH, KorathRules.CUTS_LAST}, {KorathRules.CROUCH, KorathRules.crouches(false)}, {KorathRules.LEAP, KorathRules.AIR}, {KorathRules.OPEN, KorathRules.open(false)}, {Trooper.AIM, KorathRules.burst(false)}, {Trooper.AWAKEN, StoryBoss.AWAKENS}};
		for (int[] one : all) {
			boolean blades = one[0] != Trooper.AIM && one[0] != KorathRules.SLING;
			int step = Math.max(1, one[1] / 13);
			// One picture, each of them a little further into it than the one before.
			for (int side = 0; side < 2; side++) {
				server(p -> p.level().getEntities(MoragEntities.KORATH, e -> true).forEach(Entity::discard));
				put(0, high + 0.2, -6);
				face(new Vec3(0, high + 1.2, 6));
				float yaw = side == 0 ? 150 : 20;
				for (int i = 0; i < 7; i++) {
					double x = (i - 3) * 1.9;
					server(p -> {
						Korath him = MoragEntities.KORATH.create(p.level(), EntitySpawnReason.COMMAND);
						him.setNoAi(true);
						him.draw(blades);
						him.snapTo(x, high, 6, yaw, 0);
						him.setYBodyRot(yaw);
						him.setYHeadRot(yaw);
						p.level().addFreshEntity(him);
					});
				}
				ctx.waitTicks(5);
				for (int i = 6; i >= 0; i--) {
					double x = (i - 3) * 1.9;
					server(p -> p.level().getEntities(MoragEntities.KORATH, e -> Math.abs(e.getX() - x) < 0.5).forEach(e -> e.act(one[0])));
					ctx.waitTicks(Math.max(1, i == 0 ? step : step * 2 - (step == 1 ? 0 : 1)));
				}
				shot("z_" + one[0] + (side == 0 ? "_front" : "_back"));
			}
		}
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
	}
}
