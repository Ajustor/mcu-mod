package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.UniqueStones;
import com.mcumod.phases.phase2.world.AetherBlocks;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.svartalfheim.Aether;
import com.mcumod.phases.phase3.svartalfheim.AetherAltarBlock;
import com.mcumod.phases.phase3.svartalfheim.Svartalfheim;
import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The world of the Dark Elves: {@code land}, the journey there and back; {@code monolith}, the Aether under it; {@code wreck}, their ships. */
final class SvartalfScenes extends HeroScenes {

	SvartalfScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		String part = Played.part("all");
		boolean all = "all".equals(part);
		if (all || "land".equals(part)) land();
		if (all || "monolith".equals(part)) monolith();
		if (all || "wreck".equals(part)) wreck();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private boolean here() {
		return test(p -> Svartalfheim.isSvartalfheim(p.level()));
	}

	private void go(double x, double y, double z, float yaw, float pitch) {
		command("execute in mcu:svartalfheim run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
	}

	private boolean first = true;

	private void look(double x, double y, double z, float yaw, float pitch, String name) {
		go(x, y, z, yaw, pitch);
		ctx.waitTicks(first ? 200 : 60);
		first = false;
		shot(name);
	}

	/** To look around, from as far as one sees. */
	private void looks(boolean around) {
		command("gamemode " + (around ? "spectator" : "survival") + " @a");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.renderDistance().set(around ? 16 : 8);
			mc.options.broadcastOptions();
		});
	}

	private boolean done(String advancement) {
		return test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(McuMod.id(advancement))).isDone());
	}

	// ---------------------------------------------------------------------------------------------- the land

	private void land() {
		server(p -> {
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
		});
		settle();
		refill();
		ctx.runOnClient(mc -> ClientPlayNetworking.send(DestinationPayload.realm(McuMod.id("svartalfheim"))));
		ctx.waitTicks(5);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6));
		check("the Bifrost leads to the world of the Dark Elves", until(500, this::here));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_6));
		check("on firm ground, unhurt", until(200, () -> test(p -> p.onGround() && Math.abs(p.getY() - SvartalfPlan.GROUND) < 1.1 && p.getHealth() >= p.getMaxHealth() - 1)));
		check("it is written down", until(20, () -> done("svartalfheim")));
		check("one sentinel is on watch", until(60, () -> sentinels() == 1));
		check("its land asks for the wind", ctx.computeOnClient(mc -> mc.level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.AMBIENT_SOUNDS, mc.player.position()).loop().isPresent()));
		looks(true);
		look(0.5, 64, 150.5, 180, -6, "e1_arrival");
		look(1.5, 64, 149.5, 238, 2, "e2_sentinel");
		look(22, 92, 196, 172, 10, "e3_from_above");
		look(8, 72, 112, 172, 6, "e4_bridge");
		look(60, 40, 62, 60, -4, "e5_rift");
		look(-150, 96, -180, -40, 8, "e6_far_side");
		looks(false);
		go(30.5, -20, 60.5, 0, 0);
		check("whoever falls out of it is caught, unhurt", until(100, () -> test(p -> p.onGround() && p.blockPosition().closerThan(Svartalfheim.ARRIVAL, 3) && p.getHealth() >= p.getMaxHealth() - 1)));
		go(1.5, 64, 149.5, 238, 0);
		until(60, () -> sentinels() == 1);
		server(p -> p.level().getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.SENTINEL).getFirst().interact(p, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
		check("he opens the way back", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof DestinationScreen)));
		ctx.runOnClient(mc -> {
			mc.gui.setScreen(null);
			ClientPlayNetworking.send(DestinationPayload.realm(McuMod.id("midgard")));
		});
		check("and Heimdall takes them home", until(500, () -> test(p -> p.level().dimension().equals(Level.OVERWORLD))));
		until(200, () -> test(ServerPlayer::onGround));
	}

	private int sentinels() {
		return sp.getServer().computeOnServer(s -> s.getLevel(Svartalfheim.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.isAlive() && a.role() == Asgardian.Role.SENTINEL).size());
	}

	// ---------------------------------------------------------------------------------------------- the Aether

	private static final AtomicInteger CAME = new AtomicInteger();

	private boolean lit() {
		return sp.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Svartalfheim.KEY);
			BlockState altar = level.getBlockState(Aether.ALTAR);
			return altar.is(Svartalfheim.ALTAR) && altar.getValue(AetherAltarBlock.FULL) && level.getBlockState(Aether.ALTAR.above(3)).is(AetherBlocks.LIGHT);
		});
	}

	private boolean dark() {
		return sp.getServer().computeOnServer(s -> {
			ServerLevel level = s.getLevel(Svartalfheim.KEY);
			return !level.getBlockState(Aether.ALTAR).getValue(AetherAltarBlock.FULL) && level.getBlockState(Aether.ALTAR.above()).isAir() && level.getBlockState(Aether.ALTAR.above(12)).isAir();
		});
	}

	private boolean has(Item item) {
		return test(p -> p.getInventory().countItem(item) == 1);
	}

	private void empty() {
		server(p -> p.getInventory().clearContent());
	}

	private void beforeIt() {
		go(0.5, Aether.ALTAR.getY(), -1.6, 0, 35);
		ctx.waitTicks(15);
	}

	private void touch(boolean crouching) {
		if (crouching) ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.getInput().releaseKey(options -> options.keyShift);
	}

	private boolean found() {
		return test(p -> UniqueStones.isFound(p.level().getServer(), InfinityStone.REALITY));
	}

	private void monolith() {
		CAME.set(0);
		Aether.onApproach((level, player) -> CAME.incrementAndGet());
		empty();
		looks(true);
		look(0.5, 64, 58, 180, -28, "m1_field");
		look(-70, 90, 60, 230, 12, "m2_side");
		look(10, 72, -72, 8, 2, "m3_behind");
		look(0.5, 65, -49, 0, 24, "m4_stair");
		look(0.5, 42, -18.5, 0, -5, "m5_vestibule");
		look(2.5, 42, -8.5, 10, -14, "m6_hall");
		look(-10.5, 43, -16.5, 95, 22, "m7_tombs");
		look(10.2, 43, -13.5, -125, 12, "m8_nine_worlds");
		check("nobody comes who only looks", CAME.get() == 0);
		go(0.5, 64, 100.5, 180, 0);
		looks(false);
		check("from the bridge on, not yet", !until(30, () -> CAME.get() > 0));
		go(0.5, 64, 50.5, 180, 0);
		check("somebody comes near: it is said", until(40, () -> CAME.get() == 1));
		check("once", !until(40, () -> CAME.get() > 1));

		go(0.5, 64, -46.5, 0, 10);
		ctx.waitTicks(20);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.getInput().holdKey(options -> options.keySprint);
		boolean down = until(300, () -> playerZ() > -2.2);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.getInput().releaseKey(options -> options.keySprint);
		check("one walks down to the altar without jumping (z " + playerZ() + ", y " + playerY() + ")", down && Math.abs(playerY() - Aether.ALTAR.getY()) < 0.1);
		check("it is there, and lit", lit());

		beforeIt();
		shot("m9_altar");
		touch(false);
		check("bare hands are warned first", !until(20, this::found));
		Aether.guard((level, player) -> true);
		server(p -> p.getInventory().add(new ItemStack(Phase2Items.CONTAINMENT_ORB)));
		touch(false);
		check("nobody takes it from under its guard", !until(20, this::found) && has(Phase2Items.CONTAINMENT_ORB));
		Aether.guard((level, player) -> false);
		touch(false);
		check("with an orb, it goes into it", until(20, () -> has(Phase2Items.AETHER_VESSEL) && !has(Phase2Items.CONTAINMENT_ORB)) && found());
		check("its light goes out", until(80, this::dark));
		check("it is written down", until(40, () -> done("aether")));
		shot("m10_taken");
		server(p -> p.getInventory().add(new ItemStack(Phase2Items.CONTAINMENT_ORB)));
		touch(false);
		check("there is only one", !until(20, () -> !has(Phase2Items.AETHER_VESSEL)) && has(Phase2Items.CONTAINMENT_ORB));

		empty();
		command("mcu stones release reality");
		check("lost, it does not come back before anybody's eyes", !until(60, () -> !dark()));
		go(0.5, 64, 100.5, 180, 0);
		check("but behind their back", until(100, this::lit));
		go(0.5, 64, 50.5, 180, 0);
		check("whoever comes back is told of again", until(40, () -> CAME.get() == 2));
		beforeIt();
		touch(true);
		check("bare, for whoever insists", until(20, () -> has(Phase2Items.REALITY_STONE)) && found());
		empty();
		command("mcu stones release reality");
	}

	// ---------------------------------------------------------------------------------------------- the ships

	private void wreck() {
		looks(true);
		look(-84, 88, 84, 20, 24, "s1_long");
		look(-98, 68, 114, 30, 8, "s2_break");
		int at = 0;
		for (BlockPos chest : Svartalfheim.chests()) {
			at++;
			check("chest " + at + " waits, with something in it and no stone", test(p -> {
				if (!(p.level().getServer().getLevel(Svartalfheim.KEY).getBlockEntity(chest) instanceof RandomizableContainerBlockEntity box) || box.getLootTable() == null) return false;
				box.unpackLootTable(p);
				for (InfinityStone stone : InfinityStone.values()) if (box.countItem(stone.bare()) > 0) return false;
				return !box.isEmpty() && box.countItem(Phase2Items.AETHER_VESSEL) == 0;
			}));
		}
		BlockPos first = Svartalfheim.chests().getFirst(), last = Svartalfheim.chests().get(2), top = Svartalfheim.chests().get(3);
		look(first.getX() + 3.5, first.getY() + 0.4, first.getZ() + 3.5, 135, 14, "s3_front");
		look(last.getX() + 2.7, last.getY() + 0.2, last.getZ() + 2.1, -56, 5, "s4_inside");
		look(60, 80, 60, 236, -10, "s5_standing");
		look(116.5, 65, 22.5, 90, -20, "s6_foot");
		look(top.getX() + 0.5, top.getY() + 1, top.getZ() + 2.5, 180, 20, "s7_top");
		looks(false);
		go(116.5, 64, 60.5, 180, 0);
		check("one stands there, unhurt", until(60, () -> test(p -> p.onGround() && p.getHealth() >= p.getMaxHealth() - 1)));
	}
}
