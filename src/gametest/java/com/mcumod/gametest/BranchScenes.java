package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The two ways each tree parts in: the choice on the skill screen, then what each of them does. {@code MCU_PART}: hulk, soldier, agent, thor or mystic alone. */
class BranchScenes extends HeroScenes {

	BranchScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		String part = System.getenv().getOrDefault("MCU_PART", "");
		if (part.isEmpty() || part.equals("hulk")) {
			experience();
			screen();
			hulk();
		}
		if (part.isEmpty() || part.equals("soldier")) soldier();
		if (part.isEmpty() || part.equals("agent")) agent();
		if (part.isEmpty() || part.equals("thor")) thor();
		if (part.isEmpty() || part.equals("mystic")) mystic();
		clear();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ experience

	private void experience() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			p.setAttached(McuAttachments.WINS, Map.of());
			HeroPowers.grantPath(p, "hulk");
			HeroPowers.grantPath(p, "mystic");
			HeroPowers.addXp(p, "mystic", 100);
			HeroExperience.share(p, 80);
		});
		check("all of it for the main path, half for the other", xp("mystic") == 180 && xp("hulk") == 40);
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("the first win is the business of the story", xp("mystic") == 180);
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("nothing twice in a day", xp("mystic") == 180);
		server(p -> p.setAttached(McuAttachments.WINS, Map.of("mcu:red_skull", p.level().getServer().overworld().getGameTime() - HeroExperience.DAY)));
		server(p -> HeroExperience.won(p, "mcu:red_skull", HeroExperience.BOSS));
		check("but the day after", xp("mystic") == 330 && xp("hulk") == 115);
	}

	private int xp(String path) {
		return sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()).xp(path));
	}

	// ------------------------------------------------------------------------------------------------ the choice

	private void screen() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "hulk");
			HeroPowers.addXp(p, "hulk", HeroProgress.xpForLevel(14));
		});
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		open("hulk");
		hover(s -> s.centre("professor"));
		shot("70_both_open");
		click(s -> s.centre("ravager"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("70_about_to_choose");
		learn();
		check("the ravager is learnt", rank("ravager") == 1);
		click(s -> s.centre("professor"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("70_other_closed");
		learn();
		check("the other way is closed", rank("professor") == 0);
		click(s -> s.centre("rampage"), InputConstants.MOUSE_BUTTON_LEFT);
		learn();
		check("the same way goes on", rank("rampage") == 1);

		server(p -> p.setAttached(McuAttachments.FIGHTING, p.level().getGameTime() + 200));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("no reset in the middle of a fight", rank("ravager") == 1);
		shot("70_no_reset_fighting");
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("a reset opens both ways again", rank("ravager") == 0);
		click(s -> s.centre("professor"), InputConstants.MOUSE_BUTTON_LEFT);
		learn();
		check("and the other can be taken", rank("professor") == 1);
		ctx.getInput().resizeWindow(640, 480);
		ctx.waitTicks(4);
		open("hulk");
		shot("70_small");
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
	}

	private void learn() {
		click(SkillScreen::centreOfLearn, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ Hulk

	private void hulk() {
		become("hulk", "ravager");
		check("the ravager has nothing of the professor", rank("aftershock") == 1 && rank("gamma_wave") == 0);
		transform();
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rage(100);
		ctx.waitTicks(25);
		check("a full gauge strikes harder", test(p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) > 12));

		zombie(-14);
		float hp = zombies();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(InputConstants.KEY_B, 4);
		shot("71_rock_in_the_air");
		ctx.waitTicks(15);
		check("the rock hurts", zombies() < hp);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-3);
		tap(InputConstants.KEY_N, 5);
		shot("71_roar");
		check("the roar weakens", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.hasEffect(MobEffects.WEAKNESS)).size() == 1));

		zombie(-3);
		rage(100);
		hp = zombies();
		double z = playerZ();
		ctx.getInput().holdKey(InputConstants.KEY_H);
		ctx.waitTicks(8);
		shot("71_rampage");
		ctx.waitTicks(24);
		ctx.getInput().releaseKey(InputConstants.KEY_H);
		check("the rampage hurts (" + (hp - zombies()) + ")", hp - zombies() > 20);
		check("and goes forward (" + (z - playerZ()) + ")", z - playerZ() > 1);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rage(100);
		zombie(-10); // out of reach of the first wave
		hp = zombies();
		tap(InputConstants.KEY_G, 4);
		check("the first wave does not get there", zombies() == hp);
		ctx.waitTicks(10);
		shot("71_aftershock");
		check("the second does", zombies() < hp);

		rage(20);
		float before = rage();
		zombie(-3);
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10000)));
		ctx.waitTicks(3);
		check("beating somebody feeds the rage (" + (rage() - before) + ")", rage() - before > 12);
		server(HulkAbilities::calm);
		ctx.waitTicks(40);

		become("hulk", "professor");
		transform();
		check("transformed with 20 rage", transformed());
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		rage(60);
		before = rage();
		ctx.waitTicks(100);
		check("the professor stays himself away from a fight", rage() >= before);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-4);
		server(p -> p.setHealth(10));
		hp = zombies();
		tap(InputConstants.KEY_H, 4);
		shot("72_gamma_wave");
		check("the gamma wave mends him", ownHealth() > 16);
		check("and burns the others", zombies() < hp);
		check("he strikes less hard", test(p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) < 9));
		server(HulkAbilities::calm);
		ctx.waitTicks(40);
	}

	private void transform() {
		int needed = test(p -> HeroPowers.rank(p, HulkAbilities.SELF_CONTROL) > 0) ? 25 : 60;
		rage(needed);
		tap(InputConstants.KEY_Z, 35);
	}

	private void rage(float amount) {
		server(p -> {
			var pool = p.getAttachedOrCreate(McuAttachments.RESOURCES);
			p.setAttached(McuAttachments.RESOURCES, pool.add(HulkAbilities.RAGE, amount - pool.get(HulkAbilities.RAGE)));
		});
	}

	private float rage() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(HulkAbilities.RAGE));
	}

	// ------------------------------------------------------------------------------------------------ Captain America

	private void soldier() {
		command("gamemode survival @a");
		page("soldier", "73_soldier_tree");
		become("soldier", SoldierTactics.RAMPART);
		give(Phase1Items.VIBRANIUM_SHIELD);
		check("three hearts more", test(p -> p.getAttributeValue(Attributes.MAX_HEALTH) == 30));

		// The parry
		view(CameraType.FIRST_PERSON, 180, 5);
		husk(-1.8, 100);
		float hp = zombies();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(3);
		float own = ownHealth();
		server(p -> husks(p).forEach(e -> p.hurtServer(p.level(), p.damageSources().mobAttack(e), 8)));
		ctx.waitTicks(1);
		shot("73_parry");
		check("a perfect parry costs nothing", ownHealth() == own);
		check("and stuns", hasEffect(MobEffects.SLOWNESS));

		// The guard held, an ally hit
		ctx.waitTicks(20); // bonuses are looked at every few ticks only
		check("a rampart walks slower on guard", test(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(McuMod.id("rampart"))));
		command("summon minecraft:wolf 62.5 " + y + " 1.5 {NoAI:1b,PersistenceRequired:1b,Health:40f,attributes:[{id:\"minecraft:max_health\",base:40}]}");
		server(p -> wolves(p).forEach(w -> w.tame(p)));
		server(p -> wolves(p).forEach(w -> w.setHealth(40)));
		ctx.waitTicks(2);
		float wolf = wolf();
		server(p -> husks(p).forEach(e -> wolves(p).forEach(w -> w.hurtServer(p.level(), p.damageSources().mobAttack(e), 8))));
		check("a friend takes half (" + (wolf - wolf()) + ")", Math.abs(wolf - wolf() - 4) < 0.6);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(25);
		wolf = wolf();
		server(p -> husks(p).forEach(e -> wolves(p).forEach(w -> w.hurtServer(p.level(), p.damageSources().mobAttack(e), 8))));
		check("all of it without the guard (" + (wolf - wolf()) + ")", wolf - wolf() > 7);

		// The rally
		server(p -> p.addEffect(new MobEffectInstance(MobEffects.POISON, 400)));
		ctx.waitTicks(2);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(InputConstants.KEY_B, 5);
		shot("73_rally");
		check("the rally strengthens", test(p -> p.hasEffect(MobEffects.RESISTANCE) && p.hasEffect(MobEffects.SPEED) && wolves(p).getFirst().hasEffect(MobEffects.RESISTANCE)));
		check("and heals of poison", test(p -> !p.hasEffect(MobEffects.POISON)));

		// The wall
		refill();
		husk(-6, 100);
		view(CameraType.THIRD_PERSON_BACK, 200, 12);
		command("tp @a 60.5 " + y + " 0.5 180 5");
		ctx.waitTicks(3);
		tap(InputConstants.KEY_N, 8);
		shot("73_hold_the_line");
		own = ownHealth();
		server(p -> husks(p).forEach(e -> p.hurtServer(p.level(), p.damageSources().mobAttack(e), 8)));
		check("nothing comes through the wall", ownHealth() == own);
		command("summon minecraft:arrow 60.5 " + (y + 1.6) + " -5 {Motion:[0.0,0.05,1.6]}");
		ctx.waitTicks(10);
		check("nor an arrow", ownHealth() == own && test(p -> p.level().getEntities(EntityTypes.ARROW, e -> true).isEmpty()));
		view(CameraType.THIRD_PERSON_BACK, 63.5, 135, 10);
		shot("73_wall_from_the_side");
		ctx.waitTicks(100);
		check("the wall goes", test(p -> p.level().getEntities(Phase1Entities.HOLD_THE_LINE, e -> true).isEmpty()));
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		server(p -> husks(p).forEach(e -> p.hurtServer(p.level(), p.damageSources().mobAttack(e), 8)));
		check("and then it hurts again", ownHealth() < own);
		command("kill @e[type=minecraft:wolf]");

		// The other way
		become("soldier", SoldierTactics.SHIELD_MASTER);
		give(Phase1Items.VIBRANIUM_SHIELD);
		check("the shield master has no wall", rank("hold_the_line") == 0 && rank("slam_volley") == 1);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		clear();
		for (int i = 0; i < 3; i++) summonHusk(57.5 + 3 * i, -6 - i % 2, 100);
		ctx.waitTicks(3);
		tap(InputConstants.KEY_G, 6);
		shot("74_volley");
		check("the slam throws the shield", !holds(Phase1Items.VIBRANIUM_SHIELD));
		ctx.waitTicks(60);
		check("which comes back", holds(Phase1Items.VIBRANIUM_SHIELD));
		check("after three of them", sp.getServer().computeOnServer(s -> husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(e -> e.getHealth() < 100).count() == 3));

		refill();
		husk(-3, 100);
		server(p -> husks(p).forEach(e -> e.snapTo(62.2, y, -3)));
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		hp = zombies();
		ctx.getInput().holdKey(InputConstants.KEY_LSHIFT);
		ctx.waitTicks(3);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(1);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.getInput().releaseKey(InputConstants.KEY_LSHIFT);
		ctx.waitTicks(6);
		check("the shield is on its way", !holds(Phase1Items.VIBRANIUM_SHIELD) && zombies() == hp);
		server(p -> husks(p).forEach(e -> e.snapTo(60.5, y, -3)));
		tap(InputConstants.KEY_N, 2);
		shot("74_recall");
		ctx.waitTicks(15);
		check("called back, it strikes on its way (" + (hp - zombies()) + ")", zombies() < hp);
		check("and is caught", holds(Phase1Items.VIBRANIUM_SHIELD));
	}

	private List<? extends Wolf> wolves(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.WOLF, LivingEntity::isAlive);
	}

	private float wolf() {
		return sp.getServer().computeOnServer(s -> wolves(s.getPlayerList().getPlayers().getFirst()).getFirst().getHealth());
	}

	// ------------------------------------------------------------------------------------------------ the agent

	private void agent() {
		command("gamemode survival @a");
		page("agent", "75_agent_tree");
		become("agent", AgentTactics.BLACK_WIDOW);
		give(Phase2Items.ICER, Phase2Items.WIDOW_BITE, Phase2Items.GRAPPLE_GUN);
		check("two hearts fewer", test(p -> p.getAttributeValue(Attributes.MAX_HEALTH) == 16));

		// The Icer
		view(CameraType.THIRD_PERSON_BACK, 160, 5);
		husk(-8, 100);
		float hp = zombies();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(InputConstants.KEY_R, 1);
		shot("75_icer");
		ctx.waitTicks(3);
		check("the Icer hurts and slows (" + (hp - zombies()) + ")", zombies() < hp && hasEffect(MobEffects.SLOWNESS));

		// Smoke
		server(p -> husks(p).forEach(e -> ((Mob) e).setTarget(p)));
		view(CameraType.THIRD_PERSON_BACK, 180, 15);
		tap(InputConstants.KEY_N, 12);
		shot("75_smoke");
		check("smoke makes them forget", test(p -> husks(p).stream().allMatch(e -> ((Mob) e).getTarget() == null)));
		check("the black widow calls nobody", agents() == 0);
		ctx.waitTicks(110);

		// The bite, on four
		refill();
		clear();
		for (int i = 0; i < 4; i++) summonHusk(59 + i, -5, 100);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.WIDOW_BITE)));
		ctx.waitTicks(3);
		tap(InputConstants.KEY_R, 1);
		shot("75_chain");
		ctx.waitTicks(3);
		check("the bite goes to four", sp.getServer().computeOnServer(s -> husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(e -> e.getHealth() < 100).count() == 4));

		// The execution
		refill();
		husk(-8, 100);
		double z = playerZ();
		tap(InputConstants.KEY_J, 4);
		check("not on somebody in good health", zombies() == 100 && Math.abs(playerZ() - z) < 0.5);
		server(p -> husks(p).forEach(e -> e.setHealth(25)));
		ctx.waitTicks(2);
		tap(InputConstants.KEY_J, 3);
		shot("75_execution");
		check("the execution leaps (" + playerZ() + ")", playerZ() < -6);
		check("and finishes", zombies() == 0);
		check("back to the shadows", test(p -> AgentAbilities.isHidden(p)));
		server(AgentAbilities::reveal);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		husk(-8, 500);
		server(p -> husks(p).forEach(e -> e.setHealth(100)));
		ctx.waitTicks(170);
		refill();
		tap(InputConstants.KEY_J, 3);
		check("a boss lives through it (" + zombies() + ")", zombies() > 50 && zombies() < 100);

		// The other way
		become("agent", AgentTactics.TACTICIAN);
		give(Phase2Items.ICER);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		husk(-8, 100);
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10)));
		ctx.waitTicks(25);
		check("whoever is hit is marked", hasEffect(MobEffects.GLOWING));
		hp = zombies();
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10)));
		float marked = hp - zombies();
		check("a tenth more on the marked (" + marked + " after " + (100 - hp) + ")", Math.abs(marked / (100 - hp) - 1.1) < 0.02);

		husk(-8, 100);
		tap(InputConstants.KEY_J, 16);
		view(CameraType.FIRST_PERSON, 63, 145, 12);
		shot("76_turret");
		ctx.waitTicks(40);
		check("the turret shoots (" + zombies() + ")", zombies() < 100);
		check("only one", turrets() == 1);
		clear();
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 12);
		tap(InputConstants.KEY_N, 25);
		shot("76_support");
		check("the smoke calls an agent", agents() == 1);
		ctx.waitTicks(320);
		check("the turret goes", turrets() == 0);
		ctx.waitTicks(270);
		check("the agent goes", agents() == 0);
		check("and leaves nothing", test(p -> p.level().getEntities(EntityTypes.ITEM, e -> !e.getItem().is(Items.ROTTEN_FLESH)).isEmpty()));
	}

	// ------------------------------------------------------------------------------------------------ Thor

	private void thor() {
		command("gamemode survival @a");
		page("thor", "77_thor_tree");
		fits("thor", ThorTactics.GOD, ThorTactics.WARRIOR);

		// The hammer in the hands of who has chosen nothing, to compare with.
		wielder(null);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		float plain = blow();

		wielder(ThorTactics.GOD);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		float soft = blow();
		check("the god hits less hard (" + soft + " for " + plain + ")", Math.abs(soft / plain - 0.85) < 0.02);
		husk(-12, 500);
		wolfAt(62.5, -12);
		view(CameraType.THIRD_PERSON_BACK, 180, 8);
		tap(InputConstants.KEY_H, 12);
		shot("77_storm_call");
		float first = 500 - zombies();
		ctx.waitTicks(35);
		float all = 500 - zombies();
		check("three bolts (" + first + ", then " + all + ")", first > 0 && Math.abs(all / first - 3) < 0.1);
		check("the wolf is spared", test(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).stream().allMatch(w -> w.getHealth() == w.getMaxHealth())));
		command("kill @e[type=minecraft:wolf]");
		tap(InputConstants.KEY_H, 3);
		check("not again at once", zombies() == 500 - all);
		refill();
		husk(-9, 500);
		ctx.getInput().holdKey(InputConstants.KEY_Z);
		ctx.waitTicks(16);
		check("the storm starts at once (" + zombies() + ")", zombies() < 500);
		ctx.getInput().releaseKey(InputConstants.KEY_Z);
		// Who dies meanwhile calls nothing more.
		ctx.waitTicks(230);
		refill();
		husk(-12, 500);
		tap(InputConstants.KEY_H, 1);
		wielder(null);
		ctx.waitTicks(30);

		wielder(ThorTactics.WARRIOR);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		check("a warrior stands firm", test(p -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) > 0.29));
		husk(-2, 500);
		float[] blows = new float[7];
		for (int i = 0; i < blows.length; i++) {
			blows[i] = hit();
			ctx.waitTicks(12);
		}
		check("each blow is stronger (" + java.util.Arrays.toString(blows) + ")", Math.abs(blows[1] / blows[0] - 1.08) < 0.01 && Math.abs(blows[6] / blows[0] - 1.4) < 0.01);
		ctx.waitTicks(125);
		check("for a while", Math.abs(hit() - blows[0]) < 0.1);

		clear();
		summonHusk(60.5, -2, 500);
		summonHusk(62.5, 1.5, 500);
		summonHusk(58.5, 2, 500);
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 20);
		ctx.getInput().holdKey(InputConstants.KEY_H);
		ctx.waitTicks(14);
		shot("77_whirl");
		check("the whirl hits all around", test(p -> husks(p).size() == 3 && husks(p).stream().allMatch(e -> e.getHealth() < 500)));
		ctx.waitTicks(100);
		check("and does not last", !channelling());
		ctx.getInput().releaseKey(InputConstants.KEY_H);

		// Thrown past somebody who then steps in its way back.
		refill();
		clear();
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		tap(InputConstants.KEY_G, 2);
		boolean back = until(60, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> e.isReturning()).size() == 1));
		summonHusk(60.5, -3, 500);
		ctx.waitTicks(30);
		check("the hammer strikes on its way back (" + zombies() + ")", back && zombies() < 500);

		// Dying in the middle of it.
		refill();
		ctx.waitTicks(120);
		ctx.getInput().holdKey(InputConstants.KEY_H);
		ctx.waitTicks(6);
		boolean held = channelling();
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("thor")));
		ctx.waitTicks(8);
		check("a reset ends the whirl", held && !channelling());
		ctx.getInput().releaseKey(InputConstants.KEY_H);
		ctx.waitTicks(12);
		check("and its strength", test(p -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.01));
	}

	private void wielder(String branch) {
		if (branch != null) become("thor", branch);
		else server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, "thor");
		});
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000)));
		give(Phase1Items.MJOLNIR);
		ctx.waitTicks(10);
	}

	/** Ten points of the hammer, whatever else its owner is worth. */
	private float hit() {
		float before = zombies();
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10)));
		return before - zombies();
	}

	private float blow() {
		husk(-2, 500);
		return hit();
	}

	private void wolfAt(double x, double z) {
		command("summon minecraft:wolf " + x + " " + y + " " + z + " {NoAI:1b}");
	}

	/** Trunk and either way fit in the points of the last level, and ask for most of them. */
	private void fits(String path, String... ways) {
		for (String way : ways) {
			int points = SkillTree.ofPath(path).stream().filter(n -> n.branch() == null || n.branch().isEmpty() || n.branch().equals(way)).mapToInt(n -> n.cost() * n.maxRank()).sum();
			check(way + " can be finished (" + points + ")", points > 20 && points <= 30);
		}
	}

	// ------------------------------------------------------------------------------------------------ the mystic arts

	private void mystic() {
		command("gamemode survival @a");
		page("mystic", "78_mystic_tree");
		fits("mystic", MysticTactics.MASTER, MysticTactics.GUARDIAN);

		become("mystic", MysticTactics.MASTER);
		give(Phase2Items.SLING_RING);
		husk(-8, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		tap(InputConstants.KEY_R, 5);
		float alone = 500 - zombies();
		ctx.waitTicks(40);
		tap(InputConstants.KEY_J, 12);
		check("three images", images() == 3);
		view(CameraType.THIRD_PERSON_FRONT, 180, 10);
		shot("78_images");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		float before = zombies();
		tap(InputConstants.KEY_R, 2);
		shot("78_images_cast");
		ctx.waitTicks(4);
		float four = before - zombies();
		check("they cast too (" + four + " for " + alone + ")", Math.abs(four / alone - 2.05) < 0.1);
		server(p -> p.level().getEntities(EntityTypes.MANNEQUIN, e -> true).getFirst().hurtServer(p.level(), p.damageSources().generic(), 1));
		ctx.waitTicks(2);
		check("a blow dispels one", images() == 2);
		ctx.waitTicks(200);
		check("the others go", images() == 0);
		check("and leave nothing", test(p -> p.level().getEntities(EntityTypes.ITEM, e -> !e.getItem().is(Items.ROTTEN_FLESH)).isEmpty()));

		// Portal then bolt
		refill();
		husk(-8, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.getInput().holdKey(InputConstants.KEY_V);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(InputConstants.KEY_V);
		check("a portal", portals() > 0);
		before = zombies();
		tap(InputConstants.KEY_R, 2);
		shot("78_behind");
		ctx.waitTicks(4);
		check("struck from behind (" + (before - zombies()) + " for " + alone + ")", before - zombies() > alone * 2);
		tap(InputConstants.KEY_V, 3); // next to it: closes it
		ctx.waitTicks(130);
		refill();
		husk(-8, 500);
		tap(InputConstants.KEY_V, 10);
		tap(InputConstants.KEY_R, 5);
		check("let go too early, no combo (" + (500 - zombies()) + ")", Math.abs(500 - zombies() - alone) < 0.5);

		// Shield then bolt gives mana back.
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.MYSTIC_MANA, -300)));
		ctx.waitTicks(60);
		tap(InputConstants.KEY_G, 2);
		float mana = mana();
		tap(InputConstants.KEY_R, 2);
		check("a combo gives mana (" + mana + " to " + mana() + ")", mana() > mana);

		// The other way
		become("mystic", MysticTactics.GUARDIAN);
		give(Phase2Items.SLING_RING);
		husk(-8, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		tap(InputConstants.KEY_R, 5);
		check("softer spells (" + (500 - zombies()) + ")", Math.abs((500 - zombies()) / alone - 0.85) < 0.02);
		tap(InputConstants.KEY_J, 10);
		view(CameraType.THIRD_PERSON_BACK, 150, 10);
		shot("79_return_portal");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		before = zombies();
		float own = ownHealth();
		server(p -> {
			var from = husks(p).getFirst();
			var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(p.level(), from, new ItemStack(Items.ARROW), null);
			arrow.setPos(60.5, y + 1.3, -6.5);
			arrow.setDeltaMovement(0, 0.1, 1.6);
			p.level().addFreshEntity(arrow);
		});
		ctx.waitTicks(20);
		check("the arrow goes back (" + zombies() + ", own " + ownHealth() + ")", zombies() < before && ownHealth() >= own);
		ctx.waitTicks(150);
		check("the portal closes", sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.RETURN_PORTAL, e -> true).isEmpty()));

		// Runes for a friend
		clear();
		refill();
		server(p -> {
			Wolf wolf = new Wolf(EntityTypes.WOLF, p.level());
			wolf.setNoAi(true);
			wolf.tame(p);
			wolf.snapTo(60.5, y, 3, 180, 0);
			p.level().addFreshEntity(wolf);
		});
		summonHusk(60.5, -3, 100);
		ctx.getInput().holdKey(InputConstants.KEY_G);
		ctx.waitTicks(8);
		check("the runes cover who is behind", bitten(-3) == 0);
		check("not from behind", bitten(8) > 0);
		ctx.getInput().releaseKey(InputConstants.KEY_G);
		ctx.waitTicks(20);
		check("nor once lowered", bitten(-3) > 0);
		command("kill @e[type=minecraft:wolf]");

		// From twice as far, into the mirror
		clear();
		ctx.waitTicks(100);
		refill();
		summonHusk(60.5, -11, 500);
		ctx.getInput().holdKey(InputConstants.KEY_Z);
		boolean there = until(120, () -> test(p -> MirrorDimension.isMirror(p.level())));
		ctx.getInput().releaseKey(InputConstants.KEY_Z);
		ctx.waitTicks(20);
		check("one that far comes along", there && test(p -> husks(p).size() == 1));
		shot("79_prison");
		ctx.waitTicks(60);
		tap(InputConstants.KEY_Z, 40);
		check("and back", test(p -> !MirrorDimension.isMirror(p.level())));
	}

	/** What a blow from there costs the wolf. */
	private float bitten(double z) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			Wolf wolf = p.level().getEntities(EntityTypes.WOLF, e -> true).getFirst();
			LivingEntity husk = husks(p).getFirst();
			husk.setPos(60.5, y, z);
			float before = wolf.getHealth();
			wolf.hurtServer(p.level(), p.damageSources().mobAttack(husk), 2);
			return before - wolf.getHealth();
		});
	}

	private float mana() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.MYSTIC_MANA));
	}

	private int images() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.MANNEQUIN, e -> true).size());
	}

	private int portals() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.SLING_PORTAL, e -> true).size());
	}

	private int agents() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(StoryEntities.SHIELD_AGENT, e -> true).size());
	}

	private int turrets() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.SHIELD_TURRET, e -> true).size());
	}

	// ------------------------------------------------------------------------------------------------ helpers

	/** The page of a path, before anything is chosen. */
	private void page(String path, String shot) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, path);
			HeroPowers.addXp(p, path, HeroProgress.xpForLevel(14));
		});
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		open(path);
		shot(shot);
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
	}

	/** The first in hand. */
	private void give(Item... items) {
		server(p -> {
			for (int i = 0; i < items.length; i++) p.getInventory().setItem(i, new ItemStack(items[i]));
			p.getInventory().setSelectedSlot(0);
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(5);
	}

	private boolean hasEffect(Holder<MobEffect> effect) {
		return test(p -> husks(p).stream().anyMatch(e -> e.hasEffect(effect)));
	}

	/** Every skill of a path, but those of its other branch. */
	private void become(String path, String branch) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.grantPath(p, path);
			HeroPowers.addXp(p, path, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p).buy(SkillTree.get(branch));
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
			maxOut(p, path);
		});
		ctx.waitTicks(20);
	}

	private int rank(String skill) {
		return sp.getServer().computeOnServer(s -> HeroPowers.rank(s.getPlayerList().getPlayers().getFirst(), skill));
	}

	/** One alone, that far: hostile, and in no hurry. */
	private void zombie(double z) {
		husk(z, 500);
	}

	private void husk(double z, int health) {
		clear();
		summonHusk(60.5, z, health);
		ctx.waitTicks(3);
	}

	private void summonHusk(double x, double z, int health) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b,Health:" + health + "f,attributes:[{id:\"minecraft:max_health\",base:" + health + "},{id:\"minecraft:armor\",base:0}]}");
	}

	private void clear() {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(25);
	}

	private List<? extends LivingEntity> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float zombies() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	private void open(String path) {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(path);
			return screen;
		});
		ctx.waitTicks(4);
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}
}
