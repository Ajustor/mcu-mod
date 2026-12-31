package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase3.svartalfheim.Aether;
import com.mcumod.phases.phase3.svartalfheim.AetherAltarBlock;
import com.mcumod.phases.phase3.svartalfheim.AetherWatch;
import com.mcumod.phases.phase3.svartalfheim.DarkCruiser;
import com.mcumod.phases.phase3.svartalfheim.DarkElf;
import com.mcumod.phases.phase3.svartalfheim.DarkSphere;
import com.mcumod.phases.phase3.svartalfheim.Malekith;
import com.mcumod.phases.phase3.svartalfheim.MalekithRules;
import com.mcumod.phases.phase3.svartalfheim.SvartalfEntities;
import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan;
import com.mcumod.phases.phase3.svartalfheim.Svartalfheim;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Malekith before the split stone. Parts: arrival, phase1, phase2, defeat, leave. */
final class MalekithScenes extends HydraFights {

	private static final int G = SvartalfPlan.GROUND;
	private static final double Z = SvartalfPlan.FIELD_Z + 0.5;

	private MalekithScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "arrival" -> twice(ctx, MalekithScenes::new, MalekithScenes::arrival, MalekithScenes::arrivalAgain);
			case "phase1" -> twice(ctx, MalekithScenes::new, MalekithScenes::phase1, null);
			case "phase2" -> twice(ctx, MalekithScenes::new, MalekithScenes::phase2, null);
			case "defeat" -> twice(ctx, MalekithScenes::new, MalekithScenes::defeat, MalekithScenes::defeatAgain);
			default -> twice(ctx, MalekithScenes::new, MalekithScenes::leave, MalekithScenes::leaveAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private static ServerLevel dark(net.minecraft.server.MinecraftServer server) {
		return server.getLevel(Svartalfheim.KEY);
	}

	private <T> T there(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(dark(s)));
	}

