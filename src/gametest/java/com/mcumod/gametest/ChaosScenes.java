package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.render.chaos.ChaosClient;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.chaos.ChaosAttachments;
import com.mcumod.phases.chaos.ChaosGlide;
import com.mcumod.phases.chaos.ChaosPath;
import com.mcumod.phases.chaos.ChaosRules;
import com.mcumod.phases.chaos.Dread;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.world.Post;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The path of Wanda: how it wakes up, its trunk, its two ways. */
final class ChaosScenes extends HydraFights {

	private static final int LAB = 300;

	private ChaosScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, ChaosScenes::new, ChaosScenes::path, ChaosScenes::again);
	}

	private void path() {
		awakening();
		command("tp @a 60.5 " + y + " 0.5 180 0");
		settle();
		server(p -> dress(p, Costumes.SCARLET_WITCH));
		bolt();
		grasp();
		glide();
		learn(null);
		shield();
		dread();
		scarlet();
		guardian();
		nothingLeft();
	}

	// ------------------------------------------------------------------------------------------------ the sceptre

	private boolean called() {
		return test(p -> p.getAttachedOrElse(ChaosAttachments.CALLED, false));
	}

	/** Guards, and Zemo with them: whoever does this has beaten them first. */
	private void alone(BlockPos machine) {
		server(p -> {
			for (Mob one : p.level().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(80))) one.hurtServer(p.level(), p.damageSources().genericKill(), 1_000_000);
		});
		face(Vec3.atCenterOf(machine));
		use();
		check("its radio is off", test(p -> p.level().getBlockState(machine).getValue(com.mcumod.phases.story.world.TransmitterBlock.SILENT)));
		check("nobody is left there", soon(60, () -> test(p -> p.level().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(80)).stream().noneMatch(LivingEntity::isAlive))));
	}

	private void awakening() {
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase2Items.LOKI_SCEPTER)));
		ctx.waitTicks(45); // on purpose: twice the time it takes to look around
		check("anywhere else the sceptre says nothing", !called());
		build("hydra_laboratory", LAB);
		BlockPos machine = new BlockPos(LAB, high, 0).offset(Post.HYDRA_LABORATORY.at);
		put(LAB + 0.5, high - 12, 8.5);
		server(p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.RESISTANCE, 2000, 4)));
		command("gamemode survival @a");
		within(100, p -> p.level().getEntitiesOfClass(HydraAgent.class, new AABB(p.blockPosition()).inflate(60)).size() == 7);
		server(p -> {
			p.removeAllEffects();
		});
		alone(machine);
		command("gamemode survival @a");
		face(Vec3.atCenterOf(machine).add(0, 3, 0)); // a machine at hand is used first
		check("in a laboratory it answers", soon(60, this::called));
		server(p -> p.setHealth(p.getMaxHealth()));
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(30);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(10);
		check("let go, it has only hurt", soon(20, () -> test(p -> p.getHealth() < p.getMaxHealth() && !HeroPowers.has(p, ChaosPath.PATH))));
		server(p -> {
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(10); // nothing comes back meanwhile
		});
		FixedCamera.place(ctx, new Vec3(LAB + 2.9, high - 10.4, 5.2), new Vec3(LAB + 0.5, high - 11, 8.5), 75);
		Film film = Film.start(ctx, "awakening");
		ctx.getInput().holdKey(options -> options.keyUse);
		film.roll(100);
		shot("c01_sceptre");
		film.until(60, () -> test(p -> HeroPowers.has(p, ChaosPath.PATH)));
		ctx.getInput().releaseKey(options -> options.keyUse);
		film.roll(6);
		shot("c02_awake");
		film.roll(12).stop();
		FixedCamera.leave(ctx);
		check("held to the end, it wakes her up (" + test(p -> HeroPowers.has(p, ChaosPath.PATH)) + ")", test(p -> HeroPowers.has(p, ChaosPath.PATH)));
		float left = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
		check("alive, barely (" + left + ")", left > 0 && left < 10);
		check("the sceptre is still there, with its stone", carried(Phase2Items.LOKI_SCEPTER) == 1);
		check("and the challenge is done", test(p -> p.getAdvancements().getOrStartProgress(p.level().getServer().getAdvancements().get(com.mcumod.McuMod.id("scarlet_witch"))).isDone()));
		check("it no longer calls", soon(40, () -> !called()));
		server(this::reset);
		server(p -> HeroPowers.grantPath(p, ChaosPath.PATH));
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void husk(double x, double z, String more) {
		command("summon minecraft:husk " + x + " " + y + " " + z + " {PersistenceRequired:1b,Rotation:[0f,0f],Health:140f,attributes:[{id:\"minecraft:max_health\",base:140},{id:\"minecraft:armor\",base:0}]" + more + "}");
	}

	private void none() {
		command("kill @e[type=minecraft:husk]");
		ctx.waitTicks(22);
	}

	private List<? extends Mob> husks(ServerPlayer p) {
		return p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
	}

	private float lost(double x) {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().filter(h -> Math.abs(h.getX() - x) < 0.6).mapToDouble(h -> 140 - h.getHealth()).sum());
	}

	private float lost() {
		return sp.getServer().computeOnServer(s -> (float) husks(s.getPlayerList().getPlayers().getFirst()).stream().mapToDouble(h -> 140 - h.getHealth()).sum());
	}

	private void ready() {
		refill();
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY);
			p.setHealth(p.getMaxHealth());
		});
		ctx.waitTicks(2);
	}

	private float mana() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.MYSTIC_MANA));
	}

	private float chaos() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAttachedOrCreate(McuAttachments.RESOURCES).get(ChaosPath.CHAOS));
	}

	/** What is left of her own life. */
	private float own() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	/** The trunk, and one way if it is named. */
	private void learn(String way) {
		server(p -> {
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			HeroPowers.addXp(p, ChaosPath.PATH, 1_000_000);
			HeroProgress progress = HeroPowers.progress(p);
			if (way != null) progress = progress.buy(SkillTree.get(way));
			for (int pass = 0; pass < 6; pass++) for (SkillNode node : SkillTree.ofPath(ChaosPath.PATH)) if (node.branch() == null || node.branch().equals(way)) progress = progress.buy(node);
			p.setAttached(McuAttachments.HERO_PROGRESS, progress);
		});
		ctx.waitTicks(24);
	}

	// ------------------------------------------------------------------------------------------------ what one has at once

	private void bolt() {
		view(CameraType.FIRST_PERSON, 180, 3);
		husk(60.5, -7.5, ",NoAI:1b");
		husk(61.7, -7.5, ",NoAI:1b");
		ctx.waitTicks(4);
		ready();
		FixedCamera.place(ctx, new Vec3(65.5, y + 2.2, 1.6), new Vec3(60.5, y + 1.1, -3.5), 70);
		Film film = Film.start(ctx, "bolt").roll(2);
		ctx.getInput().holdKey(Keys.PRIMARY);
		film.roll(1);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		film.roll(2);
		shot("c03_bolt");
		film.roll(12).stop();
		FixedCamera.leave(ctx);
		float whole = lost(60.5), half = lost(61.7);
		check("a bolt (" + whole + "), and half of it beside (" + half + ")", Math.abs(whole - ChaosRules.BOLT) < 0.6 && Math.abs(half - ChaosRules.BOLT / 2) < 0.6);
		check("no chaos in whoever chose no way", chaos() == 0);
		none();
	}

	private void grasp() {
		view(CameraType.FIRST_PERSON, 180, 0);
		husk(60.5, -6.5, "");
		husk(60.5, -14.5, ",NoAI:1b");
		ctx.waitTicks(3);
		ready();
		FixedCamera.place(ctx, new Vec3(67.5, y + 2.6, 1.5), new Vec3(60.5, y + 1.6, -4.5), 75);
		Film film = Film.start(ctx, "grasp").roll(2);
		ctx.getInput().holdKey(Keys.SECONDARY);
		film.roll(14);
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, -18));
		film.roll(24);
		check("lifted, he hangs", test(p -> husks(p).stream().anyMatch(h -> h.getY() > y + 1 && h.distanceTo(p) < 6)));
		shot("c04_grasp");
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 0));
		film.roll(12);
		ctx.getInput().releaseKey(Keys.SECONDARY);
		film.roll(20).stop();
		FixedCamera.leave(ctx);
		float all = lost();
		check("thrown, it hurts him and whom he meets (" + all + ")", soon(40, () -> lost() > ChaosRules.THROWN * 1.5));
		none();

		// A thing that lies there.
		command("summon minecraft:item 60.5 " + y + " -3.5 {Item:{id:\"minecraft:iron_block\",count:1},PickupDelay:32767}");
		ctx.waitTicks(10);
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 20));
		ctx.waitTicks(3);
		ready();
		ctx.getInput().holdKey(Keys.SECONDARY);
		ctx.waitTicks(12);
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, -25));
		ctx.waitTicks(14);
		check("an object too", soon(20, () -> test(p -> p.level().getEntities(EntityTypes.ITEM, e -> e.getY() > y + 1.5).size() == 1)));
		ctx.getInput().releaseKey(Keys.SECONDARY);
		command("kill @e[type=minecraft:item]");
		ctx.waitTicks(5);
		server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), 180, 0));
		ready();
		float before = mana();
		tap(Keys.SECONDARY, 4);
		check("on nothing, it costs nothing", mana() >= before - 3);
	}

	private void leap() {
		for (int i = 0; i < 2; i++) {
			ctx.getInput().holdKey(options -> options.keyJump);
			ctx.waitTicks(1);
			ctx.getInput().releaseKey(options -> options.keyJump);
			ctx.waitTicks(2);
		}
	}

	private boolean glides() {
		return test(ChaosGlide::glides);
	}

	private void glide() {
		command("gamerule fall_damage true");
		ready();
		FixedCamera.place(ctx, new Vec3(70.5, y + 9, -4), new Vec3(60.5, y + 11, -6), 80);
		command("tp @a 60.5 " + (y + 14) + " 0.5 180 0");
		leap();
		check("two jumps in the air, and she glides", soon(20, this::glides));
		Vec3 from = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		Film film = Film.start(ctx, "glide");
		ctx.getInput().holdKey(options -> options.keyUp);
		film.roll(40);
		Vec3 to = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		check("far and slowly (" + from.subtract(to) + ")", from.z - to.z > 12 && from.y - to.y < 4 && from.y - to.y > 0.5);
		shot("c05_glide");
		ctx.getInput().releaseKey(options -> options.keyUp);
		film.stop();
		FixedCamera.leave(ctx);
		ready();
		ctx.getInput().holdKey(options -> options.keyShift);
		check("down to the ground", soon(100, () -> test(p -> p.onGround())));
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("which ends it, without a scratch", soon(10, () -> !glides()) && own() > 19.5f);

		command("tp @a 60.5 " + (y + 5) + " 0.5 180 0");
		leap();
		check("again", soon(10, this::glides));
		ctx.waitTicks(8);
		leap();
		check("twice more, and she drops", soon(10, () -> !glides()));
		ctx.waitTicks(25);

		command("tp @a 60.5 " + (y + 30) + " 0.5 180 0");
		leap();
		soon(10, this::glides);
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.MYSTIC_MANA, 6)));
		check("without magic nothing carries her", soon(40, () -> !glides()));
		command("tp @a 60.5 " + y + " 0.5 180 0");
		command("gamerule fall_damage false");
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------------------------------------ what is learnt

	private void shield() {
		view(CameraType.FIRST_PERSON, 180, 0);
		ready();
		FixedCamera.place(ctx, new Vec3(63.6, y + 2.2, -3.4), new Vec3(60.5, y + 1, 0.5), 70);
		Film film = Film.start(ctx, "shield").roll(2);
		ctx.getInput().holdKey(Keys.UTILITY);
		film.roll(10);
		float before = mana(), whole = own();
		command("summon minecraft:arrow 60.5 " + (y + 1.2) + " 6.5 {Motion:[0.0,0.1,-1.6],damage:4.0}");
		film.roll(8);
		shot("c06_shield");
		film.roll(4);
		check("an arrow from behind stops there (" + own() + " of " + whole + ")", own() == whole);
		server(p -> p.hurtServer(p.level(), p.damageSources().explosion(null, null), 6));
		server(p -> p.level().explode(null, p.getX() + 2, p.getY(), p.getZ(), 2, net.minecraft.world.level.Level.ExplosionInteraction.NONE));
		film.roll(14).stop();
		FixedCamera.leave(ctx);
		float cost = before - mana();
		check("each costs magic (" + cost + ")", cost > 2 * ChaosRules.PER_BLOW);
		shot("c07_from_inside");
		server(p -> p.hurtServer(p.level(), p.damageSources().starve(), 2));
		check("hunger goes through", own() < whole);
		ctx.getInput().releaseKey(Keys.UTILITY);
		ctx.waitTicks(25);
		float had = own();
		server(p -> p.level().explode(null, p.getX() + 2, p.getY(), p.getZ(), 2, net.minecraft.world.level.Level.ExplosionInteraction.NONE));
		soon(20, () -> own() < had);
		check("let go, nothing stops anything (" + had + ", " + own() + ")", own() < had);
	}

	private void dread() {
		view(CameraType.FIRST_PERSON, 180, 0);
		for (double x : new double[]{57.9, 59.2, 60.5, 61.8, 63.1}) husk(x, -6.5, "");
		command("summon minecraft:iron_golem 40.5 " + y + " -30.5 {NoAI:1b}");
		within(60, p -> husks(p).stream().anyMatch(h -> h.getTarget() == p));
		ready();
		FixedCamera.place(ctx, new Vec3(67.5, y + 4, 2.5), new Vec3(60.5, y + 1, -5), 75);
		Film film = Film.start(ctx, "dread").roll(2);
		ctx.getInput().holdKey(Keys.ULTIMATE);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		film.roll(9);
		shot("c08_dread");
		check("two run, three turn", test(p -> husks(p).stream().filter(Dread::isAfraid).count() == 2));
		check("and none is after her", soon(20, () -> test(p -> husks(p).stream().noneMatch(h -> h.getTarget() == p))));
		film.roll(50).stop();
		FixedCamera.leave(ctx);
		check("who is afraid is far", test(p -> husks(p).stream().filter(Dread::isAfraid).peek(h -> McuMod.LOGGER.info("[check] runs at {} blocks", h.distanceTo(p))).allMatch(h -> h.distanceTo(p) > 8)));
		check("the others fight each other (" + lost() + ")", soon(70, () -> lost() > 2));
		check("it passes", soon(160, () -> test(p -> husks(p).stream().noneMatch(Dread::isAfraid))));
		command("kill @e[type=minecraft:iron_golem]");
		none();
		ready();
		float before = mana();
		tap(Keys.ULTIMATE, 4);
		check("nobody there: it costs nothing", mana() >= before);
	}

	// ------------------------------------------------------------------------------------------------ the two ways

	private void scarlet() {
		learn(ChaosPath.SCARLET);
		view(CameraType.FIRST_PERSON, 180, 0);
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, without(p, ChaosPath.UNBOUND)));
		for (int i = 0; i < 6; i++) husk(60.5 + 4 * Math.cos(i), 0.5 + 4 * Math.sin(i), ",NoAI:1b");
		ctx.waitTicks(4);
		ready();
		FixedCamera.place(ctx, new Vec3(69.5, y + 5.5, 6.5), new Vec3(60.5, y + 1, 0.5), 70);
		Film film = Film.start(ctx, "hex").roll(2);
		ctx.getInput().holdKey(Keys.SLOT_5);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.SLOT_5);
		film.roll(5);
		shot("c09_hex");
		film.roll(20).stop();
		FixedCamera.leave(ctx);
		check("the hex strikes them all (" + lost() + ")", lost() > 6 * ChaosRules.STORM);
		float risen = chaos();
		check("and chaos rises (" + risen + ")", risen > 15);
		shot("c10_gauge");
		none();

		husk(60.5, -5.5, ",NoAI:1b");
		ctx.waitTicks(4);
		chaosAt(0);
		ready();
		tap(Keys.PRIMARY, 4);
		float calm = lost();
		chaosAt(80);
		ready();
		tap(Keys.PRIMARY, 4);
		float wild = lost() - calm;
		check("the more of it, the harder she strikes (" + calm + ", " + wild + ")", wild > calm * 1.2);
		none();

		husk(60.5, -3.5, ",NoAI:1b");
		ctx.waitTicks(4);
		ready();
		float whole = own();
		FixedCamera.place(ctx, new Vec3(67.5, y + 4, 6.5), new Vec3(60.5, y + 1, 0), 70);
		film = Film.start(ctx, "escape").roll(2);
		chaosAt(99);
		ctx.getInput().holdKey(Keys.PRIMARY);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.PRIMARY);
		film.roll(4);
		shot("c11_escape");
		film.roll(14).stop();
		FixedCamera.leave(ctx);
		check("too much of it gets away (" + lost() + ")", lost() > ChaosRules.ESCAPE && chaos() < 30);
		check("and hurts her (" + whole + ", " + own() + ")", own() < whole - 3);
		chaosAt(99);
		ready();
		server(p -> p.setHealth(3));
		tap(Keys.PRIMARY, 8);
		check("without killing her (" + own() + ")", own() > 0 && own() < 3);
		learn(ChaosPath.SCARLET);
		chaosAt(99);
		ready();
		whole = own();
		tap(Keys.PRIMARY, 8);
		check("unbound, it no longer does", own() == whole && chaos() < 30);
		none();
	}

	private static HeroProgress without(ServerPlayer p, String skill) {
		HeroProgress progress = HeroProgress.NEW.addXp(ChaosPath.PATH, 1_000_000).buy(SkillTree.get(ChaosPath.SCARLET));
		for (int pass = 0; pass < 6; pass++) for (SkillNode node : SkillTree.ofPath(ChaosPath.PATH)) if (!node.id().equals(skill) && !ChaosPath.WARDEN.equals(node.branch())) progress = progress.buy(node);
		return progress;
	}

	private void chaosAt(float much) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).setEnabled(ChaosPath.CHAOS, true).with(ChaosPath.CHAOS, much)));
	}

	private void guardian() {
		learn(ChaosPath.WARDEN);
		check("a guardian has no such gauge", soon(30, () -> chaos() == 0));
		view(CameraType.FIRST_PERSON, 180, 0);
		command("summon minecraft:wolf 62.5 " + y + " 0.5 {NoAI:1b,Health:4f}");
		ctx.waitTicks(2);
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> w.tame(p)));
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> w.setHealth(4)));
		ready();
		server(p -> p.setHealth(6));
		FixedCamera.place(ctx, new Vec3(69.5, y + 5, 7.5), new Vec3(61.5, y + 1, 0.5), 70);
		Film film = Film.start(ctx, "aegis").roll(2);
		ctx.getInput().holdKey(Keys.SLOT_5);
		film.roll(2);
		ctx.getInput().releaseKey(Keys.SLOT_5);
		film.roll(6);
		shot("c12_aegis");
		film.roll(20).stop();
		FixedCamera.leave(ctx);
		check("the aegis heals her (" + own() + ")", own() > 11);
		check("and guards her", test(p -> p.hasEffect(MobEffects.ABSORPTION) && p.hasEffect(MobEffects.RESISTANCE)));
		check("and her wolf", test(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).stream().allMatch(w -> w.getHealth() > 10 && w.hasEffect(MobEffects.RESISTANCE))));
		server(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).forEach(w -> {
			w.removeAllEffects();
			w.setHealth(w.getMaxHealth());
		}));
		ready();
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(5);
		server(p -> p.level().explode(null, 62.5, y, 2.5, 2, net.minecraft.world.level.Level.ExplosionInteraction.NONE));
		ctx.waitTicks(3); // on purpose: time enough to be hurt
		check("her shield covers it as well", test(p -> p.level().getEntities(EntityTypes.WOLF, e -> true).stream().allMatch(w -> w.getHealth() == w.getMaxHealth())));
		ctx.getInput().releaseKey(Keys.UTILITY);
		command("kill @e[type=minecraft:wolf]");
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------------------------------------ nothing stays

	private void nothingLeft() {
		ready();
		command("tp @a 60.5 " + (y + 20) + " 0.5 180 0");
		leap();
		check("she glides once more", soon(20, this::glides));
		command("execute in minecraft:the_nether run tp @a 0.5 200 0.5");
		ctx.waitTicks(5);
		check("not in another world", soon(20, () -> !glides()));
		command("execute in minecraft:overworld run tp @a 60.5 " + (y + 20) + " 0.5 180 0");
		ctx.waitTicks(10);
		command("tp @a 60.5 " + (y + 20) + " 0.5 180 0");
		ready();
		leap();
		soon(20, this::glides);
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE));
		check("nor without the power", soon(20, () -> !glides()));
		check("and nobody sees red", ctx.computeOnClient(mc -> ChaosClient.fear()) == 0);
		server(p -> HeroPowers.grantPath(p, ChaosPath.PATH));
		command("tp @a 60.5 " + (y + 20) + " 0.5 180 0");
		leap();
		soon(20, this::glides);
	}

	private void again() {
		ctx.waitTicks(20);
		check("the power is saved, not the glide", soon(20, () -> test(p -> HeroPowers.has(p, ChaosPath.PATH) && !ChaosGlide.glides(p))));
	}
}
