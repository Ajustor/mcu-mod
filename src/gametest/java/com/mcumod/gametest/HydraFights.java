package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.JournalScreen;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.StoryProgress;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.NickFury;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.ShieldAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The first act: a mission from its start to its end with the keys and the mouse, a fight with each kind of soldier, the Red Skull, and saving. */
class HydraFights extends HeroScenes {

	/** Above the shallow flat world: the fortress goes fourteen blocks down. */
	final int high = y + 20;

	HydraFights(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	private interface Scene {
		void play(HydraFights scenes);
	}

	/** Plays one part, saves, and looks at the world again after opening it. */
	private static void twice(ClientGameTestContext ctx, Scene first, Scene again) {
		twice(ctx, HydraFights::new, first::play, again == null ? null : again::play);
	}

	interface Maker<T extends HydraFights> {
		T make(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground);
	}

	static <T extends HydraFights> void twice(ClientGameTestContext ctx, Maker<T> maker, java.util.function.Consumer<T> first, java.util.function.Consumer<T> again) {
		int ground, failures;
		TestWorldSave save;
		List<MobEffectInstance> before = new ArrayList<>();
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			T scenes = maker.make(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode survival @a"}) scenes.command(command);
			first.accept(scenes);
			failures = scenes.failures;
			// Whoever was fighting goes on as soon as the world is there again, before the scene can do anything about it.
			if (again != null) scenes.server(p -> {
				before.addAll(p.getActiveEffects().stream().map(MobEffectInstance::new).toList());
				p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 4));
			});
			save = sp.getWorldSave();
		}
		if (again != null) try (TestSingleplayerContext sp = save.open()) {
			sp.getConnection().waitForChunksRender();
			T scenes = maker.make(ctx, sp, ground);
			scenes.failures = failures;
			scenes.server(p -> {
				p.removeEffect(MobEffects.RESISTANCE);
				before.stream().filter(effect -> effect.is(MobEffects.RESISTANCE)).forEach(p::addEffect);
			});
			again.accept(scenes);
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	static void story(ClientGameTestContext ctx) {
		if ("world".equals(Played.part())) {
			world(ctx);
			return;
		}
		switch (Played.part("")) {
			case "rest" -> twice(ctx, HydraFights::rest, HydraFights::restAgain);
			case "early" -> twice(ctx, HydraFights::early, null);
			case "walk" -> twice(ctx, HydraFights::walks, null);
			default -> twice(ctx, HydraFights::mission, HydraFights::missionAgain);
		}
	}

	static void hydra(ClientGameTestContext ctx) {
		String part = Played.part("");
		if (part.equals("helmet")) {
			twice(ctx, HydraFights::helmet, null);
			return;
		}
		if (part.equals("givers") || part.equals("story")) {
			HostScenes.play(ctx, part);
			return;
		}
		if (!part.equals("boss")) twice(ctx, HydraFights::kinds, null);
		if (!part.equals("kinds")) twice(ctx, HydraFights::boss, HydraFights::bossAgain);
	}

	// ------------------------------------------------------------------------------------------------ tools

	<T extends Entity> List<? extends T> all(ServerLevel level, EntityType<T> type) {
		return level.getEntities(type, Entity::isAlive);
	}

	int count(EntityType<?> type) {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(type, Entity::isAlive).size());
	}

	boolean within(int ticks, Predicate<ServerPlayer> what) {
		for (int i = 0; i < ticks; i++) {
			if (test(what)) return true;
			ctx.waitTick();
		}
		return test(what);
	}

	void use() {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(3);
	}

	void hit() {
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(2);
	}

	/** Turned towards that point, from where one stands. */
	void face(Vec3 at) {
		server(p -> {
			Vec3 to = at.subtract(p.getEyePosition());
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
			p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
		});
		ctx.waitTicks(3);
	}

	void put(double x, double y, double z) {
		command("tp @a " + x + " " + y + " " + z);
		ctx.waitTicks(3);
	}

