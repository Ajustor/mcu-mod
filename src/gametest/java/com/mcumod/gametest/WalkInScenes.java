package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** The suits that open: in, out, and everything that can go wrong halfway. */
final class WalkInScenes extends HeroScenes {

	private static final List<SuitDefinition> SUITS = List.of(Phase2Suits.MARK_43, com.mcumod.phases.phase3.item.Phase3Suits.MARK_45, com.mcumod.phases.phase3.item.Phase3Suits.MARK_46, com.mcumod.phases.phase3.item.Phase3Suits.MARK_47,
			com.mcumod.phases.phase1.item.Phase1Suits.MARK_VIII, com.mcumod.phases.phase1.item.Phase1Suits.MARK_IX, com.mcumod.phases.phase1.item.Phase1Suits.MARK_X);
	/** Fewest and most pieces seen at the end of any tick. */
	private static volatile int least, most;
	private static boolean counting;

	WalkInScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	/** @param trouble the equipment and what can go wrong, otherwise the pictures */
	void run(boolean trouble) {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		if (!counting) ServerTickEvents.END_SERVER_TICK.register(server -> {
			int n = pieces(server);
			least = Math.min(least, n);
			most = Math.max(most, n);
		});
		counting = true;
		if (trouble) {
			equipment();
			interruptions(SUITS.getFirst());
		} else {
			for (SuitDefinition suit : SUITS) both(suit);
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private static int pieces(MinecraftServer server) {
		int n = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += one(p.getInventory().getItem(i));
		}
		for (SuitSentry suit : server.overworld().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved())) {
			for (SuitPiece piece : SuitPiece.values()) n += one(suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)));
		}
		for (ItemEntity item : server.overworld().getEntities(EntityTypes.ITEM, e -> !e.isRemoved())) n += one(item.getItem());
		return n;
	}

	private static int one(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem piece && piece.equipMode() == SuitEquipMode.WALK_IN ? stack.getCount() : 0;
	}

	private void start(SuitDefinition suit) {
		command("kill @e[type=mcu:suit_sentry]");
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			com.mcumod.core.progression.HeroPowers.grantPath(p, com.mcumod.phases.phase1.ability.IronManAbilities.PATH);
			maxOut(p, com.mcumod.phases.phase1.ability.IronManAbilities.PATH);
			p.getInventory().clearContent();
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
		});
		command("tp @a 60.5 " + (int) Math.round(playerY()) + " -2.5 180 5");
		refill();
		ctx.waitTicks(70); // the call has to be ready again
		least = most = 4;
	}

	private void look(CameraType camera, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(camera);
			mc.player.setXRot(pitch);
		});
	}

	private boolean worn() {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (one(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece))) == 0) return false;
			return true;
		});
	}

	private SuitSentry suit() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).stream().findFirst().orElse(null));
	}

	private void whole(String what) {
		int now = sp.getServer().computeOnServer(WalkInScenes::pieces);
		check(what + ": four pieces at every tick (" + least + " to " + most + ", now " + now + ")", least == 4 && most == 4 && now == 4);
		least = most = 4;
	}

	/** The owner clicks on the suit. */
	private void enter() {
		server(p -> p.interactOn(p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
	}

	private void both(SuitDefinition suit) {
		String id = suit.id();
		for (CameraType camera : new CameraType[]{CameraType.THIRD_PERSON_FRONT, CameraType.FIRST_PERSON}) {
			String view = id + (camera == CameraType.FIRST_PERSON ? "_first" : "_third");
			start(suit);
			look(camera, 8);
			double z = playerZ();
			tap(Keys.SLOT_5, 5);
			shot(view + "_out_1");
			ctx.waitTicks(7);
			shot(view + "_out_2");
			ctx.waitTicks(8);
			shot(view + "_out_3");
			ctx.waitTicks(8);
			shot(view + "_out_4");
			ctx.waitTicks(20);
			check(id + " stands on its own, shut", soon(60, () -> suit() != null && !suit().isBusy() && !worn()));
			check(id + " its wearer is in front (" + (z - playerZ()) + ")", z - playerZ() > 1.1 && z - playerZ() < 1.5);
			whole(id + " out");
			ctx.runOnClient(mc -> mc.player.setYRot(0));
			look(camera == CameraType.FIRST_PERSON ? camera : CameraType.THIRD_PERSON_BACK, 12);
			ctx.waitTicks(5);
			enter();
			ctx.waitTicks(8);
			shot(view + "_in_1");
			ctx.waitTicks(7);
			shot(view + "_in_2");
			look(camera, 0);
			ctx.waitTicks(5);
			shot(view + "_in_3");
			ctx.waitTicks(10);
			shot(view + "_in_4");
			ctx.waitTicks(7);
			shot(view + "_in_5");
			ctx.waitTicks(3);
			shot(view + "_in_6");
			ctx.waitTicks(12);
			check(id + " closed on its wearer", soon(60, () -> worn() && suit() == null));
			check(id + " back where it stood (" + (z - playerZ()) + ")", Math.abs(z - playerZ()) < 0.1);
			whole(id + " in");
		}
	}

	private void equipment() {
		start(com.mcumod.phases.phase3.item.Phase3Suits.MARK_46);
		look(CameraType.FIRST_PERSON, 5);
		target(-7);
		ctx.waitTicks(5);
		float plain = hit(6);
		float hurt = struck(6);
		refill();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		shot("mark46_analysis");
		check("studied enemy shines", test(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, e -> e.isCurrentlyGlowing()).size() == 1));
		float strong = hit(6), soft = struck(6);
		check("they are hit harder (" + plain + " then " + strong + ")", strong > plain * 1.3f && strong < plain * 1.4f);
		check("and hurt less (" + hurt + " then " + soft + ")", soft < hurt * 0.7f);
		ctx.waitTicks(200); // on purpose: the study lasts for so many ticks
		check("not for ever (" + plain + ")", Math.abs(hit(6) - plain) < 0.1f);

		start(com.mcumod.phases.phase3.item.Phase3Suits.MARK_47);
		clearTargets();
		command("summon minecraft:iron_golem 60.5 " + (int) Math.round(playerY()) + " -10");
		look(CameraType.FIRST_PERSON, -15);
		ctx.runOnClient(mc -> mc.player.setXRot(3));
		ctx.waitTicks(5);
		double ground = golemAt().y;
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.setXRot(-30));
		ctx.waitTicks(16);
		shot("mark47_rescue");
		check("carried off the ground (" + (golemAt().y - ground) + ")", golemAt().y - ground > 1.5);
		double before = golemAt().z;
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(20);
		soon(40, () -> before - golemAt().z > 5);
		check("thrown away (" + (before - golemAt().z) + ")", before - golemAt().z > 5);
		clearTargets();
	}

	private net.minecraft.world.phys.Vec3 golemAt() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst().position());
	}

	/** What a blow of the wearer takes from the golem. */
	private float hit(float damage) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var golem = p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			golem.damageCooldownTime = 0;
			float before = golem.getHealth();
			golem.hurtServer(p.level(), p.damageSources().playerAttack(p), damage);
			return before - golem.getHealth();
		});
	}

	/** What a blow of the golem takes from the wearer. */
	private float struck(float damage) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var golem = p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			p.damageCooldownTime = 0;
			p.setHealth(p.getMaxHealth());
			float before = p.getHealth();
			p.hurtServer(p.level(), p.damageSources().mobAttack(golem), damage);
			return before - p.getHealth();
		});
	}

	private void out(SuitDefinition suit) {
		start(suit);
		tap(Keys.SLOT_5, 45);
	}

	private void interruptions(SuitDefinition suit) {
		look(CameraType.FIRST_PERSON, 5);
		out(suit);
		enter();
		ctx.waitTicks(16);
		command("execute as @a at @s run tp @s ~10 ~ ~");
		ctx.waitTicks(25);
		check("walked away: it shuts, empty", soon(60, () -> suit() != null && !suit().isBusy() && !worn()));
		whole("walked away");

		out(suit);
		enter();
		ctx.waitTicks(10);
		refill();
		tap(Keys.SLOT_5, 45);
		check("called while it opens: they still get in", worn() && suit() == null);
		whole("called meanwhile");

		start(suit);
		tap(Keys.SLOT_5, 10);
		enter();
		enter();
		ctx.waitTicks(40);
		check("clicked while it opens: they still get out", soon(60, () -> !worn() && suit() != null && !suit().isBusy()));
		whole("clicked meanwhile");

		out(suit);
		enter();
		ctx.waitTicks(20);
		server(p -> p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst().kill(p.level()));
		ctx.waitTicks(30);
		check("destroyed around them: the pieces drop", soon(60, () -> suit() == null && !worn()));
		whole("destroyed");

		start(suit);
		command("tp @a ~ ~12 ~");
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 3);
		check("not in mid-air", worn() && suit() == null);
		ctx.waitTicks(40);

		// Last: whoever plays the test dies.
		out(suit);
		int y = (int) Math.round(playerY());
		enter();
		ctx.waitTicks(18);
		server(p -> p.kill(p.level()));
		ctx.waitTicks(10);
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> {
			mc.player.respawn();
			mc.gui.setScreen(null);
		});
		ctx.waitTicks(20);
		command("tp @a 60.5 " + y + " -6.5 180 5"); // they come back to life far away, where it is not loaded
		ctx.waitTicks(60);
		check("dead halfway: it shuts, empty", soon(100, () -> suit() != null && !suit().isBusy()));
		least = most = 4;
		ctx.waitTicks(5);
		whole("dead");
	}
}
