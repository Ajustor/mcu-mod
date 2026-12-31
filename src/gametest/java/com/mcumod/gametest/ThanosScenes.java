package com.mcumod.gametest;

import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.hela.entity.HelaEntities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.titan.Titan;
import com.mcumod.phases.phase3.titan.TitanPlan;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.thanos.ThanosItems;
import com.mcumod.phases.thanos.ThanosModule;
import com.mcumod.phases.thanos.entity.FallingMoon;
import com.mcumod.phases.thanos.entity.Thanos;
import com.mcumod.phases.thanos.entity.ThanosEntities;
import com.mcumod.phases.thanos.entity.ThanosRules;
import com.mcumod.phases.ultron.entity.UltronEntities;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** Thanos on Titan. Parts: look, poses, call, act, fight, snap, rewards, keep. */
final class ThanosScenes extends HydraFights {

	private static final int G = TitanPlan.GROUND;

	private ThanosScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "look" -> twice(ctx, ThanosScenes::new, ThanosScenes::portraits, null);
			case "poses" -> twice(ctx, ThanosScenes::new, ThanosScenes::poses, null);
			case "call" -> twice(ctx, ThanosScenes::new, ThanosScenes::call, null);
			case "fight" -> twice(ctx, ThanosScenes::new, ThanosScenes::fight, null);
			case "act" -> twice(ctx, ThanosScenes::new, ThanosScenes::act, null);
			case "snap" -> twice(ctx, ThanosScenes::new, ThanosScenes::snap, null);
			case "rewards" -> twice(ctx, ThanosScenes::new, ThanosScenes::rewards, null);
			default -> twice(ctx, ThanosScenes::new, ThanosScenes::keep, ThanosScenes::keepAgain);
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void hud(boolean shown) {
		ctx.runOnClient(mc -> {
			if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle();
		});
	}

	private void fov(int degrees) {
		ctx.runOnClient(mc -> mc.options.fov().set(degrees));
	}

	private void camera(CameraType type) {
		ctx.runOnClient(mc -> mc.options.setCameraType(type));
	}

	private void eye(double x, double up, double z, double tx, double tup, double tz) {
		put(x, high + up, z);
		face(new Vec3(tx, high + tup, tz));
	}

	private void gone() {
		server(p -> p.level().getEntities(EntityTypeTest.forClass(Entity.class), e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard));
	}

	private <T extends Trooper> void stand(EntityType<T> type, double x, double z, float turn, int action) {
		server(p -> pose(type.create(p.level(), EntitySpawnReason.COMMAND), p.level(), x, z, turn, action));
	}

	private void pose(Trooper one, ServerLevel level, double x, double z, float turn, int action) {
		one.setNoAi(true);
		one.snapTo(x, high, z, 180 + turn, 0);
		one.setYBodyRot(180 + turn);
		one.setYHeadRot(180 + turn);
		level.addFreshEntity(one);
		if (action != 0) one.act(action);
	}

	/** Him, at that point of the fight. */
	private void him(double x, double z, float turn, int phase, int action) {
		command("summon mcu:thanos " + x + " " + high + " " + z + " {NoAI:1b,phase:" + phase + ",Rotation:[" + (180 + turn) + "f,0f]}");
		server(p -> all(p.level(), ThanosEntities.THANOS).stream().filter(t -> Math.abs(t.getX() - x) < 0.3).forEach(t -> {
			t.setYBodyRot(180 + turn);
			t.setYHeadRot(180 + turn);
			if (action != 0) t.act(action);
		}));
	}

