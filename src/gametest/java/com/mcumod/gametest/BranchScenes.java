package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.loki.BorrowedFace;
import com.mcumod.phases.loki.LokiPath;
import com.mcumod.phases.loki.WalkingDouble;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierTactics;
import com.mcumod.phases.phase1.ability.ThorTactics;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.phase2.ability.MysticTactics;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.item.StoryItems;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The two ways each tree parts in: the choice on the skill screen, then what each of them does. {@code MCU_PART}: hulk, soldier, agent, thor, mystic, loki, iron or octopus alone; iron_left closes the game in the middle of a power. */
class BranchScenes extends HeroScenes {

	BranchScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		String part = Played.part("");
		if (part.isEmpty() || part.equals("hulk")) {
			experience();
			screen();
			hulk();
		}
		if (part.isEmpty() || part.equals("soldier")) soldier();
		if (part.isEmpty() || part.equals("agent")) agent();
		if (part.isEmpty() || part.equals("thor")) thor();
		if (part.isEmpty() || part.equals("mystic")) mystic();
		if (part.isEmpty() || part.equals("loki")) loki();
		if (part.isEmpty() || part.equals("iron")) iron();
		if (part.isEmpty() || part.equals("octopus")) {
			page("octopus", "90_octopus");
			failures += new OctopusPathScenes(ctx, sp, y).branches();
		}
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
		ctx.waitTicks(4); // on purpose: a reset would have been heard by then
		check("no reset in the middle of a fight", rank("ravager") == 1);
		shot("70_no_reset_fighting");
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("a reset opens both ways again", until(60, () -> rank("ravager") == 0));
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
		check("a full gauge strikes harder", until(60, () -> test(p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE) > 12)));

		zombie(-14);
		float hp = zombies();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.SLOT_5, 4);
		shot("71_rock_in_the_air");
		ctx.waitTicks(15);
		check("the rock hurts", until(60, hp, was -> zombies() < was));

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 5);
		shot("71_roar");
		check("the roar weakens", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.hasEffect(MobEffects.WEAKNESS)).size() == 1));

		zombie(-3);
		rage(100);
		hp = zombies();
		double z = playerZ();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(8);
		shot("71_rampage");
		ctx.waitTicks(24);
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_7));
		check("the rampage hurts (" + (hp - zombies()) + ")", hp - zombies() > 20);
		check("and goes forward (" + (z - playerZ()) + ")", z - playerZ() > 1);

		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		rage(100);
		zombie(-10); // out of reach of the first wave
		hp = zombies();
		tap(Keys.SECONDARY, 4);
		check("the first wave does not get there", zombies() == hp);
		ctx.waitTicks(10);
		shot("71_aftershock");
		check("the second does", zombies() < hp);

		rage(20);
		zombie(-3);
		// There and then: it burns on every tick.
		float fed = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			float had = p.getAttachedOrCreate(McuAttachments.RESOURCES).get(HulkAbilities.RAGE);
			husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10000));
			return p.getAttachedOrCreate(McuAttachments.RESOURCES).get(HulkAbilities.RAGE) - had;
		});
		check("beating somebody feeds the rage (" + fed + ")", fed > 12);
		server(HulkAbilities::calm);
		ctx.waitTicks(40);

		become("hulk", "professor");
		transform();
		check("transformed with 20 rage", transformed());
		server(p -> p.setAttached(McuAttachments.FIGHTING, 0L));
		rage(60);
		float before = rage();
		ctx.waitTicks(100); // on purpose: long enough to lose some rage
		check("the professor stays himself away from a fight", rage() >= before);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		zombie(-4);
		server(p -> p.setHealth(10));
		hp = zombies();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 4);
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
		tap(Keys.ULTIMATE, 35);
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
		ctx.getInput().holdKey(Keys.USE);
		ctx.waitTicks(3);
		float own = ownHealth();
		server(p -> husks(p).forEach(e -> p.hurtServer(p.level(), p.damageSources().mobAttack(e), 8)));
		ctx.waitTicks(1);
		shot("73_parry");
		check("a perfect parry costs nothing", ownHealth() == own);
		check("and stuns", hasEffect(MobEffects.SLOWNESS));

		// The guard held, an ally hit
		ctx.waitTicks(20); // bonuses are looked at every few ticks only
		check("a rampart walks slower on guard", until(60, () -> test(p -> p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(McuMod.id("rampart")))));
		command("summon minecraft:wolf 62.5 " + y + " 1.5 {NoAI:1b,PersistenceRequired:1b,Health:40f,attributes:[{id:\"minecraft:max_health\",base:40}]}");
		server(p -> wolves(p).forEach(w -> w.tame(p)));
		server(p -> wolves(p).forEach(w -> w.setHealth(40)));
		ctx.waitTicks(2);
		float wolf = wolf();
		server(p -> husks(p).forEach(e -> wolves(p).forEach(w -> w.hurtServer(p.level(), p.damageSources().mobAttack(e), 8))));
		check("a friend takes half (" + (wolf - wolf()) + ")", Math.abs(wolf - wolf() - 4) < 0.6);
		ctx.getInput().releaseKey(Keys.USE);
		ctx.waitTicks(25);
		wolf = wolf();
		server(p -> husks(p).forEach(e -> wolves(p).forEach(w -> w.hurtServer(p.level(), p.damageSources().mobAttack(e), 8))));
		check("all of it without the guard (" + (wolf - wolf()) + ")", wolf - wolf() > 7);

		// The rally
		server(p -> p.addEffect(new MobEffectInstance(MobEffects.POISON, 400)));
		ctx.waitTicks(2);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(Keys.SLOT_5, 5);
		shot("73_rally");
		check("the rally strengthens", test(p -> p.hasEffect(MobEffects.RESISTANCE) && p.hasEffect(MobEffects.SPEED) && wolves(p).getFirst().hasEffect(MobEffects.RESISTANCE)));
		check("and heals of poison", test(p -> !p.hasEffect(MobEffects.POISON)));

		// The wall
		refill();
		husk(-6, 100);
		view(CameraType.THIRD_PERSON_BACK, 200, 12);
		command("tp @a 60.5 " + y + " 0.5 180 5");
		ctx.waitTicks(3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		shot("73_hold_the_line");
		own = ownHealth();
		server(p -> husks(p).forEach(e -> p.hurtServer(p.level(), p.damageSources().mobAttack(e), 8)));
		check("nothing comes through the wall", ownHealth() == own);
		command("summon minecraft:arrow 60.5 " + (y + 1.6) + " -5 {Motion:[0.0,0.05,1.6]}");
		ctx.waitTicks(10);
		boolean stopped = until(60, () -> test(p -> p.level().getEntities(EntityTypes.ARROW, e -> true).isEmpty()));
		check("nor an arrow", ownHealth() == own && stopped);
		view(CameraType.THIRD_PERSON_BACK, 63.5, 135, 10);
		shot("73_wall_from_the_side");
		ctx.waitTicks(100);
		check("the wall goes", until(200, () -> test(p -> p.level().getEntities(Phase1Entities.HOLD_THE_LINE, e -> true).isEmpty())));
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
		tap(Keys.SECONDARY, 6);
		check("the slam throws the shield", soon(20, () -> !holds(Phase1Items.VIBRANIUM_SHIELD)));
		shot("74_volley");
		ctx.waitTicks(60);
		check("which comes back", until(100, () -> holds(Phase1Items.VIBRANIUM_SHIELD)));
		check("after three of them", sp.getServer().computeOnServer(s -> husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(e -> e.getHealth() < 100).count() == 3));

		refill();
		husk(-3, 100);
		server(p -> husks(p).forEach(e -> e.snapTo(62.2, y, -3)));
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		hp = zombies();
		throwHeld(6);
		check("the shield is on its way", !holds(Phase1Items.VIBRANIUM_SHIELD) && zombies() == hp);
		server(p -> husks(p).forEach(e -> e.snapTo(60.5, y, -3)));
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 2);
		shot("74_recall");
		ctx.waitTicks(15);
		boolean struck = until(60, hp, was -> zombies() < was);
		check("called back, it strikes on its way (" + (hp - zombies()) + ")", struck);
		check("and is caught", until(100, () -> holds(Phase1Items.VIBRANIUM_SHIELD)));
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
		tap(Keys.PRIMARY, 1);
		shot("75_icer");
		ctx.waitTicks(3);
		boolean iced = soon(40, hp, was -> zombies() < was && hasEffect(MobEffects.SLOWNESS));
		check("the Icer hurts and slows (" + (hp - zombies()) + ")", iced);

		// Smoke
		server(p -> husks(p).forEach(e -> ((Mob) e).setTarget(p)));
		view(CameraType.THIRD_PERSON_BACK, 180, 15);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 12);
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
		tap(Keys.PRIMARY, 1);
		shot("75_chain");
		ctx.waitTicks(3);
		check("the bite goes to four", until(60, () -> sp.getServer().computeOnServer(s -> husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(e -> e.getHealth() < 100).count() == 4)));

		// The execution
		refill();
		husk(-8, 100);
		double z = playerZ();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 4);
		check("not on somebody in good health", zombies() == 100 && Math.abs(playerZ() - z) < 0.5);
		server(p -> husks(p).forEach(e -> e.setHealth(25)));
		ctx.waitTicks(2);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 3);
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
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 3);
		check("a boss lives through it (" + zombies() + ")", zombies() > 50 && zombies() < 100);

		// Her points given back, with a full bar
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("agent"));
		});
		ctx.waitTicks(10);
		boolean back = until(60, () -> test(p -> p.getMaxHealth() == 20));
		check("the two hearts come back full", back && ownHealth() == 20); // looked at once: they heal by themselves

		// The other way
		become("agent", AgentTactics.TACTICIAN);
		give(Phase2Items.ICER);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		husk(-8, 100);
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10)));
		ctx.waitTicks(25);
		check("whoever is hit is marked", until(60, () -> hasEffect(MobEffects.GLOWING)));
		hp = zombies();
		server(p -> husks(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 10)));
		float marked = hp - zombies();
		check("a tenth more on the marked (" + marked + " after " + (100 - hp) + ")", Math.abs(marked / (100 - hp) - 1.1) < 0.02);

		husk(-8, 100);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 16);
		view(CameraType.FIRST_PERSON, 63, 145, 12);
		shot("76_turret");
		ctx.waitTicks(40);
		boolean shoots = until(200, () -> zombies() < 100);
		check("the turret shoots (" + zombies() + ")", shoots);
		check("only one", turrets() == 1);
		clear();
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 12);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 25);
		shot("76_support");
		check("the smoke calls an agent", agents() == 1);
		ctx.waitTicks(320);
		check("the turret goes", until(200, () -> turrets() == 0));
		ctx.waitTicks(270);
		check("the agent goes", until(200, () -> agents() == 0));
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
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 12);
		shot("77_storm_call");
		float first = 500 - zombies();
		ctx.waitTicks(35);
		float all = 500 - zombies();
		check("three bolts (" + first + ", then " + all + ")", first > 0 && Math.abs(all / first - 3) < 0.1);
		check("the wolf is spared", test(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).stream().allMatch(w -> w.getHealth() == w.getMaxHealth())));
		command("kill @e[type=minecraft:wolf]");
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 3);
		check("not again at once", zombies() == 500 - all);
		refill();
		husk(-9, 500);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(16); // on purpose: one that has to be gathered only strikes after twenty
		check("the storm starts at once (" + zombies() + ")", zombies() < 500);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		// Who dies meanwhile calls nothing more.
		ctx.waitTicks(230);
		refill();
		husk(-12, 500);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 1);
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
		ctx.waitTicks(125); // on purpose: longer than the strength of the last blow lasts
		check("for a while", Math.abs(hit() - blows[0]) < 0.1);

		clear();
		summonHusk(60.5, -2, 500);
		summonHusk(62.5, 1.5, 500);
		summonHusk(58.5, 2, 500);
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 20);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(14);
		shot("77_whirl");
		check("the whirl hits all around", test(p -> husks(p).size() == 3 && husks(p).stream().allMatch(e -> e.getHealth() < 500)));
		ctx.waitTicks(100);
		check("and does not last", soon(20, () -> !channelling()));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_7));

		// Thrown past somebody who then steps in its way back.
		refill();
		clear();
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		throwHeld(2);
		boolean back = until(60, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> e.isReturning()).size() == 1));
		summonHusk(60.5, -3, 500);
		ctx.waitTicks(30);
		boolean strikes = until(60, () -> back && zombies() < 500);
		check("the hammer strikes on its way back (" + zombies() + ")", strikes);

		// Dying in the middle of it.
		refill();
		ctx.waitTicks(120);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(6);
		boolean held = channelling();
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).respec("thor")));
		ctx.waitTicks(8);
		check("a reset ends the whirl", soon(10, () -> held && !channelling()));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_7));
		ctx.waitTicks(12);
		check("and its strength", until(60, () -> test(p -> p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < 0.01)));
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
	float hit() {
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
	void fits(String path, String... ways) {
		for (String way : ways) {
			int points = HeroProgress.NEW.tree(path).stream().filter(n -> n.branch() == null || n.branch().isEmpty() || n.branch().equals(way)).mapToInt(n -> n.cost() * n.maxRank()).sum();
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
		tap(Keys.PRIMARY, 5);
		float alone = 500 - zombies();
		ctx.waitTicks(40);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 12);
		check("three images", images() == 3);
		view(CameraType.THIRD_PERSON_FRONT, 180, 10);
		shot("78_images");
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		float before = zombies();
		tap(Keys.PRIMARY, 2);
		shot("78_images_cast");
		ctx.waitTicks(4);
		float four = before - zombies();
		check("they cast too (" + four + " for " + alone + ")", Math.abs(four / alone - 2.05) < 0.1);
		server(p -> p.level().getEntities(EntityTypes.MANNEQUIN, e -> true).getFirst().hurtServer(p.level(), p.damageSources().generic(), 1));
		ctx.waitTicks(2);
		check("a blow dispels one", until(40, () -> images() == 2));
		ctx.waitTicks(200);
		check("the others go", until(200, () -> images() == 0));
		check("and leave nothing", test(p -> p.level().getEntities(EntityTypes.ITEM, e -> !e.getItem().is(Items.ROTTEN_FLESH)).isEmpty()));

		// Portal then bolt
		refill();
		husk(-8, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(Keys.UTILITY);
		check("a portal", portals() > 0);
		before = zombies();
		tap(Keys.PRIMARY, 2);
		shot("78_behind");
		ctx.waitTicks(4);
		boolean behind = until(40, before, was -> was - zombies() > alone * 2);
		check("struck from behind (" + (before - zombies()) + " for " + alone + ")", behind);
		tap(Keys.UTILITY, 3); // next to it: closes it
		ctx.waitTicks(130);
		refill();
		husk(-8, 500);
		tap(Keys.UTILITY, 10);
		tap(Keys.PRIMARY, 5);
		check("let go too early, no combo (" + (500 - zombies()) + ")", Math.abs(500 - zombies() - alone) < 0.5);

		// Shield then bolt gives mana back.
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.MYSTIC_MANA, -300)));
		ctx.waitTicks(60);
		tap(Keys.SECONDARY, 2);
		float mana = mana();
		tap(Keys.PRIMARY, 2);
		check("a combo gives mana (" + mana + " to " + mana() + ")", mana() > mana);

		// The other way
		become("mystic", MysticTactics.GUARDIAN);
		give(Phase2Items.SLING_RING);
		husk(-8, 500);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		tap(Keys.PRIMARY, 5);
		check("softer spells (" + (500 - zombies()) + ")", Math.abs((500 - zombies()) / alone - 0.85) < 0.02);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 10);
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
		boolean back = until(60, before, was -> zombies() < was);
		check("the arrow goes back (" + zombies() + ", own " + ownHealth() + ")", back && ownHealth() >= own);
		ctx.waitTicks(150);
		check("the portal closes", until(100, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.RETURN_PORTAL, e -> true).isEmpty())));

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
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(8);
		boolean drawn = until(40, () -> channelling());
		check("the runes cover who is behind", drawn && bitten(-3) == 0);
		check("not from behind", bitten(8) > 0);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		ctx.waitTicks(20);
		boolean lowered = until(60, () -> !channelling());
		check("nor once lowered", lowered && bitten(-3) > 0);
		command("kill @e[type=minecraft:wolf]");

		// From twice as far, into the mirror
		clear();
		ctx.waitTicks(100);
		refill();
		summonHusk(60.5, -11, 500);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		boolean there = until(120, () -> test(p -> MirrorDimension.isMirror(p.level())));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(20);
		check("one that far comes along", until(100, () -> there && test(p -> husks(p).size() == 1)));
		shot("79_prison");
		ctx.waitTicks(60);
		tap(Keys.ULTIMATE, 40);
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

	// ------------------------------------------------------------------------------------------------ Loki

	private void loki() {
		command("gamemode survival @a");
		command("time set 12500");
		page("loki", "80_loki_tree");
		fits("loki", LokiPath.TRICKSTER, LokiPath.CONQUEROR);
		become("loki", LokiPath.TRICKSTER);
		give(StoryItems.LOKI_DAGGER);
		float soft = boltOf(true);
		trickster();
		become("loki", LokiPath.CONQUEROR);
		give(StoryItems.LOKI_DAGGER);
		float hard = boltOf(false);
		check("a conqueror's bolt for a trickster's (" + hard + " for " + soft + ")", Math.abs(hard / soft - 1.25 / 0.85) < 0.03);
		conqueror();
		clear();
	}

	private float boltOf(boolean seen) {
		readyAgain();
		husk(-8, 500);
		view(CameraType.FIRST_PERSON, 180, 5);
		if (seen) FixedCamera.place(ctx, new Vec3(65.5, y + 2.4, 1.2), new Vec3(60.5, y + 1.1, -4.5), 70);
		tap(Keys.PRIMARY, 2);
		if (seen) shot("80_bolt");
		ctx.waitTicks(6);
		if (seen) FixedCamera.leave(ctx);
		return 500 - zombies();
	}

	private void readyAgain() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
	}

	private List<WalkingDouble> walkers(ServerPlayer p) {
		return WalkingDouble.of(p);
	}

	private Vec3 walker() {
		return sp.getServer().computeOnServer(s -> walkers(s.getPlayerList().getPlayers().getFirst()).getFirst().position());
	}

	private Vec3 self() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
	}

	private void trickster() {
		// The light in a double
		clear();
		readyAgain();
		summonHusk(58.5, -3.5, 100); // no more: what is as strong as a boss is neither blinded nor imitated
		summonHusk(62.5, -4.5, 100);
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Keys.SECONDARY, 24);
		FixedCamera.place(ctx, new Vec3(66.8, y + 2.6, 1.6), new Vec3(60.5, y + 1, -3.4), 62);
		server(p -> walkers(p).getFirst().hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 3));
		ctx.waitTicks(3);
		shot("81_burst");
		FixedCamera.leave(ctx);
		check("a double struck blinds and slows", hasEffect(MobEffects.BLINDNESS) && hasEffect(MobEffects.SLOWNESS));
		check("and hurts nobody", zombies() == 200);

		// Two that change places
		clear();
		readyAgain();
		float full = mana();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.ULTIMATE, 4);
		check("nobody to change places with: nothing spent", mana() == full);
		readyAgain();
		view(CameraType.FIRST_PERSON, 200, 0);
		FixedCamera.place(ctx, new Vec3(67.5, y + 2.8, 0.5), new Vec3(61.8, y + 0.9, -2.8), 66);
		Film film = Film.start(ctx, "exchange").roll(8);
		ctx.getInput().holdKey(Keys.SECONDARY);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		int still = 0;
		Vec3 last = null;
		for (int i = 0; i < 38; i++) {
			film.roll(1);
			Vec3 now = ctx.computeOnClient(mc -> mc.level.getEntitiesOfClass(Mannequin.class, mc.player.getBoundingBox().inflate(20)).stream().findFirst().map(Entity::position).orElse(null));
			if (i > 8 && now != null && last != null && now.distanceTo(last) < 0.02) still++;
			McuMod.LOGGER.info("[walk] {} seen {} is {}", i, now, walker());
			last = now;
		}
		check("it walks evenly for who watches (" + still + " still)", still < 4);
		Vec3 mine = self(), its = walker();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		film.roll(1);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		boolean slid = false;
		for (int i = 0; i < 5; i++) {
			film.roll(1);
			slid |= ctx.computeOnClient(mc -> mc.level.getEntitiesOfClass(Mannequin.class, mc.player.getBoundingBox().inflate(20)).stream().anyMatch(e -> e.position().distanceTo(mine) > 1 && e.position().distanceTo(mine) < 5.5));
		}
		check("neither slides there", !slid);
		shot("81_exchange");
		film.roll(30).stop();
		FixedCamera.leave(ctx);
		check("each where the other was (" + self().distanceTo(its) + ", " + walker().distanceTo(mine) + ")", self().distanceTo(its) < 1.2 && walker().distanceTo(mine) < 0.6);

		// Through a wall, and out of a fall
		readyAgain();
		server(p -> walkers(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().magic(), 1)));
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.SECONDARY, 40);
		command("fill 56 " + y + " -2 65 " + (y + 4) + " -2 minecraft:stone");
		command("gamerule fall_damage true");
		command("tp @a 60.5 " + (y + 22) + " 0.5 180 -20");
		ctx.waitTicks(16);
		float own = ownHealth();
		its = walker();
		tap(Keys.ULTIMATE, 12);
		check("out of sight, in the middle of a fall (" + self().distanceTo(its) + ")", self().distanceTo(its) < 1.5 && self().z < -3);
		check("and lands unharmed", ownHealth() >= own);
		ctx.waitTicks(30);
		check("the double lands too", soon(40, () -> walkers1() == 1 && walker().y < y + 1));
		command("gamerule fall_damage false");
		command("fill 56 " + y + " -2 65 " + (y + 4) + " -2 minecraft:air");

		// Somebody else's face
		clear();
		server(p -> walkers(p).forEach(e -> e.hurtServer(p.level(), p.damageSources().magic(), 1)));
		readyAgain();
		summonHusk(60.5, -5.5, 100);
		command("summon minecraft:husk 65.5 " + y + " -9.5 {Tags:[\"hunter\"]}");
		command("summon minecraft:zombie 55.5 " + y + " -9.5 {Tags:[\"other\"],ArmorItems:[{},{},{},{}]}");
		view(CameraType.FIRST_PERSON, 180, 3);
		check("one hunts", until(60, () -> test(p -> tagged(p, "hunter").getTarget() == p)));
		crouch(Keys.UTILITY);
		stand(Keys.UTILITY);
		check("the face of a husk", test(p -> BorrowedFace.of(p) != null && BorrowedFace.of(p).type().getPath().equals("husk")));
		ctx.waitTicks(10);
		check("its kind takes one for one of theirs", soon(40, () -> test(p -> tagged(p, "hunter").getTarget() == null)));
		FixedCamera.place(ctx, new Vec3(63.9, y + 1.9, -3.4), new Vec3(60.5, y + 1, 0.2), 60);
		shot("81_borrowed_face");
		FixedCamera.leave(ctx);
		check("nobody else does", until(60, () -> test(p -> tagged(p, "other").getTarget() == p)));
		check("not even after a while", test(p -> tagged(p, "hunter").getTarget() == null));
		view(CameraType.FIRST_PERSON, 180, 5);
		tap(Keys.PRIMARY, 6);
		check("until one strikes", test(p -> BorrowedFace.of(p) == null));
		check("then they know", until(60, () -> test(p -> tagged(p, "hunter").getTarget() == p)));
		command("kill @e[type=minecraft:zombie]");
	}

	private Mob tagged(ServerPlayer p, String tag) {
		return p.level().getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class), e -> e.entityTags().contains(tag)).getFirst();
	}

	private int walkers1() {
		return sp.getServer().computeOnServer(s -> walkers(s.getPlayerList().getPlayers().getFirst()).size());
	}

	private void conqueror() {
		clear();
		readyAgain();
		view(CameraType.FIRST_PERSON, 180, 0);
		tap(Keys.SECONDARY, 140);
		check("a double all the same", walkers1() == 1);
		ctx.waitTicks(35);
		check("half as long", soon(40, () -> walkers1() == 0));

		// The blades
		readyAgain();
		husk(-8, 1000);
		summonHusk(62.3, -7.2, 1000);
		view(CameraType.FIRST_PERSON, 180, 10);
		FixedCamera.place(ctx, new Vec3(67.4, y + 3.6, -1.4), new Vec3(60.6, y + 0.9, -7.4), 66);
		Film film = Film.start(ctx, "blades").roll(4);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		film.roll(11);
		shot("82_sign");
		check("nothing falls before a second", zombies() == 2000);
		film.roll(12);
		shot("82_blades");
		film.roll(24).stop();
		FixedCamera.leave(ctx);
		float each = (2000 - zombies()) / 2;
		check("then four times on whoever stayed (" + each + ")", Math.abs(each - 4 * 5 * 1.36 * 1.45) < 1.5);

		// Three blows
		clear();
		readyAgain();
		summonHusk(60.5, -6.5, 100);
		summonHusk(64.5, -8.5, 100);
		view(CameraType.FIRST_PERSON, 180, 3);
		for (int i = 0; i < 3; i++) {
			check(i + " blows: its own master", bent() == 0);
			tap(Keys.PRIMARY, 12);
		}
		check("three: it fights for one", bent() == 1);
		FixedCamera.place(ctx, new Vec3(63.4, y + 2.2, -2.8), new Vec3(60.6, y + 1.2, -6.5), 60);
		shot("82_bent");
		FixedCamera.leave(ctx);
		ctx.waitTicks(125);
		check("for six seconds", soon(40, () -> bent() == 0));
	}

	private int bent() {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return (int) husks(p).stream().filter(e -> p.getUUID().equals(MindControl.masterOf(e))).count();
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

	// ------------------------------------------------------------------------------------------------ Iron Man, artillery

	private void iron() {
		command("gamemode survival @a");
		command("time set noon");
		page("iron_man", "80_iron_tree");
		check("the last level of Iron Man is 35, that of the others 30", HeroProgress.maxLevel("iron_man") == 35 && HeroProgress.maxLevel("thor") == 30);
		int points = SkillTree.ofPath("iron_man").stream().filter(n -> n.branch() == null || n.branch().equals(Artillery.GUNNER)).mapToInt(n -> n.cost() * n.maxRank()).sum();
		check("the trunk and artillery take every point (" + points + ")", points == 35);
		oneWay();
		if (GIF) {
			films();
			return;
		}
		heat();
		barrage();
		piercing();
		salvo();
		remote();
	}

	/** The Mark 42 away keeps its key, whatever its owner has learnt: meanwhile the barrage asks to crouch. */
	private void remote() {
		clear();
		become("iron_man", Artillery.GUNNER);
		wear(com.mcumod.phases.phase2.item.Phase2Suits.MARK_42);
		sendAway("the barrage");
		check("and nothing is aimed", !channelling() && cooldown(Artillery.BARRAGE) == 0);
		wear(Phase1Suits.MARK_VII);
		steers("in another suit that key is still for the Mark 42", false);
		view(CameraType.FIRST_PERSON, 180, 2);
		husk(-10, 500);
		rest();
		crouch(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		check("crouching, it is the barrage", until(40, () -> channels(Artillery.BARRAGE) && locks() == 1));
		stand(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		check("which leaves", until(20, () -> cooldown(Artillery.BARRAGE) > 0));
		clear();
		comesBack();
		wear(Phase1Suits.MARK_VII);
		view(CameraType.FIRST_PERSON, 180, 2);
		husk(-10, 500);
		rest();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		check("then the key alone is the barrage again", until(40, () -> channels(Artillery.BARRAGE) && locks() == 1));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		until(40, () -> !channelling());
		clear();
	}

	private static final boolean GIF = "1".equals(System.getenv("MCU_GIF"));

	/** The choice, when there is only one way to choose; then the whole tree. */
	private void oneWay() {
		ctx.getInput().resizeWindow(1920, 1080);
		language("fr_fr");
		open("iron_man");
		click(s -> s.centre(Artillery.GUNNER), InputConstants.MOUSE_BUTTON_LEFT);
		shot("80_only_way");
		learn();
		check("artillery is learnt on the screen", rank(Artillery.GUNNER) == 1 && test(p -> Artillery.GUNNER.equals(HeroPowers.progress(p).branch("iron_man"))));
		ctx.waitTicks(3);
		click(SkillScreen::centreOfRespec, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("and given back", until(60, () -> rank(Artillery.GUNNER) == 0 && test(p -> HeroPowers.progress(p).branch("iron_man") == null && HeroPowers.progress(p).points("iron_man") == 14)));
		become("iron_man", Artillery.GUNNER);
		check("everything is learnt at level 35, and nothing left", rank("full_salvo") == 1 && rank(Artillery.COOLING) == 3 && test(p -> HeroPowers.progress(p).level("iron_man") == 35 && HeroPowers.progress(p).points("iron_man") == 0));
		open("iron_man");
		click(s -> s.centre("full_salvo"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("80_fifth_column");
		ctx.getInput().resizeWindow(640, 480);
		ctx.waitTicks(4);
		open("iron_man");
		click(s -> s.centre("full_salvo"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("80_fifth_column_small");
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(854, 480);
		language("en_us");
	}

	void wear(SuitDefinition suit) {
		server(p -> {
			dress(p, suit);
			p.setHealth(p.getMaxHealth());
		});
		rest();
		ctx.waitTicks(20);
	}

	/** Cold, full and ready. */
	void rest() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
	}

	private void heat(float heat) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.OVERHEAT, heat)));
	}

	float of(ResourceType type) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(type));
	}

	int cooldown(AbilityId ability) {
		return sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return (int) p.getAttachedOrCreate(McuAttachments.COOLDOWNS).remaining(ability.toString(), p.level().getGameTime());
		});
	}

	boolean channels(AbilityId ability) {
		return test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ability.toString()));
	}

	private int locks() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrElse(McuAttachments.LOCKED_ON, List.of()).size());
	}

	private int missiles() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.MICRO_MISSILE, e -> true).size());
	}

	private int hurt(float health) {
		return sp.getServer().computeOnServer(s -> (int) husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(e -> e.getHealth() < health).count());
	}

	private void combo(KeyMapping key) {
		ctx.getInput().holdKey(Keys.SNEAK);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(key);
		ctx.waitTicks(2);
	}

	private void combined(KeyMapping key) {
		ctx.getInput().releaseKey(key);
		ctx.getInput().releaseKey(Keys.SNEAK);
		ctx.waitTicks(1);
	}

	private float shotAt(float heat) {
		husk(-6, 500);
		rest();
		heat(heat);
		tap(Keys.PRIMARY, 5);
		return 500 - zombies();
	}

	private int timeToCool() {
		heat(100);
		long start = sp.getServer().computeOnServer(s -> s.overworld().getGameTime());
		for (int i = 0; i < 80 && of(ResourceType.OVERHEAT) > 0; i++) ctx.waitTicks(5);
		return sp.getServer().computeOnServer(s -> (int) (s.overworld().getGameTime() - start));
	}

	/** So many ranks of the first two skills of the way, and all of the trunk. */
	private void trained(int cooling) {
		become("iron_man", Artillery.GUNNER);
		server(p -> {
			HeroProgress progress = HeroPowers.progress(p).respec("iron_man").buy(SkillTree.get(Artillery.GUNNER));
			for (String skill : new String[]{"repulsor_power", "micro_missiles", "unibeam"}) progress = progress.buy(SkillTree.get(skill));
			if (cooling < 0) progress = progress.respec("iron_man");
			else if (cooling > 0) {
				progress = progress.buy(SkillTree.get("barrage"));
				for (int i = 0; i < cooling; i++) progress = progress.buy(SkillTree.get(Artillery.COOLING));
			}
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		wear(Phase1Suits.MARK_VII);
	}

	private void heat() {
		wear(Phase1Suits.MARK_VII);
		view(CameraType.FIRST_PERSON, 180, 2);
		float cold = shotAt(50), hot = shotAt(70);
		check("a repulsor at 70 heat hits 20% harder than at 50 (" + cold + ", " + hot + ")", cold > 0 && Math.abs(hot / cold - 1.2f) < 0.01f);
		trained(-1);
		int plain = timeToCool();
		trained(0);
		int gunner = timeToCool();
		trained(3);
		int fast = timeToCool();
		check("from 100 to 0: " + plain + " ticks without the way, " + gunner + " with it, " + fast + " trained", Math.abs(plain - 250) <= 15 && Math.abs(gunner - 304) <= 15 && Math.abs(fast - 245) <= 15);
		become("iron_man", Artillery.GUNNER);
		wear(Phase1Suits.MARK_VII);
	}

	private void barrage() {
		view(CameraType.FIRST_PERSON, 180, 2);
		husk(-10, 500);
		rest();
		float energy = of(ResourceType.ARC_ENERGY);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(15);
		check("one target is locked once", soon(40, () -> channels(Artillery.BARRAGE) && locks() == 1));
		check("nothing leaves meanwhile", missiles() == 0 && zombies() == 500);
		shot("81_locked");
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(3);
		boolean twelve = soon(20, () -> missiles() == 12);
		check("twelve missiles leave (" + missiles() + ")", twelve);
		check("for " + (energy - of(ResourceType.ARC_ENERGY)) + " energy, " + of(ResourceType.OVERHEAT) + " heat, " + cooldown(Artillery.BARRAGE) + " ticks", energy > of(ResourceType.ARC_ENERGY) && of(ResourceType.OVERHEAT) > 10 && cooldown(Artillery.BARRAGE) > 180);
		ctx.waitTicks(50);
		boolean all = until(60, () -> 500 - zombies() > 60 && locks() == 0);
		check("all of them for that one (" + (500 - zombies()) + ")", all);

		clear();
		for (int i = 0; i < 8; i++) summonHusk(55 + i * 1.6, -9 - i % 3 * 2, 100);
		command("summon minecraft:wolf 60.5 " + y + " -5.5 {NoAI:1b}");
		server(p -> wolves(p).forEach(w -> w.tame(p)));
		rest();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(36);
		boolean six = soon(20, () -> locks() == 6);
		check("six at most (" + locks() + ")", six);
		check("not one's own wolf", test(p -> p.getAttachedOrElse(McuAttachments.LOCKED_ON, List.<Integer>of()).stream().noneMatch(id -> p.level().getEntity(id) instanceof Wolf)));
		shot("81_six_locked");
		view3();
		shot("81_six_locked_behind");
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(6);
		shot("81_volley");
		ctx.waitTicks(50);
		boolean hit = until(60, () -> hurt(100) >= 6);
		check("six of them are hit (" + hurt(100) + ")", hit);
		command("kill @e[type=minecraft:wolf]");

		view(CameraType.FIRST_PERSON, 180, 2);
		husk(-10, 500);
		rest();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(75); // on purpose: longer than the three seconds it aims for
		check("it leaves by itself after three seconds", !channelling());
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(30);
		check("and hits", until(60, () -> zombies() < 500));

		clear();
		rest();
		energy = of(ResourceType.ARC_ENERGY);
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(12);
		check("without a target it aims", soon(40, energy, was -> channels(Artillery.BARRAGE) && of(ResourceType.ARC_ENERGY) < was));
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(3);
		boolean over = soon(20, () -> !channelling());
		// Looked at once: with time the energy would come back by itself.
		check("and gives all of it back", over && missiles() == 0 && of(ResourceType.ARC_ENERGY) >= energy - 0.5f && of(ResourceType.OVERHEAT) == 0 && cooldown(Artillery.BARRAGE) == 0);

		husk(-10, 500);
		rest();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(12);
		check("locked", soon(40, () -> locks() == 1));
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0)));
		ctx.waitTicks(3);
		boolean out = soon(20, () -> !channelling() && locks() == 0);
		check("out of energy, nothing leaves", out && missiles() == 0);
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));

		// Elsewhere the key has something else to do
		wear(Phase1Suits.MARK_X);
		combo(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(8);
		check("crouching on a suit that has its own slot 8", soon(40, () -> channels(Artillery.BARRAGE) && locks() == 1));
		combined(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(40);
		wear(Phase1Suits.MARK_VII);

		husk(-10, 500);
		rest();
		ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
		ctx.waitTicks(12);
		check("locked again", soon(40, () -> locks() == 1));
		die();
		check("dead with the key down, nothing leaves", missiles() == 0 && !channelling());
		ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
		live();
		check("nor after", missiles() == 0 && zombies() == 500);
	}

	private void view3() {
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(2);
	}

	void die() {
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000));
		ctx.waitTicks(6);
	}

	void live() {
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(20);
		view(CameraType.FIRST_PERSON, 180, 2);
	}

	/** A wall two blocks thick, somebody behind it. */
	private void wall() {
		command("fill 57 " + y + " -5 64 " + (y + 4) + " -4 minecraft:stone_bricks");
	}

	private boolean wallStands() {
		return test(p -> BlockPos.betweenClosedStream(57, y, -5, 64, y + 4, -4).allMatch(pos -> p.level().getBlockState(pos).is(Blocks.STONE_BRICKS)));
	}

	private float unibeam() {
		husk(-9, 500);
		rest();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(45);
		return 500 - zombies();
	}

	private void piercing() {
		wall();
		trained(0);
		view(CameraType.FIRST_PERSON, 180, 2);
		float plain = unibeam();
		check("the unibeam of everybody stops at the wall", plain == 0 && test(p -> !Artillery.pierces(p)));
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		become("iron_man", Artillery.GUNNER);
		wear(Phase1Suits.MARK_VII);
		float through = unibeam();
		check("the piercing one hurts behind it (" + through + ")", through > 10);
		check("and the others are told", ctx.computeOnClient(mc -> Artillery.pierces(mc.player)));
		shot("82_piercing");
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("the wall is whole", wallStands());

		BlockPos source = new BlockPos(60, y, -14);
		server(p -> EnergyDomes.raise(p.level(), EnergyDome.over(source, new Vec3(60.5, y, -13.5), y, 0.5f, 7, 7, EnergyDome.BLUE_VIOLET, new EnergyReserve.Rules(400, 1, 100, 0.5f))));
		ctx.waitTicks(10);
		float sheltered = unibeam();
		shot("82_dome");
		check("a dome of Wakanda stops it (" + sheltered + ")", sheltered == 0);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		server(p -> EnergyDomes.remove(p.level(), source));
		command("fill 57 " + y + " -5 64 " + (y + 4) + " -4 minecraft:air");
		ctx.waitTicks(5);
	}

	private void salvo() {
		clear();
		for (int i = 0; i < 4; i++) summonHusk(56.5 + i * 2.6, -9 - i % 2 * 2, 1000);
		command("summon minecraft:wolf 60.5 " + y + " -4.5 {NoAI:1b}");
		server(p -> wolves(p).forEach(w -> w.tame(p)));
		view(CameraType.FIRST_PERSON, 180, 2);
		rest();
		heat(10);
		float energy = of(ResourceType.ARC_ENERGY), before = zombies(), wolf = wolf();
		combo(Keys.ULTIMATE);
		combined(Keys.ULTIMATE);
		check("one press is enough", channels(Artillery.SALVO));
		ctx.waitTicks(8); // on purpose: it gathers for twenty ticks
		check("nothing leaves while it gathers", zombies() == before && missiles() == 0);
		shot("83_gathers");
		ctx.waitTicks(25);
		shot("83_fires_first_person");
		float after = zombies();
		check("then it fires (" + (before - after) + "), " + missiles() + " missiles in the air", after < before);
		check("without heating (" + of(ResourceType.OVERHEAT) + ")", of(ResourceType.OVERHEAT) <= 10);
		tap(Keys.SECONDARY, 2);
		check("nothing else can be cast", channels(Artillery.SALVO) && cooldown(IronManAbilities.MISSILES) == 0);
		double z = playerZ();
		ctx.getInput().holdKey(Keys.BACK);
		ctx.waitTicks(10);
		ctx.getInput().releaseKey(Keys.BACK);
		check("one still walks", playerZ() - z > 1);
		view3();
		shot("83_fires_behind");
		soon(160, () -> !channelling());
		// It cools at once: the hottest it gets is only seen by whoever looks at every tick.
		float[] hottest = {0};
		soon(20, () -> (hottest[0] = Math.max(hottest[0], of(ResourceType.OVERHEAT))) > 95);
		ctx.waitTicks(4);
		shot("83_vents");
		check("all four are hit (" + (before - zombies()) + ")", hurt(1000) == 4);
		check("not one's own wolf", wolf() == wolf);
		check("then it overheats (" + hottest[0] + ")", hottest[0] > 95);
		check("and rests (" + cooldown(Artillery.SALVO) + " ticks, for " + (energy - of(ResourceType.ARC_ENERGY)) + " energy)", cooldown(Artillery.SALVO) > 1500);
		check("no block was hurt", test(p -> p.level().getBlockState(new BlockPos(60, y - 1, -9)).isSolid()));

		start();
		int now = zombiesAfter(0);
		server(p -> p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
		// It cools at once: looked at from the first tick on. And not for long: it comes to its end by itself.
		check("it ends as the chest comes off", soon(8, () -> !channelling() && of(ResourceType.OVERHEAT) > 95 && cooldown(Artillery.SALVO) > 1500));
		ctx.waitTicks(30);
		now = zombiesAfter(0);
		check("and nothing fires any more", zombiesAfter(20) == now);
		wear(Phase1Suits.MARK_VII);

		start();
		command("execute in minecraft:the_nether run tp @a 60.5 128 0.5 180 2");
		ctx.waitTicks(20);
		sp.getConnection().waitForChunksRender();
		check("it ends in another dimension (" + channelling() + ", " + of(ResourceType.OVERHEAT) + " heat, " + cooldown(Artillery.SALVO) + " ticks)", test(p -> p.level().dimension() == Level.NETHER) && !channelling() && of(ResourceType.OVERHEAT) > 60 && cooldown(Artillery.SALVO) > 1500);
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 2");
		ctx.waitTicks(20);
		sp.getConnection().waitForChunksRender();

		start();
		die();
		check("it ends in death", !channelling());
		live();
		check("nor cold (" + of(ResourceType.OVERHEAT) + " heat)", of(ResourceType.OVERHEAT) > 60);
		check("which does not make it ready again (" + cooldown(Artillery.SALVO) + ")", cooldown(Artillery.SALVO) > 1500);
		server(p -> p.getInventory().clearContent());

		// One that only has gauntlets
		wear(Phase1Suits.MARK_III);
		start();
		check("a suit without missiles fires what it has", missiles() == 0);
		server(p -> p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY));
		command("kill @e[type=minecraft:wolf]");
	}

	/** The game closed in the middle of it; then the same world again. */
	static void left(ClientGameTestContext ctx) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			BranchScenes scenes = new BranchScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("gamemode survival @a");
			scenes.become("iron_man", Artillery.GUNNER);
			scenes.wear(Phase1Suits.MARK_VII);
			scenes.start();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			sp.getConnection().waitForChunksRender();
			BranchScenes scenes = new BranchScenes(ctx, sp, ground);
			scenes.failures = failures;
			scenes.check("back in the game, nothing fires", !scenes.channelling() && scenes.locks() == 0);
			scenes.check("hot (" + scenes.of(ResourceType.OVERHEAT) + ") and not ready (" + scenes.cooldown(Artillery.SALVO) + ")", scenes.of(ResourceType.OVERHEAT) > 60 && scenes.cooldown(Artillery.SALVO) > 1500);
			scenes.check("still a gunner of level 35", scenes.test(p -> Artillery.GUNNER.equals(HeroPowers.progress(p).branch("iron_man")) && HeroPowers.progress(p).level("iron_man") == 35));
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private int zombiesAfter(int ticks) {
		if (ticks > 0) ctx.waitTicks(ticks);
		return Math.round(zombies());
	}

	/** Every weapon, for a second and a half. */
	private void start() {
		if (zombies() == 0) for (int i = 0; i < 3; i++) summonHusk(58 + i * 2.6, -9, 1000);
		view(CameraType.FIRST_PERSON, 180, 2);
		rest();
		combo(Keys.ULTIMATE);
		combined(Keys.ULTIMATE);
		ctx.waitTicks(30);
		check("it fires", soon(40, () -> channels(Artillery.SALVO)));
	}

	// ---- films

	private void films() {
		String only = System.getenv().getOrDefault("MCU_FILM", "");
		ctx.getInput().resizeWindow(1280, 720);
		command("time set 12300");
		language("fr_fr"); // the visor is in one of them
		command("kill @e[type=minecraft:item]");
		command("gamerule advance_time false");
		wear(Phase1Suits.MARK_VII);
		if (only.isEmpty() || only.contains("barrage")) {
			clear();
			for (int i = 0; i < 6; i++) summonHusk(57.4 + i * 1.6, -7.5 - (i % 2) * 2.4, 14);
			view(CameraType.FIRST_PERSON, 180, 2);
			rest();
			FixedCamera.place(ctx, new Vec3(56.6, y + 3.1, 3.0), new Vec3(61.0, y + 1.0, -4.5), 70);
			Film film = Film.start(ctx, "barrage").roll(6);
			ctx.getInput().holdKey(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8));
			film.roll(38);
			ctx.getInput().releaseKey(Reserve.last(com.mcumod.core.abilities.ActionSlot.SLOT_8));
			film.roll(46).stop();
			FixedCamera.leave(ctx);
			ctx.waitTicks(20);
		}
		if (only.isEmpty() || only.contains("unibeam")) {
			clear();
			command("kill @e[type=minecraft:item]");
			wall();
			for (int i = 0; i < 2; i++) summonHusk(60.5, -8.5 - i * 2.5, 34);
			view(CameraType.FIRST_PERSON, 180, 3);
			rest();
			FixedCamera.place(ctx, new Vec3(68.3, y + 3.6, -3.4), new Vec3(60.5, y + 1.3, -4.6), 66);
			Film film = Film.start(ctx, "unibeam").roll(6);
			ctx.getInput().holdKey(Keys.ULTIMATE);
			film.roll(74);
			ctx.getInput().releaseKey(Keys.ULTIMATE);
			film.roll(16).stop();
			check("the wall of the film is whole", wallStands());
			FixedCamera.leave(ctx);
			command("fill 57 " + y + " -5 64 " + (y + 4) + " -4 minecraft:air");
			command("fill 57 " + (y - 1) + " -5 64 " + (y - 1) + " -4 minecraft:grass_block");
		}
		if (only.isEmpty() || only.contains("salvo")) {
			salvoFilm("salvo", false);
			salvoFilm("salvo_yeux", true);
		}
		language("en_us");
	}

	private void salvoFilm(String name, boolean own) {
		clear();
		command("kill @e[type=minecraft:item]");
		ctx.waitTicks(60);
		for (int i = 0; i < 6; i++) summonHusk(54.5 + i * 2.4, -8.5 - (i % 2) * 2.5, i % 2 == 0 ? 90 : 170);
		view(CameraType.FIRST_PERSON, 180, 2);
		rest();
		if (!own) FixedCamera.place(ctx, new Vec3(64.6, y + 2.2, 1.6), new Vec3(60.2, y + 1.15, -2.6), 72);
		Film film = Film.start(ctx, name).roll(4);
		combo(Keys.ULTIMATE);
		combined(Keys.ULTIMATE);
		film.roll(own ? 170 : 180).stop();
		if (!own) FixedCamera.leave(ctx);
		ctx.waitTicks(80);
	}

	// ------------------------------------------------------------------------------------------------ helpers

	/** The page of a path, before anything is chosen. */
	void page(String path, String shot) {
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
	void give(Item... items) {
		server(p -> {
			for (int i = 0; i < items.length; i++) p.getInventory().setItem(i, new ItemStack(items[i]));
			p.getInventory().setSelectedSlot(0);
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(5);
	}

	boolean hasEffect(Holder<MobEffect> effect) {
		return test(p -> husks(p).stream().anyMatch(e -> e.hasEffect(effect)));
	}

	/** Every skill of a path, but those of its other branch. */
	void become(String path, String branch) {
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

	int rank(String skill) {
		return sp.getServer().computeOnServer(s -> HeroPowers.rank(s.getPlayerList().getPlayers().getFirst(), skill));
	}

	/** One alone, that far: hostile, and in no hurry. */
	private void zombie(double z) {
		husk(z, 500);
	}

	void husk(double z, int health) {
		clear();
		summonHusk(60.5, z, health);
		ctx.waitTicks(3);
	}

	void summonHusk(double x, double z, int health) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {NoAI:1b,PersistenceRequired:1b,Health:" + health + "f,attributes:[{id:\"minecraft:max_health\",base:" + health + "},{id:\"minecraft:armor\",base:0}]}");
	}

	void clear() {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(25);
	}

	List<? extends LivingEntity> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	float zombies() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(LivingEntity::getHealth).sum());
	}

	void open(String path) {
		ctx.setScreen(() -> {
			SkillScreen screen = new SkillScreen();
			screen.select(path);
			return screen;
		});
		ctx.waitTicks(4);
	}

	void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}
}
