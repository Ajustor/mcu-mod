package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.render.HawkeyeClient;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.hawkeye.ArrowKind;
import com.mcumod.phases.hawkeye.Clay;
import com.mcumod.phases.hawkeye.HawkArrow;
import com.mcumod.phases.hawkeye.Hawkeye;
import com.mcumod.phases.hawkeye.HawkeyeItems;
import com.mcumod.phases.hawkeye.HawkeyeModule;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.entity.Barton;
import com.mcumod.phases.story.entity.StoryEntities;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The bow of Hawkeye by the real keys, each arrow finding whoever it is for; and the man himself on his roof, from the first word to the last. */
final class HawkeyeScenes extends HydraFights {

	private static final String STAYS = "PersistenceRequired:1b,Silent:1b,IsBaby:0b,Health:100f,attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:armor\",base:0}]";

	private HawkeyeScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx, String part) {
		switch (part) {
			case "outpost" -> twice(ctx, HawkeyeScenes::new, HawkeyeScenes::outpost, HawkeyeScenes::again);
			case "film" -> twice(ctx, HawkeyeScenes::new, HawkeyeScenes::film, scenes -> { });
			default -> twice(ctx, HawkeyeScenes::new, HawkeyeScenes::powers, scenes -> { });
		}
	}

	// ------------------------------------------------------------------------------------------------ the bow

	private void range() {
		for (String rule : new String[]{"spawn_mobs", "advance_time", "advance_weather", "natural_health_regeneration", "send_command_feedback"}) command("gamerule " + rule + " false");
		command("difficulty normal");
		command("time set noon");
		command("gamemode survival @a");
		ground(0, 0, 40);
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HawkeyeItems.BOW));
		});
	}

	private void agent() {
		server(p -> {
			Gear.set(p, GearSlot.BADGE, new ItemStack(Phase2Items.SHIELD_BADGE));
			Gear.set(p, GearSlot.BACK, new ItemStack(HawkeyeItems.QUIVER));
			fill(p);
		});
		check("an agent, the bow in hand", until(40, () -> ctx.computeOnClient(mc -> Hawkeye.isArcher(mc.player)) && test(Hawkeye::isArcher)));
	}

	private void powers() {
		range();
		home();
		husk(0, 16, "1b");
		fire();
		ctx.waitTicks(20); // on purpose: nothing may leave
		check("without the badge nothing leaves the bow", test(p -> arrows(p) == 0) && hurt() == 0);
		agent();
		check("the keys are those of the bow", does(ActionSlot.PRIMARY, "hawk_arrow") && does(ActionSlot.SECONDARY, "arrow_switch") && does(ActionSlot.UTILITY, "arrow_volley"));
		around("a_quiver_back", 180, 3.1);
		around("aa_quiver_side", 130, 3.1);

		// Twenty degrees beside it.
		look(20, 0);
		check("somebody beside the middle of the view is marked", until(20, () -> ctx.computeOnClient(mc -> HawkeyeClient.lock >= 0)));
		shot("b_marked");
		fire();
		ctx.waitTicks(2);
		around("ba_drawn", -35, 2.9);
		check("and the arrow finds them (" + hurt() + ")", until(40, () -> hurt() > 5));
		check("who shoots is not out of arrows with the quiver", test(p -> p.getInventory().countItem(Items.ARROW) == 0));
		look(60, 0);
		check("whoever is behind one's shoulder is not", until(20, () -> ctx.computeOnClient(mc -> HawkeyeClient.lock < 0)));
		clear();
		husk(0, 16, "0b");
		rest();
		command("effect give @e[type=minecraft:husk] minecraft:speed infinite 3 true");
		look(12, 0);
		fire();
		check("nor does it miss somebody who runs", until(40, () -> hurt() > 5));

		clear();
		command("summon minecraft:cow 2.5 " + high + " 12.5 {NoAI:1b,Silent:1b}");
		rest();
		look(0, 0);
		fire();
		ctx.waitTicks(30); // on purpose: it may not find the cow
		check("nobody's cow is hunted down", test(p -> all(p.level(), EntityTypes.COW).getFirst().getHealth() == 10));
		command("kill @e[type=cow]");
		server(p -> wall(p, 8, Blocks.STONE));
		husk(0, 12, "1b");
		rest();
		look(0, 0);
		check("nor anybody behind a wall marked", until(20, () -> ctx.computeOnClient(mc -> HawkeyeClient.lock < 0)));
		server(p -> wall(p, 8, Blocks.AIR));

		server(p -> {
			Gear.set(p, GearSlot.BACK, ItemStack.EMPTY);
			p.getInventory().setItem(20, new ItemStack(Items.ARROW, 2));
		});
		until(20, () -> ctx.computeOnClient(mc -> !Gear.wears(mc.player, HawkeyeItems.QUIVER)));
		rest();
		fire();
		check("without the quiver an arrow is used up", until(20, () -> test(p -> p.getInventory().countItem(Items.ARROW) == 1)));
		rest();
		use();
		check("the button of any bow fires it as well", until(20, () -> test(p -> p.getInventory().countItem(Items.ARROW) == 0)));
		rest();
		float before = hurt();
		fire();
		ctx.waitTicks(20); // on purpose: nothing may leave
		check("then there is none left", hurt() == before && test(p -> arrows(p) == 0));
		server(p -> Gear.set(p, GearSlot.BACK, new ItemStack(HawkeyeItems.QUIVER)));
		clear();
		heads();
		volley();
	}

	/** What each head does. */
	private void heads() {
		server(p -> {
			int slot = 10;
			for (Item item : List.of(HawkeyeItems.EXPLOSIVE, HawkeyeItems.SHOCK, HawkeyeItems.NET, HawkeyeItems.GRAPPLE)) p.getInventory().setItem(slot++, new ItemStack(item, 3));
		});
		husk(-1, 12, "1b");
		husk(1, 12, "1b");
		server(p -> p.level().setBlock(new BlockPos(0, high, 13), Blocks.GLASS.defaultBlockState(), 2));
		next(ArrowKind.EXPLOSIVE);
		look(4, 0);
		fire();
		check("the explosive one hurts both", until(40, () -> test(p -> all(p.level(), EntityTypes.HUSK).stream().allMatch(one -> one.getHealth() < 97))));
		check("one less of them, and the glass beside still stands", test(p -> p.getInventory().countItem(HawkeyeItems.EXPLOSIVE) == 2 && p.level().getBlockState(new BlockPos(0, high, 13)).is(Blocks.GLASS)));
		server(p -> p.level().setBlock(new BlockPos(0, high, 13), Blocks.AIR.defaultBlockState(), 2));
		clear();

		husk(-1, 12, "1b");
		husk(1, 12, "1b");
		next(ArrowKind.SHOCK);
		look(4, 0);
		fire();
		check("the shock one stuns both", until(40, () -> test(p -> all(p.level(), EntityTypes.HUSK).stream().allMatch(one -> one.hasEffect(MobEffects.WEAKNESS)))));
		clear();

		husk(0, 12, "1b");
		next(ArrowKind.NET);
		look(10, 0);
		fire();
		check("the net holds its target", until(40, () -> test(p -> all(p.level(), EntityTypes.HUSK).stream().allMatch(one -> one.getAttachedOrElse(McuAttachments.WEBBED, 0L) > p.level().getGameTime()))));
		shot("c_net");
		clear();

		husk(0, 14, "0b");
		next(ArrowKind.GRAPPLE);
		look(6, 0);
		fire();
		check("the grapple brings somebody here", until(40, () -> test(p -> all(p.level(), EntityTypes.HUSK).stream().anyMatch(one -> one.getZ() < 10))));
		clear();
		server(p -> wall(p, 18, Blocks.STONE));
		rest();
		look(0, -14);
		fire();
		check("or takes one to the wall", until(40, () -> test(p -> p.getZ() > 6)));
		server(p -> wall(p, 18, Blocks.AIR));
		check("no hole in it, none left behind", until(40, () -> test(p -> arrows(p) == 0)));
		home();
		next(ArrowKind.PLAIN);
	}

	private void volley() {
		for (int x = -5; x <= 5; x += 5) husk(x, 14, "1b");
		rest();
		look(0, 0);
		press(key(ActionSlot.UTILITY), 3);
		shot("d_volley");
		check("three at once, each for somebody else", until(40, () -> test(p -> all(p.level(), EntityTypes.HUSK).stream().filter(one -> one.getHealth() < 96).count() == 3)));
		clear();
		rest();
		check("what hides an agent still has a key", ActionSlot.keys().stream().anyMatch(slot -> does(slot, "stealth")));
	}

	// ------------------------------------------------------------------------------------------------ the man

	private void outpost() {
		range();
		put(0.5, high, 16.5);
		command("place feature mcu:shield_outpost 0 " + high + " 0");
		check("Fury is there", within(120, p -> all(p.level(), StoryEntities.NICK_FURY).size() == 1));
		away();
		ctx.waitTicks(80); // on purpose: nobody may come
		check("nobody on the roof, for whoever Fury has not sent yet", count(StoryEntities.BARTON) == 0);
		finish("mcu:hydra/contact");
		finish("mcu:hydra/signal");
		check("then Hawkeye comes", within(300, p -> all(p.level(), StoryEntities.BARTON).size() == 1));
		check("on the roof, his bow in hand", test(p -> barton(p).getY() == high + 5 && barton(p).getMainHandItem().is(HawkeyeItems.BOW)));
		check("a ladder goes up there", test(p -> java.util.stream.IntStream.range(0, 5).allMatch(i -> p.level().getBlockState(new BlockPos(7, high + i, 4)).is(Blocks.LADDER))));
		put(7.5, high, 4.5);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(90);
			mc.player.setXRot(0);
		});
		ctx.getInput().holdKey(o -> o.keyUp);
		check("which takes one there", until(200, () -> test(p -> p.getY() >= high + 5 && p.getX() < 6.5)));
		ctx.getInput().releaseKey(o -> o.keyUp);
		beside();
		settle();
		shot("a_hawkeye");
		server(p -> p.getInventory().clearContent());
		word();
		check("he asks for five targets", goalOf("aim/contest") == 1);
		check("and lends an ordinary bow", has(Items.BOW) && has(Items.ARROW));
		check("he throws one in the air", within(200, p -> !all(p.level(), HawkeyeModule.CLAY).isEmpty()));
		ctx.waitTicks(3);
		shot("aa_target");
		for (int i = 0; i < 5; i++) {
			check("target " + (i + 1), within(300, p -> !all(p.level(), HawkeyeModule.CLAY).isEmpty()) && shootOne());
		}
		check("five of them, and he wants to talk", until(40, () -> goalOf("aim/contest") == 2));
		ctx.waitTicks(100); // on purpose: he may not throw any more
		check("he throws no more", count(HawkeyeModule.CLAY) == 0);
		word();
		check("the contest is won", test(p -> Stories.progress(p).isDone("mcu:aim/contest")));
		check("his bow and a quiver are theirs", has(HawkeyeItems.BOW) && has(HawkeyeItems.QUIVER) && has(HawkeyeItems.EXPLOSIVE));
		tap(ctx.computeOnClient(mc -> mc.options.keyInventory), 6);
		tap(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 4);

		second();
		defends();
	}

	/** One arrow of an ordinary bow, straight at it. */
	private boolean shootOne() {
		int before = deed();
		server(p -> all(p.level(), HawkeyeModule.CLAY).stream().findFirst().ifPresent(clay -> {
			var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(p.level(), p, new ItemStack(Items.ARROW), null);
			Vec3 way = clay.getBoundingBox().getCenter().subtract(arrow.position());
			arrow.shoot(way.x, way.y, way.z, 3, 0);
			p.level().addFreshEntity(arrow);
		}));
		if (until(30, () -> deed() > before)) return true;
		return within(200, p -> !all(p.level(), HawkeyeModule.CLAY).isEmpty()) && deed() == before && again(before);
	}

	/** A target falls while the arrow flies: once more, nearer. */
	private boolean again(int before) {
		for (int i = 0; i < 4 && deed() == before; i++) {
			within(200, p -> !all(p.level(), HawkeyeModule.CLAY).isEmpty());
			server(p -> all(p.level(), HawkeyeModule.CLAY).stream().findFirst().ifPresent(clay -> {
				var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(p.level(), p, new ItemStack(Items.ARROW), null);
				arrow.setPos(clay.position().add(0, 2, 0));
				arrow.shoot(0, -1, 0, 3, 0);
				p.level().addFreshEntity(arrow);
			}));
			until(20, () -> deed() > before);
		}
		return deed() > before;
	}

	private int deed() {
		return sp.getServer().computeOnServer(s -> Stories.progress(s.getPlayerList().getPlayers().getFirst()).deed("use:" + Clay.ID));
	}

	private void second() {
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HawkeyeItems.BOW));
		});
		agent();
		put(0.5, high, 30.5);
		command("kill @e[type=mcu:shield_agent]");
		check("twenty hits are asked for", goalOf("aim/partner") == 0);
		husk(0, 38, "1b");
		look(8, 0);
		rest();
		fire();
		check("one of them counts", until(40, () -> sp.getServer().computeOnServer(s -> Stories.progress(s.getPlayerList().getPlayers().getFirst()).deed("use:" + HawkArrow.ID)) == 1));
		for (int i = 0; i < 19; i++) server(p -> Stories.used(p, HawkArrow.ID));
		clear();
		word();
		check("the second is done, and paid for", test(p -> Stories.progress(p).isDone("mcu:aim/partner")) && has(HawkeyeItems.NET) && has(HawkeyeItems.GRAPPLE));
	}

	private void defends() {
		command("effect give @a minecraft:resistance infinite 4 true");
		command("kill @e[type=mcu:shield_agent]");
		put(-10.5, high, 20.5);
		command("summon mcu:hydra_heavy -2.5 " + high + " 24.5 {NoAI:1b}");
		look(0, -20);
		check("an enemy comes: he shoots from up there", within(300, p -> arrows(p) > 0));
		server(p -> p.connection.teleport(barton(p).getX() + 2.2, barton(p).getY(), barton(p).getZ() + 1.6, 125, 5));
		within(80, p -> barton(p).action() == com.mcumod.phases.story.entity.Trooper.AIM);
		ctx.waitTicks(6);
		shot("b_he_shoots");
		check("whoever attacks the place falls", within(1200, p -> all(p.level(), StoryEntities.HYDRA_HEAVY).isEmpty()));
		check("he did not leave his roof", test(p -> barton(p).getY() == high + 5));
		check("nobody aims at him", until(20, () -> ctx.computeOnClient(mc -> HawkeyeClient.lock < 0)));
		server(p -> barton(p).teleportTo(0.5, high, 12.5));
		put(0.5, high, 36.5); // far enough not to hear him go
		face(new Vec3(0.5, high + 1.6, 60));
		check("pushed off it, he is back up once nobody looks", within(300, p -> barton(p).getY() == high + 5));
		command("execute as @a run mcu side hydra");
		word();
		check("those of HYDRA are told to go", within(20, p -> barton(p) != null));
		shot("c_not_for_hydra");
		command("execute as @a run mcu side free");
	}

	/** The world loaded again. */
	private void again() {
		check("he is still there, alone of his kind, with his bow", within(200, p -> all(p.level(), StoryEntities.BARTON).size() == 1 && barton(p).getMainHandItem().is(HawkeyeItems.BOW)));
	}

	// ------------------------------------------------------------------------------------------------ for the page of the version

	private void film() {
		range();
		agent();
		home();
		server(p -> {
			int slot = 10;
			for (Item item : List.of(HawkeyeItems.EXPLOSIVE, HawkeyeItems.SHOCK, HawkeyeItems.NET, HawkeyeItems.GRAPPLE)) p.getInventory().setItem(slot++, new ItemStack(item, 9));
		});
		for (int x : new int[]{-7, 0, 7}) husk(x, 18, "1b");
		ctx.waitTicks(20); // on purpose: what was told at the start goes away
		FixedCamera.follow(ctx, new Vec3(-7.5, high + 4.5, -2.5), new Vec3(1.2, high + 1.8, 9), 60);
		look(0, -28);
		Film film = Film.start(ctx, "hawkeye").roll(6);
		for (ActionSlot slot : new ActionSlot[]{ActionSlot.UTILITY, ActionSlot.UTILITY}) {
			rest();
			ctx.getInput().holdKeyFor(key(slot), 1);
			film.roll(24);
		}
		for (ArrowKind kind : new ArrowKind[]{ArrowKind.EXPLOSIVE, ArrowKind.SHOCK}) {
			next(kind);
			look(kind == ArrowKind.SHOCK ? 24 : -24, -14);
			ctx.getInput().holdKeyFor(key(ActionSlot.PRIMARY), 1);
			film.roll(24);
		}
		film.stop();
		FixedCamera.leave(ctx);
		check("filmed", true);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private boolean does(ActionSlot slot, String ability) {
		return test(p -> Reserve.now(p, slot).equals(ability));
	}

	private void home() {
		command("tp @a 0.5 " + high + " 0.5 0 0");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		settle();
	}

	private void look(float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
		});
		ctx.waitTicks(4);
	}

	private void fire() {
		press(key(ActionSlot.PRIMARY), 1);
	}

	/** Everything ready again. */
	private void rest() {
		server(p -> {
			fill(p);
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
		});
		ctx.waitTicks(2);
	}

	private void next(ArrowKind kind) {
		for (int i = 0; i < 6 && !ctx.computeOnClient(mc -> Hawkeye.chosen(mc.player) == kind); i++) {
			press(key(ActionSlot.SECONDARY), 7);
		}
		rest();
		check("next, " + kind, ctx.computeOnClient(mc -> Hawkeye.chosen(mc.player) == kind) && does(ActionSlot.PRIMARY, kind.id.path()));
	}

	private void husk(double x, double z, String still) {
		command("summon minecraft:husk " + (x + 0.5) + " " + high + " " + (z + 0.5) + " {NoAI:" + still + "," + STAYS + "}");
		ctx.waitTicks(3);
	}

	private float hurt() {
		return sp.getServer().computeOnServer(s -> (float) s.overworld().getEntities(EntityTypes.HUSK, Entity::isAlive).stream().mapToDouble(one -> ((LivingEntity) one).getMaxHealth() - one.getHealth()).sum());
	}

	@Override
	void clear() {
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).forEach(Entity::discard));
		ctx.waitTicks(2);
	}

	private int arrows(ServerPlayer p) {
		return all(p.level(), HawkeyeModule.ARROW).size();
	}

	private void wall(ServerPlayer p, int z, net.minecraft.world.level.block.Block of) {
		for (int x = -6; x <= 6; x++) for (int up = 0; up < 9; up++) p.level().setBlock(new BlockPos(x, high + up, z), of.defaultBlockState(), 2);
	}

	private void around(String name, double yaw, double far) {
		Vec3 at = ctx.computeOnClient(mc -> mc.player.position()).add(0, 1.15, 0);
		double a = Math.toRadians(yaw + 180 + ctx.computeOnClient(mc -> mc.player.getYRot()));
		FixedCamera.follow(ctx, at.add(Math.sin(a) * far, 0.4, -Math.cos(a) * far), at, 60);
		ctx.waitTicks(3);
		shot(name);
		FixedCamera.leave(ctx);
	}

	private Barton barton(ServerPlayer p) {
		return all(p.level(), StoryEntities.BARTON).stream().findFirst().orElse(null);
	}

	private void finish(String mission) {
		server(p -> p.setAttached(McuAttachments.STORY, p.getAttachedOrElse(McuAttachments.STORY, com.mcumod.phases.story.StoryProgress.NEW).finish(mission)));
	}

	/** Which goal of it is next; -1 when none is, or nobody asks for it. */
	private int goalOf(String mission) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var story = Stories.of(p.registryAccess());
			var progress = Stories.progress(p);
			return story.open(progress).stream().filter(one -> one.id().equals("mcu:" + mission)).findFirst().map(one -> story.current(progress, one)).orElse(-1);
		});
	}

	/** In front of the outpost, looking at something else. */
	private void away() {
		put(0.5, high, 16.5);
		face(new Vec3(0.5, high + 1.6, 60));
	}

	private void beside() {
		server(p -> {
			Barton one = barton(p);
			p.teleportTo(one.getX(), one.getY(), one.getZ() + 1.8);
		});
		ctx.waitTicks(4);
		face(sp.getServer().computeOnServer(s -> barton(s.getPlayerList().getPlayers().getFirst()).getEyePosition()));
	}

	private void word() {
		beside();
		use();
		ctx.waitTicks(6);
	}
}