	private void there(double x, double up, double z, float yaw, float pitch) {
		command("execute in mcu:titan run tp @a " + x + " " + (G + up) + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(4);
	}

	private void land() {
		command("execute in mcu:titan run forceload add -40 -40 40 40");
		there(0.5, 0, 8.5, 180, 0);
		ctx.waitTicks(60);
	}

	private static Thanos thanos(ServerLevel level) {
		return level.getEntities(ThanosEntities.THANOS, Entity::isAlive).stream().findFirst().orElse(null);
	}

	/** Of him, on Titan; that value when he is not there. */
	private <T> T his(Function<Thanos, T> what, T none) {
		return sp.getServer().computeOnServer(s -> {
			Thanos he = thanos(s.getLevel(Titan.KEY));
			return he == null ? none : what.apply(he);
		});
	}

	private void him(Consumer<Thanos> what) {
		sp.getServer().runOnServer(s -> {
			Thanos he = thanos(s.getLevel(Titan.KEY));
			if (he != null) what.accept(he);
		});
	}

	private int action() {
		return his(Trooper::action, -1);
	}

	private void look() {
		Vec3 at = his(t -> t.getBoundingBox().getCenter().add(0, 0.4, 0), null);
		if (at != null) face(at);
	}

	private void hurt(float amount) {
		server(p -> {
			Thanos he = thanos(p.level());
			if (he == null) return;
			he.damageCooldownTime = 0;
			he.hurtServer(p.level(), p.damageSources().playerAttack(p), amount);
		});
	}

	/** Down to that part of his health, blow after blow. */
	private boolean down(double part) {
		for (int i = 0; i < 500 && his(t -> t.getHealth() > t.getMaxHealth() * part, false); i++) {
			hurt(30);
			ctx.waitTicks(2);
		}
		return his(t -> t.getHealth() <= t.getMaxHealth() * part, false);
	}

	private int things(EntityType<?> type) {
		return sp.getServer().computeOnServer(s -> s.getLevel(Titan.KEY).getEntities(type, Entity::isAlive).size());
	}

	private boolean carries(Item item) {
		return test(p -> p.getInventory().countItem(item) == 1);
	}

	private void crouch(boolean on) {
		if (on) ctx.getInput().holdKey(options -> options.keyShift);
		else ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(3);
	}

	/** Empty-handed or not, crouched, on the ground in front of one. */
	private void touch() {
		crouch(true);
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 60));
		ctx.waitTicks(3);
		use();
		crouch(false);
	}

	private void summon() {
		command("execute in mcu:titan run mcu thanos start");
		check("he comes", until(40, () -> action() >= 0));
	}

	// ------------------------------------------------------------------------------------------------ how he looks

	private void portraits() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		hud(false);
		fov(45);
		for (float turn : new float[]{25, 90, 160}) {
			gone();
			him(-2.6, 6, turn, 1, 0);
			him(0, 6, turn, 2, 0);
			stand(HelaEntities.HELA, 2.1, 6, turn, 0);
			stand(UltronEntities.ULTRON, 3.9, 6, turn, 0);
			eye(0.5, 0.3, 0.2, 0.5, 1.5, 6);
			settle();
			shot("a_beside_" + (int) turn);
		}
		gone();
		him(-0.9, 5, 22, 1, 0);
		him(1.0, 5, -22, 2, 0);
		eye(0, 0.9, 2.2, 0, 2.15, 5);
		settle();
		shot("b_faces");
		gone();
		him(0, 5, 20, 1, 0);
		eye(0, 0, 1.2, 0, 1.55, 5);
		settle();
		shot("c_whole");
		// A double, a piece of the moon, his blade in the air.
		gone();
		stand(ThanosEntities.DOUBLE, -2.4, 6, 20, 0);
		stand(ThanosEntities.DOUBLE, 0, 6, 0, ThanosRules.SWEEP);
		him(2.6, 6, -20, 2, 0);
		eye(0, 0.3, 0.2, 0, 1.4, 6);
		ctx.waitTicks(17);
		shot("d_doubles");

		// Worn and held.
		gone();
		hud(true);
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			dress(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ThanosItems.BLADE));
		});
		hud(false);
		fov(40);
		command("tp @a 0.5 " + high + " 0.5 180 5");
		camera(CameraType.THIRD_PERSON_FRONT);
		ctx.waitTicks(20);
		shot("e_worn");
		camera(CameraType.THIRD_PERSON_BACK);
		ctx.waitTicks(5);
		shot("f_from_behind");
		camera(CameraType.FIRST_PERSON);
		fov(70);
		hud(true);
		ctx.waitTicks(220); // until the advancements have been announced
		shot("g_first_person");
		ctx.getInput().pressKey(options -> options.keyInventory);
		ctx.waitTicks(8);
		shot("h_inventory");
		ctx.setScreen(() -> null);
	}

	private static void dress(ServerPlayer p) {
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		SuitPiece[] pieces = {SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS};
		for (int i = 0; i < 4; i++) p.setItemSlot(slots[i], new ItemStack(Phase1Items.piece(Phase3Suits.THANOS, pieces[i])));
	}

	private void poses() {
		ground(0, 0, 40);
		command("gamemode spectator @a");
		hud(false);
		fov(45);
		int[][] poses = {{Thanos.ARRIVE, 10, 1}, {Thanos.ARRIVE, 26, 1}, {Thanos.ARRIVE, 72, 1}, {Trooper.AWAKEN, 22, 2}, {Trooper.AWAKEN, 46, 2}, {ThanosRules.SWEEP, 13, 1}, {ThanosRules.SWEEP, 20, 1}, {ThanosRules.WHIRL, 32, 1},
				{ThanosRules.HURL, 14, 1}, {ThanosRules.POWER, 17, 2}, {ThanosRules.POWER, 31, 2}, {ThanosRules.SPACE, 16, 2}, {ThanosRules.REALITY, 30, 2}, {ThanosRules.SOUL, 20, 2}, {ThanosRules.SOUL, 31, 2},
				{ThanosRules.MOON, 16, 3}, {ThanosRules.MOON, 42, 3}, {ThanosRules.SNAP, 60, 3}, {Trooper.DAZED, 14, 3}};
		for (int i = 0; i < poses.length; i++) {
			gone();
			him(-1.7, 6, 40, poses[i][2], poses[i][0]);
			him(1.7, 6, -40, poses[i][2], poses[i][0]);
			if (i == 0) {
				eye(0, 0.3, 0, 0, 1.6, 6);
				settle();
				gone();
				him(-1.7, 6, 40, poses[i][2], poses[i][0]);
				him(1.7, 6, -40, poses[i][2], poses[i][0]);
			}
			ctx.waitTicks(poses[i][1]);
			shot(String.format("p%02d_%d_%d", i, poses[i][0], poses[i][1]));
		}
		hud(true);
	}

	// ------------------------------------------------------------------------------------------------ Titan

	private void call() {
		server(this::reset);
		check("no deed yet", test(p -> Stories.progress(p).deed("use:" + ThanosModule.LANDED) == 0));
		land();
		check("setting foot there is what was asked", within(60, p -> Stories.progress(p).deed("use:" + ThanosModule.LANDED) == 1));
		touch();
		ctx.waitTicks(10); // on purpose: he comes at once, to whoever he comes for
		check("without a stone, nobody comes", action() < 0);
		shot("a_nothing");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD)));
		server(p -> p.getInventory().setItem(5, new ItemStack(Phase2Items.SPACE_STONE)));
		touch();
		ctx.waitTicks(10); // on purpose: he comes at once, to whoever he comes for
		check("nor with a weapon in the hand", action() < 0);
		server(p -> p.getInventory().setItem(p.getInventory().getSelectedSlot(), ItemStack.EMPTY));
		command("difficulty peaceful");
		touch();
		ctx.waitTicks(10); // on purpose: he comes at once, to whoever he comes for
		check("nor in a peaceful world", action() < 0);
		command("difficulty normal");
		ctx.waitTicks(5);
		touch();
		check("with a stone on them, he comes", until(20, () -> action() == Thanos.ARRIVE));
		there(3.5, 0, -12.5, 160, -4);
		ctx.waitTicks(8);
		shot("b_hole");
		ctx.waitTicks(20);
		shot("c_out");
		float whole = his(Thanos::getHealth, 0f);
		hurt(50);
		check("nothing reaches him yet", his(t -> t.getHealth() == whole, false));
		touch();
		ctx.waitTicks(4); // on purpose: he comes at once, and one more must not
		check("only one of him", things(ThanosEntities.THANOS) == 1);
		ctx.waitTicks(24);
		look();
		shot("d_speaks");
		check("then he fights", until(160, () -> action() != Thanos.ARRIVE));
		command("effect give @a minecraft:resistance infinite 4 true");
		check("the stone is still theirs", carries(Phase2Items.SPACE_STONE));
		// Nobody left: he goes, a while later.
		there(0.5, 0, 180, 0, 0);
		check("he waits a while", his(t -> true, false));
		check("then he goes", until(ThanosRules.DESERTED + 60, () -> action() < 0));
		there(0.5, 0, 8.5, 180, 0);
		ctx.waitTicks(20);
		touch();
		check("and comes back when called again", until(20, () -> action() == Thanos.ARRIVE));
		command("execute in mcu:titan run mcu thanos stop");
		check("the command sends him away", action() < 0);
	}

	/** Every way he has to strike in a phase, each from its beginning, and with its picture. */
	private void see(String name, int... wanted) {
		Set<Integer> left = new HashSet<>();
		for (int one : wanted) left.add(one);
		Draws draws = new Draws(60, Trooper.NONE, Trooper.NONE, Trooper.AWAKEN, Thanos.ARRIVE);
		for (int i = 0; !left.isEmpty() && draws.goOn(action()); i++) {
			int now = his(t -> t.actionTime() <= 10 ? t.action() : Trooper.NONE, Trooper.NONE);
			if (left.remove(now)) {
				int[] at = switch (now) {
					case ThanosRules.SWEEP -> new int[]{12, 7};
					case ThanosRules.WHIRL -> new int[]{18, 14};
					case ThanosRules.HURL -> new int[]{16, 14};
					case ThanosRules.POWER -> new int[]{18, 16};
					case ThanosRules.SPACE -> new int[]{16, 12};
					case ThanosRules.REALITY -> new int[]{20, 6};
					case ThanosRules.SOUL -> new int[]{18, 24};
					default -> new int[]{26, 13};
				};
				for (int k = 0; k < 2; k++) {
					// Near him, it is back in his hand within a second.
					if (now == ThanosRules.HURL && k == 1) check("his blade is in the air", soon(30, () -> things(ThanosEntities.HURLED_BLADE) == 1 && !his(Thanos::isArmed, true)));
					else ctx.waitTicks(at[k]);
					// Before the first picture: they are called at the sixth tick, and the first of them is down at the forty-sixth.
					if (now == ThanosRules.MOON && k == 0) check("the moon comes down in pieces", things(ThanosEntities.FALLING_MOON) >= 3);
					look();
					shot(name + "_" + now + (k == 0 ? "_sign" : "_blow"));
				}
				if (now == ThanosRules.SOUL) check("three doubles", things(ThanosEntities.DOUBLE) == 3);
			}
			// Now near, now far, so that all of them have a reason.
			if (i % 60 == 0) {
				double away = i / 60 % 3 == 0 ? 3 : i / 60 % 3 == 1 ? 7 : 13;
				Vec3 at = his(Entity::position, Vec3.ZERO), to = at.add(at.scale(-1).multiply(1, 0, 1).normalize().scale(away));
				there(to.x, 0, to.z, 180, 0);
			}
			ctx.waitTick();
		}
		check(name + ": all his ways seen, but " + left, left.isEmpty());
	}

	private void fight() {
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		command("effect give @a minecraft:regeneration infinite 4 true");
		land();
		long before = blocks();
		summon();
		check("he fights", until(200, () -> action() != Thanos.ARRIVE));
		see("f1", ThanosRules.SWEEP, ThanosRules.WHIRL, ThanosRules.HURL);
		check("two thirds left, he changes", down(0.6666) && until(40, () -> his(Thanos::phase, 0) == 2));
		check("the gauntlet", until(20, () -> action() == Trooper.AWAKEN));
		there(0.5, 0, 0, 180, 0);
		look();
		ctx.waitTicks(40);
		shot("f1_changes");
		see("f2", ThanosRules.POWER, ThanosRules.SPACE, ThanosRules.REALITY, ThanosRules.SOUL);
		check("a third left, he changes again", down(0.3333) && until(40, () -> his(Thanos::phase, 0) == 3));
		see("f3", ThanosRules.MOON);
		until(80, () -> things(ThanosEntities.FALLING_MOON) == 0);
		check("not a block has changed", blocks() == before);
		// Out of reach, and pulled away.
		him(t -> t.teleportTo(0, G + 1, 70));
		ctx.waitTicks(12);
		check("he belongs on the square", soon(40, () -> his(t -> Math.hypot(t.getX(), t.getZ()) <= ThanosRules.STANDS + 1, false)));
		there(0.5, 0, 50, 180, 0);
		float whole = his(Thanos::getHealth, 0f);
		hurt(50);
		check("nothing reaches him from outside", his(t -> t.getHealth() >= whole, false));
	}

	private long blocks() {
		return sp.getServer().computeOnServer(s -> {
			long sum = 7;
			for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(-28, G - 3, -28, 28, G + 3, 28)) sum = sum * 31 + net.minecraft.world.level.block.Block.getId(s.getLevel(Titan.KEY).getBlockState(pos));
			return sum;
		});
	}

	/** The five missions, one after the other, as the journal tells them. */
	private void act() {
		List<String> before = sp.getServer().computeOnServer(server -> Stories.of(server.registryAccess()).entries().stream().filter(e -> !e.act().equals("mcu:infinity")).map(e -> e.id()).toList());
		for (String one : before) skip(one);
		ctx.waitTicks(10);
		soon(60, () -> goal().equals("wakanda#0"));
		check("after Dormammu, T'Challa (" + goal() + ")", goal().equals("wakanda#0"));
		journal("a_wakanda");
		did("mcu:tchalla_calls");
		check("then the dome (" + goal() + ")", goal().equals("dome#0"));
		journal("b_dome");
		skip("mcu:infinity/dome");
		ctx.waitTicks(10);
		soon(60, () -> goal().equals("titan#0"));
		check("then Titan (" + goal() + ")", goal().equals("titan#0"));
		journal("c_titan");
		land();
		check("landing there is enough (" + goal() + ")", until(80, () -> goal().equals("thanos#0")));
		journal("d_thanos");
		server(com.mcumod.phases.thanos.ThanosRewards::give);
		ctx.waitTicks(10);
		soon(60, () -> goal().equals("rest#0"));
		check("then Fury (" + goal() + ")", goal().equals("rest#0"));
		check("the ships do not come by themselves yet", !finished());
		skip("mcu:infinity/rest");
		ctx.waitTicks(10);
		ctx.waitTicks(10);
		soon(60, this::finished);
		check("it is over (" + goal() + ")", finished());
	}

	private void skip(String mission) {
		command("execute as @a run mcu story skip " + mission);
	}

	private boolean finished() {
		return test(p -> Stories.of(p.registryAccess()).entries().stream().filter(e -> e.act().equals("mcu:infinity")).allMatch(e -> Stories.progress(p).isDone(e.id())));
	}

	private void did(String what) {
		server(p -> Stories.used(p, what));
		ctx.waitTicks(10);
	}

	private void journal(String name) {
		ctx.waitTicks(10);
		tap(Keys.JOURNAL, 10);
		shot(name);
		tap(Keys.JOURNAL, 6);
	}

	private void snap() {
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		land();
		summon();
		until(200, () -> action() != Thanos.ARRIVE);
		check("down to the last third", down(0.60) && until(80, () -> action() != Trooper.AWAKEN) && down(0.30));
		check("he raises his fingers", until(1200, () -> action() == ThanosRules.SNAP));
		Vec3 at = his(Entity::position, Vec3.ZERO);
		there(at.x, 0, at.z + 4, 180, -8);
		ctx.waitTicks(50);
		look();
		shot("a_fingers");
		for (int i = 0; i < 3; i++) {
			hurt(1);
			ctx.waitTicks(2);
		}
		check("three small blows stop him", until(10, () -> action() == Trooper.DAZED));
		shot("b_stopped");
		// His blows throw one far on a world where one weighs so little: back in front of him now and then.
		boolean again = false;
		for (int i = 0; i < 24 && !again; i++) {
			there(0.5, 0, 4.5, 180, 0);
			again = until(50, () -> action() == ThanosRules.SNAP);
		}
		check("again, later", again);
		command("effect clear @a");
		server(p -> p.setHealth(4));
		float before = his(Thanos::getHealth, 0f);
		// Far from what else could hurt.
		at = his(Entity::position, Vec3.ZERO);
		there(at.x, 0, at.z + 6, 180, 0);
		check("left alone, he ends it", until(ThanosRules.SNAP_LASTS + 20, () -> action() != ThanosRules.SNAP));
		shot("c_snapped");
		float after = his(Thanos::getHealth, 0f), most = his(Thanos::getMaxHealth, 1f);
		check("and has his strength back: " + before + " " + after, after - before > most * 0.2);
		check("nobody is erased, only down", test(p -> p.isAlive() && p.getHealth() >= 1 && p.getHealth() < 4));
		check("he does not go back to an earlier way of fighting", his(Thanos::phase, 0) == 3);
	}

	private void rewards() {
		server(p -> {
			reset(p);
			p.getInventory().setItem(5, new ItemStack(Phase2Items.SPACE_STONE));
		});
		command("effect give @a minecraft:resistance infinite 4 true");
		land();
		summon();
		until(200, () -> action() != Thanos.ARRIVE);
		until(40, () -> his(t -> t.tickCount > 125, false));
		for (int i = 0; i < 600 && action() >= 0; i++) {
			hurt(200);
			ctx.waitTicks(2);
		}
		check("he falls", action() < 0);
		ctx.waitTicks(20);
		shot("a_he_falls");
		List<Item> all = new ArrayList<>(List.of(ThanosItems.BLADE));
		for (SuitPiece piece : SuitPiece.values()) all.add(Phase1Items.piece(Phase3Suits.THANOS, piece));
		for (Item one : all) check("theirs: " + one, until(60, () -> carries(one)));
		check("no stone but the one they had", carries(Phase2Items.SPACE_STONE));
		check("done, for the story", test(p -> Stories.progress(p).deed("use:" + ThanosModule.BEATEN) == 1));
		check("no double left", things(ThanosEntities.DOUBLE) == 0);
		// A second time: nothing twice.
		server(p -> com.mcumod.phases.thanos.ThanosRewards.give(p));
		ctx.waitTicks(20);
		for (Item one : all) check("not twice: " + one, carries(one));

		// The blade.
		gone();
		server(p -> {
			p.getInventory().clearContent();
			dress(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ThanosItems.BLADE));
		});
		ctx.waitTicks(5);
		check("the armour is a little better than netherite", soon(40, () -> test(p -> p.getArmorValue() == 24)));
		there(0.5, 0, 8.5, 180, 4);
		for (double x : new double[]{-1.5, 0.5, 2.5}) command("execute in mcu:titan run summon minecraft:husk " + x + " " + G + " 5.8 {NoAI:1b,Tags:[t]}");
		ctx.waitTicks(10);
		use();
		check("one blow for the three of them", wounded() == 3);
		shot("b_sweep");
		ctx.waitTicks(40);
		command("execute in mcu:titan run kill @e[tag=t]");
		command("execute in mcu:titan run summon minecraft:husk 0.5 " + G + " -1.5 {NoAI:1b,Tags:[t]}");
		ctx.waitTicks(25);
		crouch(true);
		// It is back in less than a second: looked at from the click on.
		ctx.getInput().pressKey(options -> options.keyUse);
		boolean thrown = soon(20, () -> things(ThanosEntities.THROWN_BLADE) == 1 && !carries(ThanosItems.BLADE));
		shot("c_thrown");
		crouch(false);
		check("thrown, it is no longer in the hand", thrown);
		check("strikes, and comes back", until(80, () -> carries(ThanosItems.BLADE)) && things(ThanosEntities.THROWN_BLADE) == 0 && wounded() == 1);
	}

	private long wounded() {
		return sp.getServer().computeOnServer(s -> s.getLevel(Titan.KEY).getEntities(net.minecraft.world.entity.EntityTypes.HUSK, h -> h.getHealth() < h.getMaxHealth() || h.isDeadOrDying()).stream().count());
	}

	private void keep() {
		ctx.runOnClient(mc -> mc.options.renderDistance().set(5));
		server(this::reset);
		command("effect give @a minecraft:resistance infinite 4 true");
		land();
		summon();
		until(200, () -> action() != Thanos.ARRIVE);
		check("half way through", down(0.5) && until(100, () -> his(Thanos::phase, 0) == 2));
		check("no longer rising", until(100, () -> action() != Trooper.AWAKEN));
	}

	private void keepAgain() {
		check("he is still there, once", until(100, () -> things(ThanosEntities.THANOS) == 1));
		check("where he was in the fight", his(Thanos::phase, 0) == 2 && his(t -> t.getHealth() < t.getMaxHealth() * 0.6, false));
		check("nothing of his blows is left over", things(ThanosEntities.HURLED_BLADE) + things(ThanosEntities.FALLING_MOON) == 0 || his(t -> t.tickCount > 40, false));
		check("he goes on fighting", until(200, () -> action() > 0));
		for (int i = 0; i < 600 && action() >= 0; i++) {
			hurt(200);
			ctx.waitTicks(2);
		}
		check("whoever fought him before is still rewarded", until(100, () -> carries(ThanosItems.BLADE)));
	}
}