	private void go(double x, double up, double z, float yaw, float pitch) {
		command("execute in mcu:svartalfheim run tp @a " + x + " " + (G + up) + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(3);
	}

	private void see(int distance) {
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(distance);
			mc.options.broadcastOptions();
		});
	}

	private static Malekith malekith(ServerLevel level) {
		return level.getEntities(SvartalfEntities.MALEKITH, Entity::isAlive).stream().findFirst().orElse(null);
	}

	private <T> T his(Function<Malekith, T> what, T none) {
		return there(level -> {
			Malekith he = malekith(level);
			return he == null ? none : what.apply(he);
		});
	}

	private void him(Consumer<Malekith> what) {
		his(he -> {
			what.accept(he);
			return true;
		}, false);
	}

	private int action() {
		return his(Trooper::action, -1);
	}

	private int things(EntityType<?> type) {
		return there(level -> level.getEntities(type, Entity::isAlive).size());
	}

	private int elves() {
		return things(SvartalfEntities.DARK_ELF);
	}

	private boolean active() {
		return there(AetherWatch::isActive);
	}

	private boolean full() {
		return there(level -> level.getBlockState(Aether.ALTAR).getValue(AetherAltarBlock.FULL));
	}

	private boolean found() {
		return test(p -> UniqueStones.isFound(p.level().getServer(), InfinityStone.REALITY));
	}

	private boolean done() {
		return test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id("malekith"))).isDone());
	}

	private boolean carries(Item item) {
		return test(p -> p.getInventory().countItem(item) == 1);
	}

	/** Every block of the field, and of what stands around it. */
	private long blocks() {
		return there(level -> {
			long sum = 7;
			for (BlockPos pos : BlockPos.betweenClosed(-30, G - 3, 8, 30, G + 6, 66)) sum = sum * 31 + Block.getId(level.getBlockState(pos));
			return sum;
		});
	}

	private void look() {
		Vec3 at = his(t -> t.getBoundingBox().getCenter().add(0, 0.4, 0), null);
		if (at != null) face(at);
	}

	private void hurt(float amount) {
		server(p -> {
			Malekith he = malekith(dark(p.level().getServer()));
			if (he == null) return;
			he.damageCooldownTime = 0;
			he.hurtServer(p.level(), p.damageSources().playerAttack(p), amount);
		});
	}

	private boolean down(double part) {
		for (int i = 0; i < 700 && his(t -> t.getHealth() > t.getMaxHealth() * part, false); i++) {
			hurt(30);
			ctx.waitTicks(2);
		}
		return his(t -> t.getHealth() <= t.getMaxHealth() * part, false);
	}

	private void alone() {
		sp.getServer().runOnServer(s -> dark(s).getEntities(SvartalfEntities.DARK_ELF, Entity::isAlive).forEach(e -> e.kill(dark(s))));
	}

	/** Where its picture is, and its nose. */
	private Vec3 ship() {
		return ctx.computeOnClient(mc -> {
			for (Entity one : mc.level.entitiesForRendering()) if (one instanceof DarkCruiser it) {
				double[] way = it.way(mc.level.getGameTime());
				return it.position().add(way[0], way[1], way[2]);
			}
			return null;
		});
	}

	private void safe() {
		command("effect give @a minecraft:resistance infinite 4 true");
		command("effect give @a minecraft:regeneration infinite 4 true");
	}

	/** On the road first, for the land to be there. */
	private void land() {
		command("gamerule send_command_feedback false");
		server(this::reset);
		go(0.5, 0, 100.5, 180, 0);
		until(300, () -> there(level -> level.isPositionEntityTicking(Svartalfheim.FIELD) && level.isLoaded(Aether.ALTAR)));
		ctx.waitTicks(60);
	}

	/** Until they fight. */
	private void summon() {
		go(0.5, 0, 52.5, 180, 0);
		check("he comes for whoever walks up to the stone", until(60, this::active));
		check("all of them are down, and fight", until(500, () -> his(he -> !he.isNoAi(), false) && things(SvartalfEntities.DARK_ELF) == 4 && action() != Trooper.AWAKEN && there(level -> level.getEntities(SvartalfEntities.DARK_ELF, Entity::isAlive).stream().noneMatch(DarkElf::isNoAi))));
	}

	/** To the altar and its light, with an orb and the hand on it. */
	private void touch() {
		go(0.5, Aether.ALTAR.getY() - G, -1.6, 0, 35);
		ctx.waitTicks(15);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(6);
	}

	/** What somebody in iron who does not move loses in half a minute, already counted as the difficulty makes it. */
	private void toll(String when) {
		command("effect clear @a");
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
		});
		float[] lost = {0, 0};
		for (int i = 0; i < 600; i++) {
			server(p -> {
				float now = p.getMaxHealth() - p.getHealth();
				lost[0] += now;
				lost[1] = Math.max(lost[1], now);
				p.setHealth(p.getMaxHealth());
			});
			ctx.waitTick();
		}
		McuMod.LOGGER.info("[check] note: {}, in iron, standing still for 30 s: {} health lost, {} at most at once", when, lost[0], lost[1]);
		// Twenty is a whole life: nobody dies of one blow, and there is time to see what comes.
		check(when + ": no single blow is too much (" + lost[1] + ")", lost[1] < 10);
		safe();
	}

	// ------------------------------------------------------------------------------------------------ he comes

	private void arrival() {
		see(12);
		land();
		// Taken in this world already: nothing is left to guard.
		server(p -> UniqueStones.saw(p.level(), InfinityStone.REALITY, "somebody", Aether.ALTAR));
		go(0.5, 0, 54.5, 90, -20);
		check("without the stone he does not come", !until(60, this::active));
		go(0.5, 0, 100.5, 180, 0);
		command("mcu stones release reality");
		ctx.waitTicks(60);
		long before = blocks();
		safe();
		server(p -> p.getInventory().setItem(8, new ItemStack(Phase2Items.CONTAINMENT_ORB)));
		go(0.5, 0, 54.5, 90, -18);
		check("he comes for whoever walks up to it", soon(40, this::active));
		ctx.waitTicks(4); // on purpose: anybody who came at once would be there by now
		check("nobody is there at first", his(he -> true, false) == Boolean.FALSE && elves() == 0);
		Vec3 far = ship();
		check("the ship is far away in the ash", far != null && Math.hypot(far.x, far.z - Z) > 240);
		double[] jump = {0};
		Vec3[] was = {far};
		boolean[] taken = {false};
		for (int i = 1; i < 320 && things(SvartalfEntities.MALEKITH) == 0; i++) {
			ctx.waitTick();
			Vec3 now = ship();
			if (now == null) break;
			jump[0] = Math.max(jump[0], now.distanceTo(was[0]));
			was[0] = now;
			if (i % 5 == 0) {
				face(now);
				if (i % 15 == 0) shot("a1_comes_" + i);
				if (ship() != null) was[0] = ship();
			}
		}
		check("it slides, it does not jump (" + jump[0] + ")", jump[0] < 5);
		check("it stops above the field", Math.hypot(was[0].x - 0.5, was[0].z - Z) < 0.1);
		check("he starts from under it, high up, four with him", his(he -> he.getY() > G + 15, false) && elves() == 4 && things(SvartalfEntities.MALEKITH) == 1);
		check("nothing happens to him in the air", his(he -> {
			he.hurtServer((ServerLevel) he.level(), he.damageSources().generic(), 50);
			return he.getHealth() == he.getMaxHealth();
		}, false));
		face(new Vec3(0.5, G + 12, Z));
		ctx.waitTicks(25);
		shot("a2_down");
		go(14.5, 0, 47.5, 128, -30);
		ctx.waitTicks(15);
		shot("a3_down_side");
		check("they land", until(200, () -> his(he -> !he.isNoAi() && he.onGround(), false)));
		shot("a4_landed");
		until(60, () -> ship() != null && ship().distanceTo(new Vec3(0.5, G + 25, Z)) > 20);
		face(ship() == null ? new Vec3(60, G + 30, Z) : ship());
		shot("a5_leaves");
		check("the ship goes, out of sight", until(260, () -> things(SvartalfEntities.DARK_CRUISER) == 0));
		check("they are where they fight", his(he -> Math.hypot(he.getX() - 0.5, he.getZ() - Z) <= MalekithRules.STANDS + 1, false));
		check("not a block has changed", blocks() == before);
		touch();
		check("nobody takes the stone from under him", !found() && carries(Phase2Items.CONTAINMENT_ORB) && full());
		// Again from the beginning, and the world is closed while they are in the air.
		command("execute in mcu:svartalfheim run mcu malekith stop");
		check("called off, nobody is left", things(SvartalfEntities.MALEKITH) + elves() + things(SvartalfEntities.DARK_CRUISER) == 0);
		go(0.5, 0, 100.5, 180, 0);
		ctx.waitTicks(20);
		go(0.5, 0, 54.5, 180, -10);
		check("he comes again", until(400, () -> his(he -> he.isNoAi(), false)));
		ctx.waitTicks(20);
		see(5);
	}

	private void arrivalAgain() {
		safe();
		check("nobody hangs in the air", until(60, () -> there(level -> level.getEntities(SvartalfEntities.MALEKITH, e -> e.isAlive() && e.isNoAi()).isEmpty())) || things(SvartalfEntities.DARK_CRUISER) == 1);
		check("he comes from the beginning, once", until(700, () -> action() > 0 && things(SvartalfEntities.MALEKITH) == 1) && elves() == 4);
		check("the stone waits", !found() && full());
	}

	// ------------------------------------------------------------------------------------------------ how he fights

	private void watch(String name, Consumer<Integer> then, int... wanted) {
		Set<Integer> left = new HashSet<>();
		for (int one : wanted) left.add(one);
		Draws draws = new Draws(70, Trooper.NONE, Trooper.NONE, Trooper.AWAKEN, Trooper.DAZED);
		for (int i = 0; !left.isEmpty() && draws.goOn(action()); i++) {
			int now = his(t -> t.actionTime() <= 3 ? t.action() : Trooper.NONE, Trooper.NONE);
			if (left.remove(now)) {
				int[] at = switch (now) {
					case MalekithRules.CUTS -> new int[]{8, 7};
					case MalekithRules.SINGULARITY -> new int[]{12, 24};
					case MalekithRules.WAVES -> new int[]{16, 18};
					case MalekithRules.LANCES -> new int[]{16, 9};
					case MalekithRules.BLINK -> new int[]{16, 9};
					default -> new int[]{34, 22};
				};
				for (int k = 0; k < 2; k++) {
					ctx.waitTicks(at[k]);
					look();
					shot(name + "_" + now + (k == 0 ? "_sign" : "_blow"));
				}
				then.accept(now);
			}
			if (i % 60 == 0) apart(i / 60 % 3 == 0 ? 3 : i / 60 % 3 == 1 ? 6 : 12);
			ctx.waitTick();
		}
		check(name + ": all his ways seen, but " + left, left.isEmpty());
	}

	/** That far from him, on the side of the middle. */
	private void apart(double away) {
		Vec3 at = his(Entity::position, null);
		if (at == null) return;
		Vec3 way = new Vec3(0.5, at.y, Z).subtract(at).multiply(1, 0, 1), to = at.add((way.length() < 0.5 ? new Vec3(0, 0, 1) : way.normalize()).scale(away));
		go(to.x, 0, to.z, 180, 0);
		look();
	}

	/** The next one of that kind from there on, told at its first ticks. */
	private boolean waits(int wanted, double away) {
		for (int i = 0; i < 4000; i++) {
			if (his(t -> t.action() == wanted && t.actionTime() <= 2, false)) return true;
			if (i % 40 == 0 && action() == Trooper.NONE) apart(away);
			ctx.waitTick();
		}
		return false;
	}

	private void walk(boolean on) {
		if (on) ctx.getInput().holdKey(options -> options.keyUp);
		else ctx.getInput().releaseKey(options -> options.keyUp);
	}

	private void unhurt() {
		command("effect clear @a");
		server(p -> p.setHealth(p.getMaxHealth()));
	}

	private void phase1() {
		see(8);
		land();
		safe();
		long before = blocks();
		summon();
		check("two rifles, two blades", there(level -> level.getEntities(SvartalfEntities.DARK_ELF, DarkElf::hasRifle).size()) == 2);
		// A shot leaves from the mouth of its rifle.
		go(0.5, 0, 30.5, 0, 0);
		boolean fired = false;
		double off = 99;
		for (int i = 0; i < 600 && !fired; i++) {
			ctx.waitTick();
			off = there(level -> level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.projectile.Projectile.class), e -> e.tickCount <= 1 && e.getOwner() instanceof DarkElf).stream()
					.mapToDouble(e -> Math.abs(e.getY() - e.getOwner().getY() - 1.4)).min().orElse(99));
			fired = off < 90;
		}
		check("they shoot, from the height of their rifle (" + off + ")", fired && off < 0.5);
		apart(6);
		ctx.waitTicks(30);
		look();
		shot("b1_together");
		watch("b2", now -> { }, MalekithRules.CUTS, MalekithRules.SINGULARITY);
		apart(4);
		toll("him and his soldiers");
		alone();
		apart(4);
		toll("him alone");
		check("not a block has changed", blocks() == before);

		// Whoever stands still is drawn in and hurt; whoever walks away is not.
		check("he throws it again", waits(MalekithRules.SINGULARITY, 8));
		ctx.waitTicks(3);
		Vec3 stood = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		go(stood.x + 3.5, 0, stood.z, 0, 0);
		ctx.waitTicks(MalekithRules.SINGULARITY_SIGN + 28);
		Vec3 now = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		check("it pulls whoever stays (" + now.subtract(stood).horizontalDistance() + ")", now.subtract(stood).horizontalDistance() < 2.5);
		ctx.waitTicks(40); // on purpose: the first one has closed by now
		check("and once more", waits(MalekithRules.SINGULARITY, 8));
		unhurt();
		// Away from him, half a second after the sign.
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-(p.getX() - malekith(p.level()).getX()), p.getZ() - malekith(p.level()).getZ())), 0));
		ctx.waitTicks(8);
		walk(true);
		boolean out = true;
		for (int i = 0; i < 48; i++) {
			ctx.waitTick();
			out &= test(p -> p.getHealth() >= p.getMaxHealth());
		}
		walk(false);
		check("whoever walks away gets out of it unhurt", out && there(level -> level.getEntities(SvartalfEntities.DARK_SPHERE, DarkSphere::pulls).stream().noneMatch(s -> s.distanceTo(level.players().getFirst()) < MalekithRules.PULLS)));
		safe();
	}

	/** Over each of the waves of one volley. @return whether none touched them */
	private boolean jumps() {
		boolean clean = true, holds = false;
		for (int i = 0; i < 90 && action() == MalekithRules.WAVES; i++) {
			int since = his(Trooper::actionTime, 0) - MalekithRules.WAVE_SIGN;
			double away = there(level -> level.players().getFirst().position().subtract(malekith(level).position()).horizontalDistance());
			boolean now = false;
			for (int k = 0; k < 2; k++) {
				double left = away - MalekithRules.wave(since - k * MalekithRules.WAVE_APART);
				now |= left <= away && left > 1.2 && left <= 4.6;
			}
			if (now != holds) {
				if (now) ctx.getInput().holdKey(options -> options.keyJump);
				else ctx.getInput().releaseKey(options -> options.keyJump);
				holds = now;
			}
			ctx.waitTick();
			boolean whole = test(p -> p.getHealth() >= p.getMaxHealth());
			if (clean && !whole) McuMod.LOGGER.info("[check] note: touched {} ticks after the first left him, {} away, at {}", since, away, playerY());
			clean &= whole;
		}
		ctx.getInput().releaseKey(options -> options.keyJump);
		return clean;
	}

	private void phase2() {
		see(8);
		land();
		safe();
		long before = blocks();
		summon();
		alone();
		go(-7.5, 0, 46.5, -140, -12);
		check("the stone is on its altar", full());
		check("at six tenths he turns to it", down(MalekithRules.DRAWS) && until(60, () -> action() == Trooper.AWAKEN));
		go(-9.5, 0, his(Entity::getZ, Z) + 9, -140, -12);
		look();
		ctx.waitTicks(22);
		shot("c1_draws");
		ctx.waitTicks(18);
		shot("c1_draws_later");
		check("it is in him, and no longer on the altar", until(60, () -> his(Malekith::hasAether, false)) && until(40, () -> !full()));
		check("though it is nobody's", !found() && his(he -> !(he.getMainHandItem().is(Phase2Items.REALITY_STONE)), false));
		check("he gets nothing back", his(he -> he.getHealth() <= he.getMaxHealth() * MalekithRules.DRAWS, false));
		apart(3.4);
		look();
		shot("c2_with_it");
		int[] open = {0};
		watch("c3", now -> {
			if (now != MalekithRules.UPHEAVAL) return;
			until(200, () -> action() == Trooper.DAZED);
			look();
			for (int i = 0; action() == Trooper.DAZED && i < 200; i++) {
				open[0] = his(Trooper::actionTime, 0);
				if (i == 10) shot("c3_open");
				ctx.waitTick();
			}
		}, MalekithRules.WAVES, MalekithRules.LANCES, MalekithRules.BLINK, MalekithRules.UPHEAVAL);
		check("open for three seconds after his greatest blow (" + open[0] + ")", open[0] >= 55 && open[0] <= 66);
		apart(4);
		toll("him with the Aether");

		// A wave is jumped over. The keys take from two to six ticks to reach the server here: somebody who misses it once has another go.
		boolean clean = false;
		for (int tries = 0; tries < 4 && !clean; tries++) {
			waits(MalekithRules.WAVES, 9);
			apart(10);
			unhurt();
			clean = jumps();
			safe();
		}
		check("whoever jumps in time is not touched", clean);
		safe();
		check("others are called at four tenths", down(0.4) && until(40, () -> things(SvartalfEntities.DARK_CRUISER) == 1) && elves() == 0);
		check("two for one player, from the ship", until(300, () -> elves() == 2) && there(level -> level.getEntities(SvartalfEntities.DARK_ELF, Entity::isAlive).stream().allMatch(e -> e.getY() > G + 10)));
		look();
		ctx.waitTicks(30);
		go(12.5, 0, 50.5, 135, -25);
		shot("c4_help");
		check("the ship leaves again", until(500, () -> things(SvartalfEntities.DARK_CRUISER) == 0));
		check("only once", !until(200, () -> things(SvartalfEntities.DARK_CRUISER) > 0));
		check("not a block has changed", blocks() == before);
	}

	// ------------------------------------------------------------------------------------------------ how it ends

	private void defeat() {
		see(10);
		land();
		safe();
		summon();
		check("with the Aether", down(MalekithRules.DRAWS) && until(300, () -> his(Malekith::hasAether, false)) && until(60, () -> !full()));
		check("he falls", kill());
		go(8.5, 0, 50.5, 150, -12);
		ctx.waitTicks(16);
		shot("d1_falls");
		check("not before the stone is back", !found());
		check("the Aether is on its altar again", until(80, this::full));
		int left = elves();
		check("some of his are left (" + left + ")", left > 0);
		check("it is written down", until(20, this::done));
		check("something to carry it in, for whoever had nothing", until(60, () -> carries(Phase2Items.CONTAINMENT_ORB)));
		check("the ship comes for the others", until(300, () -> things(SvartalfEntities.DARK_CRUISER) == 1) && elves() == left);
		boolean gone = until(700, () -> elves() == 0);
		go(12.5, 0, 52.5, 140, -30);
		shot("d2_they_go");
		check("they go up into it", gone);
		check("and it goes", until(300, () -> things(SvartalfEntities.DARK_CRUISER) == 0) && !active());
		check("he fell: he does not come back", comesNoMore());
		// Once more, to close the world while the Aether flies back.
		command("execute in mcu:svartalfheim run mcu malekith start");
		check("again, for this once", until(500, () -> his(he -> !he.isNoAi(), false) && action() != Trooper.AWAKEN));
		check("with the Aether again", down(MalekithRules.DRAWS) && until(300, () -> his(Malekith::hasAether, false)) && until(60, () -> !full()));
		check("he falls again", kill());
		ctx.waitTicks(12); // on purpose: the Aether is on its way back, not there yet
		check("the altar is still dark", !full());
		see(5);
	}

	private boolean kill() {
		for (int i = 0; i < 900 && things(SvartalfEntities.MALEKITH) > 0; i++) {
			hurt(200);
			ctx.waitTicks(2);
		}
		return things(SvartalfEntities.MALEKITH) == 0;
	}

	private boolean comesNoMore() {
		go(0.5, 0, 100.5, 180, 0);
		ctx.waitTicks(20);
		go(0.5, 0, 52.5, 180, 0);
		return !until(100, this::active);
	}

	private void defeatAgain() {
		check("the stone is on its altar, nobody's", until(100, this::full) && !found());
		check("none of them is left", until(100, () -> things(SvartalfEntities.MALEKITH) + elves() + things(SvartalfEntities.DARK_CRUISER) == 0) && !active());
		check("he does not come back", comesNoMore());
		server(p -> {
			p.getInventory().clearContent();
			p.getInventory().setItem(8, new ItemStack(Phase2Items.CONTAINMENT_ORB));
			p.getInventory().setSelectedSlot(0);
		});
		touch();
		shot("d3_altar");
		check("whoever beat him takes it, once", until(20, () -> carries(Phase2Items.AETHER_VESSEL)) && found() && until(100, () -> !full()));
		touch();
		check("nothing more to take", carries(Phase2Items.AETHER_VESSEL) && test(p -> p.getInventory().countItem(Phase2Items.REALITY_STONE) == 0));
	}

	private void leave() {
		see(8);
		land();
		safe();
		summon();
		check("with the Aether", down(MalekithRules.DRAWS) && until(300, () -> his(Malekith::hasAether, false)) && until(60, () -> !full()));
		check("in the middle of it", until(100, () -> action() != Trooper.AWAKEN));
		see(5);
	}

	private void leaveAgain() {
		int left = elves();
		check("he is still there, once, with the Aether", until(100, () -> things(SvartalfEntities.MALEKITH) == 1) && his(Malekith::hasAether, false) && !full() && !found());
		check("so are his soldiers (" + left + ")", left > 0 && left <= 4);
		check("wounded as he was", his(he -> he.getHealth() < he.getMaxHealth() * 0.62, false));
		check("he goes on", until(200, () -> action() > 0));
		// They fall: nobody is left.
		command("effect clear @a");
		server(p -> p.setHealth(p.getMaxHealth()));
		command("gamemode spectator @a");
		go(16.5, 6, 58.5, 140, 5);
		check("a spectator is nobody to him: he calls the ship", until(500, () -> things(SvartalfEntities.DARK_CRUISER) == 1));
		check("the Aether goes back first", until(60, this::full) && his(he -> !he.hasAether(), true));
		boolean seen = until(400, () -> his(Malekith::isNoAi, false));
		ctx.waitTicks(30);
		shot("e1_goes_up");
		check("he goes up in the light", seen);
		check("all of them are gone", until(500, () -> things(SvartalfEntities.MALEKITH) + elves() == 0));
		check("then the ship", until(300, () -> things(SvartalfEntities.DARK_CRUISER) == 0) && !active() && full());
		go(0.5, 0, 100.5, 180, 0);
		command("gamemode survival @a");
		safe();
		ctx.waitTicks(40);
		summon();
		check("complete again", his(he -> he.getHealth() == he.getMaxHealth() && !he.hasAether(), false) && things(SvartalfEntities.MALEKITH) == 1);
		// Too far away for anything to be awake there.
		go(0.5, 60, 900.5, 180, 0);
		command("gamemode creative @a");
		check("left behind far away, it is over", until(700, () -> !active()));
		go(0.5, 0, 100.5, 180, 0);
		ctx.waitTicks(100); // on purpose: whoever slept there has woken up by now
		check("and nobody is found there later", things(SvartalfEntities.MALEKITH) + elves() == 0 && full() && !found());
	}
}
