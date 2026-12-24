package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BifrostFx;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.DestinationPayload;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Stormbreaker, and the roads it opens. */
final class AsgardScenes extends HeroScenes {

	AsgardScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private long hurt() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, g -> g.getHealth() < g.getMaxHealth()).stream().count());
	}

	void stormbreaker() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
		});
		command("tp @a 60.5 " + y + " 0.5 180 20");
		ctx.waitTicks(30);
		check("it does not obey just anyone", !holds(Phase3Items.STORMBREAKER) && resting() == 1);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 " + y + " -1.5");
		view(CameraType.FIRST_PERSON, 180, 20);
		ctx.waitTicks(10);
		shot("60a_standing");
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(5);
		check("nor lets them lift it", resting() == 1 && !holds(Phase3Items.STORMBREAKER));
		server(p -> {
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(0));
		});
		ctx.waitTicks(3);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(30);
		check("whoever has Thor's powers can, worthy or not", resting() == 0 && holds(Phase3Items.STORMBREAKER));
		shot("60b_first_person");
		view(CameraType.THIRD_PERSON_FRONT, 180, 3);
		ctx.waitTicks(5);
		shot("60c_third_person");

		clearTargets();
		golem(60.5, -9);
		golem(63, -11);
		golem(58, -12);
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		tap(InputConstants.KEY_G, 3);
		shot("60d_thrown");
		ctx.waitTicks(3);
		shot("60e_from_enemy_to_enemy");
		ctx.waitTicks(60);
		check("several enemies struck in one throw", hurt() == 3);
		check("it comes back", holds(Phase3Items.STORMBREAKER));

		// From one enemy to the next, not off the walls.
		clearTargets();
		for (int i = 0; i < 3; i++) command("summon minecraft:husk " + (57.5 + 3 * i) + " " + y + " -9 {NoAI:1b,Tags:[t],Health:200f,attributes:[{id:\"minecraft:max_health\",base:200.0}]}");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		tap(InputConstants.KEY_G, 60);
		float lost = sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(EntityTypes.HUSK, h -> true).stream().mapToDouble(h -> 200 - h.getHealth()).sum());
		// One blow and its lightning make 35 at most.
		check("three blows in one throw (" + lost + ")", lost > 45 && holds(Phase3Items.STORMBREAKER));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
		command("fill 55 " + y + " -6 66 " + (y + 5) + " -6 minecraft:stone");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		tap(InputConstants.KEY_G, 14);
		check("off a wall, straight back", holds(Phase3Items.STORMBREAKER));
		command("fill 55 " + y + " -6 66 " + (y + 5) + " -6 minecraft:air");

		// Both weapons.
		clearTargets();
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			p.getInventory().setItem(1, new ItemStack(Phase1Items.MJOLNIR));
		});
		ctx.waitTicks(25);
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(25);
		command("tp @e[type=mcu:resting_mjolnir] 62.5 " + y + " -9");
		ctx.waitTicks(25);
		tap(InputConstants.KEY_G, 40);
		check("called while Mjolnir is on the belt", holds(Phase3Items.STORMBREAKER) && resting() == 0);
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(5);
		select(1);
		refill();
		tap(InputConstants.KEY_G, 45);
		check("Mjolnir in hand is thrown, not the other called", holds(Phase1Items.MJOLNIR) && resting() == 1);
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(45);
		shot("60f_both_standing");
		tap(InputConstants.KEY_G, 4);
		select(2);
		tap(InputConstants.KEY_G, 50);
		check("two calls bring both", resting() == 0 && test(p -> p.getInventory().contains(s -> s.is(Phase1Items.MJOLNIR))
				&& p.getInventory().contains(s -> s.is(Phase3Items.STORMBREAKER))));

		// Out of the sky.
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
			p.setHealth(p.getMaxHealth());
		});
		golem(62.5, -11);
		golem(58.5, -10);
		refill();
		float own = ownHealth();
		command("tp @a 60.5 " + (y + 22) + " -1.5 180 62");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(4);
		tap(InputConstants.KEY_V, 4);
		shot("60g_dive");
		ctx.waitTicks(5);
		shot("60h_dive");
		ctx.waitTicks(3);
		shot("60i_struck");
		ctx.waitTicks(20);
		check("the ground is struck", hurt() == 2);
		check("unhurt", ownHealth() >= own);
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).forEach(Entity::discard));
	}

	/** Rides the rainbow to a remembered place, to another world, and home. */
	void bifrost() {
		command("gamerule spawn_mobs false");
		command("gamerule random_tick_speed 0");
		command("gamemode survival @a");
		command("time set 13500");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
		});
		// A place far away, with somebody hostile on it.
		command("tp @a 3000.5 " + y + " 0.5 90 0");
		settle();
		ask(DestinationPayload.save("Far away"));
		check("a place remembered without magic", test(p -> PortalPlaces.of(p).places().size() == 1 && PortalPlaces.of(p).places().getFirst().name().equals("Far away")));
		command("summon minecraft:husk 3002.5 " + y + " 0.5 {PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}");
		command("summon minecraft:cow 3000.5 " + y + " 3 {PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}");
		view(CameraType.THIRD_PERSON_FRONT, 180, 8);
		settle();
		pet();

		// Crouching: the list.
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		tap(InputConstants.KEY_N, 6);
		ctx.getInput().releaseKey(options -> options.keyShift);
		shot("61a_where_to");
		check("crouching opens the list", ctx.computeOnClient(mc -> mc.gui.screen() instanceof DestinationScreen));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);

		refill();
		float stamina = stamina();
		tap(InputConstants.KEY_N, 12);
		check("let go too early, nothing happens and nothing is lost", columns(Level.OVERWORLD) == 0 && stamina() > stamina - 0.1f);
		ctx.waitTicks(100);
		refill();
		ctx.getInput().holdKey(InputConstants.KEY_N);
		ctx.waitTicks(30);
		shot("61b_opening");
		check("the column strikes", until(100, () -> columns(Level.OVERWORLD) == 1));
		ctx.waitTicks(5);
		shot("61c_struck");
		ctx.waitTicks(6);
		shot("61d_colours");
		ctx.getInput().releaseKey(InputConstants.KEY_N);
		check("carried there", until(100, () -> test(p -> Math.abs(p.getX() - 3000.5) < 4)));
		ctx.waitTicks(16);
		shot("61e_arriving");
		ctx.waitTicks(30);
		shot("61f_burnt_runes");
		check("its pet came along", sp.getServer().computeOnServer(s -> !s.overworld().getEntities(EntityTypes.WOLF, w -> w.getX() > 2900).isEmpty()));
		check("whoever was hostile is thrown back", sp.getServer().computeOnServer(s -> {
			var husks = s.overworld().getEntities(EntityTypes.HUSK, h -> true);
			husks.forEach(h -> McuMod.LOGGER.info("[check] husk at {}", h.position()));
			return husks.size() == 1 && husks.getFirst().distanceToSqr(3000.5, husks.getFirst().getY(), 0.5) > 12;
		}));
		check("cattle is left alone", sp.getServer().computeOnServer(s -> {
			var cows = s.overworld().getEntities(EntityTypes.COW, c -> true);
			return cows.size() == 1 && cows.getFirst().distanceToSqr(3000.5, cows.getFirst().getY(), 3) < 1;
		}));
		check("sight is back", ctx.computeOnClient(mc -> BifrostFx.tunnel(0) == 0f));
		check("unhurt", test(p -> p.getHealth() >= p.getMaxHealth() - 1));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> true).forEach(Entity::discard));

		// Another world.
		command("execute in minecraft:the_nether run fill -8 119 -8 8 119 8 minecraft:obsidian");
		command("execute in minecraft:the_nether run forceload add -16 -16 16 16");
		ctx.waitTicks(20);
		command("execute in minecraft:the_nether run fill -8 119 -8 8 119 8 minecraft:obsidian");
		command("execute in minecraft:the_nether run fill -8 120 -8 8 125 8 minecraft:air");
		command("execute in minecraft:the_nether run tp @a 0.5 120 0.5 180 0");
		ctx.waitTicks(40);
		settle();
		ask(DestinationPayload.save("Muspelheim"));
		ask(DestinationPayload.realm(McuMod.id("midgard")));
		ride(true);
		check("home from another world, without having been told the way", until(200, () -> test(p -> p.level().dimension() == Level.OVERWORLD)));
		ctx.waitTicks(12);
		shot("61g_home");
		ctx.waitTicks(40);
		check("sight is back again", ctx.computeOnClient(mc -> BifrostFx.tunnel(0) == 0f));
		pet();
		ask(DestinationPayload.onPlace(DestinationPayload.CHOOSE, 1));
		ride();
		check("and to that other world", until(200, () -> test(p -> p.level().dimension() == Level.NETHER && p.getY() > 118)));
		ctx.waitTicks(10);
		shot("61h_nether");
		ctx.waitTicks(40);
		check("with its pet, from world to world", sp.getServer().computeOnServer(s -> !s.getLevel(Level.NETHER).getEntities(EntityTypes.WOLF, w -> true).isEmpty()));

		command("execute in mcu:mirror_world run tp @a 60.5 " + y + " 0.5");
		ctx.waitTicks(60);
		settle();
		ride();
		check("not out of the Mirror Dimension", test(p -> p.level().dimension() == MirrorDimension.KEY));
	}

	private void pet() {
		command("execute as @a at @s run summon minecraft:wolf ~1.5 ~ ~");
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.WOLF, w -> true).forEach(w -> {
			w.tame(s.getPlayerList().getPlayers().getFirst());
			w.setOrderedToSit(false);
		}));
	}

	private void ride() {
		ride(false);
	}

	/** @param look a picture of the screen the game shows while it changes worlds */
	private void ride(boolean look) {
		ctx.waitTicks(100);
		refill();
		ctx.getInput().holdKey(InputConstants.KEY_N);
		if (look) {
			boolean seen = until(200, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof LevelLoadingScreen));
			shot("61g_between_worlds");
			McuMod.LOGGER.info("[check] {} the loading screen was up", seen ? "ok" : "FAIL");
		} else {
			ctx.waitTicks(60);
		}
		ctx.getInput().releaseKey(InputConstants.KEY_N);
	}

	private void ask(DestinationPayload request) {
		ctx.runOnClient(mc -> ClientPlayNetworking.send(request));
		ctx.waitTicks(5);
	}

	private int columns(ResourceKey<Level> level) {
		return sp.getServer().computeOnServer(s -> s.getLevel(level).getEntities(Phase3Entities.BIFROST, e -> true).size());
	}

	private void select(int slot) {
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
		ctx.waitTicks(3);
	}
}
