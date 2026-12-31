package com.mcumod.gametest;

import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.block.Phase3Blocks;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Phase 3 through its keys. */
final class Phase3Scenes extends HeroScenes {

	Phase3Scenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private void finish() {
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private float kinetic() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(PantherAbilities.KINETIC));
	}

	private void charge(float amount) {
		server(p -> {
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(PantherAbilities.KINETIC, amount));
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(12);
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			for (SuitPiece piece : suit.pieces()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
		});
		ctx.waitTicks(12);
	}

	/** A blow from a golem, as the game deals it. */
	private void blow(float damage) {
		server(p -> {
			ServerLevel level = p.level();
			LivingEntity golem = level.getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			p.damageCooldownTime = 0;
			p.hurtServer(level, p.damageSources().mobAttack(golem), damage);
		});
		ctx.waitTicks(3);
	}

	/** Loss of the golem ahead when the burst goes off with that much energy. */
	private float burst(float energy) {
		target(-2);
		charge(energy);
		float before = health();
		tap(Keys.SECONDARY, 4);
		float lost = before - health();
		ctx.waitTicks(35);
		return lost;
	}

	void panther() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		server(this::reset);

		// The herb, then its elixir, drunk as a player does.
		view(CameraType.FIRST_PERSON, 170, 25);
		server(p -> p.level().setBlock(p.blockPosition().offset(1, 0, -3), Phase3Blocks.HEART_SHAPED_HERB.defaultBlockState(), 3));
		ctx.waitTicks(5);
		shot("20a_heart_shaped_herb");
		check("the herb stands on grass", test(p -> p.level().getBlockState(p.blockPosition().offset(1, 0, -3)).is(Phase3Blocks.HEART_SHAPED_HERB)));
		tap(Keys.PRIMARY, 3);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		view(CameraType.FIRST_PERSON, 180, -20);
		ctx.getInput().holdKey(Keys.USE);
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(Keys.USE);
		ctx.waitTicks(12);
		check("the elixir makes a Black Panther", soon(60, () -> test(p -> HeroPowers.has(p, PantherAbilities.PATH) && !p.getMainHandItem().is(Phase3Items.HEART_SHAPED_ELIXIR))));
		check("faster than an ordinary human", test(p -> p.getSpeed() > 0.115 && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 2.5));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		ctx.getInput().holdKey(Keys.USE);
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(Keys.USE);
		check("a second one is not wasted", holds(Phase3Items.HEART_SHAPED_ELIXIR));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot("20b_skills_panther");
		check("only the panther's skills are shown", ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).paths().stream().map(HeroPath::id).toList().equals(java.util.List.of("panther"))));
		ctx.setScreen(() -> null);

		// Without the suit there is neither claw nor energy.
		target(-2);
		view(CameraType.FIRST_PERSON, 180, 5);
		float hp = health();
		tap(Keys.PRIMARY, 4);
		tap(Keys.SECONDARY, 4);
		blow(4);
		check("without the suit: no claws, no burst, nothing kept", health() == hp && kinetic() == 0f);
		check("pounce has to be learned", !test(p -> new PlayerCaster(p).isUnlocked(PantherAbilities.POUNCE)));

		server(p -> p.setHealth(p.getMaxHealth() / 2));
		ctx.waitTicks(12);
		wear(Phase3Suits.BLACK_PANTHER);
		check("the suit lends health and keeps the bar's proportion", test(p -> p.getMaxHealth() == 32 && Math.abs(p.getHealth() / p.getMaxHealth() - 0.5) < 0.1));
		check("it needs no reactor and does not fly", test(p -> !ArmorGantryBlockEntity.needsReactor(p) && !p.getAbilities().mayfly));
		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		ctx.waitTicks(25);
		shot("20c_suit_at_rest");

		server(p -> p.setHealth(p.getMaxHealth()));
		blow(8);
		float once = kinetic();
		check("a blow of 8 is kept (" + once + ")", once > 20f && once < 30f);
		server(p -> p.hurtServer(p.level(), p.damageSources().magic(), 1f));
		ctx.waitTicks(2); // on purpose: it would be kept at once
		check("magic is not", kinetic() <= once);
		ctx.waitTicks(60); // on purpose: how much leaks in sixty ticks, and a tick of the game is one of the server here
		check("the energy leaks slowly (" + kinetic() + ")", kinetic() < once && kinetic() > once - 5);

		charge(0);
		server(p -> p.setHealth(p.getMaxHealth()));
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 5");
		ctx.waitTicks(45);
		soon(200, () -> kinetic() > 8f);
		check("a fall of 14 blocks costs nothing and is kept (" + kinetic() + ")", kinetic() > 8f && ownHealth() == test1(p -> p.getMaxHealth()));

		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		charge(100);
		ctx.waitTicks(10);
		shot("20d_suit_charged");
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		shot("20e_charged_first_person");

		check("too little energy: nothing", burst(10) == 0f);
		float weak = burst(30), strong = burst(100);
		check("the burst hurts with what was kept (" + weak + " then " + strong + ")", weak > 2f && strong > weak * 1.7f && strong < 16f);
		check("and empties the suit", kinetic() == 0f);
		target(-3);
		view(CameraType.THIRD_PERSON_BACK, 160, 12);
		charge(100);
		tap(Keys.SECONDARY, 1);
		for (int i = 0; i < 4; i++) {
			shot("20f_burst_" + i);
			ctx.waitTicks(3);
		}

		target(-3);
		view(CameraType.THIRD_PERSON_BACK, 160, 8);
		hp = health();
		tap(Keys.PRIMARY, 1);
		shot("20g_claws");
		ctx.waitTicks(2);
		shot("20h_claws");
		check("the claws hurt (" + (hp - health()) + ")", health() < hp - 4f);

		server(p -> maxOut(p, PantherAbilities.PATH));
		refill();
		target(-6);
		view(CameraType.THIRD_PERSON_BACK, 180, -5);
		hp = health();
		tap(Keys.UTILITY, 5);
		shot("20i_pounce");
		float whole = hp;
		boolean landed = until(60, () -> health() < whole && playerZ() < -2);
		check("the pounce lands on its prey (" + (hp - health()) + ", at " + playerZ() + ")", landed);
		latePounce();
		clearTargets();

		// Off a wall, in the air.
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:stone");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, -60);
		command("tp @a 60.5 " + (y + 1) + " -0.68 180 -60");
		tap(Keys.UTILITY, 5);
		double first = playerY();
		ctx.waitTicks(16);
		double low = playerY();
		tap(Keys.UTILITY, 1);
		double[] fell = {low}; // they go on falling until the server knows of the key
		check("leaps again from a wall (" + first + ", " + low + ", " + fell[0] + ")", soon(20, () -> {
			fell[0] = Math.min(fell[0], playerY());
			return playerY() > fell[0] + 0.8 && !test(p -> p.onGround());
		}));
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:air");
		ctx.waitTicks(20);

		refill();
		target(-12);
		command("fill 58 " + y + " -8 63 " + (y + 3) + " -8 minecraft:stone");
		command("time set midnight");
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.ULTIMATE, 10);
		shot("20j_night_hunt");
		check("sees in the dark", test(p -> p.hasEffect(MobEffects.NIGHT_VISION)));
		command("time set noon");
		command("fill 58 " + y + " -8 63 " + (y + 3) + " -8 minecraft:air");

		// Someone else's suit is only cloth of metal; two heroes at once keep their own keys.
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		target(-2);
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(10);
		blow(8);
		hp = health();
		tap(Keys.PRIMARY, 4);
		check("the suit serves nobody else", health() == hp && kinetic() == 0f);
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "soldier");
			HeroPowers.grantPath(p, "thor");
			HeroPowers.grantPath(p, "panther");
		});
		wear(Phase3Suits.BLACK_PANTHER);
		charge(100);
		target(-2);
		hp = health();
		tap(Keys.SECONDARY, 5);
		check("with other powers too, the suit answers first", health() < hp);
		check("a soldier's strength is not added twice", test(p -> p.getSpeed() < 0.13));
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		});
		ctx.waitTicks(12);
		check("taken off, the suit keeps nothing", soon(60, () -> kinetic() == 0f && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty())));
		clearTargets();
		structure("vibranium_meteorite", 160, Phase3Blocks.HEART_SHAPED_HERB);
		finish();
	}

	private static int grip() {
		return WallCrawl.own;
	}

	/** Turns the head without moving the feet. */
	private void look(CameraType camera, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(camera);
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
		});
		ctx.waitTicks(3);
	}

	private void key(KeyMapping code, int ticks) {
		ctx.getInput().holdKey(code);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(code);
	}

	/** Portals from the edge of a ravine: over to the other side, and to a place remembered. */
	void ravine() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);
		server(p -> {
			HeroPowers.grantPath(p, "mystic");
			maxOut(p, "mystic");
			p.getInventory().add(new ItemStack(com.mcumod.phases.phase2.item.Phase2Items.SLING_RING));
		});
		int by = (int) Math.round(playerY()), top = by + 14;
		// Two cliffs fourteen blocks high, twelve apart; the far one three blocks higher.
		command("fill 50 " + by + " 0 71 " + (top - 1) + " 14 minecraft:stone");
		command("fill 50 " + by + " -28 71 " + (top + 2) + " -13 minecraft:stone");
		String edge = "tp @a 60.5 " + top + " 0.6 180 ";

		// Looking at the face of the other cliff, at its top, and over it.
		for (float pitch : new float[]{12, -4}) {
			command(edge + pitch);
			look(CameraType.FIRST_PERSON, 180, pitch);
			ctx.waitTicks(10);
			opened("pitch " + pitch, false, top, -13, top + 3);
		}
		// Over it, at the sky: down on the ground beyond.
		command(edge + "-20");
		look(CameraType.FIRST_PERSON, 180, -20);
		ctx.waitTicks(10);
		opened("sky", false, top, -28, by);
		// The place remembered, from the edge.
		command("tp @a 60.5 " + (top + 3) + " -20.5 180 0");
		ctx.waitTicks(10);
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.save("Cliff")));
		command(edge + "0");
		look(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(10);
		opened("remembered place", true, top, -13, top + 3);

		// Picked in the list: no need to crouch, once.
		command(edge + "0");
		look(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(10);
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.onPlace(com.mcumod.core.network.DestinationPayload.CHOOSE, 0)));
		opened("picked place", false, top, -13, top + 3);

		// Things built on the remembered place since then.
		String[] works = {
				"fill 60 T -20 60 U -20 minecraft:stone", // a pillar right on it
				"fill 57 T -24 64 U -17 minecraft:stone hollow", // a room around it
				"fill 60 T -30 60 V -10 minecraft:air", // a corridor two high and one wide
				"fill 57 T -23 64 T -18 minecraft:water"}; // a pool
		for (int i = 0; i < works.length; i++) {
			int t = top + 3;
			if (i == 2) command("fill 50 " + t + " -28 71 " + (t + 5) + " -13 minecraft:stone");
			command(works[i].replace("T", "" + t).replace("U", "" + (t + 5)).replace("V", "" + (t + 1)));
			command(edge + "0");
			look(CameraType.FIRST_PERSON, 180, 0);
			refill();
			ctx.waitTicks(74);
			ctx.getInput().holdKey(Keys.SNEAK);
			ctx.waitTicks(3);
			key(Keys.UTILITY, 24);
			ctx.getInput().releaseKey(Keys.SNEAK);
			ctx.waitTicks(30);
			shot("61_built_over_" + i);
			key(Keys.FORWARD, 12);
			ctx.waitTicks(20);
			soon(100, () -> playerZ() < -12);
			check("built over " + i + ": arrives (" + playerZ() + ", " + playerY() + ")", playerZ() < -12 && playerZ() > -30 && Math.abs(playerY() - t) < 6.1
					&& test(p -> !p.isInWall() && p.getHealth() >= p.getMaxHealth()));
			server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
			command("fill 50 " + t + " -28 71 " + (t + 6) + " -13 minecraft:air");
		}

		// In the thick of the rock, not a gap around: it opens all the same, but nobody ends up in the stone.
		int t = top + 3;
		command("fill 50 " + (t - 10) + " -40 71 " + (t + 10) + " -8 minecraft:stone");
		command("fill 58 " + (t + 11) + " -23 62 " + (t + 50) + " -16 minecraft:stone");
		command(edge + "0");
		look(CameraType.FIRST_PERSON, 180, 0);
		refill();
		ctx.waitTicks(74);
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		key(Keys.UTILITY, 24);
		ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.waitTicks(140);
		check("walled up: it still opens", soon(100, () -> portalEnds() == 2));
		shot("62_walled_up");
		key(Keys.FORWARD, 5);
		ctx.waitTicks(15); // on purpose: the time to walk in, if there was a way
		check("walled up: nobody goes in (" + playerZ() + ")", playerZ() > -8 && test(p -> !p.isInWall() && p.getHealth() >= p.getMaxHealth()));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		command("fill 50 " + (t - 10) + " -12 71 " + (t + 10) + " -8 minecraft:air");
		command("fill 50 " + t + " -40 71 " + (t + 10) + " -13 minecraft:air");
		command("fill 58 " + (t + 11) + " -23 62 " + (t + 50) + " -16 minecraft:air");

		// In a tunnel two blocks high, nose against a wall.
		command("fill 58 " + top + " 6 62 " + (top + 5) + " 13 minecraft:stone");
		command("fill 60 " + top + " 9 60 " + (top + 1) + " 13 minecraft:air");
		command("tp @a 60.5 " + top + " 12.5 180 10");
		look(CameraType.FIRST_PERSON, 180, 10);
		refill();
		ctx.waitTicks(74);
		key(Keys.UTILITY, 24);
		ctx.waitTicks(40);
		check("in a tunnel: opens", soon(100, () -> portalEnds() == 2));
		shot("63_in_a_tunnel");
		key(Keys.FORWARD, 14);
		ctx.waitTicks(20);
		soon(100, () -> playerZ() < 6);
		check("in a tunnel: out beyond the wall (" + playerZ() + ")", playerZ() < 6 && test(p -> !p.isInWall() && p.getHealth() >= p.getMaxHealth()));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		command("fill 58 " + top + " 6 62 " + (top + 5) + " 13 minecraft:air");
		refill();
		ctx.waitTicks(74);

		// Let go too early: nothing lost.
		command(edge + "0");
		refill();
		ctx.waitTicks(64);
		key(Keys.UTILITY, 6);
		ctx.waitTicks(4); // on purpose: what an open circle costs would be paid by then
		check("a circle left unfinished costs nothing", test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(com.mcumod.core.abilities.ResourceType.MYSTIC_MANA) > 495));
		shot("60_unfinished");
	}

	private void opened(String what, boolean crouching, int feet, int before, int level) {
		refill();
		ctx.waitTicks(64);
		if (crouching) ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		key(Keys.UTILITY, 24);
		if (crouching) ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.waitTicks(30);
		String[] seen = new String[1];
		boolean[] good = new boolean[2];
		server(p -> {
			var ends = p.level().getEntitiesOfClass(com.mcumod.phases.phase2.entity.SlingPortal.class, p.getBoundingBox().inflate(120));
			ends.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p)));
			seen[0] = p.position() + " " + ends.stream().map(e -> e.position().toString()).toList();
			if (ends.size() != 2) return;
			good[0] = Math.abs(ends.get(0).getY() - feet) < 1.1 && ends.get(0).distanceTo(p) < 3.2;
			good[1] = ends.get(1).getZ() < before && Math.abs(ends.get(1).getY() - level) < 0.1;
		});
		check(what + ": the other side is really drawn", ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) {
				if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal portal && com.mcumod.client.render.portal.LivePortals.isLive(portal)) return true;
			}
			return false;
		}));
		shot("60_" + what.replaceAll("[^a-z0-9]+", "_"));
		check(what + ": entrance in front of one's feet " + seen[0], good[0]);
		check(what + ": exit on top of the other cliff", good[1]);
		if (good[0] && good[1]) {
			key(Keys.FORWARD, 22);
			ctx.waitTicks(20);
			soon(100, () -> playerZ() < before);
			check(what + ": walked across (" + playerZ() + ", " + playerY() + ")", playerZ() < before && Math.abs(playerY() - level) < 0.1);
			server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		} else {
			server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		}
		ctx.waitTicks(5);
	}

	/** Along with other mods (MCU_EXTRA_MODS): a portal really drawn, and plants that grow in the mirror. */
	void pack() {
		ctx.waitTicks(500); // some of them play a film on arrival, and hold the player still
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);
		server(p -> {
			HeroPowers.grantPath(p, "mystic");
			maxOut(p, "mystic");
			p.getInventory().add(new ItemStack(com.mcumod.phases.phase2.item.Phase2Items.SLING_RING));
			String grown;
			try {
				ServerLevel mirror = p.level().getServer().getLevel(com.mcumod.phases.phase2.world.MirrorDimension.KEY);
				var at = new net.minecraft.core.BlockPos(4808, mirror.getMinY() + 20, 4808);
				mirror.getChunk(at);
				mirror.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.KELP.defaultBlockState());
				mirror.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				grown = null;
			} catch (RuntimeException e) {
				grown = e.toString();
			}
			McuMod.LOGGER.info("[check] {} a plant grows in the mirror {}", grown == null ? "ok" : "FAIL", grown == null ? "" : grown);
		});
		int by = (int) Math.round(playerY()), top = by + 14;
		command("fill 50 " + by + " 0 71 " + (top - 1) + " 14 minecraft:stone");
		command("fill 50 " + by + " -28 71 " + (top + 2) + " -13 minecraft:stone");
		command("summon minecraft:cow 60.5 " + (top + 3) + " -20");
		for (int i = 0; i < 2; i++) {
			command("tp @a 60.5 " + top + " 0.6 180 -4");
			look(CameraType.FIRST_PERSON, 180, -4);
			ctx.waitTicks(10);
			opened("pack " + i, false, top, -13, top + 3);
			shot("60_pack_hud_" + i);
		}
	}

	/** The mod's villagers: they find their block, trade at every level, teach magic, and one lives in each sanctum. */
	void villagers() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);
		int by = (int) Math.round(playerY());
		var jobs = com.mcumod.village.McuVillagers.all();
		command("fill 50 " + by + " -12 71 " + (by + 4) + " 6 minecraft:air");
		for (int i = 0; i < jobs.size(); i++) {
			int x = 56 + i * 4;
			String block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(jobs.get(i).block()).toString();
			// A pen for each: nobody takes the job of another.
			command("fill " + (x - 1) + " " + by + " -7 " + (x + 1) + " " + by + " -4 minecraft:oak_fence outline");
			command("setblock " + x + " " + by + " -6 " + block);
			command("summon minecraft:villager " + x + ".5 " + by + " -4.6 {Rotation:[0f,0f]}");
		}
		ctx.waitTicks(200);
		server(p -> {
			for (int i = 0; i < jobs.size(); i++) {
				var job = jobs.get(i);
				var at = new net.minecraft.world.phys.Vec3(56.5 + i * 4, p.getY(), -5);
				var around = p.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, net.minecraft.world.phys.AABB.ofSize(at, 3.5, 4, 5));
				boolean works = around.size() == 1 && around.getFirst().getVillagerData().profession().is(job.key());
				McuMod.LOGGER.info("[check] {} {} takes the job by the block", works ? "ok" : "FAIL", job.key().identifier());
				StringBuilder offers = new StringBuilder();
				boolean all = true;
				for (int level = 1; level <= 5; level++) {
					var trader = EntityTypes.VILLAGER.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
					trader.setVillagerData(trader.getVillagerData().withProfession(p.level().registryAccess(), job.key()).withLevel(level));
					var list = trader.getOffers();
					all &= list.size() == 2;
					for (var offer : list) offers.append(level).append(": ").append(offer.getCostA()).append(" -> ").append(offer.getResult()).append("; ");
				}
				McuMod.LOGGER.info("[check] {} {} trades at every level: {}", all ? "ok" : "FAIL", job.key().identifier(), offers);
			}
			boolean before = HeroPowers.has(p, "mystic");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.mcumod.village.McuVillagers.MYSTIC_TOME));
			p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
			McuMod.LOGGER.info("[check] {} the tome teaches magic", !before && HeroPowers.has(p, "mystic") ? "ok" : "FAIL");
		});
		command("tp @a 60.5 " + by + " 0.5 180 8");
		look(CameraType.FIRST_PERSON, 180, 8);
		ctx.waitTicks(100);
		shot("70_villagers");
		for (int i = 0; i < jobs.size(); i++) {
			command("tp @a " + (56.5 + i * 4) + " " + by + " -1.6 180 14");
			look(CameraType.FIRST_PERSON, 180, 14);
			ctx.waitTicks(20);
			shot("71_" + jobs.get(i).key().identifier().getPath());
		}
		// Trading, through the screen of the game.
		command("fill 50 " + by + " -12 71 " + (by + 1) + " -1 minecraft:air");
		command("kill @e[type=minecraft:villager]");
		for (int i = 0; i < jobs.size(); i++) {
			command("setblock " + (59 + i * 2) + " " + by + " -4 " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(jobs.get(i).block()));
		}
		command("tp @a 61.5 " + by + " -0.6 180 32");
		look(CameraType.FIRST_PERSON, 180, 32);
		ctx.waitTicks(20);
		shot("72_job_blocks");
		command("fill 50 " + by + " -12 71 " + (by + 1) + " -1 minecraft:air");
		command("summon minecraft:villager 61.5 " + by + " -2.4 {NoAI:1b,Rotation:[0f,0f],Xp:1,VillagerData:{profession:\"mcu:mystic_master\",level:1,type:\"minecraft:plains\"}}");
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.EMERALD, 30));
			p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BOOK));
		});
		look(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(20);
		ctx.getInput().pressKey(Keys.USE);
		ctx.waitTicks(15);
		shot("73_trading");
		check("the trading screen opens", ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu));
		server(p -> {
			// What the client sends when one picks the first offer, then takes the result.
			if (!(p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu)) return;
			var offers = menu.getOffers();
			for (int i = 0; i < offers.size(); i++) if (offers.get(i).getResult().is(com.mcumod.village.McuVillagers.MYSTIC_TOME)) {
				menu.setSelectionHint(i);
				menu.tryMoveItems(i);
			}
			menu.quickMoveStack(p, 2);
			p.closeContainer(); // gives the change back
			boolean bought = p.getInventory().contains(s -> s.is(com.mcumod.village.McuVillagers.MYSTIC_TOME));
			int left = p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD);
			McuMod.LOGGER.info("[check] {} the book is bought for 24 emeralds ({} left)", bought && left == 6 ? "ok" : "FAIL", left);
		});
		ctx.waitTicks(5);

		command("place feature mcu:sanctum 100 " + by + " 0");
		ctx.waitTicks(20);
		server(p -> {
			var home = new net.minecraft.world.phys.AABB(68, by - 3, -32, 132, by + 24, 32);
			var masters = p.level().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, home,
					v -> v.getVillagerData().profession().is(com.mcumod.village.McuVillagers.MYSTIC_MASTER.key()));
			McuMod.LOGGER.info("[check] {} a master lives in the sanctum ({})", masters.size() == 1 ? "ok" : "FAIL", masters.size());
		});
		command("tp @a 100.5 " + by + " 6.5 180 4");
		look(CameraType.FIRST_PERSON, 180, 4);
		ctx.waitTicks(60);
		shot("74_sanctum");
	}

	private float scale() {
		return ctx.computeOnClient(mc -> mc.player.getScale());
	}

	/** Ant-Man: every size, the places they fit in, the discs, the ants. */
	void ant() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);
		server(p -> {
			for (com.mcumod.core.suit.SuitPiece piece : com.mcumod.core.suit.SuitPiece.values()) {
				p.setItemSlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece),
						new ItemStack(com.mcumod.phases.phase1.item.Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN, piece)));
			}
		});
		ctx.waitTicks(30);
		check("the suit makes an Ant-Man", soon(60, () -> test(p -> HeroPowers.has(p, "ant_man"))));
		server(p -> maxOut(p, "ant_man"));
		ctx.waitTicks(4);
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot("40a_skills_ant");
		ctx.setScreen(() -> null);
		double y = playerY();

		// Small, seen from outside, then through its own eyes.
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("40b_suit");
		tap(Keys.PRIMARY, 3);
		shot("40c_shrinking");
		ctx.waitTicks(10);
		soon(40, () -> Math.abs(scale() - 0.125f) < 0.001f);
		check("an eighth of a man (" + scale() + ")", Math.abs(scale() - 0.125f) < 0.001f);
		shot("40d_small");
		look(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(6);
		shot("40e_small_eyes");
		int by = (int) Math.round(y);

		// Under a slab half a block above the floor, ten blocks long: nobody else fits.
		command("fill 58 " + by + " -12 63 " + by + " -3 minecraft:stone_slab[type=top]");
		command("fill 58 " + (by + 1) + " -12 63 " + (by + 2) + " -3 minecraft:stone");
		command("tp @a 60.5 " + by + " -1.5 180 0");
		look(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(4);
		key(Keys.FORWARD, 60);
		double deep = playerZ();
		check("walks into a gap of half a block (" + deep + ")", deep < -4.5 && test(p -> p.onGround()));
		shot("40f_in_the_gap");
		if (deep > -12) {
			command("tp @a 60.5 " + by + " -7.5 180 0");
			refill();
			ctx.waitTicks(14);
			tap(Keys.PRIMARY, 20);
			check("does not grow without room", Math.abs(scale() - 0.125f) < 0.001f && test(p -> p.getHealth() >= p.getMaxHealth()));
			// Without the suit, small until there is room, then as before.
			server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY));
			ctx.waitTicks(30); // on purpose: long enough to grow, if there was room
			check("still small there without the suit, and unhurt (" + scale() + ")", scale() < 0.3f && test(p -> p.getHealth() >= p.getMaxHealth()));
			command("fill 58 " + by + " -12 63 " + (by + 2) + " -3 minecraft:air");
			ctx.waitTicks(20);
			check("and grows as soon as there is room", soon(60, () -> scale() == 1f));
			server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,
					new ItemStack(com.mcumod.phases.phase1.item.Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.ANT_MAN, com.mcumod.core.suit.SuitPiece.CHEST))));
		}

		// Falls like an ant.
		refill();
		ctx.waitTicks(16);
		tap(Keys.PRIMARY, 12);
		check("small again", Math.abs(scale() - 0.125f) < 0.001f);
		command("tp @a 60.5 " + (by + 30) + " 0.5 180 0");
		ctx.waitTicks(80);
		soon(200, () -> test(p -> p.onGround()));
		check("a fall of thirty blocks does not hurt", test(p -> p.onGround() && p.getHealth() >= p.getMaxHealth()));

		// A small fist still hits hard; and against a wall one grows beside it, not into it.
		target(-2);
		look(CameraType.FIRST_PERSON, 180, -10);
		command("fill 57 " + by + " 1 64 " + (by + 3) + " 1 minecraft:stone_bricks");
		command("tp @a 60.5 " + by + " 0.92 180 -10");
		refill();
		ctx.waitTicks(16);
		tap(Keys.PRIMARY, 14);
		check("grows back beside a wall (" + scale() + ", " + playerZ() + ")", scale() == 1f && test(p -> p.level().noCollision(p)));
		command("fill 57 " + by + " 1 64 " + (by + 3) + " 1 minecraft:air");

		// Blue disc on the golem.
		target(-7);
		view(CameraType.FIRST_PERSON, 180, 2);
		refill();
		ctx.waitTicks(26);
		tap(Keys.SECONDARY, 3);
		shot("41a_disc");
		ctx.waitTicks(16);
		check("the disc shrinks the golem", soon(40, () -> test(p -> golemOf(p).getScale() < 0.3f)));
		shot("41b_small_golem");

		// Ants.
		refill();
		ctx.waitTicks(4);
		float hp = health();
		tap(Keys.ULTIMATE, 12);
		int ants = count();
		check("ants come (" + ants + ")", ants == 8);
		shot("42a_ants");
		ctx.waitTicks(30);
		look(CameraType.THIRD_PERSON_BACK, 180, 25);
		ctx.waitTicks(20);
		shot("42b_ants_fighting");
		check("and bite the golem (" + hp + " -> " + health() + ")", health() < hp);
		ctx.waitTicks(120);
		check("the golem is itself again", soon(200, () -> test(p -> golemOf(p) == null || golemOf(p).getScale() == 1f)));

		// Nothing to bite: they stay around their friend, who is smaller than they are.
		command("kill @e[type=iron_golem]");
		server(p -> { p.setLastHurtMob(null); p.setLastHurtByMob(null); });
		refill();
		tap(Keys.PRIMARY, 14);
		look(CameraType.THIRD_PERSON_BACK, 200, 20);
		ctx.waitTicks(120);
		shot("42c_among_the_ants");
		tap(Keys.PRIMARY, 14);
		look(CameraType.FIRST_PERSON, 200, 45);
		ctx.waitTicks(20);
		shot("42d_ants_at_ones_feet");

		// A red disc on a friend makes it larger.
		server(p -> p.level().getEntitiesOfClass(com.mcumod.phases.phase3.entity.PymAnt.class, p.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard));
		command("kill @e[type=iron_golem]");
		command("summon minecraft:cow 60.5 " + by + " -5.5 {NoAI:1b}");
		view(CameraType.FIRST_PERSON, 180, 8);
		refill();
		ctx.waitTicks(26);
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(4);
		tap(Keys.SECONDARY, 24);
		ctx.getInput().releaseKey(Keys.SNEAK);
		check("a red disc makes a cow twice as large", test(p -> p.level().getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, p.getBoundingBox().inflate(20)).stream().anyMatch(c -> c.getScale() > 1.9f)));
		shot("41c_large_cow");
		command("kill @e[type=cow]");

		// Giant, not under a roof.
		command("fill 57 " + (by + 4) + " -3 64 " + (by + 4) + " 4 minecraft:stone");
		refill();
		ctx.waitTicks(4);
		tap(Keys.UTILITY, 20);
		check("no giant under a roof", scale() == 1f);
		command("fill 57 " + (by + 4) + " -3 64 " + (by + 4) + " 4 minecraft:air");
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		refill();
		ctx.waitTicks(62);
		tap(Keys.UTILITY, 5);
		shot("43a_growing");
		ctx.waitTicks(16);
		soon(60, () -> Math.abs(scale() - 5f) < 0.001f);
		check("nine blocks tall (" + scale() + ")", Math.abs(scale() - 5f) < 0.001f);
		shot("43b_giant");
		check("as healthy as before, in proportion", test(p -> p.getMaxHealth() >= 40 && p.getHealth() >= p.getMaxHealth() - 1));
		command("fill 50 " + by + " -14 70 " + (by + 1) + " -8 minecraft:stone_bricks");
		target(-6);
		look(CameraType.FIRST_PERSON, 180, 30);
		ctx.waitTicks(4);
		shot("43c_giant_eyes");
		ctx.getInput().holdKey(Keys.FORWARD);
		for (int i = 0; i < 60 && playerY() < y + 1.5; i++) ctx.waitTicks(1); // a colossus takes his time
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("steps over a wall of two blocks (" + playerY() + ")", playerY() > y + 1.5);
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		command("fill 50 " + by + " -14 70 " + (by + 1) + " -8 minecraft:air");
		ctx.waitTicks(20);
		target(-3);
		command("tp @a 60.5 " + by + " 0.5 180 10");
		ctx.waitTicks(4);
		hp = health();
		key(Keys.JUMP, 2);
		ctx.waitTicks(24);
		shot("43d_stomp");
		ctx.waitTicks(10);
		float whole = hp;
		soon(60, () -> health() < whole);
		check("the ground shakes under a giant (" + hp + " -> " + health() + ")", health() < hp);
		server(p -> com.mcumod.phases.phase3.ability.PymSize.of(p));
		ctx.waitTicks(720);
		check("a giant does not last", soon(200, () -> scale() == 1f && test(p -> p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) || p.getMaxHealth() < 35)));

		// Death gives the ordinary size back.
		refill();
		ctx.waitTicks(4);
		tap(Keys.PRIMARY, 14);
		command("kill @a");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(30);
		check("back from death as large as before", soon(100, () -> scale() == 1f && test(p -> com.mcumod.phases.phase3.ability.PymSize.of(p) == 0)));
	}

	private int portalEnds() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SLING_PORTAL, e -> true).size());
	}

	private int count() {
		int[] n = new int[1];
		server(p -> n[0] = p.level().getEntitiesOfClass(com.mcumod.phases.phase3.entity.PymAnt.class, p.getBoundingBox().inflate(40)).size());
		return n[0];
	}

	void spider() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);

		// The bite.
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.SPIDER_JAR)));
		view(CameraType.FIRST_PERSON, 180, -10);
		ctx.waitTicks(3);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(14);
		check("the spider makes a Spider-Man", soon(60, () -> test(p -> HeroPowers.has(p, SpiderAbilities.PATH) && !p.getMainHandItem().is(Phase3Items.SPIDER_JAR))));
		check("stronger and faster", test(p -> p.getSpeed() > 0.11 && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 3.5));
		server(p -> p.removeAllEffects());
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot("30a_skills_spider");
		ctx.setScreen(() -> null);

		// No webs without something to shoot them.
		target(-7);
		view(CameraType.FIRST_PERSON, 180, 2);
		tap(Keys.PRIMARY, 5);
		check("no web without shooters", !webbed());
		server(p -> p.getInventory().add(new ItemStack(Phase3Items.WEB_SHOOTERS)));
		ctx.waitTicks(4);
		float hp = health();
		tap(Keys.PRIMARY, 2);
		shot("30b_web_shot");
		ctx.waitTicks(16); // the red of the blow would hide the webs
		shot("30c_webbed");
		check("the web binds and barely hurts (" + (hp - health()) + ")", webbed() && hp - health() > 0 && hp - health() < 4);
		check("a bound golem cannot walk", test(p -> golemOf(p).hasEffect(MobEffects.SLOWNESS) && golemOf(p).getSpeed() < 0.01));
		ctx.waitTicks(80);
		check("and is free after a while", soon(100, () -> !webbed() && !test(p -> golemOf(p).hasEffect(MobEffects.SLOWNESS))));

		wear(Phase3Suits.SPIDER_MAN);
		server(p -> maxOut(p, SpiderAbilities.PATH));
		check("the suit lends health", test(p -> p.getMaxHealth() == 30));
		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		ctx.waitTicks(25);
		shot("30d_suit");

		// A cow comes, a wall makes one go.
		clearTargets();
		command("summon minecraft:cow 60.5 " + y + " -14 {NoAI:0b,Tags:[prey]}");
		view(CameraType.FIRST_PERSON, 180, 4);
		ctx.waitTicks(5);
		tap(Keys.SECONDARY, 14);
		double cow = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.COW, e -> true).stream().mapToDouble(e -> e.getZ()).findFirst().orElse(-99));
		check("pulls its prey (" + cow + ")", cow > -11);
		command("kill @e[type=cow]");

		// Walls: jump against it, forward to climb.
		command("fill 56 " + y + " -4 65 " + (y + 11) + " -4 minecraft:stone_bricks");
		command("fill 56 " + (y + 12) + " -4 65 " + (y + 12) + " 6 minecraft:stone_bricks");
		refill();
		command("tp @a 60.5 " + y + " -2.6 180 0");
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		command("tp @a 60.5 " + y + " -2.6 180 0");
		ctx.waitTicks(5);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(6); // on purpose: whoever climbs would have left the ground by then
		check("walking against a wall is not climbing", grip() == 0 && playerY() < y + 0.1);
		key(Keys.JUMP, 2);
		ctx.waitTicks(22);
		double high = playerY();
		check("climbs (" + (high - y) + ")", grip() == 1 && high > y + 3);
		shot("31a_climbing");
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.waitTicks(10);
		double still = playerY();
		ctx.waitTicks(100); // on purpose: past what a server allows to somebody who floats
		check("holds still up there (" + (playerY() - still) + ")", Math.abs(playerY() - still) < 0.01 && grip() == 1);
		check("the server knows", test(p -> WallCrawl.grip(p) == WallCrawl.WALL && p.fallDistance == 0));
		key(Keys.SNEAK, 8);
		check("sneaking goes down", playerY() < still - 0.8);
		ctx.waitTicks(3);

		// Up to the ceiling, then along it.
		key(Keys.FORWARD, 60);
		check("up to the ceiling (" + (playerY() - y) + ")", playerY() > y + 9.9);
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		double from = playerZ();
		ctx.getInput().holdKey(Keys.BACK);
		for (int i = 0; i < 30; i++) {
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(Keys.BACK);
		ctx.waitTicks(10);
		soon(40, () -> playerZ() > from + 1.5 && playerY() > y + 9.9);
		check("then along the ceiling (" + (playerZ() - from) + ")", grip() == 2 && playerZ() > from + 1.5 && playerY() > y + 9.9);
		shot("31b_ceiling");
		check("the eyes are low, near the hands", ctx.computeOnClient(mc -> mc.player.getEyeHeight() < 0.3f) && test(p -> p.getEyeHeight() < 0.3f));
		look(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.waitTicks(6);
		shot("31c_ceiling_front");
		look(CameraType.FIRST_PERSON, 0, 20);
		shot("31d_ceiling_eyes");
		// Down on a line from there.
		look(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(40);
		soon(40, () -> grip() == 3 && playerY() < y + 9);
		check("let down head first (" + (playerY() - y) + ")", grip() == 3 && playerY() < y + 9 && playerY() > y + 5 && test(p -> WallCrawl.grip(p) == 3));
		shot("31e_head_down");
		key(Keys.SNEAK, 12);
		shot("31f_head_down_lower");
		key(Keys.JUMP, 12);
		check("climbing turns one over", grip() == 0);
		shot("31g_upright_again");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(40);
		command("tp @a 60.5 " + (y + 9) + " 2.5 180 -80");
		ctx.getInput().holdKey(Keys.JUMP);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(Keys.JUMP);
		ctx.waitTicks(40);
		command("fill 58 " + (y + 2) + " 1 63 " + (y + 2) + " 5 minecraft:oak_planks");
		command("tp @a 60.5 " + y + " 2.5 180 -80");
		look(CameraType.THIRD_PERSON_BACK, 180, -80);
		key(Keys.JUMP, 8);
		check("sticks to a ceiling one jumps at", grip() == 2);
		float own = ownHealth();
		key(Keys.SNEAK, 3);
		ctx.waitTicks(40);
		soon(100, () -> grip() == 0 && playerY() < y + 0.1);
		check("lets go, lands unhurt", grip() == 0 && playerY() < y + 0.1 && ownHealth() >= own);

		// Leaps off a wall.
		command("tp @a 60.5 " + (y + 4) + " -2.68 180 0");
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(8);
		ctx.getInput().releaseKey(Keys.FORWARD);
		check("holds on from a fall", grip() == 1);
		look(CameraType.THIRD_PERSON_BACK, 0, 0);
		double before = playerY();
		key(Keys.JUMP, 2);
		soon(20, () -> grip() == 0 && playerZ() > -1.5 && playerY() > before + 0.8);
		check("leaps off the wall (" + (playerZ() + 2.7) + ", " + (playerY() - before) + ")", grip() == 0 && playerZ() > -1.5 && playerY() > before + 0.8);
		ctx.waitTicks(30);
		command("fill 56 " + y + " -4 65 " + (y + 12) + " 6 minecraft:air");
		ctx.waitTicks(10);

		// Swinging between two rows of towers.
		for (int z = -20; z >= -120; z -= 20) command("fill 58 " + (y + 24) + " " + z + " 63 " + (y + 26) + " " + z + " minecraft:stone_bricks");
		view(CameraType.THIRD_PERSON_BACK, 180, -35);
		refill();
		drop(60.5, 7, 0.5, 180, -35); // from any height between there and a block and a half lower, the web sticks to the same tower
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(4);
		boolean hangs = test(p -> p.hasAttached(McuAttachments.WEB_LINE));
		if (!hangs) McuMod.LOGGER.info("[check] note: no line at {}, looks {} up and falls at {}, strength {}; for their game: {}", playerY() - y, test(p -> p.getXRot() < -30), playerZ(), stamina(),
				ctx.computeOnClient(mc -> mc.player.position() + ", on the ground " + mc.player.onGround() + ", holds " + com.mcumod.phases.phase3.ability.WallCrawl.own + ", looks " + mc.player.getXRot()));
		check("hangs from a web", hangs);
		double fastest = 0, lowest = 99, last = playerZ();
		StringBuilder path = new StringBuilder();
		// Let go on the way up, as anybody does: how long it takes to get there depends on when the web is known to hold.
		boolean rises = false;
		for (int i = 0; i < 60 && !rises; i++) {
			ctx.waitTicks(1);
			double z = playerZ();
			fastest = Math.max(fastest, last - z);
			last = z;
			lowest = Math.min(lowest, playerY() - y);
			if (i % 4 == 0) path.append(String.format(java.util.Locale.ROOT, " (%.1f %.1f)", z, playerY() - y));
			if (i == 8) shot("32a_swing");
			rises = i > 10 && z < -12 && ctx.computeOnClient(mc -> mc.player.getDeltaMovement().y > 0.25);
		}
		shot("32b_swing_up");
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(3);
		McuMod.LOGGER.info("[check] note: swing z,y{} fastest {} lowest {}", path, fastest, lowest);
		check("swings ahead (" + playerZ() + ")", playerZ() < -12 && fastest > 0.6 && lowest > 0.5);
		check("the line is gone once released", !test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		double released = playerZ();
		ctx.waitTicks(8); // on purpose: how far in eight ticks
		check("carried on by its speed (" + (released - playerZ()) + " in 8 ticks)", released - playerZ() > 4);
		McuMod.LOGGER.info("[check] note: second web asked at {} {}", playerZ(), playerY() - y);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(3);
		McuMod.LOGGER.info("[check] note: {}", test(p -> p.hasAttached(McuAttachments.WEB_LINE)) ? "hangs" : "no line");
		ctx.waitTicks(11);
		shot("32c_second_web");
		check("a second web in flight (" + playerZ() + ")", test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.getInput().releaseKey(Keys.UTILITY);
		own = ownHealth();
		ctx.waitTicks(60);
		soon(200, () -> playerY() < y + 0.1 && ctx.computeOnClient(mc -> mc.player.onGround()));
		check("lands unhurt", ownHealth() >= own && playerY() < y + 0.1);
		check("the ground stops it as it does anybody", ctx.computeOnClient(mc -> !mc.player.shouldDiscardFriction()));

		// A pendulum nobody pushes, seen from the side.
		command("tp @a 60.5 " + (y + 12) + " -29.5 180 0");
		look(CameraType.THIRD_PERSON_BACK, 180, 0);
		command("tp @a 60.5 " + (y + 12) + " -29.5 180 0");
		refill();
		ctx.waitTicks(1);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> mc.player.setYRot(90f));
		StringBuilder arc = new StringBuilder();
		float whole = ctx.computeOnClient(mc -> mc.player.getHealth());
		double furthest = playerZ(), back = -99;
		for (int i = 0; i < 100; i++) {
			ctx.waitTicks(1);
			double z = playerZ();
			furthest = Math.min(furthest, z);
			if (i > 50) back = Math.max(back, z);
			if (i % 8 == 0) arc.append(String.format(java.util.Locale.ROOT, " (%.1f %.1f)", z, playerY() - y));
			if (i % 9 == 0 && i < 72) shot("34_pendulum_" + i / 9);
		}
		ctx.getInput().releaseKey(Keys.UTILITY);
		McuMod.LOGGER.info("[check] note: pendulum z,y{}", arc);
		check("swings to the other side and back (" + furthest + ", " + back + ")", furthest < -44 && back > furthest + 8);
		ctx.waitTicks(40);
		soon(100, () -> ctx.computeOnClient(mc -> mc.player.onGround()));
		check("landed unhurt after it", ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.getHealth() >= whole));

		// Hanging still, as long as one likes.
		command("tp @a 60.5 " + y + " -18.5 180 -80");
		view(CameraType.THIRD_PERSON_BACK, 180, -80);
		command("tp @a 60.5 " + y + " -18.5 180 -80");
		refill();
		ctx.waitTicks(3);
		ctx.getInput().holdKey(Keys.UTILITY);
		key(Keys.JUMP, 40);
		double hung = playerY();
		ctx.waitTicks(110); // on purpose: as long as one likes: it has to hold
		check("climbs the line and hangs there (" + (hung - y) + ", " + (playerY() - y) + ")", playerY() > y + 4 && test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		look(CameraType.FIRST_PERSON, 180, -40);
		shot("32d_first_person");
		look(CameraType.THIRD_PERSON_BACK, 90, 5);
		ctx.waitTicks(10);
		key(Keys.SNEAK, 25);
		ctx.waitTicks(10);
		shot("32e_upside_down");
		check("going down turns one head down", grip() == 3);
		command("fill 58 " + (y + 24) + " -20 63 " + (y + 26) + " -20 minecraft:air");
		ctx.waitTicks(6);
		check("falls when what held it is gone", soon(40, () -> !test(p -> p.hasAttached(McuAttachments.WEB_LINE))));
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(40);
		for (int z = -40; z >= -120; z -= 20) command("fill 58 " + (y + 24) + " " + z + " 63 " + (y + 26) + " " + z + " minecraft:air");
		command("tp @a 60.5 " + y + " 0.5 180 -35");
		refill();
		ctx.waitTicks(3);
		tap(Keys.UTILITY, 4);
		check("nothing above: no web", !test(p -> p.hasAttached(McuAttachments.WEB_LINE)));

		// The sense.
		target(-4);
		view(CameraType.FIRST_PERSON, 180, 5);
		server(p -> p.setHealth(p.getMaxHealth()));
		refill();
		ctx.waitTicks(5);
		blow(6);
		check("an ordinary blow lands", ownHealth() < test1(p -> p.getMaxHealth()));
		server(p -> p.setHealth(p.getMaxHealth()));
		tap(Keys.ULTIMATE, 5);
		own = ownHealth();
		blow(6);
		shot("33a_spider_sense");
		check("with the sense awake it misses", ownHealth() >= own);
		server(p -> p.hurtServer(p.level(), p.damageSources().magic(), 1f));
		check("magic cannot be dodged", ownHealth() < own);
		ctx.waitTicks(170);
		blow(6);
		check("and it goes back to sleep", ownHealth() < own - 2);
		clearTargets();
		command("summon minecraft:zombie 60.5 " + y + " -9 {equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		long asked = test1L(p -> p.level().getGameTime());
		check("warns of who hunts the player", until(60, () -> test(p -> p.getAttachedOrElse(McuAttachments.DANGER, 0L) >= asked)));
		ctx.waitTicks(3);
		shot("33b_warning");
		command("kill @e[type=zombie]");

		// Two bodies that do not go together: the second power is refused, the keys do not move.
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			HeroPowers.grantPath(p, PantherAbilities.PATH);
		});
		ctx.waitTicks(12); // on purpose: a power that was taken would have changed the body by then
		check("the panther is refused to Spider-Man", test(p -> !HeroPowers.has(p, PantherAbilities.PATH) && p.getSpeed() < 0.125));
		check("the webs keep their keys", test(p -> now(p, com.mcumod.core.abilities.ActionSlot.UTILITY).equals("web_swing")
				&& now(p, com.mcumod.core.abilities.ActionSlot.PRIMARY).equals("web_shot")));
		wear(Phase3Suits.SPIDER_MAN);
		check("in the suit it is Spider-Man's", test(p -> now(p, com.mcumod.core.abilities.ActionSlot.UTILITY).equals("web_swing")));
		finish();
	}

	private static String now(net.minecraft.server.level.ServerPlayer p, com.mcumod.core.abilities.ActionSlot slot) {
		return Reserve.now(p, slot);
	}

	private static LivingEntity golemOf(net.minecraft.server.level.ServerPlayer p) {
		return p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
	}

	private boolean webbed() {
		return test(p -> golemOf(p).getAttachedOrElse(McuAttachments.WEBBED, 0L) > p.level().getGameTime());
	}

	private long test1L(java.util.function.Function<net.minecraft.server.level.ServerPlayer, Long> value) {
		return sp.getServer().computeOnServer(s -> value.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	private float test1(java.util.function.Function<net.minecraft.server.level.ServerPlayer, Float> value) {
		return sp.getServer().computeOnServer(s -> value.apply(s.getPlayerList().getPlayers().getFirst()));
	}

	/** Somebody whose line is slow: his game hears of the leap half a second after the server, and tells of all of it at once. */
	private void latePounce() {
		clearTargets();
		golem(65.5, -6); // not where the first one leapt: he would be the prey
		float hp = health();
		String cast = sp.getServer().computeOnServer(s -> {
			ServerPlayer other = Doll.connect(s, "Late"); // the server moves him as it does any player, and puts him back where his game says he is
			HeroPowers.grantPath(other, PantherAbilities.PATH);
			maxOut(other, PantherAbilities.PATH);
			dress(other, Phase3Suits.BLACK_PANTHER);
			fill(other);
			other.teleportTo(other.level(), 65.5, y, 0.5, java.util.Set.of(), 180, 0, false);
			Doll.walk(other, java.util.List.of());
			other.setOnGround(true);
			return com.mcumod.core.McuCore.PIPELINE.cast(PantherAbilities.POUNCE, new com.mcumod.core.abilities.AbilityContext(new com.mcumod.core.abilities.ServerPlayerCaster(other), com.mcumod.core.abilities.ActionSlot.UTILITY, com.mcumod.core.abilities.AbilitySource.INNATE, 1)).toString();
		});
		// Until then he still stands there, and says so.
		for (int i = 0; i < 2; i++) {
			boolean feels = i > 0; // not before it has settled after having been sent there
			ctx.waitTicks(i == 0 ? 2 : 10);
			sp.getServer().runOnServer(s -> Doll.stands(s.getPlayerList().getPlayerByName("Late"), feels));
		}
		sp.getServer().runOnServer(s -> {
			ServerPlayer other = s.getPlayerList().getPlayerByName("Late");
			java.util.List<Vec3> way = new java.util.ArrayList<>();
			Vec3 at = other.position(), speed = new Vec3(0, 0.45, -1.35);
			for (int i = 0; i < 6; i++) {
				way.add(at = at.add(speed));
				speed = new Vec3(0, (speed.y - 0.08) * 0.98, speed.z * 0.91);
			}
			Doll.walk(other, way);
		});
		check("so does that of somebody whose line is slow (" + cast + ", " + (hp - health()) + ")", until(10, () -> health() < hp));
		sp.getServer().runOnServer(s -> s.getPlayerList().getPlayerByName("Late").connection.disconnect(net.minecraft.network.chat.Component.literal("out")));
	}
}
