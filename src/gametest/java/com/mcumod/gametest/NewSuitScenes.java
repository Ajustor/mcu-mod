package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase3.ability.AntAbilities;
import com.mcumod.phases.phase3.ability.PymSize;
import com.mcumod.phases.phase3.ability.SpiderAbilities;
import com.mcumod.phases.phase3.ability.WallCrawl;
import com.mcumod.phases.phase3.ability.WebWings;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.phase3.space.Vacuum;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** The suits closer to the films: the Mark 45, the gadgets and wings of Spider-Man, the Iron Spider, the Wasp. */
final class NewSuitScenes extends HeroScenes {

	NewSuitScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private void begin() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		command("time set noon");
		server(this::reset);
	}

	private void finish() {
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void wear(SuitDefinition suit) {
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
		});
	}

	private boolean whole(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				if (!(p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn) || worn.suit() != suit) return false;
			}
			return true;
		});
	}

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

	/** Both faces of whoever wears it. */
	private void sides(String name) {
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(4);
		shot(name + "_front");
		look(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.waitTicks(4);
		shot(name + "_back");
	}

	private String now(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot));
	}

	private float stamina(ServerPlayer p) {
		return p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.STAMINA);
	}

	private static boolean webbed(LivingEntity e) {
		return e.getAttachedOrElse(McuAttachments.WEBBED, 0L) > e.level().getGameTime();
	}

	private long golems(java.util.function.Predicate<LivingEntity> which) {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).stream().filter(which).count());
	}

	private void husk(double x, double z) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {NoAI:1b}");
	}

	private long husks(java.util.function.Predicate<LivingEntity> which) {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> true).stream().filter(which).count());
	}

	/** What a golem that stands there does to them, as the game deals it. */
	private float blow(double z, float damage) {
		target(z);
		ctx.waitTicks(4);
		float before = ownHealth();
		server(p -> {
			LivingEntity golem = p.level().getEntities(EntityTypes.IRON_GOLEM, e -> true).getFirst();
			p.damageCooldownTime = 0;
			p.hurtServer(p.level(), p.damageSources().mobAttack(golem), damage);
		});
		ctx.waitTicks(3);
		return before - ownHealth();
	}

	void mark45() {
		begin();
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			dress(p, Phase3Suits.MARK_45);
		});
		ctx.waitTicks(30);
		sides("a_mark45");
		check("lends health", test(p -> p.getMaxHealth() == 30));
		check("its own weapons", now(ActionSlot.SECONDARY).equals("swarm_darts") && now(ActionSlot.SLOT_6).equals("flares") && now(ActionSlot.SLOT_7).equals("converging_beam"));

		// Four enemies, one of them behind; and a cow that has done nothing.
		view(CameraType.FIRST_PERSON, 180, 0);
		husk(60.5, -8);
		husk(66.5, -4);
		husk(54.5, -4);
		husk(60.5, 9);
		command("summon minecraft:cow 62.5 " + y + " -6 {NoAI:1b}");
		look(CameraType.THIRD_PERSON_BACK, 180, 20);
		refill();
		tap(Keys.SECONDARY, 5);
		shot("b_darts");
		ctx.waitTicks(45);
		long hit = husks(e -> e.getHealth() < e.getMaxHealth()) + 4 - husks(e -> true);
		check("the darts find all four, even behind (" + hit + ")", hit == 4);
		check("and leave the cow alone", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.COW, e -> true).stream().allMatch(e -> e.getHealth() == e.getMaxHealth())));
		check("no dart left", sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase3Entities.SWARM_DART, e -> true).isEmpty()));
		command("kill @e[type=husk]");
		command("kill @e[type=cow]");

		target(-9);
		view(CameraType.FIRST_PERSON, 180, 2);
		refill();
		float whole = health();
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_7));
		ctx.waitTicks(20);
		float first = whole - health();
		shot("c_beam_eyes");
		ctx.waitTicks(24);
		float middle = health();
		ctx.waitTicks(14);
		float last = middle - health();
		look(CameraType.THIRD_PERSON_BACK, 150, 8);
		look(CameraType.THIRD_PERSON_FRONT, 180, 8);
		shot("c_beam");
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_7));
		check("the beam burns deeper with time (" + first + " then " + last + ")", first > 0 && last > first * 1.4f);
		clearTargets();

		// Out of it, and back in.
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(40);
		tap(Keys.SLOT_5, 45);
		check("stands on its own", test(p -> p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).size() == 1) && !whole(Phase3Suits.MARK_45));
		look(CameraType.FIRST_PERSON, 0, 5);
		shot("d_sentry");
		ctx.waitTicks(80);
		server(p -> p.interactOn(p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
		ctx.waitTicks(80);
		check("and closes on its owner again, whole", whole(Phase3Suits.MARK_45));
		finish();
	}

	/** The suit of Rhodes and its four weapons. */
	void warMachine() {
		SuitDefinition suit = com.mcumod.phases.warmachine.WarMachine.SUIT;
		begin();
		server(p -> {
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			dress(p, suit);
		});
		ctx.waitTicks(30);
		sides("a_war_machine");
		check("lends as much health as the best of Stark's", test(p -> p.getMaxHealth() == 34));
		check("four weapons of its own", now(ActionSlot.PRIMARY).equals("forearm_cannons") && now(ActionSlot.SECONDARY).equals("shoulder_minigun")
				&& now(ActionSlot.SLOT_6).equals("micro_missiles") && now(ActionSlot.SLOT_7).equals("ex_wife"));

		target(-9);
		view(CameraType.FIRST_PERSON, 180, 2);
		refill();
		float whole = health();
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.PRIMARY));
		ctx.waitTicks(14);
		shot("b_cannons_eyes");
		look(CameraType.THIRD_PERSON_BACK, 180, 8);
		shot("b_cannons");
		ctx.waitTicks(12);
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.PRIMARY));
		check("the cannons hurt (" + (whole - health()) + ")", health() < whole);

		view(CameraType.FIRST_PERSON, 180, 2);
		ctx.waitTicks(20);
		refill();
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).forEach(e -> e.setHealth(e.getMaxHealth())));
		whole = health();
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SECONDARY));
		ctx.waitTicks(24);
		float slow = whole - health();
		shot("c_minigun_eyes");
		look(CameraType.THIRD_PERSON_BACK, 180, 8);
		ctx.waitTicks(16);
		float middle = health();
		ctx.waitTicks(14);
		float fast = middle - health();
		shot("c_minigun");
		look(CameraType.THIRD_PERSON_FRONT, 180, 8);
		shot("c_minigun_front");
		check("the minigun speeds up (" + slow + " then " + fast + ")", slow > 0 && fast > slow);
		clearTargets();
		check("and heats until it stops", until(160, () -> test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).ability().isEmpty())));
		check("too hot", test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT) > 60));
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SECONDARY));
		look(CameraType.THIRD_PERSON_BACK, 180, 8);
		ctx.waitTicks(40);
		shot("c_minigun_folded");
		if (System.getenv("MCU_GIF") != null) {
			for (String side : new String[]{"back", "front"}) {
				target(-9);
				refill();
				until(400, () -> test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT) < 5));
				look(side.equals("back") ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT, 180, 8);
				Film film = Film.start(ctx, "minigun_" + side).roll(8);
				ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SECONDARY));
				film.roll(66);
				ctx.getInput().releaseKey(Reserve.last(ActionSlot.SECONDARY));
				film.roll(26).stop();
				clearTargets();
			}
		}

		// Through a wall: one that works, and one that does not.
		target(-9);
		command("fill 58 " + y + " -4 63 " + (y + 4) + " -4 minecraft:stone_bricks");
		view(CameraType.FIRST_PERSON, 180, 0);
		whole = health();
		server(p -> com.mcumod.phases.warmachine.WarMachine.launch(p, p.level(), false));
		ctx.waitTicks(4);
		shot("d_ex_wife");
		check("the big one goes through the wall", hurtSince(whole));
		ctx.waitTicks(60);
		whole = health();
		server(p -> com.mcumod.phases.warmachine.WarMachine.launch(p, p.level(), true));
		ctx.waitTicks(50); // on purpose: time enough to go off, had it been a good one
		check("the dud does nothing at all", health() == whole && sp.getServer().computeOnServer(s -> s.overworld().getEntities(com.mcumod.phases.phase1.entity.Phase1Entities.HEAVY_MISSILE, e -> true).isEmpty()));
		refill();
		check("cool again", until(400, () -> test(p -> p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT) < 60)));
		float energy = energy();
		key(Reserve.key(ctx, ActionSlot.SLOT_7), 5);
		check("its key fires one, dud or not (" + energy + " then " + energy() + ")", until(20, () -> test(p -> !p.getAttachedOrCreate(McuAttachments.COOLDOWNS).isReady("mcu:ex_wife", p.level().getGameTime()))));
		command("fill 58 " + y + " -4 63 " + (y + 4) + " -4 minecraft:air");
		clearTargets();

		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(40);
		tap(Keys.SLOT_5, 45);
		check("stands on its own", test(p -> p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved()).size() == 1) && !whole(suit));
		look(CameraType.FIRST_PERSON, 0, 5);
		shot("e_sentry");
		server(p -> {
			var alone = p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst();
			var back = alone.position().subtract(net.minecraft.world.phys.Vec3.directionFromRotation(0, alone.yBodyRot).scale(2.5));
			p.teleportTo(p.level(), back.x, back.y, back.z, java.util.Set.of(), alone.yBodyRot, 5, true);
		});
		ctx.waitTicks(20);
		shot("e_sentry_back");
		ctx.waitTicks(60);
		server(p -> p.interactOn(p.level().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO));
		ctx.waitTicks(80); // on purpose: the whole of its closing
		check("and closes on its owner again, whole", whole(suit));
		finish();
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
	}

	private boolean hurtSince(float before) {
		return until(60, () -> health() < before);
	}

	void gadgets() {
		begin();
		server(p -> HeroPowers.grantPath(p, SpiderAbilities.PATH));
		wear(Phase3Suits.SPIDER_MAN);
		ctx.waitTicks(12);
		server(p -> maxOut(p, SpiderAbilities.PATH));
		check("one key to choose, one to use", now(ActionSlot.SLOT_7).equals("gadget_switch") && now(ActionSlot.SLOT_6).equals("electric_web") && now(ActionSlot.SLOT_8).isEmpty());

		clearTargets();
		golem(60.5, -7);
		golem(63, -7);
		view(CameraType.FIRST_PERSON, 180, 2);
		refill();
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 2);
		shot("a_electric_web");
		ctx.waitTicks(8);
		check("the current holds and hurts both", golems(NewSuitScenes::webbed) == 2 && golems(e -> e.getHealth() < e.getMaxHealth()) == 2);

		tap(Reserve.key(ctx, ActionSlot.SLOT_7), 6);
		check("the next gadget", now(ActionSlot.SLOT_6).equals("web_grenade"));
		clearTargets();
		golem(60.5, -7);
		golem(62.5, -8);
		view(CameraType.FIRST_PERSON, 180, 6);
		refill();
		ctx.waitTicks(20);
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 5);
		shot("b_grenade_flying");
		ctx.waitTicks(9);
		shot("b_grenade_open");
		check("wraps everyone around (" + golems(NewSuitScenes::webbed) + ")", golems(NewSuitScenes::webbed) == 2);
		clearTargets();

		// A wall, somebody behind it.
		tap(Reserve.key(ctx, ActionSlot.SLOT_7), 6);
		check("the last gadget", now(ActionSlot.SLOT_6).equals("scout_drone"));
		command("fill 55 " + y + " -8 66 " + (y + 5) + " -8 minecraft:stone_bricks");
		husk(60.5, -12);
		view(CameraType.FIRST_PERSON, 180, -5);
		refill();
		check("hidden so far", !scouted());
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 30);
		check("the drone is out", drones() == 1);
		check("and shows who is behind the wall", scouted());
		shot("c_drone");
		command("tp @a 60.5 " + y + " -4.5 180 -20");
		ctx.waitTicks(6);
		shot("c_drone_close");
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 40);
		check("the same key calls it back", drones() == 0 && !scouted());
		key(Keys.SNEAK, 1);
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		tap(Reserve.key(ctx, ActionSlot.SLOT_7), 4);
		ctx.getInput().releaseKey(Keys.SNEAK);
		check("crouching goes back", now(ActionSlot.SLOT_6).equals("web_grenade"));
		tap(Reserve.key(ctx, ActionSlot.SLOT_7), 4);

		// Gone with its owner to another world, or without them.
		refill();
		tap(Reserve.key(ctx, ActionSlot.SLOT_6), 10);
		check("out again", drones() == 1);
		command("execute in minecraft:the_nether run tp @a 60.5 128 0.5 180 0");
		ctx.waitTicks(60);
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(60);
		check("no drone left behind, the suit whole", drones() == 0 && whole(Phase3Suits.SPIDER_MAN));
		command("kill @e[type=husk]");
		command("fill 55 " + y + " -8 66 " + (y + 5) + " -8 minecraft:air");

		// The wings: a jump while falling.
		server(p -> p.setHealth(p.getMaxHealth()));
		look(CameraType.THIRD_PERSON_FRONT, 180, 10);
		command("tp @a 60.5 " + (y + 45) + " 0.5 180 10");
		ctx.waitTicks(10);
		check("falls like anybody", !test(ServerPlayer::isFallFlying));
		key(Keys.JUMP, 2);
		ctx.waitTicks(8);
		check("a jump opens them", test(WebWings::glides));
		shot("d_wings_front");
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		double from = playerZ(), high = playerY();
		shot("d_wings_back");
		look(CameraType.THIRD_PERSON_BACK, 180, -30);
		ctx.waitTicks(14);
		check("looking up does not lift one back up (" + (playerY() - high) + ")", playerY() < high);
		look(CameraType.THIRD_PERSON_BACK, 180, 12);
		ctx.waitTicks(30);
		check("carried far (" + (from - playerZ()) + ")", from - playerZ() > 15);
		float own = ownHealth();
		for (int i = 0; i < 200 && !test(p -> p.onGround()); i++) ctx.waitTicks(1);
		ctx.waitTicks(5);
		check("lands on its feet (" + (own - ownHealth()) + ")", !test(ServerPlayer::isFallFlying) && ownHealth() >= own);

		// Into a wall: hands and feet, not the nose.
		command("fill 55 " + y + " -22 66 " + (y + 40) + " -22 minecraft:stone_bricks");
		look(CameraType.THIRD_PERSON_BACK, 180, 8);
		drop(60.5, 34, 0.5, 180, 8);
		for (int i = 0; i < 5; i++) ctx.waitTicks(1);
		key(Keys.JUMP, 2);
		StringBuilder way = new StringBuilder();
		for (int i = 0; i < 80 && WallCrawl.own != WallCrawl.WALL; i++) {
			ctx.waitTicks(1);
			if (i % 4 == 0) way.append((String) ctx.computeOnClient(mc -> String.format(java.util.Locale.ROOT, " (%.1f %.1f%s)", mc.player.getZ(), mc.player.getY() - y, mc.player.isFallFlying() ? " glides" : "")));
		}
		ctx.waitTicks(6);
		if (WallCrawl.own != WallCrawl.WALL || !test(p -> WallCrawl.grip(p) == WallCrawl.WALL)) McuMod.LOGGER.info("[check] note: holds {}, for the server {}, {} high, by way of{}", WallCrawl.own, test(p -> WallCrawl.grip(p) == WallCrawl.WALL), playerY() - y, way);
		check("holds on to the wall it flies into (" + playerZ() + ", " + (own - ownHealth()) + ")", WallCrawl.own == WallCrawl.WALL && test(p -> WallCrawl.grip(p) == WallCrawl.WALL && !p.isFallFlying()) && ownHealth() >= own);
		shot("e_on_the_wall");
		look(CameraType.THIRD_PERSON_BACK, 0, 0);
		key(Keys.JUMP, 2);
		ctx.waitTicks(3);
		check("the leap off it does not open them", !test(ServerPlayer::isFallFlying));
		ctx.waitTicks(8);
		key(Keys.JUMP, 2);
		ctx.waitTicks(3);
		check("another jump does", test(WebWings::glides));
		wear(Phase3Suits.IRON_SPIDER);
		ctx.waitTicks(4);
		check("not sewn into the other suit", !test(ServerPlayer::isFallFlying));
		ctx.waitTicks(60);
		command("fill 55 " + y + " -22 66 " + (y + 40) + " -22 minecraft:air");
		finish();
	}

	private long drones() {
		return sp.getServer().computeOnServer(s -> {
			long n = 0;
			for (var level : s.getAllLevels()) n += level.getEntities(Phase3Entities.SCOUT_DRONE, e -> !e.isRemoved()).size();
			return n;
		});
	}

	private boolean scouted() {
		return ctx.computeOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.HUSK && InfraredScan.shows(e)) return true;
			return false;
		});
	}

	void iron() {
		begin();
		wear(Phase3Suits.IRON_SPIDER);
		ctx.waitTicks(12);
		check("only plates without the powers of Spider-Man", now(ActionSlot.SLOT_8).isEmpty() && now(ActionSlot.PRIMARY).isEmpty());
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			HeroPowers.grantPath(p, SpiderAbilities.PATH);
		});
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		wear(Phase3Suits.IRON_SPIDER);
		ctx.waitTicks(9);
		shot("a_nanites_1");
		ctx.waitTicks(7);
		shot("a_nanites_2");
		ctx.waitTicks(30);
		server(p -> maxOut(p, SpiderAbilities.PATH));
		sides("a_iron_spider");
		check("webs, gadgets and legs, without a reactor", now(ActionSlot.PRIMARY).equals("web_shot") && now(ActionSlot.UTILITY).equals("web_swing")
				&& now(ActionSlot.SLOT_6).equals("electric_web") && now(ActionSlot.SLOT_8).equals("spider_legs") && !test(p -> HeroPowers.has(p, IronManAbilities.PATH)));

		// Struck by the four of them.
		target(-2.2);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		refill();
		float before = health();
		tap(Reserve.key(ctx, ActionSlot.SLOT_8), 1);
		shot("b_strike_1");
		ctx.waitTicks(2);
		shot("b_strike_2");
		ctx.waitTicks(6);
		check("the legs strike (" + (before - health()) + ")", before - health() > 12);
		ctx.waitTicks(16);
		clearTargets();
		sides("b_legs_out");
		target(-2.2);
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Reserve.key(ctx, ActionSlot.SLOT_8), 1);
		shot("b_strike_eyes");
		ctx.waitTicks(20);

		// Crossed in front: from there nothing gets through, from behind everything does.
		clearTargets();
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		refill();
		ctx.getInput().holdKey(Reserve.key(ctx, ActionSlot.SLOT_8));
		ctx.waitTicks(16);
		shot("c_guard");
		float breath = sp.getServer().computeOnServer(s -> stamina(s.getPlayerList().getPlayers().getFirst()));
		float lost = blow(-3, 8);
		float left = sp.getServer().computeOnServer(s -> stamina(s.getPlayerList().getPlayers().getFirst()));
		check("parries from the front (" + lost + ", stamina " + breath + " to " + left + ")", lost == 0 && left < breath - 15);
		lost = blow(4, 8);
		check("not from behind (" + lost + ")", lost > 0);
		look(CameraType.FIRST_PERSON, 180, 0);
		shot("c_guard_eyes");
		ctx.getInput().releaseKey(Reserve.last(ActionSlot.SLOT_8));
		ctx.waitTicks(4);
		check("nor once lowered", blow(-3, 8) > 0);
		clearTargets();

		// On a wall, then under a ceiling.
		command("fill 56 " + y + " -4 65 " + (y + 7) + " -4 minecraft:stone_bricks");
		command("fill 56 " + (y + 8) + " -4 65 " + (y + 8) + " 6 minecraft:stone_bricks");
		refill();
		command("tp @a 60.5 " + y + " -2.6 180 0");
		look(CameraType.THIRD_PERSON_BACK, 180, 0);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(4);
		key(Keys.JUMP, 2);
		ctx.waitTicks(16);
		check("climbs (" + (playerY() - y) + ")", WallCrawl.own == WallCrawl.WALL && playerY() > y + 2);
		shot("d_wall");
		ctx.getInput().releaseKey(Keys.FORWARD);
		ctx.waitTicks(14);
		check("and nothing shakes it off", test(p -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8));
		look(CameraType.THIRD_PERSON_FRONT, 90, 0);
		ctx.waitTicks(4);
		shot("d_wall_side");
		look(CameraType.THIRD_PERSON_BACK, 180, 0);
		key(Keys.FORWARD, 40);
		ctx.getInput().holdKey(Keys.BACK);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(Keys.BACK);
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		ctx.waitTicks(8);
		check("then along the ceiling", WallCrawl.own == WallCrawl.CEILING);
		shot("d_ceiling");
		key(Keys.SNEAK, 4);
		ctx.waitTicks(30);
		command("fill 56 " + y + " -4 65 " + (y + 8) + " 6 minecraft:air");
		ctx.waitTicks(12);
		check("lighter on the ground again", test(p -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.8));

		check("airtight", test(Vacuum::airtight));
		tap(Keys.HELMET, 12);
		check("not with the helmet open", !test(Vacuum::airtight));
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		shot("e_helmet_open");
		tap(Keys.HELMET, 12);
		server(p -> p.setAttached(com.mcumod.phases.ultron.UltronModule.SELF_REPAIR, true)); // not even with the core
		server(p -> p.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST)).setDamageValue(20));
		ctx.waitTicks(100);
		int torn = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.CHEST)).getDamageValue());
		check("worn, it does not mend itself (20 to " + torn + ")", torn == 20);
		finish();
	}

	private float scale() {
		return ctx.computeOnClient(mc -> mc.player.getScale());
	}

	private boolean flying() {
		return ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	void wasp() {
		begin();
		wear(Phase3Suits.WASP);
		ctx.waitTicks(30);
		check("the suit makes a Wasp", test(p -> HeroPowers.has(p, AntAbilities.PATH)));
		server(p -> maxOut(p, AntAbilities.PATH));
		sides("a_wasp");
		check("stingers and a dive, no giant and no ants", now(ActionSlot.PRIMARY).equals("shrink") && now(ActionSlot.SECONDARY).equals("pym_disc")
				&& now(ActionSlot.UTILITY).equals("wasp_sting") && now(ActionSlot.ULTIMATE).equals("wasp_dive"));

		target(-9);
		view(CameraType.FIRST_PERSON, 180, 2);
		refill();
		float before = health();
		tap(Keys.UTILITY, 1);
		shot("b_sting_eyes");
		ctx.waitTicks(4);
		float tall = before - health();
		check("the stingers bite (" + tall + ")", tall > 5);
		look(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(14);
		tap(Keys.UTILITY, 2);
		shot("b_sting");
		ctx.waitTicks(14);

		// Wings: only once small.
		look(CameraType.FIRST_PERSON, 180, 5);
		clearTargets();
		refill();
		twice();
		check("too heavy to fly", !flying());
		ctx.waitTicks(12);
		tap(Keys.PRIMARY, 14);
		check("small (" + scale() + ")", Math.abs(scale() - 0.125f) < 0.001f);
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		ctx.waitTicks(6);
		shot("c_small_back");
		look(CameraType.THIRD_PERSON_FRONT, 180, 10);
		shot("c_small_front");
		twice();
		key(Keys.JUMP, 12);
		ctx.waitTicks(3);
		check("then the wings carry (" + (playerY() - y) + ")", flying() && playerY() > y + 0.8);
		shot("d_flying_front");
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		ctx.waitTicks(3);
		shot("d_flying_back");
		float breath = sp.getServer().computeOnServer(s -> stamina(s.getPlayerList().getPlayers().getFirst()));
		check("for some breath (" + breath + ")", breath < 99);
		tap(Keys.PRIMARY, 16);
		check("full size, back on foot", scale() == 1f && !flying());
		ctx.waitTicks(20);

		// Straight through somebody.
		target(-4);
		view(CameraType.FIRST_PERSON, 180, 0);
		refill();
		ctx.waitTicks(10);
		before = health();
		tap(Keys.ULTIMATE, 3);
		look(CameraType.THIRD_PERSON_BACK, 180, 5);
		shot("e_dive");
		ctx.waitTicks(12);
		check("dives through (" + (before - health()) + ", " + playerZ() + ")", before - health() > 6 && playerZ() < -5 && Math.abs(scale() - 0.125f) < 0.001f);
		clearTargets();
		target(-14);
		refill();
		ctx.waitTicks(8);
		before = health();
		ctx.runOnClient(mc -> {
			for (Entity e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.IRON_GOLEM) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
		});
		ctx.waitTicks(3);
		tap(Keys.UTILITY, 5);
		check("as strong when small (" + (before - health()) + ")", Math.abs(before - health() - tall) < 0.5f);
		clearTargets();

		// One who grew in the other suit does not stay a giant in this one.
		tap(Keys.PRIMARY, 16);
		wear(Phase3Suits.ANT_MAN);
		ctx.waitTicks(20);
		server(p -> PymSize.ask(p, PymSize.GIANT));
		ctx.waitTicks(30);
		check("a giant as Ant-Man (" + scale() + ")", scale() > 2);
		wear(Phase3Suits.WASP);
		ctx.waitTicks(40);
		check("not as the Wasp (" + scale() + ")", scale() == 1f);
		finish();
	}

	/** Space, twice. */
	private void twice() {
		key(Keys.JUMP, 2);
		ctx.waitTicks(2);
		key(Keys.JUMP, 2);
		ctx.waitTicks(2);
	}
}
