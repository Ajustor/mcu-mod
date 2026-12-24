package com.mcumod.gametest;

import com.mcumod.phases.phase3.asgard.Asgard;
import com.mcumod.phases.phase3.asgard.AsgardPlan;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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

	/** The first world of the road: reached for the first time, looked at, fallen from, left without Stormbreaker. */
	void asgard() {
		if ("views".equals(System.getenv("MCU_PART"))) {
			views();
			return;
		}
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("gamerule send_command_feedback false");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.STORMBREAKER));
		});
		settle();
		ask(DestinationPayload.realm(McuMod.id("asgard")));
		long start = System.nanoTime();
		ride();
		check("carried to Asgard, never seen before", until(200, () -> in(Asgard.KEY)));
		McuMod.LOGGER.info("[check] there after {} ms", (System.nanoTime() - start) / 1_000_000);
		check("inside the observatory", test(p -> p.getY() > 70 && p.getY() < 73 && Math.abs(p.getX()) < 14 && Math.abs(p.getZ() - AsgardPlan.OBSERVATORY_Z) < 14));
		check("Heimdall is there at once", count(Asgardian.Role.HEIMDALL) == 1);
		ctx.waitTicks(130);
		check("Heimdall is at his post, alone", count(Asgardian.Role.HEIMDALL) == 1);
		command("effect give @a minecraft:night_vision 1 0 true");
		at(0.5, 71, 203, 0, 5, "62a_heimdall");
		command("gamemode spectator @a");
		portrait(Asgardian.Role.HEIMDALL, "62a_portrait_heimdall");
		at(9, 80, 150, 176, -4, "62c_bridge");
		at(-95, 118, 80, 218, 18, "62e_town_above");
		at(215, 62, 130, 100, -4, "62f_falling_sea");
		at(2.5, 72, 46, 180, -12, "62g_avenue");
		at(-10, 74, 26, 60, 12, "62h_forge");
		at(0.5, 74, -60, 180, -2, "62i_throne_room");
		at(30, 80, 6, 150, 12, "62j_gardens");
		portrait(Asgardian.Role.GUARD, "62j_portrait_guard");
		portrait(Asgardian.Role.CITIZEN, "62j_portrait_citizen");
		portrait(Asgardian.Role.SMITH, "62j_portrait_smith");
		command("gamemode survival @a");
		at(0.5, 71, 48, 180, 0, "62k_guards");
		at(0.5, 71, 18, 180, 0, "62l_people");
		ctx.waitTicks(110);
		command("gamerule spawn_mobs true");
		ctx.waitTicks(200);
		check("nothing else lives there", sp.getServer().computeOnServer(s -> java.util.stream.StreamSupport.stream(s.getLevel(Asgard.KEY).getAllEntities().spliterator(), false)
				.noneMatch(e -> e instanceof net.minecraft.world.entity.Mob && !(e instanceof Asgardian))));
		command("gamerule spawn_mobs false");
		int smiths = count(Asgardian.Role.SMITH), citizens = count(Asgardian.Role.CITIZEN);
		check("one smith (" + smiths + "), people in the streets (" + citizens + ")", smiths == 1 && citizens >= 8);
		check("he sells Uru", sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.SMITH)
				.stream().anyMatch(a -> a.getOffers().stream().anyMatch(o -> o.getResult().is(Phase3Items.RAW_URU)))));
		command("execute in mcu:asgard run tp @a -19.5 71 30.5 90 0");
		ctx.waitTicks(5);
		interact(Asgardian.Role.SMITH);
		shot("62m_trades");
		ctx.setScreen(() -> null);

		// A temple on an island: the chest is there.
		int[] chest = null;
		for (int cx = -8; cx < 8 && chest == null; cx++) for (int cz = -8; cz < 8 && chest == null; cz++) chest = AsgardPlan.chest(AsgardPlan.Isle.ofCell(cx, cz));
		int[] c = chest;
		command("gamemode spectator @a");
		at(c[0] + 0.5, c[1] + 6, c[2] + 14, 180, 22, "62n_temple");
		check("treasure in the temples", sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getBlockState(new BlockPos(c[0], c[1], c[2])).is(Blocks.CHEST)));
		command("gamemode survival @a");

		// Over the edge.
		command("execute in mcu:asgard run tp @a 215 40 0");
		check("whoever falls is caught", until(200, () -> test(p -> p.getY() > 69 && Math.abs(p.getZ() - AsgardPlan.OBSERVATORY_Z) < 14)));
		ctx.waitTicks(20);
		check("alive and unhurt", test(p -> p.isAlive() && p.getHealth() > p.getMaxHealth() - 1));
		// Touching the water next to the edge does not make the sea run out.
		BlockPos shore = new BlockPos(196, AsgardPlan.SEA, 0), beyond = new BlockPos(201, AsgardPlan.SEA, 0);
		command("gamemode spectator @a");
		at(190, 75, 0, -90, 20, "62n_edge");
		sp.getServer().runOnServer(s -> {
			s.getLevel(Asgard.KEY).setBlockAndUpdate(shore, Blocks.STONE.defaultBlockState());
			s.getLevel(Asgard.KEY).setBlockAndUpdate(shore, Blocks.AIR.defaultBlockState());
		});
		ctx.waitTicks(60);
		check("the sea stays in its bowl", sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getFluidState(shore).isSource()
				&& s.getLevel(Asgard.KEY).getBlockState(beyond).is(com.mcumod.phases.phase3.asgard.AsgardBlocks.SEA_FALL)));
		command("gamemode survival @a");
		sp.getServer().runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(-3, 69, AsgardPlan.OBSERVATORY_Z - 11, 3, 70, AsgardPlan.OBSERVATORY_Z - 5)) s.getLevel(Asgard.KEY).setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		});
		command("execute in mcu:asgard run tp @a 215 40 0");
		ctx.waitTicks(200);
		check("even when the floor was dug away", test(p -> p.isAlive() && p.onGround() && p.getY() > 69));

		// Home without Stormbreaker nor powers.
		server(this::reset);
		at(0.5, 71, 212, 0, -5, "62o_before_him");
		check("no powers left", test(p -> !Bifrost.able(p)));
		interact(Asgardian.Role.HEIMDALL);
		check("he asks where to", ctx.computeOnClient(mc -> mc.gui.screen() instanceof DestinationScreen));
		shot("62p_where_to");
		ask(DestinationPayload.realm(McuMod.id("midgard")));
		check("and sends one home", until(300, () -> in(Level.OVERWORLD)));
		ctx.waitTicks(40);
		check("the screen is gone", ctx.computeOnClient(mc -> mc.gui.screen() == null));
		ask(DestinationPayload.realm(McuMod.id("asgard")));
		ctx.waitTicks(60);
		check("not from anywhere else", in(Level.OVERWORLD));

		// Back again: nobody twice, nobody missing.
		ctx.waitTicks(200);
		command("execute in mcu:asgard run tp @a 0.5 71 205");
		ctx.waitTicks(230);
		check("still one Heimdall", count(Asgardian.Role.HEIMDALL) == 1);
		command("execute in mcu:asgard run kill @e[type=mcu:asgardian,distance=..40]");
		ctx.waitTicks(130);
		check("never missing for long", count(Asgardian.Role.HEIMDALL) == 1);

		// A sorcerer's portal: the other world and its sky, seen from this one.
		view(CameraType.FIRST_PERSON, 180, 3);
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f,
				p.level().getServer().getLevel(Asgard.KEY), new BlockPos(0, 71, 180), 180f));
		ctx.waitTicks(80);
		shot("62q_through_a_portal");
		command("tp @a 60.5 " + y + " -1.6 180 0");
		settle();
		ctx.getInput().holdKey(options -> options.keyUp);
		check("one walks into Asgard", until(60, () -> in(Asgard.KEY)));
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> mc.player.setYRot(0));
		ctx.waitTicks(5);
		shot("62r_looking_back_home");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private boolean in(ResourceKey<Level> level) {
		return test(p -> p.level().dimension() == level);
	}

	private void at(double x, double y, double z, float yaw, float pitch, String name) {
		command("execute in mcu:asgard run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(40);
		shot(name);
	}

	/** The same world opened again, the player still in Asgard. */
	void asgardReopened() {
		command("gamemode spectator @a");
		command("execute in mcu:asgard run tp @a 0.5 80 -30 180 0");
		ctx.waitTicks(20);
		check("still in Asgard", in(Asgard.KEY));
		int people = 0;
		for (int[] at : new int[][]{{0, 205}, {0, 40}, {0, -60}}) {
			command("execute in mcu:asgard run tp @a " + at[0] + " 74 " + at[1]);
			ctx.waitTicks(120);
			for (Asgardian.Role role : Asgardian.Role.values()) McuMod.LOGGER.info("[check] around {}: {} {}", at[1], count(role), role);
			if (at[1] == 205) check("Heimdall came back as he was, alone", count(Asgardian.Role.HEIMDALL) == 1);
			if (at[1] == 40) {
				check("the smith too", count(Asgardian.Role.SMITH) == 1);
				check("and still sells Uru", sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == Asgardian.Role.SMITH)
						.getFirst().getOffers().stream().filter(o -> o.getResult().is(Phase3Items.RAW_URU)).count() == 1));
				people = count(Asgardian.Role.CITIZEN);
			}
		}
		check("the townsfolk kept their place (" + people + ")", people >= 8 && people <= 12);
		check("everyone still has a home", sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> !a.hasHome()).isEmpty()));
		at(2.5, 72, 46, 180, -12, "64a_reopened");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** From afar, with a long sight: {@code MCU_PART=views}. */
	private void views() {
		command("gamemode spectator @a");
		command("gamerule send_command_feedback false");
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(24);
			mc.options.broadcastOptions();
		});
		command("execute in mcu:asgard run tp @a 60 110 60 0 0");
		ctx.waitTicks(500);
		at(0.5, 76, 160, 180, -12, "63a_from_the_bridge");
		at(150, 140, 190, 142, 14, "63b_whole");
		at(-70, 135, 70, 212, 14, "63c_city");
		at(215, 75, 130, 100, 4, "63d_edge");
	}

	private void portrait(Asgardian.Role role, String name) {
		Vec3 eye = sp.getServer().computeOnServer(s -> {
			Asgardian one = s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == role).getFirst();
			one.setNoAi(true);
			one.setYRot(200);
			one.yBodyRot = one.yHeadRot = 200;
			return one.position();
		});
		at(eye.x + 0.2, eye.y - 0.2, eye.z - 2.6, 0, 3, name);
		sp.getServer().runOnServer(s -> s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == role).getFirst().setNoAi(false));
	}

	private int count(Asgardian.Role role) {
		return sp.getServer().computeOnServer(s -> s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == role).size());
	}

	private void interact(Asgardian.Role role) {
		sp.getServer().runOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			s.getLevel(Asgard.KEY).getEntities(Phase3Entities.ASGARDIAN, a -> a.role() == role).getFirst().interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		});
		ctx.waitTicks(10);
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
