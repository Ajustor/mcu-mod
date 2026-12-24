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
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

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
		tap(InputConstants.KEY_G, 4);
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
		tap(InputConstants.KEY_R, 3);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		view(CameraType.FIRST_PERSON, 180, -20);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(45);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(12);
		check("the elixir makes a Black Panther", test(p -> HeroPowers.has(p, PantherAbilities.PATH) && !p.getMainHandItem().is(Phase3Items.HEART_SHAPED_ELIXIR)));
		check("faster than an ordinary human", test(p -> p.getSpeed() > 0.115 && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 2.5));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase3Items.HEART_SHAPED_ELIXIR)));
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(45);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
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
		tap(InputConstants.KEY_R, 4);
		tap(InputConstants.KEY_G, 4);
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
		ctx.waitTicks(2);
		check("magic is not", kinetic() <= once);
		ctx.waitTicks(60);
		check("the energy leaks slowly (" + kinetic() + ")", kinetic() < once && kinetic() > once - 5);

		charge(0);
		server(p -> p.setHealth(p.getMaxHealth()));
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 5");
		ctx.waitTicks(45);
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
		tap(InputConstants.KEY_G, 1);
		for (int i = 0; i < 4; i++) {
			shot("20f_burst_" + i);
			ctx.waitTicks(3);
		}

		target(-3);
		view(CameraType.THIRD_PERSON_BACK, 160, 8);
		hp = health();
		tap(InputConstants.KEY_R, 1);
		shot("20g_claws");
		ctx.waitTicks(2);
		shot("20h_claws");
		check("the claws hurt (" + (hp - health()) + ")", health() < hp - 4f);

		server(p -> maxOut(p, PantherAbilities.PATH));
		refill();
		target(-6);
		view(CameraType.THIRD_PERSON_BACK, 180, -5);
		hp = health();
		tap(InputConstants.KEY_V, 5);
		shot("20i_pounce");
		ctx.waitTicks(20);
		check("the pounce lands on its prey (" + (hp - health()) + ")", health() < hp && playerZ() < -2);
		clearTargets();

		// Off a wall, in the air.
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:stone");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, -60);
		command("tp @a 60.5 " + (y + 1) + " -0.68 180 -60");
		tap(InputConstants.KEY_V, 5);
		double first = playerY();
		ctx.waitTicks(16);
		double low = playerY();
		tap(InputConstants.KEY_V, 5);
		check("leaps again from a wall (" + first + ", " + low + ", " + playerY() + ")", playerY() > low + 0.8);
		command("fill 58 " + y + " -2 63 " + (y + 9) + " -2 minecraft:air");
		ctx.waitTicks(20);

		refill();
		target(-12);
		command("fill 58 " + y + " -8 63 " + (y + 3) + " -8 minecraft:stone");
		command("time set midnight");
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(InputConstants.KEY_Z, 10);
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
		tap(InputConstants.KEY_R, 4);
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
		tap(InputConstants.KEY_G, 5);
		check("with other powers too, the suit answers first", health() < hp);
		check("a soldier's strength is not added twice", test(p -> p.getSpeed() < 0.13));
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		});
		ctx.waitTicks(12);
		check("taken off, the suit keeps nothing", kinetic() == 0f && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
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

	private void key(int code, int ticks) {
		ctx.getInput().holdKey(code);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(code);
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
		check("the spider makes a Spider-Man", test(p -> HeroPowers.has(p, SpiderAbilities.PATH) && !p.getMainHandItem().is(Phase3Items.SPIDER_JAR)));
		check("stronger and faster", test(p -> p.getSpeed() > 0.11 && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 3.5));
		server(p -> p.removeAllEffects());
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot("30a_skills_spider");
		ctx.setScreen(() -> null);

		// No webs without something to shoot them.
		target(-7);
		view(CameraType.FIRST_PERSON, 180, 2);
		tap(InputConstants.KEY_R, 5);
		check("no web without shooters", !webbed());
		server(p -> p.getInventory().add(new ItemStack(Phase3Items.WEB_SHOOTERS)));
		ctx.waitTicks(4);
		float hp = health();
		tap(InputConstants.KEY_R, 2);
		shot("30b_web_shot");
		ctx.waitTicks(16); // the red of the blow would hide the webs
		shot("30c_webbed");
		check("the web binds and barely hurts (" + (hp - health()) + ")", webbed() && hp - health() > 0 && hp - health() < 4);
		check("a bound golem cannot walk", test(p -> golemOf(p).hasEffect(MobEffects.SLOWNESS) && golemOf(p).getSpeed() < 0.01));
		ctx.waitTicks(80);
		check("and is free after a while", !webbed() && !test(p -> golemOf(p).hasEffect(MobEffects.SLOWNESS)));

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
		tap(InputConstants.KEY_G, 14);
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
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(6);
		check("walking against a wall is not climbing", grip() == 0 && playerY() < y + 0.1);
		key(InputConstants.KEY_SPACE, 2);
		ctx.waitTicks(22);
		double high = playerY();
		check("climbs (" + (high - y) + ")", grip() == 1 && high > y + 3);
		shot("31a_climbing");
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		ctx.waitTicks(10);
		double still = playerY();
		ctx.waitTicks(100); // past what a server allows to somebody who floats
		check("holds still up there (" + (playerY() - still) + ")", Math.abs(playerY() - still) < 0.01 && grip() == 1);
		check("the server knows", test(p -> WallCrawl.grip(p) == WallCrawl.WALL && p.fallDistance == 0));
		key(InputConstants.KEY_LSHIFT, 8);
		check("sneaking goes down", playerY() < still - 0.8);
		ctx.waitTicks(3);

		// Up to the ceiling, then along it.
		key(InputConstants.KEY_W, 60);
		check("up to the ceiling (" + (playerY() - y) + ")", playerY() > y + 9.9);
		look(CameraType.THIRD_PERSON_BACK, 180, 10);
		double from = playerZ();
		ctx.getInput().holdKey(InputConstants.KEY_S);
		for (int i = 0; i < 30; i++) {
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseKey(InputConstants.KEY_S);
		ctx.waitTicks(10);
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
		ctx.getInput().holdKey(InputConstants.KEY_V);
		ctx.waitTicks(40);
		check("let down head first (" + (playerY() - y) + ")", grip() == 3 && playerY() < y + 9 && playerY() > y + 5 && test(p -> WallCrawl.grip(p) == 3));
		shot("31e_head_down");
		key(InputConstants.KEY_LSHIFT, 12);
		shot("31f_head_down_lower");
		key(InputConstants.KEY_SPACE, 12);
		check("climbing turns one over", grip() == 0);
		shot("31g_upright_again");
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		ctx.waitTicks(40);
		command("tp @a 60.5 " + (y + 9) + " 2.5 180 -80");
		ctx.getInput().holdKey(InputConstants.KEY_SPACE);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(InputConstants.KEY_SPACE);
		ctx.waitTicks(40);
		command("fill 58 " + (y + 2) + " 1 63 " + (y + 2) + " 5 minecraft:oak_planks");
		command("tp @a 60.5 " + y + " 2.5 180 -80");
		look(CameraType.THIRD_PERSON_BACK, 180, -80);
		key(InputConstants.KEY_SPACE, 8);
		check("sticks to a ceiling one jumps at", grip() == 2);
		float own = ownHealth();
		key(InputConstants.KEY_LSHIFT, 3);
		ctx.waitTicks(40);
		check("lets go, lands unhurt", grip() == 0 && playerY() < y + 0.1 && ownHealth() >= own);

		// Leaps off a wall.
		command("tp @a 60.5 " + (y + 4) + " -2.68 180 0");
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.waitTicks(8);
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		check("holds on from a fall", grip() == 1);
		look(CameraType.THIRD_PERSON_BACK, 0, 0);
		double before = playerY();
		key(InputConstants.KEY_SPACE, 2);
		ctx.waitTicks(4);
		check("leaps off the wall (" + (playerZ() + 2.7) + ", " + (playerY() - before) + ")", grip() == 0 && playerZ() > -1.5 && playerY() > before + 0.8);
		ctx.waitTicks(30);
		command("fill 56 " + y + " -4 65 " + (y + 12) + " 6 minecraft:air");
		ctx.waitTicks(10);

		// Swinging between two rows of towers.
		for (int z = -20; z >= -120; z -= 20) command("fill 58 " + (y + 24) + " " + z + " 63 " + (y + 26) + " " + z + " minecraft:stone_bricks");
		view(CameraType.THIRD_PERSON_BACK, 180, -35);
		refill();
		command("tp @a 60.5 " + (y + 6) + " 0.5 180 -35");
		ctx.waitTicks(2);
		ctx.getInput().holdKey(InputConstants.KEY_W);
		ctx.getInput().holdKey(InputConstants.KEY_V);
		ctx.waitTicks(4);
		check("hangs from a web", test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		double fastest = 0, lowest = 99, last = playerZ();
		StringBuilder path = new StringBuilder();
		for (int i = 0; i < 26; i++) {
			ctx.waitTicks(1);
			double z = playerZ();
			fastest = Math.max(fastest, last - z);
			last = z;
			lowest = Math.min(lowest, playerY() - y);
			if (i % 4 == 0) path.append(String.format(java.util.Locale.ROOT, " (%.1f %.1f)", z, playerY() - y));
			if (i == 8) shot("32a_swing");
			if (i == 18) shot("32b_swing_up");
		}
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		ctx.waitTicks(3);
		McuMod.LOGGER.info("[check] note: swing z,y{} fastest {} lowest {}", path, fastest, lowest);
		check("swings ahead (" + playerZ() + ")", playerZ() < -12 && fastest > 0.6 && lowest > 0.5);
		check("the line is gone once released", !test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		double released = playerZ();
		ctx.waitTicks(8);
		check("carried on by its speed (" + (released - playerZ()) + " in 8 ticks)", released - playerZ() > 4);
		McuMod.LOGGER.info("[check] note: second web asked at {} {}", playerZ(), playerY() - y);
		ctx.getInput().holdKey(InputConstants.KEY_V);
		ctx.waitTicks(3);
		McuMod.LOGGER.info("[check] note: {}", test(p -> p.hasAttached(McuAttachments.WEB_LINE)) ? "hangs" : "no line");
		ctx.waitTicks(11);
		shot("32c_second_web");
		check("a second web in flight (" + playerZ() + ")", test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		ctx.getInput().releaseKey(InputConstants.KEY_W);
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		own = ownHealth();
		ctx.waitTicks(60);
		check("lands unhurt", ownHealth() >= own && playerY() < y + 0.1);
		check("the ground stops it as it does anybody", ctx.computeOnClient(mc -> !mc.player.shouldDiscardFriction()));

		// A pendulum nobody pushes, seen from the side.
		command("tp @a 60.5 " + (y + 12) + " -29.5 180 0");
		look(CameraType.THIRD_PERSON_BACK, 180, 0);
		command("tp @a 60.5 " + (y + 12) + " -29.5 180 0");
		refill();
		ctx.waitTicks(1);
		ctx.getInput().holdKey(InputConstants.KEY_V);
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
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		McuMod.LOGGER.info("[check] note: pendulum z,y{}", arc);
		check("swings to the other side and back (" + furthest + ", " + back + ")", furthest < -44 && back > furthest + 8);
		ctx.waitTicks(40);
		check("landed unhurt after it", ctx.computeOnClient(mc -> mc.player.onGround() && mc.player.getHealth() >= whole));

		// Hanging still, as long as one likes.
		command("tp @a 60.5 " + y + " -18.5 180 -80");
		view(CameraType.THIRD_PERSON_BACK, 180, -80);
		command("tp @a 60.5 " + y + " -18.5 180 -80");
		refill();
		ctx.waitTicks(3);
		ctx.getInput().holdKey(InputConstants.KEY_V);
		key(InputConstants.KEY_SPACE, 40);
		double hung = playerY();
		ctx.waitTicks(110);
		check("climbs the line and hangs there (" + (hung - y) + ", " + (playerY() - y) + ")", playerY() > y + 4 && test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		look(CameraType.FIRST_PERSON, 180, -40);
		shot("32d_first_person");
		look(CameraType.THIRD_PERSON_BACK, 90, 5);
		ctx.waitTicks(10);
		key(InputConstants.KEY_LSHIFT, 25);
		ctx.waitTicks(10);
		shot("32e_upside_down");
		check("going down turns one head down", grip() == 3);
		command("fill 58 " + (y + 24) + " -20 63 " + (y + 26) + " -20 minecraft:air");
		ctx.waitTicks(6);
		check("falls when what held it is gone", !test(p -> p.hasAttached(McuAttachments.WEB_LINE)));
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		ctx.waitTicks(40);
		for (int z = -40; z >= -120; z -= 20) command("fill 58 " + (y + 24) + " " + z + " 63 " + (y + 26) + " " + z + " minecraft:air");
		command("tp @a 60.5 " + y + " 0.5 180 -35");
		refill();
		ctx.waitTicks(3);
		tap(InputConstants.KEY_V, 4);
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
		tap(InputConstants.KEY_Z, 5);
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

		// Two heroes at once: the panther keeps the keys it had.
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			HeroPowers.grantPath(p, PantherAbilities.PATH);
		});
		ctx.waitTicks(12);
		check("both bodies do not add up", test(p -> p.getSpeed() < 0.125));
		check("the panther keeps V, the webs keep R", test(p -> now(p, com.mcumod.core.abilities.ActionSlot.UTILITY).equals("panther_pounce")
				&& now(p, com.mcumod.core.abilities.ActionSlot.PRIMARY).equals("web_shot")));
		wear(Phase3Suits.SPIDER_MAN);
		check("in the suit it is Spider-Man's", test(p -> now(p, com.mcumod.core.abilities.ActionSlot.UTILITY).equals("web_swing")));
		finish();
	}

	private static String now(net.minecraft.server.level.ServerPlayer p, com.mcumod.core.abilities.ActionSlot slot) {
		return com.mcumod.core.McuCore.INPUT_ROUTER.resolve(new PlayerCaster(p), slot).map(g -> g.ability().path()).orElse("");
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
}
