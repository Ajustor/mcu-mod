package com.mcumod.gametest;

import com.mcumod.client.gui.SkillScreen;
import com.mcumod.client.render.skull.RedFaceLayer;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.skull.RedFace;
import com.mcumod.phases.skull.SkullAttachments;
import com.mcumod.phases.skull.SkullModule;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.skull.SkullPathRules;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.item.StoryItems;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The super-soldiers of the flawed serum: how one becomes one and stops being one, their face, their pistol and their two ways. */
final class SkullPathScenes extends HydraFights {

	private SkullPathScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, SkullPathScenes::new, SkullPathScenes::skull, SkullPathScenes::again);
	}

	private void skull() {
		left();
		drink();
		tree();
		face();
		volley();
		marks();
		beam();
		surge();
		commander();
		livingWeapon();
		nothingLeft();
	}

	// ------------------------------------------------------------------------------------------------ tools

	private List<? extends Mob> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float life() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	private void dummy(double x, double z) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500},{id:\"minecraft:armor\",base:0}]}");
		ctx.waitTicks(3);
	}

	private void alone() {
		command("kill @e[type=!player]");
		ctx.waitTicks(25);
	}

	private void ready() {
		refill();
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(2);
	}

	private int rank(String skill) {
		return sp.getServer().computeOnServer(s -> HeroPowers.rank(s.getPlayerList().getPlayers().getFirst(), skill));
	}

	private int points() {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()).points(Serum.PATH));
	}

	private int charges() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrElse(SkullAttachments.CHARGES, SkullPathRules.Charge.NONE).count());
	}

	private float energy() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.STAMINA));
	}

	private void hold(Item item) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item)));
		ctx.waitTicks(4);
	}

	/** Of the last level with that serum, with every skill of that way, or of none. */
	private void become(Serum serum, String way) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.inject(p, serum);
			HeroPowers.addXp(p, Serum.PATH, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p);
			if (way != null) progress = progress.buy(SkillTree.get(way));
			for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(Serum.PATH)) if (node.branch() == null || node.branch().equals(way)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
			if (serum == Serum.FLAWED) p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(StoryItems.SKULL_PISTOL));
		});
		ctx.waitTicks(20);
		ready();
	}

	/** To the last drop. */
	private void drinkIt() {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(6);
	}

	// ------------------------------------------------------------------------------------------------ how one gets it

	private void fall() {
		server(p -> {
			RedSkull boss = new RedSkull(StoryEntities.RED_SKULL, p.level());
			boss.snapTo(60.5, y, -6.5, 0, 0);
			p.level().addFreshEntity(boss);
			boss.die(p.damageSources().playerAttack(p));
			boss.discard();
		});
		ctx.waitTicks(4);
	}

	private void left() {
		clear();
		view(CameraType.FIRST_PERSON, 180, 0);
		fall();
		check("beaten, he leaves his serum", carried(SkullModule.FLAWED_SERUM) == 1);
		fall();
		check("one, however often he falls", carried(SkullModule.FLAWED_SERUM) == 1);
		alone();
	}

	private void drink() {
		// Somebody who has gone a long way as Captain America.
		become(Serum.ERSKINE, SoldierTactics.RAMPART);
		float hearts = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMaxHealth());
		check("Captain America, with nothing of the Red Skull", rank("shield_throw_basic") == 1 && rank(SoldierTactics.RAMPART) == 1 && rank("skull_volley") == 0 && !test(RedFace::shows));
		int left = points();
		hold(SkullModule.FLAWED_SERUM);
		ctx.waitTicks(20);
		shot("k01_serum");
		drinkIt();
		check("drunk, one is a Red Skull", test(p -> HeroPowers.has(p, Serum.FLAWED) && !HeroPowers.has(p, Serum.ERSKINE)) && carried(SkullModule.FLAWED_SERUM) == 0);
		check("the level stays and the points come back (" + left + ", then " + points() + ")", points() == HeroProgress.MAX_LEVEL && test(p -> HeroPowers.progress(p).level(Serum.PATH) == HeroProgress.MAX_LEVEL && HeroPowers.progress(p).branch(Serum.PATH) == null));
		check("with a pistol to use it with", carried(StoryItems.SKULL_PISTOL) == 1);
		ctx.waitTicks(4);
		shot("k02_told");
		check("the body is the same but for what was bought (" + hearts + ")", test(p -> p.getMaxHealth() == 24 && p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(com.mcumod.McuMod.id("super_soldier"))));

		hold(SkullModule.FLAWED_SERUM);
		drinkIt();
		check("nobody drinks it twice", carried(SkullModule.FLAWED_SERUM) == 1);

		// A shield is a shield.
		alone();
		dummy(60.5, -3.5);
		view(CameraType.FIRST_PERSON, 180, 5);
		hold(Phase1Items.VIBRANIUM_SHIELD);
		tap(Keys.SECONDARY, 8);
		check("no slam", life() == 500);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(10);
		check("a shield still guards", soon(40, () -> test(LivingEntity::isBlocking)));
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(6);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(4); // on purpose: the shield must not leave
		check("and does not fly", holds(Phase1Items.VIBRANIUM_SHIELD) && life() == 500);

		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(SkullPath.COMMANDER))));
		hold(Phase1Items.SUPER_SOLDIER_SERUM);
		drinkIt();
		check("the other serum does the reverse", test(p -> HeroPowers.has(p, Serum.ERSKINE)) && points() == HeroProgress.MAX_LEVEL && rank("shield_throw_basic") == 1 && rank(SkullPath.COMMANDER) == 0);
		ctx.waitTicks(4);
		check("and the face is back", soon(40, () -> !test(p -> p.hasAttached(SkullAttachments.FACE))));

		// Somebody else altogether, then somebody who cannot.
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
		});
		hold(SkullModule.FLAWED_SERUM);
		drinkIt();
		check("it opens the path to whoever had none", test(p -> HeroPowers.has(p, Serum.FLAWED)) && points() == 1 && rank("skull_volley") == 1);
		check("no second pistol", carried(StoryItems.SKULL_PISTOL) == 0);
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "hulk");
		});
		hold(SkullModule.FLAWED_SERUM);
		drinkIt();
		check("nothing for whoever carries gamma rays", carried(SkullModule.FLAWED_SERUM) == 1 && !test(p -> HeroPowers.has(p, Serum.PATH)));
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW.inject(Serum.FLAWED));
			StartingPower.give(p, SoldierAbilities.PATH);
		});
		check("a kit of Captain America makes a Captain America", test(p -> HeroPowers.has(p, Serum.ERSKINE)));
	}

	// ------------------------------------------------------------------------------------------------ the screen

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	private void open() {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(Serum.PATH);
			return screen;
		});
		ctx.waitTicks(4);
	}

	private void tree() {
		become(Serum.FLAWED, SkullPath.COMMANDER);
		check("a commander has nothing of the rest", rank("skull_spoils") == 1 && rank("skull_voice") == 3 && rank("skull_overflow") == 0 && rank("shield_slam") == 0 && points() == 2);
		List<String> wrong = SkillMapScenes.crossed("red_skull", HeroProgress.NEW.inject(Serum.FLAWED).tree(Serum.PATH));
		check("no link goes through another skill " + wrong, wrong.isEmpty());
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		open();
		hover(s -> s.centre("skull_order"));
		shot("k03_tree");
		click(s -> s.centre("soldier_charge"), 0);
		shot("k03_tree_charge");
		click(s -> s.centre("skull_beam"), 0);
		shot("k03_tree_beam");
		ctx.setScreen(() -> null);
		for (Item item : List.of(SkullModule.FLAWED_SERUM, Phase1Items.SUPER_SOLDIER_SERUM)) hold(item);
		ctx.getInput().resizeWindow(640, 480);
		ctx.waitTicks(4);
		open();
		shot("k03_tree_small");
		click(s -> s.centre("skull_marks"), 0);
		shot("k03_tree_small_words");
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
	}

	// ------------------------------------------------------------------------------------------------ the face

	/** What is drawn of the player for everybody. */
	private boolean seen() {
		return ctx.computeOnClient(mc -> {
			AbstractClientPlayer player = mc.player;
			var state = (AvatarRenderState) mc.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1f);
			return state.getDataOrDefault(RedFaceLayer.SHOWN, false);
		});
	}

	private void face() {
		become(Serum.FLAWED, SkullPath.COMMANDER);
		command("time set 6000");
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		check("a red face", test(RedFace::shows) && seen());
		FixedCamera.place(ctx, new Vec3(60.9, y + 1.75, -1.1), new Vec3(60.5, y + 1.55, 0.5), 60);
		shot("k04_face");
		FixedCamera.place(ctx, new Vec3(62.2, y + 1.8, 0.1), new Vec3(60.5, y + 1.5, 0.5), 60);
		shot("k04_face_side");
		tap(Keys.HELMET, 6);
		check("the mask is on", !test(RedFace::shows) && !seen());
		shot("k04_masked");
		FixedCamera.leave(ctx);
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		ctx.waitTicks(6);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		check("still on after a death", soon(40, () -> test(p -> HeroPowers.has(p, Serum.FLAWED) && !RedFace.shows(p))));
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.HELMET, 6);
		check("and off again", within(40, RedFace::shows));
		ctx.waitTicks(4);
		check("for everybody", soon(40, () -> seen()));

		FixedCamera.place(ctx, new Vec3(61.6, y + 1.8, -1.6), new Vec3(60.5, y + 1.3, 0.5), 60);
		server(p -> p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET)));
		ctx.waitTicks(6);
		shot("k04_face_iron_helmet");
		check("under an ordinary helmet, open in front", seen());
		server(p -> dress(p, Costumes.CAPTAIN_AMERICA));
		ctx.waitTicks(6);
		check("under a cowl, which leaves the mouth bare", soon(40, () -> seen()));
		shot("k04_face_costume");
		server(p -> dress(p, com.mcumod.phases.phase1.item.Phase1Suits.MARK_III));
		ctx.waitTicks(30);
		shot("k04_face_suit_shut");
		check("not under a closed helmet", !seen());
		tap(Keys.HELMET, 24);
		shot("k04_face_suit_open");
		check("but under an open one", seen() && test(RedFace::shows));
		tap(Keys.HELMET, 24);
		server(p -> {
			for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) p.setItemSlot(slot, ItemStack.EMPTY);
			p.setAttached(McuAttachments.SUIT_LOCK, com.mcumod.core.attachment.SuitLock.NONE);
			p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.INVISIBILITY, 200));
		});
		ctx.waitTicks(10);
		shot("k04_face_invisible");
		server(p -> p.removeAllEffects());
		FixedCamera.leave(ctx);

		// The doubles of Loki.
		server(p -> HeroPowers.grantPath(p, LokiPath.PATH));
		hold(null);
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		tap(Keys.SECONDARY, 30);
		check("a double has the same face", test(p -> WalkingDouble.of(p).size() == 1 && RedFace.shows(WalkingDouble.of(p).getFirst())));
		shot("k04_double");
		server(p -> WalkingDouble.of(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().magic(), 1)));
		ctx.waitTicks(14);
	}

	// ------------------------------------------------------------------------------------------------ the pistol

	private void volley() {
		become(Serum.FLAWED, SkullPath.COMMANDER);
		alone();
		// Bare of what changes the numbers: a hand that is not steady yet, and nobody to lead.
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec(Serum.PATH)));
		dummy(60.5, -3.5);
		view(CameraType.FIRST_PERSON, 180, 8);
		ready();
		tap(Keys.PRIMARY, 1);
		within(40, p -> husks(p).getFirst().getHealth() < 500);
		ctx.waitTicks(16);
		float each = damageOf(SkullPathRules.BOLT);
		check("three bolts (" + (500 - life()) + " for " + each + " each)", Math.abs(500 - life() - 3 * each) < 0.6);
		become(Serum.FLAWED, null);
		alone();
		dummy(60.5, -8.5);
		each = damageOf(SkullPathRules.BOLT);
		float before = life();
		view(CameraType.FIRST_PERSON, 180, 3);
		FixedCamera.place(ctx, new Vec3(65.5, y + 2.4, 1.2), new Vec3(60.5, y + 1.1, -4), 70);
		Film film = Film.start(ctx, "volley").roll(4);
		ctx.getInput().holdKey(Keys.PRIMARY);
		film.roll(1);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		film.roll(4);
		shot("k05_volley");
		film.roll(18).stop();
		FixedCamera.leave(ctx);
		check("four for a steady hand (" + (before - life()) + ")", Math.abs(before - life() - 4 * each) < 0.6);
		check("no block is harmed", test(p -> p.level().getBlockState(net.minecraft.core.BlockPos.containing(60.5, y - 1, -8.5)).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)));

		// In the other hand, and in none.
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(StoryItems.SKULL_PISTOL));
		});
		ctx.waitTicks(4);
		ready();
		before = life();
		tap(Keys.PRIMARY, 24);
		check("from the other hand too", life() < before);
		server(p -> p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY));
		ctx.waitTicks(4);
		ready();
		before = life();
		tap(Keys.PRIMARY, 12);
		tap(Keys.SECONDARY, 40);
		check("nothing without the pistol", life() == before);
	}

	/** With what the level of the player adds. */
	private float damageOf(float base) {
		return sp.getServer().computeOnServer(s -> HeroPowers.damage(s.getPlayerList().getPlayers().getFirst(), Serum.PATH, base));
	}

	private void marks() {
		become(Serum.FLAWED, null);
		alone();
		dummy(60.5, -8.5);
		dummy(61.5, -9.5);
		dummy(60.5, -20.5);
		// Looks at the ground between the first two.
		view(CameraType.FIRST_PERSON, 180, 10);
		FixedCamera.place(ctx, new Vec3(67.5, y + 4.6, -1.5), new Vec3(60.5, y + 0.6, -8), 65);
		Film film = Film.start(ctx, "marks").roll(4);
		ctx.getInput().holdKey(Keys.SECONDARY);
		film.roll(1);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		film.roll(17);
		shot("k06_marks");
		check("nothing yet", life() == 1500);
		film.roll(9);
		shot("k06_burst");
		film.roll(20).stop();
		FixedCamera.leave(ctx);
		float each = damageOf(SkullPathRules.BURST);
		check("once each, whoever stands there (" + (1500 - life()) + " for " + each + ")", Math.abs(1500 - life() - 2 * each) < 0.6);
	}

	private void beam() {
		become(Serum.FLAWED, null);
		alone();
		dummy(60.5, -8.5);
		dummy(60.5, -11.5);
		view(CameraType.FIRST_PERSON, 180, 2);
		ready();
		FixedCamera.place(ctx, new Vec3(66.5, y + 2.8, 2), new Vec3(60.5, y + 1.1, -4.5), 70);
		Film film = Film.start(ctx, "beam").roll(4);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		film.roll(30);
		shot("k07_beam");
		check("the first one stops it (" + life() + ")", life() < 1000 && test(p -> husks(p).stream().filter(h -> h.getHealth() < 500).count() == 1));
		film.roll(50).stop();
		check("three seconds, no more", test(p -> !p.hasAttached(SkullAttachments.RAY)));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		FixedCamera.leave(ctx);
		float done = 1000 - life();
		check("(" + done + ") in all", done > 20 && done < 80);

		// Slower than the eyes, and never through a wall.
		alone();
		ready();
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(16);
		command("tp @a 60.5 " + y + " 0.5 270 0");
		ctx.waitTicks(6);
		double off = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			var ray = p.getAttached(SkullAttachments.RAY);
			return ray == null ? -1 : Math.toDegrees(Math.acos(Math.clamp(ray.way().dot(p.getLookAngle()), -1, 1)));
		});
		check("it lags behind the eyes (" + off + ")", off > 40 && off < 89);
		shot("k07_beam_turns");
		ctx.waitTicks(3);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(4);
		check("let go, it is over", soon(40, () -> test(p -> !p.hasAttached(SkullAttachments.RAY))));
		dummy(60.5, -8.5);
		command("fill 58 " + y + " -4 63 " + (y + 3) + " -4 minecraft:glass");
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(30); // on purpose: the ray would have hurt by then
		check("a wall stops it", life() == 500 && test(p -> p.getAttached(SkullAttachments.RAY).length() < 5));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(4);
		command("fill 58 " + y + " -4 63 " + (y + 3) + " -4 minecraft:air");
	}

	private void surge() {
		become(Serum.FLAWED, null);
		alone();
		dummy(60.5, -5.5);
		server(p -> husks(p).forEach(h -> h.setItemSlot(EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE))));
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		FixedCamera.place(ctx, new Vec3(67.5, y + 2.6, -2.5), new Vec3(60.5, y + 1, -4), 70);
		Film film = Film.start(ctx, "surge").roll(3);
		ctx.getInput().holdKey(Keys.UTILITY);
		film.roll(7);
		shot("k08_surge");
		film.roll(8);
		ctx.getInput().releaseKey(Keys.UTILITY);
		film.roll(14).stop();
		FixedCamera.leave(ctx);
		float once = damageOf(SkullPathRules.SURGE), done = 500 - life();
		check("a blow of energy, armour or not (" + done + " for " + once + ")", done >= once - 0.1 && Math.abs(done / once - Math.round(done / once)) < 0.05);
	}

	// ------------------------------------------------------------------------------------------------ the two ways

	private float struckBy(LivingEntity[] pair, float damage) {
		float before = pair[1].getHealth();
		pair[1].hurtServer((net.minecraft.server.level.ServerLevel) pair[1].level(), pair[0].damageSources().mobAttack(pair[0]), damage);
		return before - pair[1].getHealth();
	}

	private List<? extends Wolf> wolves(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive);
	}

	/** Ten points of the teeth of a wolf that is ours. */
	private float bite() {
		ctx.waitTicks(25);
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return struckBy(new LivingEntity[]{wolves(p).getFirst(), husks(p).getFirst()}, 10);
		});
	}

	private void commander() {
		become(Serum.FLAWED, SkullPath.COMMANDER);
		alone();
		dummy(60.5, -9.5);
		command("summon minecraft:wolf 62.5 " + y + " -1.5 {NoAI:1b,PersistenceRequired:1b}");
		ctx.waitTicks(3);
		float stray = bite();
		server(p -> wolves(p).forEach(w -> w.tame(p)));
		float ours = bite();
		check("friends strike harder (" + stray + ", " + ours + ")", Math.abs(stray - 10) < 0.1 && Math.abs(ours - 11) < 0.1);
		command("tp @a 60.5 " + y + " 30.5 180 0");
		float far = bite();
		check("not too far away (" + far + ")", Math.abs(far - 10) < 0.1);

		server(p -> wolves(p).forEach(w -> w.setNoAi(false)));
		view(CameraType.FIRST_PERSON, 180, 3);
		ready();
		server(p -> wolves(p).forEach(w -> w.setTarget(null)));
		FixedCamera.place(ctx, new Vec3(66.5, y + 3.4, 3.5), new Vec3(60.5, y + 1, -4), 70);
		Film film = Film.start(ctx, "order").roll(3);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6));
		film.roll(1);
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_6));
		film.roll(7);
		shot("k09_order");
		check("whoever is aimed at is seen by all", test(p -> husks(p).getFirst().hasEffect(MobEffects.GLOWING)));
		check("a wolf goes for them", within(20, p -> wolves(p).getFirst().getTarget() == husks(p).getFirst()));
		film.roll(40).stop();
		FixedCamera.leave(ctx);
		server(p -> wolves(p).forEach(w -> w.setNoAi(true)));
		float ordered = bite();
		check("and strikes harder still (" + ordered + ")", Math.abs(ordered - 12) < 0.1);
		// Blood of the enemy.
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.STAMINA, -60)));
		float before = energy();
		server(p -> husks(p).getFirst().hurtServer(p.level(), p.damageSources().mobAttack(wolves(p).getFirst()), 100000));
		float after = energy();
		check("somebody falls: it gives heart (" + (after - before) + ")", Math.abs(after - before - SkullPathRules.SPOILS) < 1.5);
		ctx.waitTicks(130);
		dummy(60.5, -9.5);
		float over = bite();
		check("the order is over (" + over + ")", Math.abs(over - 11) < 0.1 && test(p -> p.getAttachedOrElse(SkullAttachments.FACE, false)));

		// Whoever obeys through the stone, a creature that would never have thought of it.
		command("summon minecraft:zombie 58.5 " + y + " -1.5 {PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
		ctx.waitTicks(2);
		server(p -> p.level().getEntities(EntityTypes.ZOMBIE, LivingEntity::isAlive).forEach(z -> com.mcumod.phases.phase2.stone.MindControl.sway(z, p, 1200)));
		view(CameraType.FIRST_PERSON, 180, 3);
		ready();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		check("whoever obeys goes for them too", within(20, p -> p.level().getEntities(EntityTypes.ZOMBIE, LivingEntity::isAlive).stream().allMatch(z -> z.getTarget() == husks(p).getFirst())));
		ctx.waitTicks(200);
		alone();
	}

	/** One blow of the player, big enough to be counted. */
	private float blow() {
		ctx.waitTicks(12);
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			LivingEntity husk = husks(p).getFirst();
			float before = husk.getHealth();
			husk.hurtServer(p.level(), p.damageSources().playerAttack(p), 10);
			return before - husk.getHealth();
		});
	}

	private void livingWeapon() {
		become(Serum.FLAWED, SkullPath.LIVING_WEAPON);
		alone();
		dummy(60.5, -2.5);
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 6);
		check("nothing to let out yet", life() == 500);
		float first = blow();
		check("a blow charges one", charges() == 1);
		float last = 0;
		for (int i = 0; i < 6; i++) last = blow();
		check("up to five, each worth something (" + first + ", then " + last + ")", charges() == 5 && Math.abs(first - 10) < 0.1 && Math.abs(last - 12) < 0.1);

		// Full: the ray goes through, for half of what it costs.
		dummy(60.5, -6.5);
		ready();
		float full = energy();
		view(CameraType.FIRST_PERSON, 180, 5);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(24);
		shot("k10_beam_through");
		check("it goes through (" + (full - energy()) + " stamina)", test(p -> husks(p).stream().allMatch(h -> h.getHealth() < 500)));
		check("and costs half", full - energy() < 20);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(4); // on purpose: none must be lost

		check("still full", charges() == 5);
		dummy(63.5, 1.5);
		ready();
		float before = life();
		FixedCamera.place(ctx, new Vec3(66, y + 4.4, 5.5), new Vec3(60.5, y + 1, 0), 70);
		Film film = Film.start(ctx, "overflow").roll(5);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6));
		film.roll(1);
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_6));
		film.roll(5);
		shot("k11_overflow");
		film.roll(22).stop();
		FixedCamera.leave(ctx);
		float each = damageOf(SkullPathRules.overflowDamage(5)) * SkullPathRules.charged(5);
		check("all around (" + (before - life()) + " for " + each + ")", Math.abs(before - life() - 2 * each) < 1);
		check("three charges stay", charges() == 3);
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		ctx.waitTicks(4);
		check("lost once the fight is over", soon(40, () -> charges() == 0 && test(p -> !p.hasAttached(SkullAttachments.CHARGES))));
		alone();
	}

	// ------------------------------------------------------------------------------------------------ nothing stays

	private boolean clean() {
		return test(p -> !p.hasAttached(SkullAttachments.CHARGES) && !p.hasAttached(SkullAttachments.RAY));
	}

	private void busy() {
		view(CameraType.FIRST_PERSON, 180, 5);
		dummy(60.5, -2.5);
		blow();
		ready();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(16);
		check("a ray and a charge", soon(40, () -> !clean() && charges() > 0 && test(p -> p.hasAttached(SkullAttachments.RAY))));
	}

	private void nothingLeft() {
		become(Serum.FLAWED, SkullPath.LIVING_WEAPON);
		busy();
		command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("in another world, neither", clean());
		check("but the same face", test(RedFace::shows) && seen());
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 0");
		ctx.waitTicks(20);
		alone();
		busy();
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		ctx.waitTicks(4);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("dead, neither", clean());
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		check("nor once back, still a Red Skull", soon(40, () -> clean() && test(p -> HeroPowers.has(p, Serum.FLAWED) && RedFace.shows(p)) && rank(SkullPath.LIVING_WEAPON) == 1));
		alone();
		become(Serum.FLAWED, SkullPath.LIVING_WEAPON);
		busy();
		hold(Phase1Items.SUPER_SOLDIER_SERUM);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("the ray stops without the pistol", within(4, p -> !p.hasAttached(SkullAttachments.RAY)));
		drinkIt();
		check("the other serum takes the charges away", clean() && test(p -> HeroPowers.has(p, Serum.ERSKINE)));
		alone();
		// Somebody who beat him before he had any on him, and is of the flawed serum by other means.
		server(p -> {
			reset(p);
			HeroPowers.inject(p, Serum.FLAWED);
			p.setAttached(McuAttachments.STORY, new StoryProgress(Map.of("defeat:mcu:red_skull", 1), Set.of(), Map.of(), false));
		});
		ctx.waitTicks(4);
	}

	private void again() {
		ctx.waitTicks(20);
		check("saved: still a Red Skull, red face and all", soon(40, () -> test(p -> HeroPowers.has(p, Serum.FLAWED) && RedFace.shows(p)) && seen()));
		check("whoever had beaten him finds a serum", carried(SkullModule.FLAWED_SERUM) == 1);
		check("once", test(p -> com.mcumod.phases.story.Stories.progress(p).deed("given:mcu:flawed_serum") == 1));
		check("and nothing else", clean());
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		ctx.waitTicks(4);
		check("without the path, no red face", soon(40, () -> test(p -> !p.hasAttached(SkullAttachments.FACE)) && !seen()));
	}
}
