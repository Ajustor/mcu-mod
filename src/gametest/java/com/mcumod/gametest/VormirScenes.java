package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.vormir.Vormir;
import com.mcumod.phases.phase3.vormir.VormirPlan;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Vormir: the journey, the path, the price, and what the stone shows. */
final class VormirScenes extends HeroScenes {

	VormirScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	private boolean here() {
		return test(p -> p.level().dimension().equals(Vormir.KEY));
	}

	private void there(double x, double y, double z, float yaw, float pitch, String name) {
		command("execute in mcu:vormir run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.waitTicks(50);
		shot(name);
	}

	private void useAltar(boolean crouching) {
		if (crouching) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(3);
	}

	private int wolves() {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (ServerLevel level : s.getAllLevels()) n += level.getEntities(EntityTypes.WOLF, w -> w.isAlive()).size();
			return n;
		});
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
		});
		settle();
		refill();
		command("execute at @p run summon minecraft:wolf ~1 ~ ~"); // within reach of the column
		ctx.waitTicks(5);
		server(p -> p.level().getEntities(EntityTypes.WOLF, w -> true).forEach(w -> {
			w.tame(p);
			w.setNoAi(true); // it stays near him until they leave
		}));
		ctx.runOnClient(mc -> ClientPlayNetworking.send(DestinationPayload.realm(McuMod.id("vormir"))));
		ctx.waitTicks(5);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6));
		check("the Bifrost leads to Vormir", until(500, this::here));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_6));
		ctx.waitTicks(130);
		soon(200, () -> test(p -> p.onGround()));
		check("on firm ground, unhurt (" + playerZ() + ")", test(p -> p.onGround() && Math.abs(p.getY() - VormirPlan.FOOT) < 1.6 && p.getHealth() >= p.getMaxHealth() - 1));
		check("the wolf came along", test(p -> p.level().getEntities(EntityTypes.WOLF, w -> w.isAlive()).size() == 1));
		server(p -> p.level().getEntities(EntityTypes.WOLF, w -> true).forEach(w -> w.setNoAi(false)));
		check("the keeper is there, alone", test(p -> p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.KEEPER).size() == 1));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		shot("w1_arrival");
		command("execute in mcu:vormir run tp @a 3.6 65 128 -135 0");
		ctx.waitTicks(10);
		shot("w2_keeper");
		server(p -> p.level().getEntities(Phase3Entities.ASGARDIAN, a -> true).getFirst().interact(p, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
		ctx.waitTicks(5);
		check("he opens the way back", soon(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof DestinationScreen)));
		ctx.runOnClient(mc -> mc.gui.setScreen(null));
		if (!"short".equals(Played.part())) {
			command("gamemode spectator @a");
			ctx.runOnClient(mc -> mc.options.renderDistance().set(16));
			there(0.5, 90, 190, 180, 0, "w3_mountain");
			ctx.waitTicks(60);
			there(-150, 130, -110, -58, 14, "w4_from_the_side");
			there(0.5, 72, -75, 0, -18, "w5_the_wall");
			there(0.5, VormirPlan.SUMMIT + 3, 12, 180, 4, "w6_summit");
			there(-9, VormirPlan.SUMMIT + 6, 9, -152, 16, "w7_altar");
			there(100, 75, 170, 120, 3, "w8_dunes");
			command("gamemode survival @a");
			command("effect clear @a");
			ctx.runOnClient(mc -> mc.options.renderDistance().set(8));
		}

		// The path, walked from bottom to top without a jump.
		command("execute in mcu:vormir run tp @a 0.5 65 124 180 0");
		ctx.waitTicks(40);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keySprint);
		boolean up = until(700, () -> playerZ() < 8);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keySprint);
		check("one walks up to the summit without jumping (z " + playerZ() + ")", up && test(p -> Math.abs(p.getY() - VormirPlan.SUMMIT) < 0.1));

		command("execute in mcu:vormir run tp @e[type=wolf] 0.5 " + VormirPlan.SUMMIT + " 12");
		server(p -> p.level().getEntities(EntityTypes.WOLF, w -> true).forEach(w -> w.setOrderedToSit(true)));
		command("execute in mcu:vormir run tp @a 0.5 " + VormirPlan.SUMMIT + " -6.3 180 26");
		ctx.waitTicks(20);
		useAltar(false);
		useAltar(true);
		check("nothing without an animal", wolves() == 1);
		command("execute in mcu:vormir run tp @e[type=wolf] 3.5 " + VormirPlan.SUMMIT + " -6.5");
		ctx.waitTicks(10);
		useAltar(true);
		check("never at once: the price is told first", wolves() == 1);
		shot("w9_the_price");
		ctx.waitTicks(5);
		useAltar(true);
		ctx.waitTicks(30);
		shot("w10_over_the_edge");
		check("accepted, a soul is taken", until(200, () -> wolves() == 0));
		check("one wakes up in the water, the stone in hand", until(100, () -> test(p -> p.getMainHandItem().is(Phase2Items.SOUL_STONE) && p.isInWater() && !p.isInWall() && p.getY() >= com.mcumod.phases.phase3.vormir.VormirPlan.WATER - 1.05)));
		check("only one", test(p -> p.getInventory().countItem(Phase2Items.SOUL_STONE) == 1));
		// Nobody else dies for a stone that is no longer there.
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.SOUL_VESSEL));
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		});
		ctx.waitTicks(25);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			var wolf = EntityTypes.WOLF.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			wolf.snapTo(3.5, VormirPlan.SUMMIT, -6.5, 0, 0);
			wolf.tame(p);
			wolf.setOrderedToSit(true);
			p.level().addFreshEntity(wolf);
		});
		command("execute in mcu:vormir run tp @a 0.5 " + VormirPlan.SUMMIT + " -6.3 180 26");
		ctx.waitTicks(20);
		useAltar(true);
		ctx.waitTicks(5);
		useAltar(true);
		ctx.waitTicks(60); // on purpose: what the altar takes is gone by then
		check("a second animal is safe: the altar has nothing left to give", wolves() == 1);
		server(p -> {
			p.level().getEntities(EntityTypes.WOLF, w -> true).forEach(net.minecraft.world.entity.Entity::discard);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.SOUL_VESSEL));
		});
		ctx.waitTicks(80);
		shot("w11_awake");
		check("its keeper is still at his post", test(p -> p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.KEEPER).size() == 1));

		// What it shows: a cow behind a wall.
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(20);
		command("fill 56 " + y + " -5 65 " + (y + 4) + " -5 minecraft:stone");
		command("summon minecraft:cow 60.5 " + y + " -9.5 {NoAI:1b}");
		ctx.waitTicks(20);
		check("a cow behind a wall", until(200, () -> ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.COW) return mc.gui.screen() == null;
			return false;
		})));
		tap(Keys.SECONDARY, 8);
		check("the stone shows living souls through walls", until(40, () -> ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.COW) return InfraredScan.shows(e);
			return false;
		})));
		shot("w12_souls");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}
}