	/** In the units of the interface, from the middle of the screen. */
	void click(int dx, int dy) {
		double[] at = ctx.computeOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			return new double[]{(mc.getWindow().getGuiScaledWidth() / 2 + dx) * scale, (mc.getWindow().getGuiScaledHeight() / 2 + dy) * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(1); // the left one
		ctx.waitTicks(6);
	}

	boolean journalOpen() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof JournalScreen);
	}

	/** The journal says so, as soon as the server has had the time to tell. */
	private boolean told(String goal) {
		for (int i = 0; i < 3 && !goal().equals(goal); i++) ctx.waitTick();
		return goal().equals(goal);
	}

	String goal() {
		return ctx.computeOnClient(mc -> {
			StoryHud.Next next = StoryHud.next(mc.player);
			return next == null ? "none" : next.entry().mission().id() + "#" + next.goal();
		});
	}

	private boolean done(String mission) {
		return test(p -> Stories.progress(p).isDone("mcu:hydra/" + mission));
	}

	boolean has(net.minecraft.world.item.Item item) {
		return test(p -> p.getInventory().countItem(item) > 0);
	}

	void ground(int x, int z, int radius) {
		command("fill " + (x - radius) + " " + (high - 1) + " " + (z - radius) + " " + (x + radius) + " " + (high - 1) + " " + (z + radius) + " minecraft:grass_block");
	}

	/** Walks up to the nearest of them, hits until nothing is left. */
	boolean slay(EntityType<?> type, int limit) {
		for (int i = 0; i < limit; i++) {
			Vec3 at = sp.getServer().computeOnServer(s -> {
				ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				Entity e = s.overworld().getEntities(type, Entity::isAlive).stream().min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(p))).orElse(null);
				if (e == null) return null;
				p.setHealth(p.getMaxHealth());
				Vec3 beside = com.mcumod.phases.story.world.Garrison.spot(s.overworld(), e.position(), 1.4, 2, 30);
				if (beside != null) p.teleportTo(beside.x, beside.y, beside.z);
				return e.getBoundingBox().getCenter();
			});
			if (at == null) return true;
			ctx.waitTicks(2);
			face(at);
			hit();
			ctx.waitTicks(9);
		}
		return false;
	}

	/**
	 * One of the masters of a place, in the open, against somebody who flies over him and shoots: he goes on fighting, and is hurt.
	 *
	 * @param reaches whether he has something for whoever is that high
	 */
	void hovers(EntityType<? extends com.mcumod.phases.story.entity.StoryBoss> type, String name, double height, boolean reaches) {
		put(0.5, high + height, 0.5);
		com.mcumod.phases.story.entity.StoryBoss one = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			p.getAbilities().mayfly = p.getAbilities().flying = true;
			p.onUpdateAbilities();
			var boss = type.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			boss.snapTo(0.5, high, 6.5, 180, 0);
			boss.setHomeTo(new net.minecraft.core.BlockPos(0, high, 0), 16);
			boss.awaken();
			s.overworld().addFreshEntity(boss);
			return boss;
		});
		check(name + " gets up", within(200, p -> one.action() != Trooper.AWAKEN));
		int[] felt = {0};
		boolean stays = true;
		// Which attack comes is drawn by lot: whoever has one that goes up there is given the time to come to it.
		for (int i = 0; i < 2400 && stays && (i < 400 || felt[0] == 0 && (reaches || i < 1000)); i++) {
			if (i % 10 == 0) command("tp @a 0.5 " + (high + height) + " 0.5");
			stays = test(p -> {
				if (p.hurtTime > 0) felt[0]++;
				p.setHealth(p.getMaxHealth());
				return !one.isRemoved();
			});
			ctx.waitTick();
		}
		shot("up_" + name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_') + "_" + (int) height);
		check(name + " goes on fighting somebody " + (int) height + " blocks up", stays);
		check(name + " can be shot from there", within(200, p -> {
			if (one.action() == Trooper.AWAKEN) return false;
			float had = one.getHealth();
			one.damageCooldownTime = 0;
			one.hurtServer(p.level(), p.damageSources().playerAttack(p), 5);
			return one.getHealth() < had;
		}));
		McuMod.LOGGER.info("[check] {} and somebody {} blocks up: hurt for {} ticks", name, height, felt[0]);
		if (reaches) check(name + " answers somebody " + (int) height + " blocks up", felt[0] > 0);
		server(p -> p.level().getEntities((Entity) null, p.getBoundingBox().inflate(80), e -> e != p).forEach(Entity::discard));
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------------------------------------ a mission

	private void mission() {
		ground(0, 0, 60);
		put(0.5, high, 40.5);
		check("starts with the first contact (" + goal() + ")", goal().equals("contact#0"));
		shot("s01_reminder");
		tap(Keys.JOURNAL, 8);
		check("the journal opens by its key", journalOpen());
		shot("s02_journal");
		tap(Keys.JOURNAL, 6);
		check("and closes by it", !journalOpen());

		command("place feature mcu:shield_outpost 0 " + high + " 0");
		check("Nick Fury and his agents are at the outpost", within(120, p -> all(p.level(), StoryEntities.NICK_FURY).size() == 1 && all(p.level(), StoryEntities.SHIELD_AGENT).size() == 3));
		put(0.5, high, 16.5);
		face(new Vec3(0.5, high + 1.6, 0.5));
		ctx.waitTicks(30);
		settle();
		shot("s03_shield_outpost");
		check("the outpost is reached (" + goal() + ")", goal().equals("contact#1"));
		// On foot, through the door.
		ctx.getInput().holdKey(options -> options.keyUp);
		for (int i = 0; i < 100 && test(p -> p.getZ() > 2.2); i++) ctx.waitTick();
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(6);
		face(new Vec3(0.5, high + 1.4, -0.5));
		shot("s04_nick_fury");
		use();
		check("a word with him ends the first mission", done("contact"));
		check("and gives his pager", has(StoryItems.FURY_PAGER));
		ctx.waitTicks(80);
		shot("s05_what_he_says");
		check("next: the signal (" + goal() + ")", goal().equals("signal#0"));
		check("he cannot be hurt", test(p -> {
			NickFury fury = all(p.level(), StoryEntities.NICK_FURY).getFirst();
			return !fury.hurtServer(p.level(), p.damageSources().playerAttack(p), 50) && fury.getHealth() == fury.getMaxHealth();
		}));

		tap(Keys.JOURNAL, 8);
		shot("s06_journal_signal");
		click(56, 107 - 18);
		check("the reminder is put away by a click", test(p -> Stories.progress(p).quiet()));
		click(-100, -107 + 26 + 17 + 8);
		shot("s07_journal_past_mission");
		click(56, 107 - 18);
		check("and brought back", test(p -> !Stories.progress(p).quiet()));
		tap(Keys.JOURNAL, 6);

		signal();
	}

	private void signal() {
		command("gamemode creative @a");
		put(200.5, high + 30, 60.5);
		command("forceload add 160 -40 240 40");
		settle();
		ground(200, 0, 40);
		command("place feature mcu:hydra_outpost 200 " + high + " 0");
		server(p -> {
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
			p.getInventory().setSelectedSlot(4);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
		});
		put(200.5, high, 34.5);
		command("gamemode survival @a");
		check("the garrison takes its posts", within(80, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() == 4 && all(p.level(), StoryEntities.HYDRA_OFFICER).size() == 1));
		face(new Vec3(200.5, high + 3, 0));
		settle();
		shot("s08_hydra_outpost");
		put(200.5, high, 14.5);
		face(new Vec3(200.5, high + 2, 0));
		ctx.waitTicks(30);
		soon(100, () -> goal().equals("signal#1"));
		check("the outpost is found (" + goal() + ")", goal().equals("signal#1"));
		shot("s09_under_fire");
		check("the riflemen fall", slay(StoryEntities.HYDRA_RIFLEMAN, 90));
		check("and the officer", slay(StoryEntities.HYDRA_OFFICER, 60));
		check("their deaths count (" + goal() + ")", goal().equals("signal#2"));
		put(200.5, high, -1.5);
		face(Vec3.atCenterOf(new BlockPos(200, high, -4)));
		shot("s10_transmitter");
		use();
		check("the transmitter is off", test(p -> p.level().getBlockState(new BlockPos(200, high, -4)).getValue(TransmitterBlock.SILENT)));
		check("which is what was asked (" + goal() + ")", goal().equals("signal#3"));
		ctx.waitTicks(40); // on purpose: long enough for others to be sent
		check("nobody comes back", count(StoryEntities.HYDRA_RIFLEMAN) + count(StoryEntities.HYDRA_OFFICER) == 0);

		put(200.5, high, 25.5);
		face(new Vec3(200.5, high + 1, 40));
		server(p -> {
			for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(StoryItems.FURY_PAGER)) p.getInventory().setSelectedSlot(i);
		});
		ctx.waitTicks(4);
		check("the pager is in the hand", soon(40, () -> holds(StoryItems.FURY_PAGER)));
		use();
		check("Fury comes when paged", within(20, p -> all(p.level(), StoryEntities.NICK_FURY).stream().anyMatch(f -> f.distanceTo(p) < 12)));
		toFury();
		shot("s11_paged");
		use();
		check("the report ends the mission", done("signal"));
		check("with what was promised", test(p -> p.getInventory().countItem(StoryItems.TESSERACT_CELL) >= 4 && p.getInventory().countItem(Phase1Items.TITANIUM_INGOT) >= 8));
		check("next: the scepter (" + goal() + ")", goal().equals("scepter#0"));

		// Dying loses nothing of it.
		server(p -> p.getInventory().clearContent());
		command("gamerule immediate_respawn true");
		command("kill @a");
		ctx.waitTicks(30);
		soon(100, () -> test(p -> p.isAlive()) && goal().equals("scepter#0"));
		check("death forgets nothing", done("contact") && done("signal"));
		check("nor does the client (" + goal() + ")", goal().equals("scepter#0"));
		// What one already has counts as soon as it is asked for.
		server(p -> p.getInventory().add(new ItemStack(Phase2Items.LOKI_SCEPTER)));
		ctx.waitTicks(30);
		check("the scepter already in the bag counts", soon(60, () -> test(p -> Stories.progress(p).deed("obtain:#mcu:loki_scepters") == 1)));
	}

	private void missionAgain() {
		ctx.waitTicks(30);
		soon(100, () -> goal().equals("scepter#0"));
		check("read again: two missions behind", done("contact") && done("signal") && !done("scepter"));
		check("and on the client (" + goal() + ")", goal().equals("scepter#0"));
		put(200.5, high, 14.5);
		ctx.waitTicks(60); // on purpose: those who keep a base come as soon as somebody is near
		check("a base one has been to stays empty", count(StoryEntities.HYDRA_RIFLEMAN) == 0);
		check("its transmitter still off", test(p -> p.level().getBlockState(new BlockPos(200, high, -4)).getValue(TransmitterBlock.SILENT)));
		server(p -> p.setAttached(com.mcumod.core.attachment.McuAttachments.STORY, StoryProgress.NEW));
		ctx.waitTicks(25);
		check("starting again asks for the first contact", soon(60, () -> goal().equals("contact#0")));
	}

	/** In a real landscape: the next place is found, pointed at, and reached. */
	private static void world(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed("story")).create()) {
			sp.getConnection().waitForChunksRender();
			HydraFights scenes = new HydraFights(ctx, sp, 100);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule advance_time false", "difficulty peaceful", "gamemode creative @a"}) scenes.command(command);
			for (String place : new String[]{"shield_outpost", "hydra_outpost", "hydra_base", "hydra_laboratory", "hydra_fortress"}) {
				String id = McuMod.id(place).toString();
				boolean found = scenes.within(200, p -> Stories.progress(p).places().containsKey(id));
				scenes.check(place + " is located", found);
				if (!found) break;
				ctx.waitTicks(5);
				if (place.equals("shield_outpost")) {
					scenes.shot("w0_reminder");
					scenes.tap(Keys.JOURNAL, 8);
					scenes.shot("w0_journal");
					scenes.tap(Keys.JOURNAL, 6);
				}
				int[] at = scenes.sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					var where = Stories.progress(p).places().get(id);
					s.overworld().getChunk(where.x() >> 4, where.z() >> 4);
					int top = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, where.x(), where.z());
					p.getAbilities().flying = true;
					p.onUpdateAbilities();
					p.teleportTo(where.x() + 0.5, top + 20, where.z() + 32.5);
					return new int[]{where.x(), top, where.z()};
				});
				ctx.waitTicks(20);
				scenes.face(new Vec3(at[0], at[1], at[2]));
				scenes.settle();
				ctx.waitTicks(20);
				scenes.shot("w_" + place);
				scenes.command("tp @a " + at[0] + " " + (at[1] + 4) + " " + (at[2] + 12));
				scenes.check(place + " is reached", scenes.within(80, p -> Stories.progress(p).deed("reach:" + id) > 0));
				scenes.command("execute as @a run mcu story skip mcu:hydra/" + switch (place) {
					case "shield_outpost" -> "contact";
					case "hydra_outpost" -> "signal";
					case "hydra_base" -> "scepter";
					case "hydra_laboratory" -> "laboratory";
					default -> "fortress";
				});
			}
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ------------------------------------------------------------------------------------------------ missions 3 to 5

	private static final int BASE = 200, LABORATORY = 300, FORTRESS = 400;
	private static final int X = FORTRESS;

	/** One of the bases, on ground of its own, seen by nobody yet. */
	void build(String structure, int x) {
		command("gamemode creative @a");
		put(x + 0.5, high + 30, 70.5);
		command("forceload add " + (x - 40) + " -40 " + (x + 40) + " 40");
		settle();
		ground(x, 0, 34);
		command("place feature mcu:" + structure + " " + x + " " + high + " 0");
	}

	Bunker bunker(int x) {
		return sp.getServer().computeOnServer(s -> Bunker.near(s.overworld(), new BlockPos(x, high, 0)));
	}

	void arm() {
		server(p -> {
			reset(p);
			p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
			p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
			p.getInventory().setSelectedSlot(0);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
			p.getInventory().setItem(8, new ItemStack(StoryItems.FURY_PAGER));
		});
		command("effect give @a minecraft:strength infinite 3 true");
	}

	private void skip(String mission) {
		command("execute as @a run mcu story skip mcu:hydra/" + mission);
		ctx.waitTicks(25);
	}

	int carried(net.minecraft.world.item.Item item) {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().countItem(item));
	}

	int experience() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().totalExperience);
	}

	/** Who or what one would act upon. */
	private String faced() {
		return ctx.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit ? hit.getEntity() instanceof NickFury ? "Fury" : hit.getEntity().toString() : mc.hitResult == null ? "nothing" : mc.hitResult.getType().toString());
	}

	/** Two steps in front of him, and looking at him. He turns up anywhere around, and there may be the fence or a wall in between: from the nearest side one sees him from. */
	private void toFury() {
		Vec3 fury = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			NickFury one = all(s.overworld(), StoryEntities.NICK_FURY).stream().filter(f -> f.distanceTo(p) < 12).findFirst().orElse(null);
			if (one == null) return null;
			Vec3 way = p.position().subtract(one.position()).multiply(1, 0, 1).normalize().scale(2);
			for (int i = 0; i < 16; i++) {
				Vec3 near = one.position().add(way.yRot((i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * (float) Math.PI / 8));
				BlockPos floor = BlockPos.containing(near).below();
				if (!p.level().getBlockState(floor).isFaceSturdy(p.level(), floor, net.minecraft.core.Direction.UP) || !p.level().noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(near))) continue;
				var between = p.level().clip(new net.minecraft.world.level.ClipContext(near.add(0, p.getEyeHeight(), 0), one.getEyePosition(), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
				if (between.getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
				p.teleportTo(near.x, near.y, near.z);
				break;
			}
			return one.getEyePosition();
		});
		ctx.waitTicks(3);
		if (fury != null) face(fury);
		// Whoever has just been struck down lies there for a second, and would take the word meant for him.
		String before = faced();
		if (!soon(60, () -> faced().equals("Fury")) || !before.equals("Fury")) McuMod.LOGGER.info("[check] note: in front of Fury: {}, then {}", before, faced());
	}

	/** Pages Nick Fury from the lawn in front of that base, and has a word with him. */
	void handIn(int x, String shot) {
		command("kill @e[type=item]");
		put(x + 0.5, high, 25.5);
		face(new Vec3(x + 0.5, high + 1, 40));
		server(p -> p.getInventory().setSelectedSlot(8));
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
		within(220, p -> !p.getCooldowns().isOnCooldown(p.getMainHandItem()));
		ctx.waitTicks(4);
		use();
		check("Fury comes to " + x, within(20, p -> all(p.level(), StoryEntities.NICK_FURY).stream().anyMatch(f -> f.distanceTo(p) < 12)));
		toFury();
		use();
		ctx.waitTicks(60);
		shot(shot);
		server(p -> p.getInventory().setSelectedSlot(0));
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
	}

	private boolean silent(int x, Post post) {
		return test(p -> p.level().getBlockState(new BlockPos(x, high, 0).offset(post.at)).getValue(TransmitterBlock.SILENT));
	}

	/** Beats the master of the fortress, sword in hand, from the foot of the stairs. */
	private boolean beatSkull() {
		put(FORTRESS + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		return within(80, p -> skull(p) != null) && slay(StoryEntities.RED_SKULL, 260);
	}

	private void rest() {
		ground(0, 0, 60);
		put(0.5, high, 40.5);
		skip("contact");
		skip("signal");
		check("the third mission is next (" + goal() + ")", goal().equals("scepter#0"));

		build("hydra_base", BASE);
		arm();
		put(BASE + 0.5, high, 24.5);
		command("gamemode survival @a");
		check("the base is guarded", within(100, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() == 3 && all(p.level(), StoryEntities.HYDRA_OFFICER).size() == 1 && all(p.level(), StoryEntities.HYDRA_HEAVY).size() == 1));
		check("and found (" + goal() + ")", within(40, p -> Stories.progress(p).deed("reach:mcu:hydra_base") == 1) && told("scepter#1"));
		check("its men fall", slay(StoryEntities.HYDRA_OFFICER, 60) && slay(StoryEntities.HYDRA_HEAVY, 60) && slay(StoryEntities.HYDRA_RIFLEMAN, 90));
		// The chest, opened and emptied of the scepter by hand.
		Bunker base = bunker(BASE);
		BlockPos chest = base.chest();
		Vec3 before = base.at(0, -10, -12);
		put(before.x, before.y, before.z);
		face(Vec3.atCenterOf(chest));
		use();
		ctx.waitTicks(8);
		int slot = sp.getServer().computeOnServer(s -> {
			var menu = s.getPlayerList().getPlayers().getFirst().containerMenu;
			for (int i = 0; i < 27 && i < menu.slots.size(); i++) if (menu.getSlot(i).getItem().is(Phase2Items.LOKI_SCEPTER)) return i;
			return -1;
		});
		shot("r1_scepter_in_its_chest");
		check("the scepter is in the chest", slot >= 0);
		click(-88 + 8 + 18 * (slot % 9) + 8, -83 + 18 + 18 * (slot / 9) + 8);
		tap(InputConstants.KEY_ESCAPE, 8);
		check("and in the bag (" + goal() + ")", has(Phase2Items.LOKI_SCEPTER) && within(40, p -> Stories.progress(p).deed("obtain:#mcu:loki_scepters") == 1));
		ctx.waitTicks(5);
		check("back to Fury (" + goal() + ")", goal().equals("scepter#2"));
		int had = experience(), vibranium = carried(Phase1Items.RAW_VIBRANIUM), apples = carried(Items.GOLDEN_APPLE);
		handIn(BASE, "r2_scepter_report");
		check("mission 3 ends", done("scepter"));
		check("four raw vibranium, two golden apples", carried(Phase1Items.RAW_VIBRANIUM) == vibranium + 4 && carried(Items.GOLDEN_APPLE) == apples + 2);
		check("and experience (" + (experience() - had) + ")", experience() - had >= 300);
		check("he leaves them the scepter", has(Phase2Items.LOKI_SCEPTER));
		check("next: the laboratory (" + goal() + ")", goal().equals("laboratory#0"));

		laboratory();
		int ingots = carried(Phase1Items.VIBRANIUM_INGOT), cells = carried(StoryItems.TESSERACT_CELL);
		apples = carried(Items.GOLDEN_APPLE);
		had = experience();
		handIn(LABORATORY, "r4_laboratory_report");
		check("mission 4 ends", done("laboratory"));
		check("two ingots, six cells, four apples", carried(Phase1Items.VIBRANIUM_INGOT) == ingots + 2 && carried(StoryItems.TESSERACT_CELL) == cells + 6 && carried(Items.GOLDEN_APPLE) == apples + 4);
		check("and experience (" + (experience() - had) + ")", experience() - had >= 400);
		check("next: the fortress (" + goal() + ")", goal().equals("fortress#0"));

		build("hydra_fortress", FORTRESS);
		arm();
		put(FORTRESS + 0.5, high, 24.5);
		command("gamemode survival @a");
		check("the fortress is found (" + goal() + ")", within(60, p -> Stories.progress(p).deed("reach:mcu:hydra_fortress") == 1));
		ctx.waitTicks(5);
		check("he is all that is left (" + goal() + ")", goal().equals("fortress#1"));
		check("the Red Skull falls", beatSkull());
		ctx.waitTicks(10);
		check("back to Fury once more (" + goal() + ")", goal().equals("fortress#2"));
		ingots = carried(Phase1Items.VIBRANIUM_INGOT);
		int serums = carried(Phase1Items.SUPER_SOLDIER_SERUM);
		had = experience();
		handIn(FORTRESS, "r6_the_end_of_act_one");
		check("mission 5 ends", done("fortress"));
		check("six ingots and the serum", carried(Phase1Items.VIBRANIUM_INGOT) == ingots + 6 && carried(Phase1Items.SUPER_SOLDIER_SERUM) == serums + 1);
		check("and experience (" + (experience() - had) + ")", experience() - had >= 1000);
		check("the second act opens (" + goal() + ")", goal().equals("pegasus#0"));
		tap(Keys.JOURNAL, 8);
		check("the journal still opens", journalOpen());
		shot("r7_journal_all_done");
		tap(Keys.JOURNAL, 6);
		// He has something to say to somebody who is through.
		int serum = carried(Phase1Items.SUPER_SOLDIER_SERUM);
		use();
		ctx.waitTicks(10);
		check("another word gives nothing twice", carried(Phase1Items.SUPER_SOLDIER_SERUM) == serum);
	}

	/** The fourth mission, all but its report. */
	private void laboratory() {
		build("hydra_laboratory", LABORATORY);
		arm();
		put(LABORATORY + 0.5, high, 24.5);
		command("gamemode survival @a");
		check("the laboratory is guarded, and Zemo is there", within(100, p -> p.level().getEntitiesOfClass(HydraAgent.class, new AABB(p.blockPosition()).inflate(60)).stream().filter(Entity::isAlive).count() == 7));
		check("the laboratory is found", within(60, p -> Stories.progress(p).deed("reach:mcu:hydra_laboratory") == 1));
		// Zemo too: he fights on, and would come between whoever is left and the transmitter.
		check("its guards fall", slay(StoryEntities.HYDRA_OFFICER, 60) && slay(StoryEntities.HYDRA_HEAVY, 90) && slay(StoryEntities.HYDRA_RIFLEMAN, 90) && slay(StoryEntities.ZEMO, 90));
		BlockPos radio = new BlockPos(LABORATORY, high, 0).offset(Post.HYDRA_LABORATORY.at);
		put(LABORATORY + 0.5, high - 12, 8.5);
		face(Vec3.atCenterOf(radio));
		shot("r3_laboratory");
		use();
		check("its transmitter is off", silent(LABORATORY, Post.HYDRA_LABORATORY));
	}

	private void restAgain() {
		ctx.waitTicks(30);
		check("read again: the act is over", done("scepter") && done("laboratory") && done("fortress") && goal().equals("pegasus#0"));
		put(FORTRESS + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		check("and he does not rise again", !within(80, p -> skull(p) != null));
	}

	/** Somebody who did not wait to be asked: the scepter found and lost, the Red Skull beaten, before Fury says a word of either. */
	private void early() {
		ground(0, 0, 60);
		put(0.5, high, 40.5);
		check("nothing done yet (" + goal() + ")", goal().equals("contact#0"));
		server(p -> p.getInventory().add(new ItemStack(Phase2Items.LOKI_SCEPTER)));
		ctx.waitTicks(30);
		server(p -> p.getInventory().clearContent());
		build("hydra_fortress", FORTRESS);
		arm();
		put(FORTRESS + 0.5, high, 24.5);
		command("gamemode survival @a");
		ctx.waitTicks(30); // on purpose: long enough for whoever keeps the place to be there, and the fight has a limit of its own
		check("the Red Skull falls before the story starts", beatSkull());
		ctx.waitTicks(30); // on purpose: what he was worth has been counted by then
		check("still the first mission (" + goal() + ")", goal().equals("contact#0"));

		put(0.5, high, 40.5);
		skip("contact");
		skip("signal");
		check("the base has to be found (" + goal() + ")", goal().equals("scepter#0"));
		build("hydra_base", BASE);
		arm();
		put(BASE + 0.5, high, 24.5);
		command("gamemode survival @a");
		check("the scepter, long gone, counts (" + goal() + ")", within(60, p -> Stories.progress(p).deed("reach:mcu:hydra_base") == 1 && Stories.progress(p).deed("obtain:#mcu:loki_scepters") == 1) && !has(Phase2Items.LOKI_SCEPTER));
		ctx.waitTicks(5);
		soon(60, () -> goal().equals("scepter#2"));
		check("a report is all it takes (" + goal() + ")", goal().equals("scepter#2"));
		command("kill @e[type=!player]");
		handIn(BASE, "e1_scepter_report");
		check("mission 3 ends", done("scepter") && !done("laboratory"));

		laboratory();
		int serums = carried(Phase1Items.SUPER_SOLDIER_SERUM), cells = carried(StoryItems.TESSERACT_CELL);
		handIn(LABORATORY, "e2_two_reports_in_one");
		check("one word ends the laboratory and the fortress he fell in", done("laboratory") && done("fortress"));
		check("both rewards are given, once", carried(Phase1Items.SUPER_SOLDIER_SERUM) == serums + 1 && carried(StoryItems.TESSERACT_CELL) == cells + 6);
		check("the second act opens (" + goal() + ")", goal().equals("pegasus#0"));

		put(FORTRESS + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		check("no second fight for his victor", !within(60, p -> skull(p) != null));
		command("execute as @a run mcu story restart");
		check("but one for whoever starts the story again", within(60, p -> skull(p) != null));
	}

	// ------------------------------------------------------------------------------------------------ on foot, through every base

	int bruises() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DAMAGE_TAKEN)));
	}

	/** Walks there in a straight line, with the key. */
	boolean walk(double x, double z) {
		Vec3 to = new Vec3(x, 0, z);
		face(new Vec3(x, sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getEyeY()), z));
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean there = within(140, p -> p.position().multiply(1, 0, 1).distanceTo(to) < 0.35);
		ctx.getInput().releaseKey(options -> options.keyUp);
		ctx.waitTicks(4);
		if (!there) McuMod.LOGGER.info("[walk] stopped at {} on the way to {} {}", sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position()), x, z);
		return there;
	}

	/** Holds on to a ladder that way until the feet are that high. */
	private boolean climb(double x, double z, double feet) {
		face(new Vec3(x, sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getEyeY()), z));
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean there = within(200, p -> p.getY() >= feet);
		ctx.getInput().releaseKey(options -> options.keyUp);
		return there;
	}

	/** Lets go: the ladder does the rest. */
	private boolean down(double feet) {
		boolean there = within(200, p -> p.getY() <= feet + 0.1 && p.onGround());
		ctx.waitTicks(4);
		return there;
	}

	void passage(String structure, int x, java.util.function.BooleanSupplier way) {
		build(structure, x);
		put(x + 0.5, high, 20.5);
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.resetFallDistance();
		});
		ctx.waitTicks(10);
		int before = bruises();
		boolean through = way.getAsBoolean();
		check(structure + ": in and out on foot", through);
		check(structure + ": without a scratch (" + (bruises() - before) + ")", bruises() == before);
	}

	private void walks() {
		command("gamerule fall_damage true");
		command("difficulty peaceful"); // nobody at home: only the way counts, and what it does is read from the statistics
		int s = 100, o = 200, b = 300, l = 400, f = 500;
		server(p -> p.teleportTo(0.5, y + 7, 0.5));
		int before = bruises();
		ctx.waitTicks(50);
		soon(100, () -> bruises() > before);
		check("a fall does hurt here (" + (bruises() - before) + ")", bruises() > before);
		passage("shield_outpost", s, () -> walk(s + 0.5, 2.5) && walk(s - 3.5, 1.5) && walk(s + 0.5, 2.5) && walk(s + 0.5, 12.5));
		passage("hydra_outpost", o, () -> walk(o + 0.5, 1.5) && walk(o - 1.5, -3.5) && walk(o - 4.5, -3.5) && walk(o - 1.5, -3.5) && walk(o + 0.5, 1.5)
				// Up the tower and down again.
				&& walk(o + 6.7, 1.7) && walk(o + 6.5, 4.5) && walk(o + 6.5, 6.5) && climb(o + 4, 6.5, high + 6) && walk(o + 7.2, 6.5) && walk(o + 5.7, 6.5) && down(high)
				&& walk(o + 6.5, 6.5) && walk(o + 6.5, 4.5) && walk(o + 6.7, 1.7) && walk(o + 0.5, 1.5) && walk(o + 0.5, 12.5));
		// By the door and the stairs to the laboratory, and out again; then down the shaft, and up.
		passage("hydra_base", b, () -> {
			Bunker base = bunker(b);
			return base != null && stand(base, 0, 0, 24) && walks(base, 0, 18, 0, 12, 0, 5, -1, 3, -1, -4, 1, -4, 1, 3, 4, 3, 4, -8, 3, -12, 4, -8, 4, 3, 1, 3, 1, -4, -1, -4, -1, 3, 0, 5, 0, 24);
		});
		passage("hydra_base", b + 1000, () -> {
			Bunker base = bunker(b + 1000);
			int top = sp.getServer().computeOnServer(it -> base.shaft(it.overworld()));
			return stand(base, 14, top, -4) && walks(base, 12, -4) && walks(base, 11.2, -4) && down(high - 10) && walks(base, 11, -2, 8, -0.5, 4, -0.5, 4, -8, 4, -0.5, 8, -0.5, 11, -2, 11, -3.4)
					&& climb(base.at(11, 0, -6).x, base.at(11, 0, -6).z, high + top + 0.8) && walks(base, 14, -4);
		});
		passage("hydra_laboratory", l, () -> walk(l + 0.5, 0.5) && walk(l + 0.5, -2.4) && down(high - 12)
				&& walk(l + 0.5, 4.5) && walk(l + 8.5, 4.5) && walk(l - 7.5, 4.5) && walk(l + 0.5, 4.5) && walk(l + 0.5, -2.3) && climb(l + 0.5, -5, high + 0.8) && walk(l + 0.5, 0.5) && walk(l + 0.5, 12.5));
		passage("hydra_fortress", f, () -> walk(f + 0.5, 9.5) && walk(f + 11.5, 9.5) && walk(f + 11.5, 12.2) && climb(f + 11.5, 15, high + 6) && walk(f + 11.5, 13.5)
				&& walk(f - 9.5, 13.5) && walk(f + 11.5, 13.5) && walk(f + 11.5, 12.7) && down(high)
				&& walk(f + 9.5, 9.5) && walk(f + 0.5, 9.5) && walk(f + 0.5, -6.5) && walk(f + 0.5, 9.5)
				&& walk(f - 4.5, 10.5) && walk(f - 6.5, 10.5) && spiral(f, false) && walk(f - 3.5, 7.5) && walk(f + 0.5, 3.5) && walk(f + 0.5, -5.5) && walk(f + 0.5, 3.5) && walk(f - 3.5, 7.5)
				&& spiral(f, true) && walk(f - 4.5, 10.5) && walk(f + 0.5, 9.5) && walk(f + 0.5, 20.5));
	}

	private boolean stand(Bunker base, double x, double y, double z) {
		Vec3 at = base.at(x, y, z);
		put(at.x, at.y, at.z);
		return true;
	}

	/** From one point of the drawing to the next: x, z, x, z... */
	boolean walks(Bunker base, double... way) {
		for (int i = 0; i < way.length; i += 2) if (!walk(base.at(way[i], 0, way[i + 1]).x, base.at(way[i], 0, way[i + 1]).z)) return false;
		return true;
	}

	/** The stairs of the fortress, one step after the other. */
	boolean spiral(int x, boolean up) {
		List<int[]> way = new java.util.ArrayList<>(List.of(RING));
		if (up) java.util.Collections.reverse(way);
		for (int[] step : way) if (!walk(x - 9 + step[0] + 0.5, 9 + step[1] + 0.5)) return false;
		return true;
	}

	// ------------------------------------------------------------------------------------------------ each kind

	private HydraAgent soldier(ServerLevel level, EntityType<HydraAgent> type, double x, double z) {
		HydraAgent one = new HydraAgent(type, level, type == StoryEntities.HYDRA_HEAVY ? HydraAgent.Rank.HEAVY : type == StoryEntities.HYDRA_OFFICER ? HydraAgent.Rank.OFFICER : HydraAgent.Rank.RIFLEMAN);
		one.snapTo(x, y, z, 0, 0);
		level.addFreshEntity(one);
		return one;
	}

	void clear() {
		command("kill @e[type=!player]");
		server(p -> {
			reset(p);
			p.removeAllEffects();
		});
		ctx.waitTicks(3);
	}

	/** The most one blow took, over that time, standing still. */
	float worst(int ticks) {
		float worst = 0, before = ownHealth();
		for (int i = 0; i < ticks; i++) {
			ctx.waitTick();
			float now = ownHealth();
			worst = Math.max(worst, before - now);
			if (now < 14) server(p -> p.setHealth(p.getMaxHealth()));
			before = ownHealth();
		}
		return worst;
	}

	private void kinds() {
		for (var type : List.of(StoryEntities.HYDRA_RIFLEMAN, StoryEntities.HYDRA_HEAVY, StoryEntities.HYDRA_OFFICER)) {
			String name = EntityType.getKey(type).getPath();
			clear();
			view(CameraType.FIRST_PERSON, 180, 0);
			server(p -> soldier(p.level(), type, 60.5, -8.5));
			int pose = type == StoryEntities.HYDRA_HEAVY ? Trooper.CHARGE : type == StoryEntities.HYDRA_OFFICER ? Trooper.RADIO : Trooper.AIM;
			check(name + " announces it", within(120, p -> all(p.level(), type).stream().anyMatch(e -> e.action() == pose)));
			ctx.waitTicks(6);
			shot("h1_" + name);
			float worst = worst(140);
			check(name + " hurts, and not too much (" + worst + ")", worst > 1 && worst < 12);
			if (type == StoryEntities.HYDRA_OFFICER) check("nobody stopped him: two more came (" + count(StoryEntities.HYDRA_RIFLEMAN) + ")", count(StoryEntities.HYDRA_RIFLEMAN) == 2);
		}
		shot("h2_reinforcements");

		clear();
		server(p -> soldier(p.level(), StoryEntities.HYDRA_OFFICER, 60.5, -5.5));
		within(60, p -> all(p.level(), StoryEntities.HYDRA_OFFICER).stream().anyMatch(e -> e.action() == Trooper.RADIO));
		server(p -> all(p.level(), StoryEntities.HYDRA_OFFICER).forEach(e -> e.hurtServer(p.level(), p.damageSources().playerAttack(p), 2)));
		worst(80);
		check("struck in time, he calls nobody", count(StoryEntities.HYDRA_RIFLEMAN) == 0);

		clear();
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		server(p -> {
			p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
			soldier(p.level(), StoryEntities.HYDRA_RIFLEMAN, 60.5, -8.5);
		});
		ctx.waitTicks(4);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(8);
		float before = ownHealth();
		boolean shots = within(60, p -> !all(p.level(), StoryEntities.ENERGY_BOLT).isEmpty());
		shot("h3_behind_the_shield");
		ctx.waitTicks(50); // on purpose: the whole salvo comes, and nothing may go through
		check("a raised shield stops the bolts", shots && ownHealth() >= before);
		ctx.getInput().releaseKey(options -> options.keyUse);

		// Who stands with whom.
		clear();
		command("gamemode creative @a");
		server(p -> {
			HydraAgent one = soldier(p.level(), StoryEntities.HYDRA_RIFLEMAN, 56.5, -8.5), two = soldier(p.level(), StoryEntities.HYDRA_RIFLEMAN, 64.5, -8.5);
			one.hurtServer(p.level(), p.damageSources().mobAttack(two), 1);
		});
		ctx.waitTicks(60); // on purpose: long enough to take aim at each other
		check("comrades do not fight each other", test(p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).stream().allMatch(e -> e.getTarget() == null)));
		server(p -> MindControl.sway(all(p.level(), StoryEntities.HYDRA_RIFLEMAN).getFirst(), p, 1200));
		check("one swayed turns on the other", within(120, p -> {
			var men = all(p.level(), StoryEntities.HYDRA_RIFLEMAN);
			return men.size() < 2 || men.stream().anyMatch(e -> e.getTarget() instanceof HydraAgent);
		}));
		clear();
		server(p -> {
			soldier(p.level(), StoryEntities.HYDRA_RIFLEMAN, 60.5, -12.5);
			ShieldAgent agent = new ShieldAgent(StoryEntities.SHIELD_AGENT, p.level());
			agent.snapTo(56.5, y, -5.5, 0, 0);
			p.level().addFreshEntity(agent);
		});
		check("S.H.I.E.L.D. and HYDRA fight each other", within(100, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).stream().anyMatch(e -> e.getTarget() instanceof ShieldAgent)
				&& all(p.level(), StoryEntities.SHIELD_AGENT).stream().anyMatch(e -> e.getTarget() instanceof HydraAgent)));
		shot("h4_shield_against_hydra");
		command("gamemode survival @a");
		clear();
		server(p -> {
			ShieldAgent agent = new ShieldAgent(StoryEntities.SHIELD_AGENT, p.level());
			agent.snapTo(60.5, y, -4.5, 0, 0);
			p.level().addFreshEntity(agent);
			agent.hurtServer(p.level(), p.damageSources().playerAttack(p), 2);
		});
		ctx.waitTicks(60); // on purpose: long enough to take aim and fire
		check("an agent never fires at a player", ownHealth() == test20());

		// The guns, in our hands.
		for (var gun : List.of(StoryItems.HYDRA_RIFLE, StoryItems.HYDRA_CANNON, StoryItems.HYDRA_PISTOL, StoryItems.SHIELD_PISTOL, StoryItems.SKULL_PISTOL)) {
			clear();
			view(CameraType.FIRST_PERSON, 180, 0);
			target(-7.5);
			server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(gun)));
			ctx.waitTicks(8);
			float whole = health();
			use();
			ctx.waitTicks(1);
			shot("h5_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun).getPath());
			ctx.waitTicks(14);
			soon(40, () -> health() < whole);
			check(gun + " hits (" + (whole - health()) + ")", health() < whole);
		}
		clear();
		clearTargets();
		server(p -> {
			int i = 0;
			for (var type : List.of(StoryEntities.HYDRA_RIFLEMAN, StoryEntities.HYDRA_HEAVY, StoryEntities.HYDRA_OFFICER)) {
				HydraAgent one = soldier(p.level(), type, 57 + i++ * 1.6, -3.5);
				one.setNoAi(true);
			}
			Trooper[] others = {new RedSkull(StoryEntities.RED_SKULL, p.level()), new ShieldAgent(StoryEntities.SHIELD_AGENT, p.level()), new NickFury(StoryEntities.NICK_FURY, p.level())};
			for (Trooper one : others) {
				one.snapTo(57 + i++ * 1.6, y, -3.5, 0, 0);
				one.setNoAi(true);
				p.level().addFreshEntity(one);
			}
		});
		command("gamemode creative @a");
		command("tp @a 61 " + y + " 0.8 180 5");
		ctx.waitTicks(20);
		shot("h6_everybody");
		command("tp @a 61 " + y + " -7.8 0 5");
		ctx.waitTicks(10);
		shot("h7_from_behind");
	}

	private float test20() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMaxHealth());
	}

	// ------------------------------------------------------------------------------------------------ the Red Skull


	private RedSkull skull(ServerPlayer p) {
		return all(p.level(), StoryEntities.RED_SKULL).stream().findFirst().orElse(null);
	}

	/** The boss in a closed helmet, in French, whose words are longer: everything the screen may have to hold at once, and the assistant reading the alert. */
	private void helmet() {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected("fr_fr");
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
		for (String mission : new String[]{"contact", "signal", "scepter", "laboratory"}) command("execute as @a run mcu story skip mcu:hydra/" + mission);
		command("forceload add " + (X - 32) + " -32 " + (X + 32) + " 32");
		command("gamemode creative @a");
		put(X + 0.5, high + 30, 50.5);
		settle();
		ground(X, 0, 30);
		command("place feature mcu:hydra_fortress " + X + " " + high + " 0");
		command("kill @e[type=!player]");
		server(p -> {
			reset(p);
			p.setAttached(com.mcumod.core.attachment.McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE.with(com.mcumod.core.attachment.HeroProfile.IRON_MAN));
			maxOut(p, com.mcumod.core.attachment.HeroProfile.IRON_MAN);
			dress(p, com.mcumod.phases.phase1.item.Phase1Suits.MARK_VII);
			fill(p);
		});
		ctx.runOnClient(mc -> {
			com.mcumod.client.assistant.AssistantHud.clear();
			com.mcumod.client.assistant.AssistantHud.last();
		});
		put(X + 0.5, high + Post.HALL_FLOOR + 1, 6.5);
		face(new Vec3(X + 0.5, high + Post.HALL_FLOOR + 3, -9));
		command("gamemode survival @a");
		check("he rises for a suit of armour", within(100, p -> skull(p) != null));
		ctx.waitTicks(25);
		check("announced", soon(60, () -> ctx.computeOnClient(mc -> AlertBanner.shown() != null)));
		// What was said is given once: the first answer is kept.
		String[] heard = new String[1];
		soon(60, () -> (heard[0] = ctx.computeOnClient(mc -> com.mcumod.client.assistant.AssistantHud.last())) != null);
		String said = heard[0];
		check("and read out in the helmet (" + said + ")", said != null && said.contains("Crâne Rouge") && said.contains("trône"));
		check("the reminder asks for the fortress", ctx.computeOnClient(mc -> StoryHud.next(mc.player) != null && StoryHud.next(mc.player).entry().id().endsWith("fortress")));
		shot("h01_everything");
	}

	private void boss() {
		command("gamemode creative @a");
		put(X + 0.5, high + 30, 50.5);
		command("forceload add " + (X - 32) + " -32 " + (X + 32) + " 32");
		settle();
		ground(X, 0, 30);
		command("place feature mcu:hydra_fortress " + X + " " + high + " 0");
		put(X + 0.5, high, 28.5);
		command("gamemode survival @a");
		face(new Vec3(X + 0.5, high + 4, 0));
		check("the fortress is manned", within(100, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() == 4 && all(p.level(), StoryEntities.HYDRA_HEAVY).size() == 2 && all(p.level(), StoryEntities.HYDRA_OFFICER).size() == 1));
		check("every one of them has room to stand", test(p -> p.level().getEntitiesOfClass(HydraAgent.class, new AABB(p.blockPosition()).inflate(80)).stream().allMatch(e -> p.level().noCollision(e, e.getBoundingBox().deflate(0.05)))));
		settle();
		shot("b01_fortress");
		check("no boss while one is outside", test(p -> skull(p) == null));
		command("gamemode creative @a");
		command("kill @e[type=!player]");
		put(X + 0.5, high, 6.5);
		face(new Vec3(X - 9, high + 1, 9.5));
		settle();
		shot("b02_yard");
		// Down the stairs on foot, all of them.
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
		});
		check("the stairs lead down to the hall", stairs());
		shot("b03_foot_of_the_stairs");
		check("not while one is still on the stairs", !within(30, p -> skull(p) != null));
		Vec3 foot = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().position());
		McuMod.LOGGER.info("[check] stands at {} {} from the middle", foot.x - X - 0.5, foot.z - 0.5);
		// A few steps more, still on foot.
		face(new Vec3(X + 0.5, foot.y + 1.62, 5));
		ctx.getInput().holdKey(options -> options.keyUp);
		boolean risen = within(60, p -> skull(p) != null);
		ctx.getInput().releaseKey(options -> options.keyUp);
		check("he rises when one comes in", risen);
		ctx.waitTicks(10);
		check("announced to the player", soon(40, () -> ctx.computeOnClient(mc -> AlertBanner.shown() != null)));
		put(X + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		face(new Vec3(X + 0.5, high + Post.HALL_FLOOR + 3, -9));
		shot("b04_he_rises");
		check("nothing touches him meanwhile", test(p -> skull(p) != null && (skull(p).action() != Trooper.AWAKEN || !skull(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 30))));

		boolean[] seen = new boolean[15];
		float worst = attacks(seen, 900, false);
		check("first phase: volley " + seen[Trooper.VOLLEY] + ", charge " + seen[Trooper.LUNGE] + ", marks " + seen[Trooper.BURST], seen[Trooper.VOLLEY] && seen[Trooper.LUNGE] && seen[Trooper.BURST]);
		check("and no beam yet", !seen[Trooper.BEAM]);
		check("no blow takes more than half a life (" + worst + ")", worst > 1 && worst <= 10);

		server(p -> {
			RedSkull boss = skull(p);
			float whole = boss.getHealth();
			boss.hurtServer(p.level(), p.damageSources().playerAttack(p), 500);
			McuMod.LOGGER.info("[check] {} one enormous blow only takes {}", whole - boss.getHealth() <= 37 ? "ok" : "FAIL", whole - boss.getHealth());
			boss.setHealth(boss.getMaxHealth() / 2 - 1);
		});
		ctx.waitTicks(15);
		check("half way, he changes", soon(20, () -> test(p -> skull(p) != null && skull(p).action() == Trooper.AWAKEN)));
		shot("b08_second_phase");
		check("and calls two riflemen", within(20, p -> all(p.level(), StoryEntities.HYDRA_RIFLEMAN).size() == 2));
		command("kill @e[type=mcu:hydra_rifleman]");
		seen = new boolean[15];
		worst = attacks(seen, 1300, true);
		check("second phase: the beam", seen[Trooper.BEAM]);
		check("still nothing deadly at once (" + worst + ")", worst <= 10);
	}

	private static final int[][] RING = {{2, 1}, {2, 0}, {2, -1}, {2, -2}, {1, -2}, {0, -2}, {-1, -2}, {-2, -2}, {-2, -1}, {-2, 0}, {-2, 1}, {-2, 2}, {-1, 2}, {0, 2}, {1, 2}, {2, 2}, {2, 1}, {2, 0}, {2, -1}, {2, -2}};

	/** Follows the spiral step by step with the keys. */
	private boolean stairs() {
		put(X - 9 + 2.5, high, 10.5);
		int cx = X - 9, cz = 9;
		for (int[] step : RING) {
			Vec3 to = new Vec3(cx + step[0] + 0.5, 0, cz + step[1] + 0.5);
			face(new Vec3(to.x, sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getEyeY()), to.z));
			ctx.getInput().holdKey(options -> options.keyUp);
			for (int i = 0; i < 24 && test(p -> p.position().multiply(1, 0, 1).distanceTo(to) > 0.45); i++) ctx.waitTick();
			ctx.getInput().releaseKey(options -> options.keyUp);
			ctx.waitTicks(3);
		}
		return test(p -> Math.abs(p.getY() - (high + Post.HALL_FLOOR + 1)) < 0.6 && p.getX() > X - 7 && p.isAlive());
	}

	/** Stands in the hall and takes it, healed all along, until every attack was seen. Returns the worst single blow. */
	private float attacks(boolean[] seen, int ticks, boolean second) {
		float worst = 0, before = ownHealth();
		for (int i = 0; i < ticks; i++) {
			if (i % 60 == 0) {
				Vec3 at = sp.getServer().computeOnServer(s -> {
					ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
					RedSkull boss = skull(p);
					return boss == null ? null : boss.getEyePosition();
				});
				if (at == null) return worst;
				face(at);
			}
			int[] now = sp.getServer().computeOnServer(s -> {
				RedSkull boss = skull(s.getPlayerList().getPlayers().getFirst());
				return boss == null ? new int[]{0, 0} : new int[]{boss.action(), boss.actionTime()};
			});
			boolean fresh = !seen[now[0]];
			if (fresh && now[1] > (now[0] == Trooper.BEAM ? 40 : now[0] == Trooper.BURST ? 20 : now[0] == Trooper.LUNGE ? 2 : 8)) {
				seen[now[0]] = true;
				if (now[0] != Trooper.NONE && now[0] != Trooper.AWAKEN) shot("b" + (second ? "1" : "0") + "5_action_" + now[0]);
			}
			ctx.waitTick();
			float health = ownHealth();
			worst = Math.max(worst, before - health);
			if (health < 12) server(p -> p.setHealth(p.getMaxHealth()));
			before = ownHealth();
			if (seen[Trooper.VOLLEY] && seen[Trooper.LUNGE] && seen[Trooper.BURST] && (!second || seen[Trooper.BEAM])) break;
		}
		return worst;
	}

	private void bossAgain() {
		ctx.waitTicks(20);
		check("read again: he is there, in his second phase", soon(60, () -> test(p -> skull(p) != null && skull(p).getHealth() <= skull(p).getMaxHealth() / 2)));
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD)));
		command("effect give @a minecraft:strength infinite 3 true");
		check("only one of him", count(StoryEntities.RED_SKULL) == 1);
		boolean fell = slay(StoryEntities.RED_SKULL, 220);
		check("he can be brought down by the sword", fell);
		ctx.waitTicks(12);
		shot("b20_the_end");
		check("the story knows", test(p -> Stories.progress(p).deed("defeat:mcu:red_skull") == 1));
		check("he leaves his pistol and the Tesseract", within(60, p -> {
			var things = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p.blockPosition()).inflate(40));
			return (p.getInventory().countItem(StoryItems.SKULL_PISTOL) > 0 || things.stream().anyMatch(e -> e.getItem().is(StoryItems.SKULL_PISTOL)))
					&& (p.getInventory().countItem(com.mcumod.phases.phase1.block.Phase1Blocks.TESSERACT_ITEM) > 0 || things.stream().anyMatch(e -> e.getItem().is(com.mcumod.phases.phase1.block.Phase1Blocks.TESSERACT_ITEM)));
		}));
		ctx.waitTicks(80); // on purpose: long enough to rise again
		check("and does not rise again for his victor", count(StoryEntities.RED_SKULL) == 0);
		// The one who comes after.
		server(p -> {
			for (BlockPos pos : BlockPos.betweenClosed(X - 2, high - 1, -13, X + 2, high + 1, -9)) {
				if (p.level().getBlockState(pos).is(StoryBlocks.TRANSMITTER)) {
					p.level().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
					p.level().setBlockAndUpdate(pos, StoryBlocks.TRANSMITTER.defaultBlockState().setValue(TransmitterBlock.POST, Post.HYDRA_FORTRESS));
				}
			}
		});
		put(X + 0.5, high + Post.HALL_FLOOR + 1, 2.5);
		check("he does for somebody new", within(80, p -> skull(p) != null));
		// Alone again: he gives up.
		put(X + 0.5, high, 90.5);
		check("left alone, he goes", within(320, p -> skull(p) == null));
	}
}
