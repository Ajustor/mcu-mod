package com.mcumod.gametest;

import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.entity.WinterSoldier;
import com.mcumod.phases.winter.MetalArm;
import com.mcumod.phases.winter.Rage;
import com.mcumod.phases.winter.WinterModule;
import com.mcumod.phases.winter.WinterNights;
import com.mcumod.phases.winter.WinterPath;
import com.mcumod.phases.winter.WinterRules;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Winter Soldier: far away, then for good, then on his knees; and what his serum makes of somebody. */
final class WinterScenes extends HydraFights {

	/** Far from where the world begins: he goes near no home. */
	private static final int FAR = 400;

	private WinterScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if ("powers".equals(Played.part(""))) twice(ctx, WinterScenes::new, WinterScenes::powers, null);
		else if ("fight".equals(Played.part(""))) twice(ctx, WinterScenes::new, WinterScenes::alone, null);
		else twice(ctx, WinterScenes::new, WinterScenes::ghost, WinterScenes::again);
	}

	// ------------------------------------------------------------------------------------------------ the ghost

	private void ghost() {
		command("gamerule send_command_feedback false");
		server(p -> {
			p.getInventory().clearContent();
			StoryProgress done = p.getAttachedOrElse(McuAttachments.STORY, StoryProgress.NEW);
			for (String mission : new String[]{"hydra/contact", "hydra/signal", "hydra/scepter", "hydra/laboratory", "hydra/fortress", "wings/plans", "wings/flight"}) done = done.finish("mcu:" + mission);
			p.setAttached(McuAttachments.STORY, done.atLeast("talk:captain_rogers", 0));
		});
		ground(0, 0, 40);
		put(0.5, high, 16.5);
		command("place feature mcu:shield_outpost 0 " + high + " 0");
		face(new Vec3(0.5, high + 1.6, 60));
		check("Captain America is there", within(260, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
		check("and nobody beside him yet", count(StoryEntities.BARNES) == 0);
		word();
		check("he tells of a ghost", goalOf("ghost/shadow") == 1);

		floor();
		ctx.waitTicks(200); // on purpose: nobody may come
		check("nobody by day", count(StoryEntities.WINTER_SOLDIER) == 0);
		command("time set midnight");
		command("effect give @a minecraft:night_vision infinite 0 true");
		for (int i = 1; i <= WinterRules.SHOWS; i++) apparition(i);
		check("three times, and there is something to tell", goalOf("ghost/shadow") == 2);
		ctx.waitTicks(100); // on purpose: nobody may come
		check("then he waits for that", count(StoryEntities.WINTER_SOLDIER) == 0);

		put(0.5, high, 16.5);
		check("Captain America is still there", within(100, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1));
		word();
		check("told, and the next one waits", test(p -> Stories.progress(p).isDone("mcu:ghost/shadow")) && goalOf("ghost/friend") == 0);
		put(16.5, high, 16.5);
		ctx.waitTicks(260); // on purpose: nobody may come
		check("he does not come so near to where the world begins", count(StoryEntities.WINTER_SOLDIER) == 0);

		command("effect give @a minecraft:resistance infinite 2 true");
		put(FAR + 0.5, high, 0.5);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD)));
		check("far from everything, he comes for good", within(900, p -> soldier(p) != null && !soldier(p).isWatching()));
		facing();
		shot("b_he_comes");
		fight();
		knees();
	}

	private void apparition(int i) {
		check(i + ": somebody is watching", until(900, () -> test(p -> soldier(p) != null && soldier(p).isWatching())));
		double away = sp.getServer().computeOnServer(s -> (double) soldier(one(s)).distanceTo(one(s)));
		check(i + ": from far away (" + away + ")", away > WinterRules.NEAR - 2 && away < WinterRules.FAR + 2);
		check(i + ": nothing reaches him", test(p -> !soldier(p).hurtServer(p.level(), p.damageSources().generic(), 50)));
		if (i == 1) {
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> mc.options.fov().set(30));
			facing();
			shot("a_far_away");
			ctx.runOnClient(mc -> mc.options.fov().set(70));
		} else facing();
		check(i + ": looked at, he is gone", until(80, () -> count(StoryEntities.WINTER_SOLDIER) == 0));
		face(new Vec3(FAR + 0.5, high - 20, 0.6));
		sp.getServer().runOnServer(s -> WinterNights.soon(one(s)));
	}

	/** A lawn far from everything, once the land is there to hold it. */
	private void floor() {
		put(FAR + 0.5, high, 0.5);
		check("a lawn to fight on", until(200, () -> {
			ground(FAR, 0, 48);
			return test(p -> !p.level().getBlockState(new BlockPos(FAR - 48, high - 1, -48)).isAir() && !p.level().getBlockState(new BlockPos(FAR + 48, high - 1, 48)).isAir());
		}));
		put(FAR + 0.5, high, 0.5);
	}

	/** The fight and nothing else. */
	private void alone() {
		command("gamerule send_command_feedback false");
		floor();
		command("time set midnight");
		command("effect give @a minecraft:night_vision infinite 0 true");
		command("effect give @a minecraft:resistance infinite 2 true");
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD)));
		check("he comes when he is called", until(100, () -> test(p -> soldier(p) != null || WinterNights.come(p) != null)));
		fight();
	}

	private void fight() {
		check("he gets up to it", until(120, () -> test(p -> soldier(p) != null && soldier(p).action() != Trooper.AWAKEN)));
		// His shield comes back harder than it left.
		server(p -> {
			WinterSoldier him = soldier(p);
			him.setNoAi(true);
			p.teleportTo(him.getX(), him.getY(), him.getZ() + 6);
		});
		facing();
		float[] before = {ownHealth(), him()};
		server(p -> {
			ThrownShield shield = new ThrownShield(p.level(), p, p.getMainHandItem().copy());
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			shield.configure(8, 0);
			Vec3 way = soldier(p).getBoundingBox().getCenter().subtract(shield.position());
			shield.shoot(way.x, way.y, way.z, 1.5f, 0);
			p.level().addFreshEntity(shield);
		});
		check("he catches a shield", until(60, () -> holds(Phase1Items.VIBRANIUM_SHIELD)) && him() == before[1]);
		check("and it comes back hard (" + before[0] + " to " + ownHealth() + ")", ownHealth() < before[0]);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			soldier(p).setNoAi(false);
		});
		boolean[] seen = new boolean[3];
		for (int i = 0; i < 1500 && !(seen[0] && seen[1] && seen[2]); i++) {
			int act = sp.getServer().computeOnServer(s -> soldier(one(s)) == null ? -1 : soldier(one(s)).action());
			int which = act == Trooper.VOLLEY ? 0 : act == Trooper.WIND_UP || act == Trooper.LUNGE ? 1 : act == Trooper.THROW ? 2 : -1;
			if (which >= 0 && !seen[which]) {
				seen[which] = true;
				ctx.waitTicks(8);
				facing();
				shot(new String[]{"c_rifle", "ca_knife", "cb_fist"}[which]);
			}
			if (i % 60 == 0) server(p -> {
				p.setHealth(p.getMaxHealth());
				WinterSoldier him = soldier(p);
				if (him == null) return;
				// Always in the same place: he forgets those who go too far.
				him.teleportTo(FAR + 0.5, high, 0.5);
				p.teleportTo(FAR + 0.5, high, 0.5 + (p.level().getRandom().nextBoolean() ? 5 : 13));
			});
			ctx.waitTick();
		}
		check("the rifle from afar", seen[0]);
		check("the knife", seen[1]);
		check("the fist", seen[2]);
		check("nobody but them hurts him (" + him() + " left)", him() == 240);
		server(p -> {
			WinterSoldier him = soldier(p);
			him.setHealth(him.getMaxHealth() * 0.45f);
		});
		check("then he no longer holds back", until(100, () -> test(p -> soldier(p) != null && soldier(p).action() == Trooper.AWAKEN)));
		until(100, () -> test(p -> soldier(p).action() != Trooper.AWAKEN));
	}

	private float him() {
		return sp.getServer().computeOnServer(s -> soldier(one(s)) == null ? -1 : soldier(one(s)).getHealth());
	}

	private void finishHim() {
		server(p -> {
			WinterSoldier him = soldier(p);
			him.setHealth(1);
			him.hurtServer(p.level(), p.damageSources().playerAttack(p), 50);
		});
	}

	private void knees() {
		finishHim();
		check("beaten, he is on his knees", within(10, p -> soldier(p) != null && soldier(p).isKneeling()) && goalOf("ghost/friend") == 1);
		beside(2.4);
		ctx.waitTicks(20);
		shot("d_on_his_knees");
		check("nobody strikes him then", test(p -> !soldier(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 50)));
		server(p -> soldier(p).standUp());
		check("left alone, he goes", until(20, () -> count(StoryEntities.WINTER_SOLDIER) == 0));
		check("and nothing is lost", goalOf("ghost/friend") == 1);

		sp.getServer().runOnServer(s -> WinterNights.soon(one(s)));
		check("he comes again", within(900, p -> soldier(p) != null));
		until(120, () -> test(p -> soldier(p) != null && soldier(p).action() != Trooper.AWAKEN));
		until(20, () -> test(p -> soldier(p).getTarget() != null));
		finishHim();
		within(10, p -> soldier(p).isKneeling());
		beside(2);
		use();
		check("a word, and he is somebody again", until(20, () -> count(StoryEntities.WINTER_SOLDIER) == 0 && goalOf("ghost/friend") == 2));
		ctx.waitTicks(10);
		shot("e_his_name");
		check("what they gave him is theirs now", carried(WinterModule.SERUM) == 1);
		command("time set noon");
		put(0.5, high, 16.5);
		within(100, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1);
		word();
		check("Captain America knows", test(p -> Stories.progress(p).isDone("mcu:ghost/friend")));
		face(new Vec3(0.5, high + 1.6, 60));
		put(0.5, high, 16.5);
		face(new Vec3(0.5, high + 1.6, 60));
		check("and Bucky comes to the outpost", within(260, p -> all(p.level(), StoryEntities.BARNES).size() == 1));
		server(p -> {
			var bucky = all(p.level(), StoryEntities.BARNES).getFirst();
			p.teleportTo(bucky.getX() - 0.6, bucky.getY(), bucky.getZ() + 2.8);
		});
		ctx.waitTicks(6);
		face(sp.getServer().computeOnServer(s -> all(s.overworld(), StoryEntities.BARNES).getFirst().getEyePosition()));
		settle();
		shot("f_both");
		use();
		ctx.waitTicks(6); // on purpose: nothing may come
		check("he has nothing more to give", carried(WinterModule.SERUM) == 1);
	}

	/** The world loaded again. */
	private void again() {
		check("both are still there, once each", within(200, p -> all(p.level(), StoryEntities.CAPTAIN_ROGERS).size() == 1 && all(p.level(), StoryEntities.BARNES).size() == 1));
		// The other side of it.
		command("execute as @a run mcu side hydra");
		command("time set midnight");
		put(FAR + 0.5, high, 0.5);
		server(p -> p.getInventory().clearContent());
		check("he comes for them too", until(200, () -> test(p -> soldier(p) != null || WinterNights.come(p) != null)));
		until(120, () -> test(p -> soldier(p) != null && soldier(p).action() != Trooper.AWAKEN));
		ctx.waitTicks(5);
		finishHim();
		within(10, p -> soldier(p).isKneeling());
		beside(2);
		use();
		check("HYDRA has its weapon back", until(20, () -> count(StoryEntities.WINTER_SOLDIER) == 0));
		check("and one serum in a life is enough", carried(WinterModule.SERUM) == 0);
	}

	// ------------------------------------------------------------------------------------------------ the serum

	private void powers() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.inject(p, Serum.ERSKINE);
			HeroPowers.addXp(p, Serum.PATH, 1_000_000);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		check("Captain America, both arms his own", test(p -> !MetalArm.shows(p)));
		hold(WinterModule.SERUM);
		ctx.waitTicks(10);
		shot("k01_serum");
		ctx.getInput().holdKey(o -> o.keyUse);
		ctx.waitTicks(45);
		ctx.getInput().releaseKey(o -> o.keyUse);
		check("drunk, one is a Winter Soldier", until(20, () -> test(p -> HeroPowers.has(p, Serum.WINTER) && MetalArm.shows(p))) && carried(WinterModule.SERUM) == 0);
		check("the level stays and the points come back", test(p -> HeroPowers.progress(p).level(Serum.PATH) == HeroProgress.MAX_LEVEL && HeroPowers.progress(p).points(Serum.PATH) == HeroProgress.MAX_LEVEL));
		ctx.waitTicks(10);
		shot("k02_own_arm");
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		settle();
		shot("k03_front");
		view(CameraType.THIRD_PERSON_BACK, 230, 5);
		settle();
		shot("k04_behind");
		List<String> wrong = SkillMapScenes.crossed("winter_soldier", HeroProgress.NEW.inject(Serum.WINTER).tree(Serum.PATH));
		check("a map where nothing crosses " + wrong, wrong.isEmpty());

		learn(WinterPath.FURY);
		tap(Keys.SKILLS, 10);
		shot("k05_skills");
		tap(Keys.SKILLS, 8);
		check("the keys are his", does(ActionSlot.PRIMARY, "winter_fist") && does(ActionSlot.SECONDARY, "winter_catch") && does(ActionSlot.ULTIMATE, "winter_hurl"));
		fist();
		caught();
		hurl();
		rage();
		learn(WinterPath.GHOST);
		smoke();
		server(p -> HeroPowers.inject(p, Serum.ERSKINE));
		check("another serum, and the arm is gone", until(20, () -> test(p -> !MetalArm.shows(p) && Rage.share(p) == 0)));
	}

	private void learn(String way) {
		server(p -> {
			HeroProgress progress = HeroProgress.NEW.inject(Serum.WINTER).addXp(Serum.PATH, 1_000_000).buy(SkillTree.get(way));
			for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(Serum.PATH)) if (node.branch() == null || node.branch().equals(way)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(10);
	}

	private void hold(Item item) {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item)));
		ctx.waitTicks(4);
	}

	private boolean does(ActionSlot slot, String ability) {
		return until(20, () -> ctx.computeOnClient(mc -> Reserve.now(mc.player, slot).equals(ability)));
	}

	private List<? extends Mob> husks(ServerPlayer p) {
		return p.level().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(30), one -> one.getType() == EntityTypes.HUSK);
	}

	private float life() {
		return sp.getServer().computeOnServer(s -> husks(one(s)).stream().map(Mob::getHealth).min(Float::compare).orElse(-1f));
	}

	/** Alone in front of one who does nothing, everything ready. */
	private void dummy(double z) {
		dummy(z, 500);
	}

	private void dummy(double z, float life) {
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> {
			husks(p).forEach(Mob::discard);
			Mob husk = EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND);
			husk.snapTo(60.5, y, z, 0, 0);
			husk.setNoAi(true);
			husk.setPersistenceRequired();
			husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(life);
			husk.setHealth(life);
			p.level().addFreshEntity(husk);
			calm(p);
		});
		ctx.waitTicks(6);
	}

	private void calm(ServerPlayer p) {
		fill(p);
		p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
		p.setHealth(p.getMaxHealth());
		p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(Rage.GAUGE, 0));
	}

	private float gauge() {
		return sp.getServer().computeOnServer(s -> Rage.share(one(s)));
	}

	private void fist() {
		dummy(-2.4);
		tap(Keys.PRIMARY, 0);
		ctx.waitTicks(4);
		shot("m01_fist");
		check("the fist hurts (" + life() + ")", until(10, () -> life() < 492));
		check("and rage builds up (" + gauge() + ")", gauge() > 0.05);
		check("left alone, it falls", until(260, () -> gauge() == 0));
	}

	private void caught() {
		dummy(-9);
		float before = ownHealth();
		tap(Keys.SECONDARY, 0);
		server(p -> {
			Mob husk = husks(p).getFirst();
			EnergyBolt.fire(p.level(), husk, husk.getEyePosition(), p.getEyePosition(), 2, 9, 0, EnergyBolt.TESSERACT);
		});
		ctx.waitTicks(3);
		shot("m02_hand_open");
		check("a shot goes back to whoever fired it (" + life() + ")", until(30, () -> life() < 495));
		check("and does nothing on the way (" + ownHealth() + ")", ownHealth() == before);
		until(80, () -> !test(MetalArm::isOpen));
		ctx.waitTicks(10); // on purpose: the hand is down
		server(p -> {
			Mob husk = husks(p).getFirst();
			EnergyBolt.fire(p.level(), husk, husk.getEyePosition(), p.getEyePosition(), 2, 4, 0, EnergyBolt.TESSERACT);
		});
		check("the hand down, it hurts", until(30, () -> ownHealth() < before));
	}

	private void hurl() {
		dummy(-2.2, 100);
		server(p -> husks(p).getFirst().setNoAi(false));
		ctx.waitTick();
		tap(Keys.ULTIMATE, 0);
		check("thrown far away", until(60, () -> test(p -> husks(p).getFirst().distanceTo(p) > 6)) && life() < 97);
	}

	private void rage() {
		dummy(-2.4);
		float calm = quake();
		check("everybody around feels the ground blow (" + calm + ")", calm > 3);
		dummy(-2.4);
		full();
		float angry = quake();
		check("more so in a rage (" + angry + ")", angry > calm * 1.5);
		shot("m03_ground_blow");

		dummy(-2.4);
		full();
		float health = ownHealth();
		server(p -> p.hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 10));
		float most = health - ownHealth();
		server(this::calm);
		ctx.waitTicks(25);
		server(p -> p.hurtServer(p.level(), p.damageSources().mobAttack(husks(p).getFirst()), 10));
		float least = health - ownHealth();
		check("but one is easier to hurt (" + most + ", calm " + least + ")", most > least * 1.1 && most < least * 1.2);
		shot("m04_gauge");
	}

	private void full() {
		server(p -> {
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(Rage.GAUGE, true).with(Rage.GAUGE, WinterRules.FULL));
			Rage.stir(p);
		});
	}

	private float quake() {
		float before = life();
		var key = com.mcumod.gametest.Reserve.key(ctx, ActionSlot.SLOT_6);
		tap(key, 0);
		until(20, () -> life() < before);
		return before - life();
	}

	private void smoke() {
		dummy(-2.4);
		var key = com.mcumod.gametest.Reserve.key(ctx, ActionSlot.SLOT_6);
		tap(key, 4);
		shot("m05_smoke");
		check("in the smoke, nobody sees them", until(20, () -> test(AgentAbilities::isHidden)));
		float before = life();
		tap(Keys.PRIMARY, 0);
		until(20, () -> life() < before);
		float first = before - life();
		check("the first blow shows them", until(20, () -> test(p -> !AgentAbilities.isHidden(p))));
		dummy(-2.4);
		float again = life();
		tap(Keys.PRIMARY, 0);
		until(30, () -> life() < again);
		float plain = again - life();
		check("and is worth more than another (" + first + ", then " + plain + ")", first > plain * 1.6);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private static ServerPlayer one(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private WinterSoldier soldier(ServerPlayer p) {
		return all(p.level(), StoryEntities.WINTER_SOLDIER).stream().findFirst().orElse(null);
	}

	private void facing() {
		Vec3 at = sp.getServer().computeOnServer(s -> soldier(one(s)) == null ? null : soldier(one(s)).getEyePosition());
		if (at != null) face(at);
	}

	private void beside(double away) {
		server(p -> p.teleportTo(soldier(p).getX(), soldier(p).getY(), soldier(p).getZ() + away));
		ctx.waitTicks(4);
		face(sp.getServer().computeOnServer(s -> soldier(one(s)).position().add(0, 1, 0)));
	}

	private void word() {
		server(p -> {
			var cap = all(p.level(), StoryEntities.CAPTAIN_ROGERS).getFirst();
			p.teleportTo(cap.getX(), cap.getY(), cap.getZ() + 2.3);
		});
		ctx.waitTicks(4);
		face(sp.getServer().computeOnServer(s -> all(s.overworld(), StoryEntities.CAPTAIN_ROGERS).getFirst().getEyePosition()));
		use();
		ctx.waitTicks(6);
	}

	/** Which goal of it is next; -1 when none is, or nobody asks for it. */
	private int goalOf(String mission) {
		return sp.getServer().computeOnServer(s -> {
			var story = Stories.of(one(s).registryAccess());
			var progress = Stories.progress(one(s));
			return story.open(progress).stream().filter(it -> it.id().equals("mcu:" + mission)).findFirst().map(it -> story.current(progress, it)).orElse(-1);
		});
	}
}
