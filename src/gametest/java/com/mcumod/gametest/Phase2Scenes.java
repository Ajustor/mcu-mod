package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.ability.ModularSuit;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.FloorPlan;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Phase 2 through its keys: spells, portals, Mirror Dimension; then suits, gadgets, stones and ruins. */
final class Phase2Scenes extends HeroScenes {

	Phase2Scenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private void start() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
	}

	private void hold(Item main, Item off) {
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
			p.setItemInHand(InteractionHand.OFF_HAND, off == null ? ItemStack.EMPTY : new ItemStack(off));
		});
	}

	private void keep(KeyMapping key, int ticks) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(ticks);
	}

	private void release(KeyMapping key) {
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(2);
	}

	private int count(EntityType<?> type) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (var level : s.getAllLevels()) for (Entity e : level.getAllEntities()) if (e.getType() == type) n++;
			return n;
		});
	}

	private Vec3 position() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
	}

	private float mana() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
				.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.MYSTIC_MANA));
	}

	/** z of the only arrow, or NaN. */
	private double arrowZ() {
		return sp.getServer().computeOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) if (e.getType() == EntityTypes.ARROW) return e.getZ();
			return Double.NaN;
		});
	}

	/** Combat spells alone: quick loop. */
	void spells() {
		start();
		server(this::reset);
		hold(Phase2Items.SLING_RING, null);
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(5);
		check("sling ring opens the mystic path", test(p -> HeroPowers.has(p, "mystic")));
		server(p -> maxOut(p, "mystic"));
		refill();
		ctx.waitTicks(12);
		check("mana gauge on", mana() > 0);

		target(-8);
		float hp = health();
		tap(Keys.PRIMARY, 2);
		shot("20a_bolt");
		check("bolt hurts", health() < hp);
		float bolt = hp - health();
		ctx.waitTicks(12);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		target(-5);
		tap(Keys.SLOT_5, 2);
		shot("20b_whip");
		ctx.waitTicks(18);
		tap(Keys.SLOT_5, 18);
		tap(Keys.PRIMARY, 3);
		shot("20c_crimson_bands");
		check("whip whip bolt binds", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM,
				e -> e.hasEffect(MobEffects.SLOWNESS)).size() == 1));

		// Mandala: hits from the front cost mana, hits from behind go through.
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		target(-5);
		refill();
		ctx.waitTicks(20);
		keep(Keys.SECONDARY, 8);
		shot("20d_mandala");
		float own = ownHealth(), mana = mana();
		strike(-3);
		ctx.waitTicks(2);
		check("mandala blocks the front", ownHealth() == own && mana() < mana);
		ctx.waitTicks(22); // damage immunity
		strike(3);
		ctx.waitTicks(2);
		check("mandala leaves the back open", ownHealth() < own);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		ctx.waitTicks(2);
		shot("20e_mandala_first_person");
		server(p -> p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst().setPos(p.getX(), p.getY(), p.getZ() - 3));
		ctx.waitTicks(3);
		hp = health();
		release(Keys.SECONDARY);
		tap(Keys.PRIMARY, 4);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		shot("20f_nova");
		check("shield then bolt bursts, on top of the bolt (" + bolt + " alone, " + (hp - health()) + " together)", health() < hp - bolt - 5);
	}

	void mystic() {
		spells();
		portals();
		mirror();
		mirrorExits();
		timeStop();
		cloak();
		skills("mystic", "24_skills_mystic");
		command("effect clear @a");
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(MirrorDimension::enter);
		settle();
		// The beginnings of a base.
		command("execute in mcu:mirror_world run setblock 58 " + y + " -2 minecraft:gold_block");
		command("execute in mcu:mirror_world run setblock 57 " + y + " -2 minecraft:chest");
		command("execute in mcu:mirror_world run item replace block 57 " + y + " -2 container.0 with minecraft:emerald 7");
		ctx.waitTicks(4);
		check("inside before leaving the game", inMirror() && base());
	}

	/** Second half, once the world has been closed inside the Mirror Dimension and opened again. */
	void afterReopening() {
		settle();
		check("still in the mirror with a way back after reopening", inMirror());
		check("the base is still there", base());
		check("what was built there still gives itself", test(p -> {
			p.level().destroyBlock(new BlockPos(58, y, -2), true, p);
			return !p.level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(net.minecraft.world.item.Items.GOLD_BLOCK)).isEmpty();
		}));
		command("execute as @a run mcu return");
		cameBack("after reopening");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private boolean base() {
		return test(p -> {
			var mirror = p.level().getServer().getLevel(MirrorDimension.KEY);
			return mirror.getBlockState(new BlockPos(58, y, -2)).is(Blocks.GOLD_BLOCK)
					&& mirror.getBlockEntity(new BlockPos(57, y, -2)) instanceof net.minecraft.world.Container c
					&& c.getItem(0).is(net.minecraft.world.item.Items.EMERALD) && c.getItem(0).getCount() == 7
					&& !p.level().getServer().overworld().getBlockState(new BlockPos(58, y, -2)).is(Blocks.GOLD_BLOCK);
		});
	}

	private boolean inMirror() {
		return test(p -> MirrorDimension.isMirror(p.level()));
	}

	private void cameBack(String how) {
		ctx.waitTicks(30);
		settle();
		check("out of the mirror: " + how, !inMirror() && position().distanceTo(new Vec3(60.5, y, 0.5)) < 2);
	}

	/** Every other way out. */
	private void mirrorExits() {
		command("tp @a 60.5 " + y + " 0.5 180 5");
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.waitTicks(30);
		keep(Keys.ULTIMATE, 10);
		server(p -> p.hurtServer(p.level(), p.level().damageSources().generic(), 1f));
		ctx.waitTicks(30);
		check("a hit breaks the incantation", !inMirror()
				&& test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().isEmpty()));
		release(Keys.ULTIMATE);

		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		refill();
		ctx.waitTicks(3);
		keep(Keys.ULTIMATE, 32);
		release(Keys.ULTIMATE);
		settle();
		check("in again", inMirror());
		tap(Keys.ULTIMATE, 2);
		cameBack("pressing the key again");

		server(MirrorDimension::enter);
		settle();
		check("coming back does not copy again: what was broken stays broken", test(p -> !p.level().getBlockState(new BlockPos(60, y, -4)).is(Blocks.DIAMOND_BLOCK)));
		check("a piston cannot take a reflection away", test(p -> {
			var level = p.level();
			BlockPos ground = new BlockPos(62, y - 1, 3);
			boolean stays = !net.minecraft.world.level.block.piston.PistonBaseBlock.isPushable(level.getBlockState(ground), level, ground, net.minecraft.core.Direction.UP, false, net.minecraft.core.Direction.UP);
			level.setBlockAndUpdate(ground, Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
			return stays && net.minecraft.world.level.block.piston.PistonBaseBlock.isPushable(level.getBlockState(ground), level, ground, net.minecraft.core.Direction.UP, false, net.minecraft.core.Direction.UP);
		}));
		command("execute as @a at @s run tp @s ~700 ~ ~");
		ctx.waitTicks(60);
		settle();
		check("one can travel: the land is there too", test(p -> MirrorDimension.isMirror(p.level()) && (p.level().getBlockState(p.blockPosition().below()).is(Blocks.GRASS_BLOCK)
				|| p.level().getBlockState(p.blockPosition().below(2)).is(Blocks.GRASS_BLOCK))));
		shot("22c_mirror_far");
		command("execute as @a run mcu return");
		ctx.waitTicks(30);
		settle();
		check("one leaves where one stands", !inMirror() && Math.abs(position().x - 760.5) < 2);
		command("tp @a 60.5 " + y + " 0.5 180 5");
		settle();

		server(MirrorDimension::enter);
		settle();
		command("execute as @a at @s run tp @s ~ -200 ~");
		cameBack("falling into the void");
	}

	/** Hit coming from a point dz blocks along z (the player faces -z). */
	private void strike(double dz) {
		server(p -> {
			LivingEntity golem = p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			golem.setPos(p.getX(), p.getY(), p.getZ() + dz);
			p.hurtServer(p.level(), p.level().damageSources().mobAttack(golem), 3f);
		});
	}

	/** A room in a meadow, without and with a portal in it: nothing that grows outside, nor beyond, is to be seen through its walls. */
	void meadow() {
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("tp @a 106 " + y + " 40 180 0");
		settle();
		for (String at : java.util.List.of("92 # 26 124 # 54", "46 # -20 76 # 16")) {
			command("fill " + at.replace("#", "" + y) + " minecraft:short_grass");
			command("fill " + at.replace("#", "" + y) + " minecraft:cornflower replace minecraft:air");
		}
		for (int i = 0; i < 24; i++) command("setblock " + (48 + i * 5 % 27) + " " + y + " " + (-19 + i * 7 % 33) + " minecraft:oxeye_daisy");
		command("fill 54 " + y + " -9 67 " + (y + 5) + " 5 minecraft:oak_planks hollow");
		command("fill 55 " + (y - 1) + " -8 66 " + (y - 1) + " 4 minecraft:oak_planks");
		command("fill 55 " + y + " -8 66 " + (y + 4) + " 4 minecraft:air");
		command("setblock 65 " + (y + 1) + " 3 minecraft:lantern");
		// Behind the walls: nobody in the room should see them.
		for (String at : java.util.List.of("57.5 # -13", "63.5 # -13", "49 # -2", "49 # 1", "71 # -13", "71 # -6")) {
			command("summon minecraft:slime " + at.replace("#", "" + y) + " {NoAI:1b,Size:2}");
		}
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(60);
		shot("36a_room");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -5), 0f,
				p.level(), new BlockPos(102, y, 40), -90f));
		ctx.waitTicks(60);
		for (int i = 0; i < 3; i++) {
			ctx.waitTicks(1);
			shot("36b_portal" + i);
		}
		view(CameraType.FIRST_PERSON, 60.5, 90, 3);
		ctx.waitTicks(20);
		shot("36c_portal_out_of_sight");
		view(CameraType.FIRST_PERSON, 60.5, -140, 3);
		ctx.waitTicks(20);
		shot("36d_portal_at_the_edge");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		ctx.waitTicks(60);
		shot("36e_closed");
		check("pictures of the room taken", true);
	}

	/** Creatures where nobody should see them: a pig behind the exit, which its picture leaves out, and a slime behind the opening, which hides it. */
	void strangers() {
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("tp @a 106 " + y + " 40 180 0");
		settle();
		command("fill 112 " + y + " 30 112 " + (y + 5) + " 50 minecraft:lime_wool");
		command("summon minecraft:creeper 108.5 " + y + " 42.5 {NoAI:1b,Rotation:[90f,0f]}");
		command("summon minecraft:pig 99.8 " + y + " 40.5 {NoAI:1b,Rotation:[90f,0f]}");
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(20);
		command("summon minecraft:slime 60.5 " + y + " -8 {NoAI:1b,Size:1}");
		ctx.waitTicks(10);
		shot("35a_the_slime_in_sight");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f,
				p.level(), new BlockPos(102, y, 40), -90f));
		ctx.waitTicks(60);
		shot("35b_neither_in_sight");
		for (int i = 0; i < 3; i++) {
			ctx.waitTicks(1);
			shot("35c_frame" + i);
		}
		view(CameraType.FIRST_PERSON, 58.5, -160, 3);
		ctx.waitTicks(10);
		shot("35d_from_the_left");
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		ctx.waitTicks(10);
		shot("35e_third_person");
		check("the portal is drawn", ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal portal && com.mcumod.client.render.portal.LivePortals.isLive(portal)) return true;
			return false;
		}));
	}

	/** What lies beyond a portal: a yard the player never looked at, 45 blocks to the side, behind a wall. */
	void liveView() {
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("tp @a 106 " + y + " 40 180 0"); // blocks can only be placed in loaded chunks
		settle();
		command("fill 101 " + y + " 30 101 " + (y + 7) + " 50 minecraft:obsidian");
		command("fill 112 " + y + " 30 112 " + (y + 5) + " 50 minecraft:lime_wool");
		command("fill 112 " + (y + 1) + " 40 112 " + (y + 3) + " 40 minecraft:diamond_block");
		command("summon minecraft:cow 107.5 " + y + " 39.2 {NoAI:1b,Rotation:[90f,0f]}");
		command("summon minecraft:creeper 108.5 " + y + " 42.5 {NoAI:1b,Rotation:[90f,0f]}");
		command("setblock 106 " + y + " 37 minecraft:campfire");
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(20);
		shot("31a_before");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f,
				p.level(), new BlockPos(102, y, 40), -90f));
		opening("31b", net.minecraft.world.level.Level.OVERWORLD);
		ctx.waitTicks(10);
		shot("31c_open");
		command("setblock 110 " + (y + 1) + " 40 minecraft:gold_block");
		command("execute as @e[type=minecraft:cow] at @s run tp @s ~ ~1 ~");
		ctx.waitTicks(12);
		shot("31d_blocks_and_mobs_move");
		view(CameraType.FIRST_PERSON, 57.5, -145, 3);
		ctx.waitTicks(10);
		shot("31e_from_the_left");
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		ctx.waitTicks(10);
		shot("31f_third_person");
		command("tp @a 75.5 " + y + " -8 0 0");
		settle();
		command("tp @a 60.5 " + y + " -8 0 0");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle();
		shot("31g_from_behind");

		// Walking through, one picture per tick around the crossing.
		command("tp @a 75.5 " + y + " -1.6 180 0");
		settle();
		command("tp @a 60.5 " + y + " -1.6 180 0");
		settle();
		ctx.waitTicks(10);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(4);
		for (int i = 0; i < 10; i++) {
			ctx.waitTicks(1);
			shot("32" + (char) ('a' + i) + "_walking_x" + Math.round(position().x * 10) / 10.0);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(10);
		check("walked out of the other end (" + position() + ")", position().x > 102.5 && Math.abs(position().z - 40.5) < 0.5);
		check("the server agrees with the player's game", test(p -> p.position().distanceTo(position()) < 0.05
				&& Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() + 90)) < 1));
		ctx.runOnClient(mc -> mc.player.setYRot(90));
		ctx.waitTicks(1);
		shot("33a_looking_back_at_once");
		view3(CameraType.THIRD_PERSON_BACK);
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 40 && position().x > 80; i++) ctx.waitTicks(1);
		look("33b_third_person_just_through");
		ctx.waitTicks(1);
		look("33c_a_tick_later");
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(4);
		check("walked back (" + position() + ")", position().z > -3.5 && Math.abs(position().x - 60.5) < 0.5);
		for (int round = 0; round < 3; round++) {
			int start = round;
			command("tp @a 75.5 " + y + " -1.6 180 0");
			settle();
			command("tp @a 60.5 " + y + " " + (-1.6 + start * 0.07) + " 180 0");
			settle();
			ctx.getInput().holdKey(options -> options.keyUp);
			for (int i = 0; i < 40 && position().x < 80; i++) ctx.waitTicks(1);
			look("34_round" + round + "a");
			ctx.waitTicks(1);
			look("34_round" + round + "b");
			ctx.waitTicks(1);
			look("34_round" + round + "c");
			ctx.waitTicks(4);
			look("34_round" + round + "d");
			ctx.getInput().releaseKey(options -> options.keyUp);
		}
		view3(CameraType.FIRST_PERSON);
	}

	/** Same thing 3000 blocks away: the client has to be sent a place its player is not in. */
	void distantView() {
		int far = 3000;
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command("forceload add " + (far - 16) + " 16 " + (far + 32) + " 64");
		ctx.waitTicks(40);
		command("fill " + (far - 1) + " " + y + " 30 " + (far - 1) + " " + (y + 7) + " 50 minecraft:obsidian");
		command("fill " + (far + 10) + " " + y + " 30 " + (far + 10) + " " + (y + 5) + " 50 minecraft:orange_wool");
		command("summon minecraft:cow " + (far + 5.5) + " " + y + " 39.2 {NoAI:1b,Rotation:[90f,0f],PersistenceRequired:1b}");
		command("setblock " + (far + 4) + " " + y + " 37 minecraft:campfire");
		ctx.waitTicks(5);
		command("forceload remove all");
		view(CameraType.FIRST_PERSON, 180, 3);
		command("summon minecraft:pig 58.5 " + y + " 1.5 {NoAI:1b,Rotation:[180f,0f]}");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f,
				p.level(), new BlockPos(far, y, 40), -90f));
		for (int i = 0; i < 5; i++) {
			ctx.waitTicks(i == 0 ? 6 : 12);
			shot("41" + (char) ('a' + i) + "_far_away");
		}
		check("the client knows the far cow", clientSees(EntityTypes.COW) == 1);
		check("far chunks came", farChunks(far) > 80);
		long[] costs = new long[40];
		for (int i = 0; i < costs.length; i++) {
			ctx.waitTicks(1);
			costs[i] = ctx.computeOnClient(mc -> com.mcumod.client.render.portal.LivePortals.lastCost());
		}
		java.util.Arrays.sort(costs);
		check("processor time of a view: median " + costs[20] / 1000 + " us, worst " + costs[39] / 1000 + " us", costs[20] < 8_000_000);
		command("tp @a 60.5 " + y + " -1.6 180 0");
		settle();
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 40 && position().x < 2000; i++) ctx.waitTicks(1);
		shot("42a_just_through");
		ctx.waitTicks(1);
		shot("42b_a_tick_later");
		ctx.waitTicks(8);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(10);
		shot("42c_later");
		check("walked 3000 blocks away (" + position() + ")", position().x > far && test(p -> p.position().distanceTo(position()) < 0.05));
		ctx.runOnClient(mc -> mc.player.setYRot(90));
		ctx.waitTicks(1);
		shot("42d_looking_back_at_once");
		check("the client still knows the pig left behind", clientSees(EntityTypes.PIG) == 1);
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 60 && position().x > 2000; i++) ctx.waitTicks(1);
		shot("42e_back_just_through");
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(10);
		check("walked back (" + position() + ")", position().x < 70 && test(p -> p.position().distanceTo(position()) < 0.05));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		ctx.waitTicks(30);
		check("far chunks are given back (" + farChunks(far) + ")", farChunks(far) == 0);
		check("near chunks are all there", ctx.computeOnClient(mc -> mc.level.hasChunk(3, 0) && mc.level.hasChunk(6, 3) && mc.level.hasChunk(0, -3)));
		shot("42f_closed");
	}

	private boolean agree() {
		return ctx.computeOnClient(mc -> mc.player.position()).distanceTo(position()) < 0.05;
	}

	private void cast(float pitch) {
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		refill();
		ctx.runOnClient(mc -> mc.player.setXRot(pitch));
		ctx.waitTicks(3);
		ctx.getInput().holdKey(Keys.UTILITY);
		for (int i = 0; i < 100 && count(Phase2Entities.SLING_PORTAL) == 0; i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(Keys.UTILITY);
	}

	/** Portals at one's feet and overhead, the place of the last portal, and mining through an upright one. */
	void flatPortals() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("fill 95 " + y + " 30 115 " + (y + 6) + " 50 minecraft:air");
		command("tp @a 105.5 " + y + " 40.5 -90 0");
		settle();
		command("fill 112 " + y + " 30 112 " + (y + 5) + " 50 minecraft:lime_wool");
		server(p -> {
			HeroPowers.grantPath(p, "mystic");
			p.getInventory().add(new ItemStack(Phase2Items.SLING_RING));
			p.setAttached(McuAttachments.HERO_PROGRESS, new com.mcumod.core.progression.HeroProgress(java.util.Map.of("mystic", 9000),
					java.util.Map.of("sling_mark", 1, "sling_portal", 1), java.util.List.of()));
		});
		refill();
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		ctx.runOnClient(mc -> mc.player.setXRot(80));
		ctx.waitTicks(3);
		keep(Keys.UTILITY, 30);
		release(Keys.UTILITY);
		check("without a destination nothing opens at one's feet", count(Phase2Entities.SLING_PORTAL) == 0);
		command("tp @a 105.5 " + y + " 40.5 -90 0");
		settle();
		refill();
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.save("Yard")));
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		float health = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
		cast(80);
		int through = -1;
		for (int i = 0; i < 120 && through < 0; i++) {
			ctx.waitTicks(1);
			if (i % 4 == 0 || i > 20 && i < 40) shot("71_" + (100 + i) + "_floor");
			if (position().x > 90) through = i;
		}
		shot("72a_just_through");
		ctx.waitTicks(1);
		shot("72b_a_tick_later");
		ctx.waitTicks(30);
		shot("72c_landed");
		check("fell through the ground after " + through + " ticks", through > 0);
		check("landed on the place (" + position() + ")", position().distanceTo(new Vec3(105.5, y, 40.5)) < 1.2 && agree());
		check("facing as it was remembered", test(p -> Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() + 90)) < 2));
		check("unhurt", test(p -> p.getHealth() >= health));
		check("the last portal is remembered", places(p -> p.last().map(m -> m.place().pos().getX()).orElse(0) == 60 && p.places().size() == 1));
		ctx.runOnClient(mc -> mc.player.setXRot(-80));
		ctx.waitTicks(10);
		shot("72d_looking_up_at_the_other_end");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));

		// Back by the place of the last portal, overhead.
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		shot("73a_list");
		ctx.setScreen(() -> null);
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.onPlace(
				com.mcumod.core.network.DestinationPayload.CHOOSE, com.mcumod.core.portal.Destinations.LAST)));
		cast(-80);
		ctx.waitTicks(50);
		shot("73b_overhead");
		check("nobody is taken without jumping", position().x > 90);
		ctx.getInput().holdKey(options -> options.keyJump);
		for (int i = 0; i < 30 && position().x > 90; i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyJump);
		shot("74a_out_of_the_ground");
		ctx.waitTicks(2);
		shot("74b_later");
		ctx.waitTicks(40);
		check("jumped back to the last portal and stayed there (" + position() + ")", position().distanceTo(new Vec3(60.5, y, 0.5)) < 1.5 && agree());

		// A cow and an item on a ring in the ground.
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		command("summon minecraft:cow 60.5 " + y + " -6.5 {NoAI:0b}");
		command("summon minecraft:item 60.2 " + y + " -6.2 {Item:{id:\"minecraft:stick\",count:1}}");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(),
				new com.mcumod.phases.phase2.entity.SlingPortal.End(p.level(), new Vec3(60.5, y, -6.5), 0f, com.mcumod.core.portal.Tilt.FLOOR),
				com.mcumod.phases.phase2.entity.SlingPortal.End.flat(p.level(), new Vec3(105.5, y + 3, 40.5), -90f, com.mcumod.core.portal.Tilt.CEILING)));
		ctx.waitTicks(40);
		check("creatures and things fall too", test(p -> p.level().getEntities(EntityTypes.COW, e -> e.getX() > 90).size() == 1
				&& p.level().getEntities(EntityTypes.ITEM, e -> e.getX() > 90).size() == 1));

		// An arm through an upright one.
		BlockPos ore = new BlockPos(104, y + 1, 40);
		command("kill @e[type=minecraft:cow]");
		command("setblock 104 " + (y + 1) + " 40 minecraft:dirt");
		command("setblock 104 " + (y + 1) + " 43 minecraft:dirt");
		command("tp @a 60.5 " + y + " -1.5 180 0");
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f, p.level(), new BlockPos(102, y, 40), -90f));
		ctx.waitTicks(80);
		check("one points at the block over there", ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b
				&& b.getType() != net.minecraft.world.phys.HitResult.Type.MISS && b.getBlockPos().equals(ore)));
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(8);
		shot("75a_mining_through");
		ctx.waitTicks(40);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(5);
		shot("75b_mined");
		check("the block is mined, on both sides", test(p -> p.level().getBlockState(ore).isAir()) && ctx.computeOnClient(mc -> mc.level.getBlockState(ore).isAir()));
		check("a block out of reach is refused", test(p -> !p.isWithinBlockInteractionRange(new BlockPos(112, y + 1, 40), 1)));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		ctx.waitTicks(4);
		check("nothing is within reach once it is closed", test(p -> !p.isWithinBlockInteractionRange(ore, 1)));
		fallIntoTheNether();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void fallIntoTheNether() {
		String there = "execute in minecraft:the_nether run ";
		var nether = net.minecraft.world.level.Level.NETHER;
		command(there + "forceload add 190 30 210 50");
		ctx.waitTicks(40);
		command(there + "fill 192 80 32 208 88 48 minecraft:air");
		command(there + "fill 192 79 32 208 79 48 minecraft:crimson_nylium");
		command(there + "forceload remove all");
		server(p -> p.setAttached(McuAttachments.DESTINATIONS, com.mcumod.core.portal.Destinations.NONE.add("Nether",
				new com.mcumod.core.portal.PortalMark(net.minecraft.core.GlobalPos.of(nether, new BlockPos(200, 80, 40)), 0f))));
		// From a slab under a low ceiling: neither a whole block high nor room to stand back.
		command("fill 58 " + y + " 8 62 " + y + " 12 minecraft:stone_slab");
		command("fill 58 " + (y + 3) + " 8 62 " + (y + 3) + " 12 minecraft:glass");
		command("tp @a 60.5 " + (y + 0.5) + " 10.5 180 0");
		settle();
		float health = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
		cast(80);
		boolean loading = false;
		int through = -1;
		for (int i = 0; i < 160 && through < 0; i++) {
			ctx.waitTicks(1);
			loading |= ctx.computeOnClient(mc -> mc.gui.screen() != null);
			if (i % 10 == 0) shot("76a_" + (100 + i));
			if (ctx.computeOnClient(mc -> mc.level.dimension() == nether)) through = i;
		}
		shot("76b_just_through");
		ctx.waitTicks(30);
		shot("76c_landed");
		check("fell into the Nether after " + through + " ticks, without a loading screen", through >= 0 && !loading);
		check("landed on the place there (" + position() + ")", test(p -> p.level().dimension() == nether)
				&& position().distanceTo(new Vec3(200.5, 80, 40.5)) < 1.2 && agree());
		check("unhurt there", test(p -> p.getHealth() >= health));
		check("the last portal is where one stood", places(p -> p.last().map(m -> m.place().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)).orElse(false)));
		// Up again through the same ring, hanging over the place.
		ctx.runOnClient(mc -> mc.player.setXRot(-60));
		command("execute as @a at @s run tp @s 200.5 81.3 40.5");
		ctx.waitTicks(2);
		ctx.getInput().holdKey(options -> options.keyJump);
		command("effect give @a minecraft:jump_boost 5 3 true");
		StringBuilder way = new StringBuilder();
		for (int i = 0; i < 60 && !ctx.computeOnClient(mc -> mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD); i++) {
			way.append(ctx.<String, RuntimeException>computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%.2f ", mc.player.getY())));
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(options -> options.keyJump);
		way.append("| ");
		for (int i = 0; i < 40; i++) {
			way.append(ctx.<String, RuntimeException>computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%s %.2f ", mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD ? "o" : "n", mc.player.getY())));
			ctx.waitTicks(1);
		}
		McuMod.LOGGER.info("[check] note: up through the ring {}", way);
		shot("77a_back_up_through_the_ground");
		shot("77b_later");
		check("back out of the ground, and not taken again (" + position() + ")", test(p -> p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD)
				&& position().distanceTo(new Vec3(60.5, y + 0.5, 10.5)) < 1.5 && agree());
	}

	/** What the server does from the moment the player is in another world: 0 is that very moment, 1 the start of the tick after it, and so on. */
	private static volatile java.util.function.IntConsumer meanwhile;
	private static int since;
	private static boolean listening;

	/** Those that the scene follows, by their names: the number of each is the same on both sides, whatever its world. */
	private final java.util.Map<String, Integer> who = new java.util.concurrent.ConcurrentHashMap<>();

	private static void listen() {
		if (listening) return;
		listening = true;
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			since = 0;
			var act = meanwhile;
			if (act != null) act.accept(0);
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(server -> {
			var act = meanwhile;
			if (act != null) act.accept(++since);
		});
	}

	private Entity comes(String name, net.minecraft.server.level.ServerLevel level, EntityType<? extends net.minecraft.world.entity.Mob> type, double x, double y, double z) {
		var one = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		one.setNoAi(true);
		one.setPersistenceRequired();
		one.snapTo(x, y, z, 90, 0);
		return comes(name, level, one);
	}

	private Entity comes(String name, net.minecraft.server.level.ServerLevel level, Entity one) {
		level.addFreshEntity(one);
		who.put(name, one.getId());
		return one;
	}

	private void goes(net.minecraft.server.MinecraftServer server, String... names) {
		for (String name : names) for (var level : server.getAllLevels()) {
			Entity one = level.getEntity(who.get(name));
			if (one != null) one.discard();
		}
	}

	/** Which of these the player's game has in that world, be it around them or beyond a portal. */
	private java.util.List<String> known(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world, String... names) {
		return ctx.computeOnClient(mc -> {
			var level = com.mcumod.client.render.portal.ForeignWorlds.find(world.identifier());
			return java.util.Arrays.stream(names).filter(name -> level != null && level.getEntity(who.get(name)) != null).toList();
		});
	}

	/** Until those that went away while the player changed worlds are gone for them too; and whether those that stay were there at every tick. */
	private void leaves(String what, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world, String[] gone, String... stay) {
		boolean always = true, over = false;
		// Longer than the server takes to send the land again, and to offer what is on it to somebody who stands still.
		for (int i = 0; i < 100; i++) {
			always &= known(world, stay).size() == stay.length;
			over = known(world, gone).isEmpty();
			if (over && i >= 40) break;
			ctx.waitTicks(1);
		}
		check(what + ": what went away is gone (left: " + known(world, gone) + ")", over);
		check(what + ": what stays never flickers", always);
	}

	private void through(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> to, String what) {
		boolean loading = false, there = false;
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 80 && !there; i++) {
			ctx.waitTicks(1);
			loading |= ctx.computeOnClient(mc -> mc.gui.screen() != null);
			there = ctx.computeOnClient(mc -> mc.level.dimension() == to);
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		check(what + ", without a loading screen", there && !loading);
	}

	/** The player's game shows that one where it is, and there is only one of its kind. */
	private boolean inPlace(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world, String name) {
		Vec3 at = sp.getServer().computeOnServer(s -> {
			Entity one = s.getLevel(world).getEntity(who.get(name));
			return one == null ? null : one.position();
		});
		return at != null && ctx.computeOnClient(mc -> {
			var level = com.mcumod.client.render.portal.ForeignWorlds.find(world.identifier());
			Entity one = level == null ? null : level.getEntity(who.get(name));
			return one != null && one.position().distanceTo(at) < 0.1;
		});
	}

	/**
	 * Whoever goes through a portal takes the world they saw in it as it is, and leaves theirs seen from the other side. What disappears from
	 * either one at that moment, before the server tells them about it as it tells everybody, is not to be left standing in their game.
	 */
	private void gone() {
		var nether = net.minecraft.world.level.Level.NETHER;
		var home = net.minecraft.world.level.Level.OVERWORLD;
		String there = "execute in minecraft:the_nether run ";
		var other = new java.util.UUID(0, 43);
		listen();
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command(there + "forceload add 184 16 232 64");
		check("the land beyond is there", until(400, () -> sp.getServer().computeOnServer(s -> s.getLevel(nether).isLoaded(new BlockPos(200, 80, 40)) && s.getLevel(nether).isLoaded(new BlockPos(214, 80, 48)))));
		command(there + "fill 198 80 32 214 88 48 minecraft:air");
		command(there + "fill 198 79 32 214 79 48 minecraft:crimson_nylium");
		view(CameraType.FIRST_PERSON, 180, 3);
		server(p -> {
			var here = p.level();
			var beyond = here.getServer().getLevel(nether);
			comes("piglin", beyond, EntityTypes.PIGLIN, 208.5, 80, 37.5);
			comes("hoglin", beyond, EntityTypes.HOGLIN, 208.5, 80, 43.5);
			comes("magma cube", beyond, EntityTypes.MAGMA_CUBE, 206.5, 80, 36.5);
			comes("strider", beyond, EntityTypes.STRIDER, 206.5, 80, 45.5);
			comes("zombified piglin", beyond, EntityTypes.ZOMBIFIED_PIGLIN, 210.5, 80, 39.5);
			comes("blaze", beyond, EntityTypes.BLAZE, 210.5, 80, 41.5);
			var stick = new net.minecraft.world.entity.item.ItemEntity(beyond, 207.5, 80, 41.5, new ItemStack(net.minecraft.world.item.Items.STICK));
			stick.setNeverPickUp();
			comes("item", beyond, stick);
			comes("pig", here, EntityTypes.PIG, 57.5, y, 1.5);
			comes("cow", here, EntityTypes.COW, 63.5, y, 0.5);
			comes("sheep", here, EntityTypes.SHEEP, 65.5, y, 0.5);
			comes("goat", here, EntityTypes.GOAT, 55.5, y, 0.5);
			comes("fox", here, EntityTypes.FOX, 57.5, y, 3.5);
			comes("horse", here, EntityTypes.HORSE, 63.5, y, 4.5);
			com.mcumod.phases.phase2.entity.SlingPortal.open(other, here, new BlockPos(66, y, -4), 0f, beyond, new BlockPos(205, 80, 34), 0f);
			com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), here, new BlockPos(60, y, -4), 0f, beyond, new BlockPos(200, 80, 40), -90f);
			for (var level : new net.minecraft.server.level.ServerLevel[]{here, beyond}) for (Entity e : level.getAllEntities()) {
				if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal ring && (ring.getX() > 64 && ring.getX() < 70 || ring.getX() > 204)) who.put(level == here ? "ring" : "ring beyond", e.getId());
			}
		});
		String[] beyond = {"piglin", "hoglin", "magma cube", "strider", "zombified piglin", "blaze", "item", "ring beyond"}, here = {"pig", "cow", "sheep", "goat", "fox", "horse", "ring"};
		check("all of it is seen, on both sides", until(200, () -> known(nether, beyond).size() == beyond.length && known(home, here).size() == here.length));
		check("one can go through", until(200, () -> ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal portal && e.distanceToSqr(60.5, y, -3.5) < 1 && com.mcumod.client.render.portal.PortalOpening.isPassable(portal)) return true;
			}
			return false;
		})));

		// There on foot.
		var server = sp.getServer().computeOnServer(s -> s);
		meanwhile = t -> {
			if (t == 0) goes(server, "magma cube", "cow");
			if (t == 1) {
				goes(server, "item", "sheep");
				com.mcumod.phases.phase2.entity.SlingPortal.close(other);
			}
			if (t == 1 || t == 3) server.getLevel(nether).getEntity(who.get("hoglin")).snapTo(208.5 - t, 80, 43.5);
		};
		command("tp @a 60.5 " + y + " -1.6 180 0");
		settle();
		through(nether, "walked into the Nether");
		leaves("there", nether, new String[]{"magma cube", "item", "ring beyond"}, "piglin", "hoglin", "strider", "zombified piglin", "blaze");
		leaves("behind", home, new String[]{"cow", "sheep", "ring"}, "pig", "goat", "fox", "horse");
		check("who moved is where it is", until(40, () -> inPlace(nether, "hoglin")));
		shot("86a_there");

		// And back.
		meanwhile = t -> {
			if (t == 0) goes(server, "goat", "strider");
			if (t == 1) goes(server, "zombified piglin");
		};
		ctx.runOnClient(mc -> mc.player.setYRot(90));
		through(home, "walked back");
		leaves("back home", home, new String[]{"goat"}, "pig", "fox", "horse");
		leaves("left there", nether, new String[]{"strider", "zombified piglin"}, "piglin", "hoglin", "blaze");

		// There and back at once, before anything could be told about either side.
		meanwhile = null;
		server(p -> {
			var was = p.level();
			Vec3 from = p.position();
			sends(p, server.getLevel(nether), new Vec3(203.5, 80, 40.5));
			goes(server, "fox", "blaze");
			sends(p, was, from);
		});
		leaves("there and back at once", home, new String[]{"fox"}, "pig", "horse");
		leaves("beyond, after that", nether, new String[]{"blaze"}, "piglin", "hoglin");

		// In the saddle: the mount goes as well, and does not stay behind for whoever looks back.
		int mount = who.get("horse");
		server(p -> {
			Entity horse = p.level().getEntity(mount);
			p.startRiding(horse, true, false);
		});
		check("in the saddle", until(40, () -> ctx.computeOnClient(mc -> mc.player.getVehicle() != null)));
		server(p -> who.put("mount", sends(p.getVehicle(), server.getLevel(nether), new Vec3(203.5, 80, 40.5)).getId()));
		check("rode there", until(40, () -> ctx.computeOnClient(mc -> mc.level.dimension() == nether && mc.player.getVehicle() != null)));
		leaves("in the saddle", nether, new String[0], "mount", "piglin", "hoglin");
		check("the mount is not left behind as well", until(60, () -> ctx.computeOnClient(mc -> {
			var level = com.mcumod.client.render.portal.ForeignWorlds.find(home.identifier());
			return level != null && level.getEntity(mount) == null && level.getEntity(who.get("pig")) != null;
		})));
		shot("86b_mounted");
		server(p -> {
			p.stopRiding();
			com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID());
		});
		command(there + "forceload remove all");
		check("everything is given back", until(60, () -> test(p -> com.mcumod.core.portal.PortalWorlds.shown(p)[0] == 0 && com.mcumod.core.portal.PortalWorlds.shown(p)[1] == 0)
				&& ctx.computeOnClient(mc -> com.mcumod.client.render.portal.ForeignWorlds.find(home.identifier()) == null)));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private static Entity sends(Entity one, net.minecraft.server.level.ServerLevel to, Vec3 at) {
		return one.teleport(new net.minecraft.world.level.portal.TeleportTransition(to, at, Vec3.ZERO, one.getYRot(), one.getXRot(), net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
	}

	/** Another dimension, seen while standing in this one. */
	void netherView() {
		if ("gone".equals(Played.part(""))) {
			gone();
			return;
		}
		String there = "execute in minecraft:the_nether run ";
		int x = 200;
		command("gamerule spawn_mobs false");
		command("gamemode creative @a");
		command(there + "forceload add " + (x - 16) + " 16 " + (x + 32) + " 64");
		ctx.waitTicks(60);
		command(there + "fill " + (x - 2) + " 80 32 " + (x + 14) + " 88 48 minecraft:air");
		command(there + "fill " + (x - 2) + " 79 32 " + (x + 14) + " 79 48 minecraft:crimson_nylium");
		command(there + "fill " + (x + 12) + " 80 34 " + (x + 12) + " 85 46 minecraft:blackstone");
		command(there + "setblock " + (x + 11) + " 82 40 minecraft:glowstone");
		command(there + "summon minecraft:piglin " + (x + 6.5) + " 80 39 {NoAI:1b,IsImmuneToZombification:1b,Rotation:[90f,0f],PersistenceRequired:1b}");
		command(there + "summon minecraft:magma_cube " + (x + 7.5) + " 80 42 {NoAI:1b,Size:0,Rotation:[90f,0f],PersistenceRequired:1b}");
		ctx.waitTicks(5);
		command(there + "forceload remove all");
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(40);
		int chunks = mainChunks();
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.open(p.getUUID(), p.level(), new BlockPos(60, y, -4), 0f,
				p.level().getServer().getLevel(net.minecraft.world.level.Level.NETHER), new BlockPos(x, 80, 40), -90f));
		opening("61a", net.minecraft.world.level.Level.NETHER);
		ctx.waitTicks(20);
		shot("61b_nether");
		check("the portal shows a live picture", ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal portal && com.mcumod.client.render.portal.LivePortals.isLive(portal)) return true;
			}
			return false;
		}));
		check("its creatures are known there, not here", seenBeyond(EntityTypes.PIGLIN) == 1 && clientSees(EntityTypes.PIGLIN) == 0);
		check("the player's own world keeps its chunks (" + chunks + " -> " + mainChunks() + ")", mainChunks() == chunks);
		command(there + "setblock " + (x + 9) + " 81 40 minecraft:gold_block");
		command(there + "execute as @e[type=minecraft:piglin] at @s run tp @s ~ ~1 ~");
		command(there + "kill @e[type=minecraft:magma_cube]");
		ctx.waitTicks(30);
		shot("61f_changes");
		check("a dead creature disappears there too", seenBeyond(EntityTypes.MAGMA_CUBE) == 0);
		long cost = ctx.computeOnClient(mc -> com.mcumod.client.render.portal.LivePortals.lastCost());
		check("processor time of the view: " + cost / 1000 + " us", cost < 12_000_000);
		view(CameraType.FIRST_PERSON, 57.5, -145, 3);
		ctx.waitTicks(10);
		shot("61g_from_the_left");

		command("summon minecraft:pig 58.5 " + y + " 1.5 {NoAI:1b,Rotation:[180f,0f]}");
		command("tp @a 60.5 " + y + " -1.6 180 0");
		settle();
		ctx.waitTicks(5);
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean loading = false;
		int beyond = -1;
		for (int i = 0; i < 14; i++) {
			ctx.waitTicks(1);
			loading |= ctx.computeOnClient(mc -> mc.gui.screen() != null);
			boolean through = ctx.computeOnClient(mc -> mc.level.dimension() == net.minecraft.world.level.Level.NETHER);
			if (through && beyond < 0) beyond = i;
			if (i >= 4 || through) shot("62" + (char) ('a' + i) + (through ? "_there" : "_here"));
		}
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(10);
		check("walked into the other dimension", beyond >= 0 && test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER));
		check("without a loading screen", !loading);
		check("both sides agree on where (" + position() + ")", position().x > x && ctx.computeOnClient(mc -> mc.player.position()).distanceTo(position()) < 0.05);
		check("creatures came along once", clientSees(EntityTypes.PIGLIN) == 1);
		ctx.runOnClient(mc -> mc.player.setYRot(90));
		ctx.waitTicks(1);
		shot("63a_looking_back_at_once");
		ctx.waitTicks(20);
		shot("63b_looking_back");
		check("the pig left behind is still seen", ctx.computeOnClient(mc -> {
			var level = com.mcumod.client.render.portal.ForeignWorlds.find(net.minecraft.world.level.Level.OVERWORLD.identifier());
			int n = 0;
			if (level != null) for (Entity e : level.entitiesForRendering()) if (e.getType() == EntityTypes.PIG) n++;
			return n;
		}) == 1);
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 60 && !ctx.computeOnClient(mc -> mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD); i++) ctx.waitTicks(1);
		shot("64a_back");
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(20);
		shot("64b_back_later");
		check("walked back home (" + position() + ")", test(p -> p.level().dimension() == net.minecraft.world.level.Level.OVERWORLD)
				&& position().x < 70 && ctx.computeOnClient(mc -> mc.player.position()).distanceTo(position()) < 0.05);
		check("home has all its chunks (" + mainChunks() + ")", mainChunks() >= chunks);
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		ctx.waitTicks(20);
		check("everything is given back", test(p -> com.mcumod.core.portal.PortalWorlds.shown(p)[0] == 0)
				&& ctx.computeOnClient(mc -> com.mcumod.client.render.portal.ForeignWorlds.find(net.minecraft.world.level.Level.NETHER.identifier()) == null));
		shot("61h_closed");
	}

	/** Follows a portal in front of the player from its first spark: the inside must stay shut until it is ready. */
	private void opening(String prefix, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> to) {
		float ring = -1;
		boolean early = false, backwards = false, partial = false;
		int open = -1, shots = 0;
		for (int i = 0; i < 160 && open < 0; i++) {
			ctx.waitTicks(1);
			float[] now = ctx.computeOnClient(mc -> {
				for (Entity e : mc.level.entitiesForRendering()) {
					if (e instanceof com.mcumod.phases.phase2.entity.SlingPortal portal && e.distanceTo(mc.player) < 16) {
						float[] p = com.mcumod.client.render.portal.PortalOpening.progress(portal);
						return new float[]{p[0], p[1], com.mcumod.client.render.portal.LivePortals.isLive(portal) ? 1 : 0,
								com.mcumod.client.render.portal.PortalOpening.isPassable(portal) ? 1 : 0};
					}
				}
				return null;
			});
			if (now == null) continue;
			backwards |= now[0] < ring;
			ring = now[0];
			partial |= ring > 0.05f && ring < 0.95f;
			early |= now[1] > 0 && (now[2] == 0 || ring < 1) || now[3] == 1 && now[1] == 0;
			if (shots < 14 && (i % 3 == 0 || now[1] > 0)) shot(prefix + (char) ('a' + shots++) + "_ring" + Math.round(ring * 100) + "_open" + Math.round(now[1] * 100));
			if (now[1] >= 1) open = i;
		}
		check("the ring is drawn little by little", partial && !backwards);
		check("nothing opens before the other side is ready", !early);
		check("the portal to " + to.identifier() + " opened after " + open + " ticks", open > 0);
	}

	private int mainChunks() {
		return ctx.computeOnClient(mc -> mc.level.getChunkSource().getLoadedChunksCount());
	}

	private int seenBeyond(net.minecraft.world.entity.EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			var level = com.mcumod.client.render.portal.ForeignWorlds.find(net.minecraft.world.level.Level.NETHER.identifier());
			int n = 0;
			if (level != null) for (Entity e : level.entitiesForRendering()) if (e.getType() == type) n++;
			return n;
		});
	}

	/** The destinations screen, from an apprentice's list to a master's coordinates, Nether included. */
	void places() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		server(p -> {
			HeroPowers.grantPath(p, "mystic");
			p.getInventory().add(new ItemStack(Phase2Items.SLING_RING));
			p.setAttached(McuAttachments.HERO_PROGRESS, new com.mcumod.core.progression.HeroProgress(java.util.Map.of("mystic", 9000),
					java.util.Map.of("sling_mark", 1), java.util.List.of()));
			// A place remembered by an older version of the mod.
			p.setAttached(McuAttachments.PORTAL_MARK, new com.mcumod.core.portal.PortalMark(
					net.minecraft.core.GlobalPos.of(p.level().dimension(), new BlockPos(12, y, 80)), 0f));
		});
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(20);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		check("slot 6 opens the destinations", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.DestinationScreen)));
		check("the place of the old version is there", places(p -> p.places().size() == 1 && p.places().getFirst().at().place().pos().getX() == 12));
		type(0, "Sanctum");
		ctx.clickScreenButton("screen.mcu.save_place");
		ctx.waitTicks(6);
		shot("51a_places");
		check("place saved under its name and chosen", places(p -> p.places().size() == 2 && p.places().get(1).name().equals("Sanctum") && p.chosen() == 1));
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.aim(
				new BlockPos(5, 64, 5), net.minecraft.world.level.Level.NETHER.identifier())));
		check("coordinates are refused to apprentices", places(p -> p.coordinates().isEmpty()));
		ctx.setScreen(() -> null);

		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, new com.mcumod.core.progression.HeroProgress(java.util.Map.of("mystic", 9000),
				java.util.Map.of("sling_mark", 1, "mirror_dimension", 1, "portal_coordinates", 1), java.util.List.of())));
		ctx.waitTicks(4);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		type(1, "-2500");
		type(2, "oops");
		type(3, "1800");
		ctx.clickScreenButton("screen.mcu.aim");
		ctx.waitTicks(4);
		check("nonsense is not sent", places(p -> p.coordinates().isEmpty()));
		type(2, String.valueOf(y + 20));
		ctx.clickScreenButton("screen.mcu.aim");
		ctx.waitTicks(4);
		shot("51b_coordinates");
		check("coordinates chosen", places(p -> p.target().map(m -> m.place().pos().getX()).orElse(0) == -2500));
		ctx.setScreen(() -> null);
		float before = mana();
		openRemote("51c_to_coordinates");
		check("portal to unexplored coordinates, set on the ground", exitIs(-2500, y, 1800));
		check("the distance is paid (" + before + " -> " + manaOnceOpen + ")", before - manaOnceOpen > 110);

		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.aim(
				new BlockPos(30, 60, 30), net.minecraft.world.level.Level.NETHER.identifier())));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
		refill();
		ctx.waitTicks(70);
		before = mana();
		keep(Keys.SNEAK, 3);
		keep(Keys.UTILITY, 5);
		release(Keys.UTILITY);
		release(Keys.SNEAK);
		check("letting go early does not cost the distance (" + before + " -> " + mana() + ")", before - mana() < 70);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		refill();
		ctx.waitTicks(5);
		openRemote("51d_to_the_nether");
		check("a portal to the Nether opens", count(Phase2Entities.SLING_PORTAL) == 2);
		// The ring is drawn in its own time, and once the other side is there: walked through before, it is no way in.
		for (int i = 0; i < 1200 && !ctx.computeOnClient(mc -> mc.level.getEntitiesOfClass(com.mcumod.phases.phase2.entity.SlingPortal.class, mc.player.getBoundingBox().inflate(12)).stream()
				.anyMatch(com.mcumod.client.render.portal.PortalOpening::isPassable)); i++) ctx.waitTicks(1);
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 400 && !test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER); i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("walked into the Nether", test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER));
		settle();
		ctx.waitTicks(20);
		shot("51e_in_the_nether");
		check("standing free, not in lava", test(p -> !p.isInWall() && !p.isInLava() && p.isAlive()));
		server(p -> com.mcumod.phases.phase2.entity.SlingPortal.close(p.getUUID()));
	}

	private void openRemote(String name) {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(Keys.UTILITY);
		for (int i = 0; i < 230 && count(Phase2Entities.SLING_PORTAL) == 0; i++) ctx.waitTicks(1);
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.getInput().releaseKey(options -> options.keyShift);
		manaOnceOpen = mana();
		ctx.waitTicks(45);
		shot(name);
	}

	/** Before it regenerates. */
	private float manaOnceOpen;

	private boolean exitIs(int x, int height, int z) {
		return test(p -> com.mcumod.phases.phase2.entity.SlingPortal.exitsNear(p, 20).stream()
				.anyMatch(at -> Math.abs(at.x - x) < 2.5 && at.y == height && Math.abs(at.z - z) < 2.5));
	}

	private boolean places(java.util.function.Predicate<com.mcumod.core.portal.Destinations> what) {
		return test(p -> what.test(p.getAttachedOrElse(McuAttachments.DESTINATIONS, com.mcumod.core.portal.Destinations.NONE)));
	}

	private void type(int box, String text) {
		ctx.runOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox)
				.map(c -> (net.minecraft.client.gui.components.EditBox) c).skip(box).findFirst().orElseThrow().setValue(text));
	}

	private int farChunks(int x) {
		return ctx.computeOnClient(mc -> {
			int[] n = {0};
			((com.mcumod.client.render.portal.LoadedChunks) mc.level.getChunkSource()).mcu$forEachChunk(c -> {
				if (Math.abs(c.getPos().x() - (x >> 4)) < 20) n[0]++;
			});
			return n[0];
		});
	}

	private int clientSees(net.minecraft.world.entity.EntityType<?> type) {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == type) n++;
			return n;
		});
	}

	private void look(String name) {
		com.mcumod.McuMod.LOGGER.info("[check] ok {}: {}", name, ctx.<String, RuntimeException>computeOnClient(mc -> mc.player.getYRot()
				+ " head " + mc.player.yHeadRotO + ">" + mc.player.yHeadRot + " body " + mc.player.yBodyRotO + ">" + mc.player.yBodyRot
				+ " pos " + mc.player.position() + " camera " + mc.gameRenderer.mainCamera().position() + " " + mc.gameRenderer.mainCamera().yRot()));
		shot(name);
	}

	private void view3(CameraType camera) {
		ctx.runOnClient(mc -> mc.options.setCameraType(camera));
		ctx.waitTicks(3);
	}

	private void portals() {
		clearTargets();
		command("fill 50 " + y + " -31 71 " + (y + 8) + " -31 minecraft:red_wool");
		command("fill 56 " + y + " -30 58 " + (y + 3) + " -30 minecraft:gold_block");
		view(CameraType.FIRST_PERSON, 180, 3);
		refill();
		ctx.waitTicks(20);
		keep(Keys.UTILITY, 12);
		shot("21a_portal_drawing");
		ctx.waitTicks(10);
		release(Keys.UTILITY);
		check("portal has two ends", count(Phase2Entities.SLING_PORTAL) == 2);
		ctx.waitTicks(14);
		shot("21b_portal_open");
		view(CameraType.FIRST_PERSON, 59.5, 160, 3);
		ctx.waitTicks(8);
		shot("21c_portal_from_the_side");

		command("summon minecraft:arrow 60.5 " + (y + 1.4) + " 0.0 {Motion:[0.0,0.05,-1.2],pickup:0b}");
		ctx.waitTicks(12);
		double arrow = arrowZ();
		check("arrows go through (z " + arrow + ")", arrow < -20);
		command("kill @e[type=minecraft:arrow]");

		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(22);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(4);
		check("walking through leads to the target (z " + position().z + ")", position().z < -20);
		shot("21d_other_side");
		command("execute as @a at @s run tp @s ~ ~ ~ 0 5");
		ctx.waitTicks(10);
		shot("21e_looking_back");

		// Marked place, reached from far away.
		command("tp @a 60.5 " + y + " 0.5 90 0");
		settle();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		server(p -> com.mcumod.phases.phase2.ability.PortalPlaces.handle(p, com.mcumod.core.network.DestinationPayload.save("Here")));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		command("tp @a 60.5 " + y + " 90.5 180 0");
		settle();
		refill();
		ctx.waitTicks(60);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		keep(Keys.UTILITY, 24);
		release(Keys.UTILITY);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(12);
		shot("21f_portal_to_mark");
		command("summon minecraft:arrow 60.5 " + (y + 1.4) + " 90.0 {Motion:[0.0,0.05,-1.2],pickup:0b}");
		ctx.waitTicks(10);
		double arrowX = sp.getServer().computeOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) if (e.getType() == EntityTypes.ARROW) return e.getX();
			return Double.NaN;
		});
		check("the arrow's flight turns with the exit (x " + arrowX + ")", arrowX < 57 && Math.abs(arrowZ()) < 2);
		command("kill @e[type=minecraft:arrow]");
		ctx.getInput().holdKey(options -> options.keyUp);
		ctx.waitTicks(22);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(4);
		check("crouching portal leads to the mark (z " + position().z + ")", Math.abs(position().z) < 2);
		check("walk and look turn with the exit (x " + position().x + ")", position().x < 60.8
				&& test(p -> Math.abs(net.minecraft.util.Mth.wrapDegrees(p.getYRot() - 90)) < 1));
		tap(Keys.UTILITY, 4);
		check("pressing the key next to it closes the portal", count(Phase2Entities.SLING_PORTAL) == 0);
	}

	private void mirror() {
		view(CameraType.FIRST_PERSON, 180, 5);
		refill();
		command("setblock 60 " + y + " -4 minecraft:diamond_block");
		command("setblock 62 " + y + " -4 minecraft:chest{Items:[{Slot:0b,id:\"minecraft:diamond\",count:64}]}");
		command("summon minecraft:zombie 63.5 " + y + " -2.5 {NoAI:1b,PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}");
		ctx.waitTicks(4);
		keep(Keys.ULTIMATE, 14);
		shot("22a_mirror_cast");
		ctx.waitTicks(16);
		release(Keys.ULTIMATE);
		ctx.waitTicks(20);
		settle();
		check("in the Mirror Dimension", test(p -> MirrorDimension.isMirror(p.level())));
		check("the monster beside one stays behind", test(p -> p.level().getEntities(EntityTypes.ZOMBIE, e -> true).isEmpty()));
		check("blocks are copied", test(p -> p.level().getBlockState(new BlockPos(60, y, -4)).is(Blocks.DIAMOND_BLOCK)));
		check("chests are copied empty", test(p -> p.level().getBlockEntity(new BlockPos(62, y, -4)) instanceof net.minecraft.world.Container c && c.isEmpty()));
		shot("22b_mirror_dimension");
		server(p -> {
			p.level().destroyBlock(new BlockPos(60, y, -4), true, p);
			p.drop(new ItemStack(net.minecraft.world.item.Items.STICK), true, net.minecraft.util.Prediction.SERVER_ONLY);
		});
		ctx.waitTicks(4);
		check("mirror blocks give nothing, own items stay", test(p -> {
			var items = p.level().getEntities(EntityTypes.ITEM, e -> true);
			return items.size() == 1 && items.getFirst().getItem().is(net.minecraft.world.item.Items.STICK);
		}));
		server(p -> p.hurtServer(p.level(), p.level().damageSources().generic(), 1000f));
		ctx.waitTicks(20);
		settle();
		check("dying in the mirror brings back alive", test(p -> p.isAlive() && !MirrorDimension.isMirror(p.level())));
		check("back where one left", position().distanceTo(new Vec3(60.5, y, 0.5)) < 2);
		check("the real block is intact", test(p -> p.level().getBlockState(new BlockPos(60, y, -4)).is(Blocks.DIAMOND_BLOCK)));
		check("the monster is where it was", test(p -> p.level().getEntities(EntityTypes.ZOMBIE, e -> true).size() == 1));
		command("kill @e[type=minecraft:zombie]");
	}

	private void timeStop() {
		server(p -> p.setHealth(p.getMaxHealth()));
		hold(Phase2Items.EYE_OF_AGAMOTTO, null);
		command("kill @e[type=mcu:sling_portal]");
		view(CameraType.THIRD_PERSON_BACK, 180, 15);
		refill();
		ctx.waitTicks(5);
		tap(Keys.ULTIMATE, 10);
		command("summon minecraft:arrow 58.5 " + (y + 2) + " -4.5 {Motion:[0.0,0.2,-1.0],pickup:0b}");
		ctx.waitTicks(5);
		double before = arrowZ();
		shot("23a_time_stop");
		ctx.waitTicks(20);
		check("arrows hang in the air", arrowZ() == before);
		ctx.waitTicks(110);
		check("time flows again", arrowZ() != before);
		command("kill @e[type=minecraft:arrow]");
	}

	private void cloak() {
		hold(null, null);
		command("kill @e[type=mcu:sling_portal]");
		server(p -> p.setItemSlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST), new ItemStack(Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST))));
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.waitTicks(15);
		check("the cloak lets a sorcerer fly", test(p -> p.getAbilities().mayfly));
		shot("23b_cloak_back");
		view(CameraType.THIRD_PERSON_FRONT, 215, 0);
		shot("23c_cloak_front");
		server(p -> {
			p.setItemSlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST), new ItemStack(Phase1Items.piece(com.mcumod.phases.phase1.item.Costumes.MYSTIC_ROBES, SuitPiece.CHEST)));
			com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, new ItemStack(Phase1Items.piece(Phase2Suits.CLOAK, SuitPiece.CHEST)));
		});
		ctx.waitTicks(10);
		check("on the back too, over the tunic", test(p -> p.getAbilities().mayfly) && ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.CLOAKED, false)));
		shot("23d_cloak_over_tunic");
		server(p -> com.mcumod.phases.phase2.gear.Gear.set(p, com.mcumod.phases.phase2.gear.GearSlot.BACK, ItemStack.EMPTY));
		ctx.waitTicks(10);
		check("no flight without it", test(p -> !p.getAbilities().mayfly));
	}

	private void skills(String path, String name) {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(path);
			return screen;
		});
		ctx.waitTicks(5);
		shot(name);
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	// ---------------------------------------------------------------------------------------------- suits and gear

	private boolean wears(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				if (!p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(suit, piece))) return false;
			}
			return true;
		});
	}

	private int stored(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) n += (int) p.getInventory().getNonEquipmentItems().stream().filter(s2 -> s2.is(Phase1Items.piece(suit, piece))).count();
			return n;
		});
	}

	void gear() {
		start();
		suits();
		agent();
		stones();
		// One of each in a world, and these two were just held.
		command("mcu stones release power");
		command("mcu stones release reality");
		ruin("sanctum", 220, Phase2Items.SLING_RING);
		ruin("morag_vault", 300, Phase2Items.POWER_ORB);
		ruin("dark_monolith", 380, Phase2Items.REALITY_STONE);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void ruin(String feature, int x, Item treasure) {
		structure(feature, x, Blocks.CHEST);
		check(feature + " holds its treasure", test(p -> BlockPos.betweenClosedStream(x - 24, y - 3, -24, x + 24, y + 30, 24).anyMatch(pos -> {
			if (!(p.level().getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest)) return false;
			chest.unpackLootTable(p);
			return chest.hasAnyMatching(stack -> stack.is(treasure));
		})));
	}

	private void suits() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			for (SuitPiece piece : SuitPiece.values()) p.getInventory().add(new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, piece)));
		});
		view(CameraType.THIRD_PERSON_FRONT, 200, 5);
		tap(Keys.SLOT_5, 9);
		shot("30a_mark42_incoming");
		ctx.waitTicks(10);
		shot("30b_mark42_assembling");
		ctx.waitTicks(40);
		check("Mark 42 assembled", wears(Phase2Suits.MARK_42));
		shot("30c_mark42_worn");
		view(CameraType.THIRD_PERSON_BACK, 200, 5);
		shot("30d_mark42_back");
		refill();
		ctx.waitTicks(20);
		tap(Keys.SLOT_5, 8);
		shot("30e_mark42_apart");
		ctx.waitTicks(50);
		check("Mark 42 taken off, nothing lost", stored(Phase2Suits.MARK_42) == 4);

		server(p -> {
			p.getInventory().clearContent();
			for (SuitPiece piece : SuitPiece.values()) {
				p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, piece)));
			}
		});
		view(CameraType.THIRD_PERSON_FRONT, 200, 5);
		shot("31a_mark43_worn");
		refill();
		ctx.waitTicks(15);
		tap(Keys.SLOT_5, 5);
		check("sentry left behind", count(Phase2Entities.SUIT_SENTRY) == 1 && !wears(Phase2Suits.MARK_43));
		command("summon minecraft:husk 60.5 " + y + " -9.5 {NoAI:1b,PersistenceRequired:1b}");
		view(CameraType.FIRST_PERSON, 63.5, 125, 5);
		ctx.waitTicks(50);
		shot("31b_mark43_sentry");
		// It does nothing until its plates are shut again.
		int waited = 50;
		for (; waited < 200 && sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.getHealth() < e.getMaxHealth()).isEmpty() && !s.overworld().getEntities(EntityTypes.HUSK, e -> true).isEmpty()); waited += 5) ctx.waitTicks(5);
		McuMod.LOGGER.info("[check] the sentry took {} ticks", waited);
		check("sentry shoots monsters", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.getHealth() >= e.getMaxHealth()).isEmpty()));
		command("kill @e[type=minecraft:husk]");
		command("execute as @a at @s run tp @s ~12 ~ ~");
		refill();
		ctx.waitTicks(15);
		tap(Keys.SLOT_5, 70);
		check("sentry comes when called", sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return s.overworld().getEntities(Phase2Entities.SUIT_SENTRY, e -> e.distanceTo(p) < 4).size() == 1;
		}));
		server(p -> {
			SuitSentry sentry = p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst();
			p.interactOn(sentry, InteractionHand.MAIN_HAND, Vec3.ZERO);
		});
		// It may have to come down to earth first.
		check("stepping into the sentry", until(160, () -> wears(Phase2Suits.MARK_43)) && count(Phase2Entities.SUIT_SENTRY) == 0);
	}

	private static java.util.Set<SuitPart> on(SuitPart... parts) {
		return java.util.Set.of(parts);
	}

	private boolean wearsExactly(java.util.Set<SuitPart> parts) {
		return test(p -> ModularSuit.worn(p).equals(parts));
	}

	private ItemStack markPiece(ServerPlayer p, SuitPiece piece) {
		ItemStack stack = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, piece));
		stack.setDamageValue(20 + piece.ordinal());
		stack.enchant(p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 2);
		return stack;
	}

	private void panel() {
		refill();
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 3);
		ctx.getInput().releaseKey(Keys.SNEAK);
		check("crouching, the suit call opens the panel", ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.SuitPartsScreen));
	}

	/** Picks a part by its number, then closes the panel. */
	private void pick(int number, int wait) {
		panel();
		ctx.getInput().pressKey(InputConstants.KEY_1 + number - 1);
		ctx.waitTicks(2);
		tap(Keys.SLOT_5, 2);
		ctx.waitTicks(wait);
	}

	private boolean crafts(java.util.function.Function<ServerPlayer, java.util.List<ItemStack>> grid) {
		return test(p -> {
			java.util.List<ItemStack> items = grid.apply(p);
			return p.level().getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
					net.minecraft.world.item.crafting.CraftingInput.of(items.size(), 1, items), p.level()).isPresent();
		});
	}

	/** Whether an anvil and a grindstone make one chestplate of two; both must agree. */
	private boolean merges(ServerPlayer p, boolean whole) {
		var anvil = new net.minecraft.world.inventory.AnvilMenu(0, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(p.level(), p.blockPosition()));
		var stone = new net.minecraft.world.inventory.GrindstoneMenu(0, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(p.level(), p.blockPosition()));
		int results = 0;
		for (var menu : java.util.List.of(anvil, stone)) {
			ItemStack one = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_42, SuitPiece.CHEST)), two = one.copy();
			one.setDamageValue(50);
			two.setDamageValue(50);
			menu.getSlot(0).set(whole ? one : SuitParts.take(one, SuitPart.LEFT_GLOVE));
			menu.getSlot(1).set(whole ? two : SuitParts.take(two, SuitPart.RIGHT_GLOVE));
			if (!menu.getSlot(2).getItem().isEmpty()) results++;
		}
		if (results == 1) throw new IllegalStateException("anvil and grindstone disagree");
		return results == 2;
	}

	/** The Mark 42, one part at a time. */
	void parts() {
		start();
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			for (SuitPiece piece : SuitPiece.values()) p.getInventory().add(markPiece(p, piece));
		});
		clearTargets();
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		panel();
		shot("50a_panel");
		ctx.getInput().pressKey(InputConstants.KEY_6);
		ctx.waitTicks(6);
		shot("50b_panel_coming");
		ctx.waitTicks(25);
		shot("50c_panel_worn");
		tap(Keys.SLOT_5, 5);
		check("only the left gauntlet came", wearsExactly(on(SuitPart.LEFT_GLOVE)));
		check("it protects like a gauntlet (" + sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getArmorValue()) + ")", test(p -> p.getArmorValue() == 1));
		check("the rest stays whole in one stack", stored(Phase2Suits.MARK_42) == 4 && test(p -> p.getInventory().getNonEquipmentItems().stream()
				.anyMatch(i -> SuitParts.isShare(i) && SuitParts.of(i).size() == 4 && i.isEnchanted())));
		shot("51a_left_glove");
		command("summon minecraft:iron_golem 60.5 " + y + " 6.5 {NoAI:1b,Tags:[\"foe\"]}");
		view(CameraType.THIRD_PERSON_BACK, 0, 5);
		ctx.waitTicks(10);
		float hp = golemHealth();
		tap(Keys.PRIMARY, 2);
		shot("51b_left_shot");
		ctx.waitTicks(10);
		check("a gauntlet alone fires", golemHealth() < hp);
		hp = golemHealth();
		tap(Keys.SECONDARY, 40);
		check("no missiles without the torso", golemHealth() == hp);
		clearTargets();

		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		pick(3, 3);
		shot("52a_right_arm_flying");
		ctx.waitTicks(30);
		check("then the right arm", wearsExactly(on(SuitPart.LEFT_GLOVE, SuitPart.RIGHT_ARM)));
		pick(1, 30);
		pick(8, 30);
		check("helmet and boots", wearsExactly(on(SuitPart.LEFT_GLOVE, SuitPart.RIGHT_ARM, SuitPart.HELMET, SuitPart.BOOTS)));
		shot("52b_some_parts");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("52c_some_parts_back");
		check("the boots fly", test(p -> p.getAbilities().mayfly));
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.waitTicks(3);
		shot("52d_first_person_arm");
		check("no share goes on a crafting table", !crafts(p -> java.util.List.of(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy(), markPiece(p, SuitPiece.CHEST))));
		check("nor in a recipe that wants the chestplate", test(p -> {
			var wanted = net.minecraft.world.item.crafting.Ingredient.of(Phase1Items.piece(Phase2Suits.MARK_42, SuitPiece.CHEST));
			return wanted.test(markPiece(p, SuitPiece.CHEST)) && !wanted.test(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
		}));
		check("nor two of them in an anvil or a grindstone", test(p -> merges(p, true) && !merges(p, false)));
		check("whole ones still do", crafts(p -> java.util.List.of(markPiece(p, SuitPiece.CHEST), markPiece(p, SuitPiece.CHEST))));

		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		refill();
		ctx.waitTicks(60);
		tap(Keys.SLOT_5, 12);
		shot("53a_the_rest_coming");
		ctx.waitTicks(60);
		check("the suit call brings the rest", wears(Phase2Suits.MARK_42) && test(p -> ModularSuit.worn(p).size() == 8));
		check("the chestplate is what it was", test(p -> ItemStack.matches(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), markPiece(p, SuitPiece.CHEST))));
		check("nothing left behind", stored(Phase2Suits.MARK_42) == 0);
		shot("53b_complete");
		pick(2, 6);
		shot("54a_torso_off");
		ctx.waitTicks(40);
		check("only the torso left", test(p -> ModularSuit.worn(p).size() == 7 && !ModularSuit.worn(p).contains(SuitPart.TORSO)) && stored(Phase2Suits.MARK_42) == 1);
		shot("54b_without_torso");
		pick(2, 40);
		check("and is back", test(p -> ItemStack.matches(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), markPiece(p, SuitPiece.CHEST))));
		refill();
		ctx.waitTicks(40);
		tap(Keys.SLOT_5, 8);
		shot("55a_all_off");
		ctx.waitTicks(60);
		check("all off, four whole pieces again", wearsExactly(on()) && stored(Phase2Suits.MARK_42) == 4 && test(p -> p.getInventory().getNonEquipmentItems().stream()
				.anyMatch(i -> ItemStack.matches(i, markPiece(p, SuitPiece.CHEST)))));

		server(p -> {
			p.getInventory().clearContent();
			var at = new net.minecraft.core.BlockPos(63, y, 3);
			var state = com.mcumod.phases.stark.StarkBlocks.STATION.defaultBlockState();
			p.level().setBlockAndUpdate(at, state);
			state.getBlock().setPlacedBy(p.level(), at, state, p, ItemStack.EMPTY);
			var station = (com.mcumod.phases.stark.station.SuitStationBlockEntity) p.level().getBlockEntity(at);
			station.accept(p.getUUID(), java.util.List.of(markPiece(p, SuitPiece.CHEST)));
		});
		view(CameraType.THIRD_PERSON_BACK, 325, 10);
		pick(5, 40);
		shot("56_from_a_station");
		check("a gauntlet leaves the station, which keeps the rest", wearsExactly(on(SuitPart.RIGHT_GLOVE)) && test(p -> SuitParts.of(((com.mcumod.phases.stark.station.SuitStationBlockEntity) p.level()
				.getBlockEntity(new net.minecraft.core.BlockPos(63, y, 3))).chest()).size() == 4));
		server(p -> p.level().removeBlock(new net.minecraft.core.BlockPos(63, y, 3), false));
		command("kill @e[type=minecraft:item]");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			dress(p, Phase1Suits.MARK_III);
		});
		refill();
		ctx.waitTicks(60);
		tap(Keys.SLOT_5, 40);
		check("a bolted suit is not replaced", wears(Phase1Suits.MARK_III));
		for (SuitDefinition other : new SuitDefinition[]{Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.MARK_43}) {
			server(p -> {
				reset(p);
				HeroPowers.grantPath(p, "iron_man");
				maxOut(p, "iron_man");
				dress(p, other);
				p.getInventory().add(markPiece(p, SuitPiece.CHEST));
				ModularSuit.toggle(p, SuitPart.LEFT_GLOVE.ordinal());
			});
			ctx.waitTicks(30);
			check("nor a part put over the " + other.id(), wears(other) && stored(Phase2Suits.MARK_42) == 1);
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private float golemHealth() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, e -> true).stream().map(g -> g.getHealth()).findFirst().orElse(0f));
	}

	/** The hand that closes on somebody, and the cell Veronica drops. */
	private void gripAndCage() {
		String zombie = "summon minecraft:zombie 60.5 " + y + " %s {Silent:1b,Tags:[\"foe\"],attributes:[{id:\"minecraft:max_health\",base:200}],Health:200f,equipment:{head:{id:\"minecraft:iron_helmet\"}}}";
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		refill();
		command(String.format(zombie, "-4.5"));
		ctx.waitTicks(5);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(25);
		shot("38h1_grip");
		double lifted = foe().getY() - y, hp = foe().getHealth();
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(3);
		check("lifted (" + lifted + ") and crushed (" + hp + ")", lifted > 0.5 && hp < 200);
		ctx.waitTicks(25);
		shot("38h2_thrown");
		check("then thrown away (" + foe().getZ() + ")", foe().getZ() < -9);
		command("kill @e[tag=foe]");
		view(CameraType.FIRST_PERSON, 180, 6);
		command(String.format(zombie, "-10.5"));
		refill();
		ctx.waitTicks(4);
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		ctx.getInput().releaseKey(Keys.SNEAK);
		shot("38h3_cage_falls");
		ctx.waitTicks(20);
		double z = foe().getZ();
		shot("38h4_caged");
		ctx.waitTicks(30);
		check("the cage holds it (" + z + " to " + foe().getZ() + ")", count(Phase2Entities.RESTRAINT) == 1 && Math.abs(foe().getZ() - z) < 1.1);
		float before = foe().getHealth();
		refill();
		// It took a step or two before the cage came down: it is aimed at where it stands.
		command("execute as @a at @s anchored eyes facing entity @e[tag=foe,limit=1] eyes run tp @s ~ ~ ~ ~ ~");
		ctx.waitTicks(4);
		tap(Keys.PRIMARY, 6);
		check("one shoots between the bars", foe().getHealth() < before);
		ctx.waitTicks(60);
		check("a mighty one gets out sooner", count(Phase2Entities.RESTRAINT) == 0);
		command("kill @e[tag=foe]");
		ctx.waitTicks(5);
	}

	private net.minecraft.world.entity.LivingEntity foe() {
		return sp.getServer().computeOnServer(s -> {
			for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.LivingEntity foe && e.entityTags().contains("foe")) return foe;
			return null;
		});
	}

	/** Suitcase and pod, with the player's own keys: every piece must come and go with its wear. */
	void carriers() {
		start();
		carrier(Phase1Suits.MARK_V, Phase2Items.MARK_5_CASE, "35", 7);
		carrier(Phase1Suits.MARK_VII, Phase2Items.MARK_7_BRACELETS, "36", 9);
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE));
		ctx.waitTicks(45);
		use();
		check("no suit without a reactor", !wears(Phase1Suits.MARK_VII) && count(Phase2Entities.SUIT_CARRIER) == 0);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** The suit-up platform with the newer suits, and carriers in awkward places. */
	void stations() {
		start();
		command("execute in minecraft:the_nether run forceload add 184 24 216 56");
		underARoof();
		intoTheNether();
		platform(Phase1Suits.MARK_IV);
		platform(Phase1Suits.MARK_VI);
		newCartridges();
		notOverAnotherSuit();
		command("execute in minecraft:the_nether run forceload remove all");
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(2);
	}

	private void carrier(SuitDefinition suit, net.minecraft.world.item.Item carrier, String prefix, int step) {
		String id = suit.id();
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(carrier));
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = new ItemStack(Phase1Items.piece(suit, piece));
				stack.setDamageValue(11 + piece.ordinal());
				stack.enchant(p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
						.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 2);
				p.getInventory().add(stack);
			}
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
		});
		clearTargets();
		view(CameraType.THIRD_PERSON_FRONT, 200, 8);
		ctx.waitTicks(10);
		use();
		check(id + ": pieces go into their carrier", stored(suit) == 0 && loaded() == 4);
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
		});
		ctx.waitTicks(90);
		shot(prefix + "a_" + id + "_carried");
		use();
		for (int i = 0; i < 9; i++) {
			ctx.waitTicks(step);
			shot(prefix + "b" + i + "_" + id);
		}
		for (int i = 0; i < 100 && !wears(suit); i++) ctx.waitTicks(1);
		check(id + ": worn", wears(suit));
		check(id + ": with its wear and enchantments", worn(suit));
		check(id + ": the hat stays underneath, and nothing moves in a full inventory", under() == 1 && cobblestone() == 35 * 64 && onGround().equals("[]"));
		ctx.waitTicks(90);
		check(id + ": nothing left behind", count(Phase2Entities.SUIT_CARRIER) == 0 && count(Phase2Entities.FLYING_SUIT_PIECE) == 0);
		shot(prefix + "c_" + id + "_worn");
		refill();
		ctx.waitTicks(20);
		tap(Keys.SLOT_5, 14);
		shot(prefix + "d_" + id + "_put_away");
		check(id + ": put away with the key", !wears(suit) && stored(suit) == 0 && loaded() == 4);
		check(id + ": the hat is on again", under() == 0 && onGround().equals("[]") && test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.LEATHER_HELMET)));
		ctx.waitTicks(90);
		refill();
		tap(Keys.SLOT_5, 3);
		check(id + ": called with the key", count(Phase2Entities.SUIT_CARRIER) == 1 && loaded() == 0);
		// Whatever happens on the way, nothing is lost.
		command("kill @a");
		ctx.waitTicks(30);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(60);
		check(id + ": dying on the way loses nothing (" + dropped(suit) + ")", dropped(suit) == 4);
		command("kill @e[type=minecraft:item]");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			p.teleportTo(60.5, y, 0.5);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(carrier));
		});
		ctx.waitTicks(10);
	}

	/** Dropped from orbit around the Mark 43, worn, used, and sent back. */
	void hulkbuster() {
		start();
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			p.setItemInHand(InteractionHand.MAIN_HAND, beacon());
		});
		ctx.waitTicks(10);
		boolean[] byHand = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			ItemStack ours = new ItemStack(Phase1Items.piece(Phase2Suits.HULKBUSTER, SuitPiece.CHEST));
			ItemStack mark43 = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST));
			// Slot 6 of the player's own menu is the chest.
			return new boolean[]{p.inventoryMenu.getSlot(6).mayPlace(ours), p.inventoryMenu.getSlot(6).mayPlace(mark43)};
		});
		check("not put on by hand, unlike a Mark 43", !byHand[0] && byHand[1]);
		use();
		check("refused without a Mark 43 underneath", loaded() == 4 && count(Phase2Entities.SUIT_CARRIER) == 0);
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = new ItemStack(Phase1Items.piece(Phase2Suits.MARK_43, piece));
				stack.setDamageValue(11 + piece.ordinal());
				stack.enchant(p.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
						.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 2);
				p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), stack);
			}
		});
		view(CameraType.THIRD_PERSON_FRONT, 200, 8);
		ctx.waitTicks(10);
		shot("38a_before");
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).isEmpty()) p.getInventory().setItem(i, new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
		});
		use();
		boolean tried = false;
		for (int i = 0; i < 88; i++) {
			ctx.waitTicks(1);
			if (i % 11 == 10) shot("38b" + i / 11 + "_drop");
			boolean half = test(p -> {
				int on = 0;
				for (SuitPiece piece : SuitPiece.values()) if (p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase2Suits.HULKBUSTER, piece))) on++;
				return on == 1 || on == 2; // the last ones are still at least 6 ticks away
			});
			if (half && !tried) {
				tried = true;
				use();
				check("cannot be sent back half way through", loaded() == 0);
			}
		}
		check("tried half way through", tried);
		waitFor(Phase2Suits.HULKBUSTER);
		ctx.waitTicks(15);
		check("Hulkbuster worn", wears(Phase2Suits.HULKBUSTER));
		check("far bigger than a man", test(p -> p.getBbHeight() > 2.8f && p.getMaxHealth() >= 40));
		check("the Mark 43 stays underneath", under() == 4 && stored(Phase2Suits.MARK_43) == 0);
		check("with a full inventory nothing moves nor falls", cobblestone() == 35 * 64 && count(net.minecraft.world.entity.EntityTypes.ITEM) == 0);
		tap(Keys.HELMET, 12);
		check("its helmet opens too", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)) && wears(Phase2Suits.HULKBUSTER));
		tap(Keys.HELMET, 12);
		ItemStack[] outer = new ItemStack[1];
		server(p -> {
			outer[0] = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).copy();
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
		});
		ctx.waitTicks(10);
		check("a lost piece uncovers the one below", under() == 3 && test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getDamageValue() == 11 + SuitPiece.HELMET.ordinal()));
		server(p -> {
			com.mcumod.phases.phase2.ability.UnderSuit.keep(p, SuitPiece.HELMET, p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, outer[0]);
		});
		ctx.waitTicks(90);
		check("the pod left", count(Phase2Entities.SUIT_CARRIER) == 0);
		shot("38c_worn_front");
		tap(Keys.HELMET, 45);
		shot("38c0_helmet_open");
		tap(Keys.HELMET, 12);
		view(CameraType.THIRD_PERSON_BACK, 180, 10);
		ctx.waitTicks(5);
		shot("38d_worn_back");
		view(CameraType.THIRD_PERSON_BACK, 90, 0);
		command("summon minecraft:iron_golem 60.5 " + y + " -3.5 {NoAI:1b,Tags:[\"foe\"]}");
		view(CameraType.FIRST_PERSON, 180, 10);
		refill();
		ctx.waitTicks(10);
		shot("38e_first_person");
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(12);
		shot("38f_jackhammer");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(10);
		shot("38g_jackhammer_back");
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		float left = sp.getServer().computeOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.golem.IronGolem golem) return golem.getHealth();
			return 0f;
		});
		check("the fists wreck an iron golem (100 -> " + left + ")", left < 60);
		command("kill @e[tag=foe]");
		gripAndCage();
		refill();
		ctx.waitTicks(20);
		String ground = onGround();
		// Out of it, and in again.
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(Keys.SLOT_5, 8);
		shot("38i1_out");
		ctx.waitTicks(8);
		shot("38i2_out");
		check("a man again while it opens", test(p -> p.getBbHeight() < 1.9f) && under() == 0 && wears(Phase2Suits.MARK_43));
		ctx.waitTicks(6);
		shot("38i3_out");
		ctx.waitTicks(20);
		shot("38i4_out");
		check("it stands open", standing() == com.mcumod.core.suit.WalkInSequence.Phase.OPEN);
		check("its wearer is out, the Mark 43 as it was", wears(Phase2Suits.MARK_43) && worn(Phase2Suits.MARK_43) && Math.abs(position().z + 2.1) < 4);
		check("nothing in the inventory nor on the ground", cobblestone() == 35 * 64 && onGround().equals(ground) && stored(Phase2Suits.HULKBUSTER) == 0);
		ctx.waitTicks(100);
		check("it stays open", standing() == com.mcumod.core.suit.WalkInSequence.Phase.OPEN);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		var middle = suitAt();
		for (int round = 0; round < 4; round++) {
			command("tp @a ~3000 ~20 ~");
			boolean unloaded = false;
			for (int i = 0; i < 40 && !unloaded; i++) {
				ctx.waitTicks(10);
				unloaded = standing() == null;
			}
			command("tp @a " + middle.x + " " + middle.y + " " + (middle.z - 4.5) + " 0 2");
			for (int i = 0; i < 200 && standing() == null; i++) ctx.waitTicks(1);
			String at = describe();
			ctx.waitTicks(5); // its size is only worked out on its first tick
			check("unloaded (" + unloaded + ") then loaded again: open, as big, whole (" + at + ", then " + describe() + ")", unloaded && describe().equals("OPEN, 4 pieces, 3.2 high, 200/200"));
		}
		for (int side : new int[]{0, 3, -3}) {
			var from = middle.add(side, 0, side == 0 ? -4.5 : -3);
			float turn = (float) Math.toDegrees(Math.atan2(from.x - middle.x, middle.z - from.z));
			command("tp @a " + from.x + " " + from.y + " " + from.z + " " + turn + " 2");
			ctx.waitTicks(8);
			shot("38j0_open_" + side);
		}
		ItemStack[] bare = new ItemStack[1];
		server(p -> {
			bare[0] = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).copy();
			p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY);
		});
		board();
		ctx.waitTicks(3);
		check("not without a complete Mark 43", standing() == com.mcumod.core.suit.WalkInSequence.Phase.OPEN);
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, bare[0]));
		ctx.waitTicks(3);
		board();
		ctx.waitTicks(20);
		command("execute as @a at @s run tp @s ~10 ~ ~");
		ctx.waitTicks(35);
		check("walked away half way: open again", standing() == com.mcumod.core.suit.WalkInSequence.Phase.OPEN && wears(Phase2Suits.MARK_43));
		command("execute as @a at @s run tp @s ~-10 ~ ~-1.5");
		ctx.waitTicks(5);
		board();
		view(CameraType.THIRD_PERSON_FRONT, 0, 5);
		ctx.waitTicks(20);
		shot("38j1_in");
		ctx.waitTicks(7);
		shot("38j2_in");
		ctx.waitTicks(6);
		shot("38j3_in");
		ctx.waitTicks(20);
		shot("38j4_in");
		check("closed on its wearer, the Mark 43 underneath", wears(Phase2Suits.HULKBUSTER) && under() == 4 && standing() == null && test(p -> p.getBbHeight() > 2.8f));
		check("still nothing moved", cobblestone() == 35 * 64 && onGround().equals(ground));
		refill();
		ctx.waitTicks(60);
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Keys.SLOT_5, 2);
		for (int i = 0; i < 9; i++) {
			shot("38k" + i + "_first_out");
			ctx.waitTicks(4);
		}
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> mc.player.setYRot(0));
		ctx.waitTicks(3);
		board();
		for (int i = 0; i < 12; i++) {
			ctx.waitTicks(4);
			shot("38l" + (char) ('a' + i) + "_first_in");
		}
		check("in again, in first person", wears(Phase2Suits.HULKBUSTER) && under() == 4);
		refill();
		ctx.waitTicks(60);
		tap(Keys.SLOT_5, 45);
		refill();
		ctx.waitTicks(30);
		use();
		check("the beacon takes back the one standing", standing() == null && loaded() == 4 && wears(Phase2Suits.MARK_43) && onGround().equals(ground));
		ctx.waitTicks(100);
		use();
		waitFor(Phase2Suits.HULKBUSTER);
		ctx.waitTicks(100);
		refill();
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		tap(Keys.SLOT_5, 16);
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("sent back, the Mark 43 is on again, as it was", wears(Phase2Suits.MARK_43) && worn(Phase2Suits.MARK_43) && loaded() == 4 && stored(Phase2Suits.MARK_43) == 0 && under() == 0);
		check("the inventory did not move, nothing fell (" + ground + " -> " + onGround() + ")", cobblestone() == 35 * 64 && onGround().equals(ground));
		server(p -> {
			for (int i = 0; i < 36; i++) if (p.getInventory().getItem(i).is(net.minecraft.world.item.Items.COBBLESTONE)) p.getInventory().setItem(i, ItemStack.EMPTY);
		});
		ctx.waitTicks(12);
		check("back to human size", test(p -> p.getBbHeight() < 1.9f && p.getHealth() <= p.getMaxHealth()));
		view(CameraType.THIRD_PERSON_FRONT, 200, 8);
		ctx.waitTicks(110);
		shot("38h_put_away");
		refill();
		tap(Keys.SLOT_5, 4);
		check("called with the key", count(Phase2Entities.SUIT_CARRIER) == 1 && loaded() == 0 && count(Phase2Entities.SUIT_SENTRY) == 0);
		waitFor(Phase2Suits.HULKBUSTER);
		String before = "worn " + wears(Phase2Suits.HULKBUSTER) + ", underneath " + under() + ", carriers " + count(Phase2Entities.SUIT_CARRIER);
		command("kill @a");
		ctx.waitTicks(10); // twenty after a death the game takes the player away, and what they kept loaded with them: nothing on the ground is found any more
		int over = dropped(Phase2Suits.HULKBUSTER), below = dropped(Phase2Suits.MARK_43);
		check("dying drops both suits (" + over + " and " + below + "; before: " + before + "; on the ground: " + onGround() + ")", over == 4 && below == 4);
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.waitTicks(30);
		check("human again after death", test(p -> p.getBbHeight() < 1.9f));
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** What the Hulkbuster left standing is doing, or null when there is none. */
	private com.mcumod.core.suit.WalkInSequence.Phase standing() {
		return sp.getServer().computeOnServer(s -> {
			var suit = com.mcumod.phases.phase2.entity.SuitSentry.hulkbusterOf(s.getPlayerList().getPlayers().getFirst());
			return suit == null ? null : suit.phase();
		});
	}

	private String describe() {
		return sp.getServer().computeOnServer(s -> {
			var suit = com.mcumod.phases.phase2.entity.SuitSentry.hulkbusterOf(s.getPlayerList().getPlayers().getFirst());
			if (suit == null) return "gone";
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!suit.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).isEmpty()) n++;
			return suit.phase() + ", " + n + " pieces, " + Math.round(suit.getBbHeight() * 10) / 10.0 + " high, " + Math.round(suit.getHealth()) + "/" + Math.round(suit.getMaxHealth());
		});
	}

	private net.minecraft.world.phys.Vec3 suitAt() {
		return sp.getServer().computeOnServer(s -> com.mcumod.phases.phase2.entity.SuitSentry.hulkbusterOf(s.getPlayerList().getPlayers().getFirst()).position());
	}

	private void board() {
		server(p -> p.interactOn(com.mcumod.phases.phase2.entity.SuitSentry.hulkbusterOf(p), InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
	}

	static ItemStack beacon() {
		ItemStack beacon = new ItemStack(Phase2Items.VERONICA_BEACON);
		java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(Phase2Suits.HULKBUSTER, piece)));
		beacon.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(pieces));
		return beacon;
	}

	private void loadedBracelets(SuitDefinition suit) {
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
			java.util.List<ItemStack> pieces = new java.util.ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(suit, piece)));
			bracelets.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(pieces));
			p.setItemInHand(InteractionHand.MAIN_HAND, bracelets);
		});
		ctx.waitTicks(45);
	}

	private void waitFor(SuitDefinition suit) {
		for (int i = 0; i < 260 && !wears(suit); i++) ctx.waitTicks(1);
	}

	private void underARoof() {
		loadedBracelets(Phase1Suits.MARK_VII);
		command("fill 55 " + (y + 4) + " -5 65 " + (y + 6) + " 5 minecraft:stone");
		ctx.waitTicks(5);
		use();
		waitFor(Phase1Suits.MARK_VII);
		check("the pod comes under a roof too", wears(Phase1Suits.MARK_VII));
		command("fill 55 " + (y + 4) + " -5 65 " + (y + 6) + " 5 minecraft:air");
		ctx.waitTicks(100);
	}

	private void intoTheNether() {
		command("execute in minecraft:the_nether run fill 198 79 38 202 79 42 minecraft:stone");
		command("execute in minecraft:the_nether run fill 198 80 38 202 83 42 minecraft:air");
		loadedBracelets(Phase1Suits.MARK_VII);
		use();
		command("execute in minecraft:the_nether run tp @a 200.5 80 40.5 0 0");
		ctx.waitTicks(40);
		waitFor(Phase1Suits.MARK_VII);
		check("the suit follows into another dimension", wears(Phase1Suits.MARK_VII) && test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER));
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		settle();
	}

	/** The only way into these suits outside of creative mode. */
	private void platform(SuitDefinition suit) {
		loadedBracelets(suit);
		BlockPos at = new BlockPos(60, y - 1, 8);
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			if (!(p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity)) FloorItem.set(FloorPlan.PLATFORM, p.level(), at, Direction.NORTH);
		});
		command("tp @a 60.5 " + y + " 8.5 180 0");
		ctx.waitTicks(10);
		check(suit.id() + ": the platform takes it", test(p -> {
			if (!(p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity platform)) return false;
			for (SuitPiece piece : SuitPiece.values()) platform.hang(new ItemStack(Phase1Items.piece(suit, piece)));
			TestPower.fill(p.level(), at);
			return platform.tryStart(p);
		}));
		waitFor(suit);
		ctx.waitTicks(40);
		check(suit.id() + ": put on by the platform, and it stays on", wears(suit));
		shot("37_" + suit.id() + "_platform");
	}

	/** The Mark VI fires its lasers once; taking it off on the platform reloads them. */
	private void newCartridges() {
		BlockPos at = new BlockPos(60, y - 1, 8);
		server(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).set(Phase1Items.SPENT_LASERS, true));
		check("the platform takes the suit off", until(100, () -> !dresses(at)) && test(p -> p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity platform && platform.tryStart(p)));
		check("all of it", until(260, () -> !dresses(at)) && test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()));
		server(p -> TestPower.fill(p.level(), at));
		check("and puts it back on", test(p -> p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity platform && platform.tryStart(p)));
		waitFor(Phase1Suits.MARK_VI);
		ctx.waitTicks(40);
		check("with new cartridges", wears(Phase1Suits.MARK_VI) && test(p -> !p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).has(Phase1Items.SPENT_LASERS)));
	}

	private boolean dresses(BlockPos at) {
		return test(p -> p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity platform && platform.sequence().isRunning());
	}

	/** Straight after {@link #platform}: that suit is still on. */
	private void notOverAnotherSuit() {
		server(p -> {
			ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
			bracelets.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(
					java.util.List.of(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, SuitPiece.CHEST)))));
			p.setItemInHand(InteractionHand.MAIN_HAND, bracelets);
		});
		command("tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(45);
		use();
		check("refused over a suit from the platform", wears(Phase1Suits.MARK_VI) && loaded() == 1 && count(Phase2Entities.SUIT_CARRIER) == 0);
	}

	/** Pieces waiting under the Hulkbuster. */
	private int under() {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (SuitPiece piece : SuitPiece.values()) if (!com.mcumod.phases.phase2.ability.UnderSuit.get(s.getPlayerList().getPlayers().getFirst(), piece).isEmpty()) n++;
			return n;
		});
	}

	/** Every item lying around. */
	private String onGround() {
		return sp.getServer().computeOnServer(s -> {
			var names = new java.util.TreeSet<String>();
			for (Entity e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.item.ItemEntity item) names.add(item.getItem().toString());
			return names.toString();
		});
	}

	private int cobblestone() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(net.minecraft.world.item.Items.COBBLESTONE));
	}

	private int loaded() {
		return sp.getServer().computeOnServer(s -> (int) s.getPlayerList().getPlayers().getFirst().getMainHandItem()
				.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY).nonEmptyItemCopyStream().count());
	}

	private boolean worn(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack stack = p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				if (stack.getDamageValue() != 11 + piece.ordinal() || stack.getEnchantments().size() != 1) return false;
			}
			return true;
		});
	}

	/** Pieces of that suit lying around, or still in a transport. */
	private int dropped(SuitDefinition suit) {
		return sp.getServer().computeOnServer(s -> {
			int n = 0;
			for (Entity e : s.overworld().getAllEntities()) {
				ItemStack stack = e instanceof net.minecraft.world.entity.item.ItemEntity item ? item.getItem() : ItemStack.EMPTY;
				if (stack.getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem piece && piece.suit() == suit) n++;
			}
			return n;
		});
	}

	private void agent() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "agent");
			maxOut(p, "agent");
		});
		hold(Phase2Items.WIDOW_BITE, Phase2Items.GRAPPLE_GUN);
		target(-6);
		view(CameraType.FIRST_PERSON, 180, 3);
		refill();
		float hp = health();
		tap(Keys.PRIMARY, 2);
		shot("32a_widow_bite");
		check("widow's bite hurts", health() < hp);
		ctx.waitTicks(10);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 5);
		check("stealth on", test(AgentAbilities::isHidden));
		check("mobs cannot see the agent", test(p -> !p.canBeSeenAsEnemy()));
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		shot("32b_stealth_seen_by_oneself");
		server(p -> p.hurtServer(p.level(), p.level().damageSources().generic(), 1f));
		ctx.waitTicks(3);
		check("a hit breaks stealth", test(p -> !AgentAbilities.isHidden(p)));

		clearTargets();
		command("fill 55 " + y + " -20 66 " + (y + 14) + " -20 minecraft:stone_bricks");
		view(CameraType.THIRD_PERSON_BACK, 180, -28);
		refill();
		ctx.waitTicks(10);
		double z = position().z;
		tap(Keys.UTILITY, 5);
		shot("32c_grapple");
		ctx.waitTicks(12);
		check("grapple pulls", position().z < z - 6);
		skills("agent", "32d_skills_agent");
		skills("iron_man", "32e_skills_iron_man");
	}

	private void stones() {
		server(this::reset);
		hold(null, Phase2Items.POWER_ORB);
		target(-10);
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(5);
		float hp = health();
		tap(Keys.SECONDARY, 3);
		shot("33a_power_blast");
		check("power blast hurts", health() < hp);
		ctx.waitTicks(10);
		check("sealed stone: only strain from use", ownHealth() >= 20f);
		hold(null, Phase2Items.AETHER_VESSEL);
		target(-6);
		view(CameraType.THIRD_PERSON_BACK, 180, 10);
		tap(Keys.SECONDARY, 6);
		shot("33b_reality_warp");
		check("reality warp lifts", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM,
				e -> e.hasEffect(MobEffects.LEVITATION)).size() == 1));
		clearTargets();
		refill();
		hold(null, Phase2Items.POWER_STONE);
		ctx.waitTicks(45);
		shot("33c_bare_stone_overload");
		check("a bare stone burns", ownHealth() >= 20f);
		ctx.waitTicks(60);
		check("then bursts on its bearer", ownHealth() < 20f);
		server(this::reset);
	}
}
