package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.phases.invasion.InvasionBlocks;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.invasion.InvasionRules.Stage;
import com.mcumod.phases.invasion.InvasionRules;
import com.mcumod.phases.invasion.InvasionState;
import com.mcumod.phases.invasion.Invasions;
import com.mcumod.phases.invasion.PortalDeviceBlock;
import com.mcumod.phases.invasion.SkyHole;
import com.mcumod.phases.invasion.entity.Chitauri;
import com.mcumod.phases.invasion.entity.Flyer;
import com.mcumod.phases.invasion.entity.Invader;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mcumod.phases.invasion.entity.Leviathan;
import com.mcumod.phases.invasion.entity.LeviathanPart;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.story.entity.Trooper;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** The invasion of New York: the hole in the sky from everywhere, the waves, the end, and saving in the middle of it. */
final class InvasionScenes extends HeroScenes {

	/** On the roof of a tower. */
	private final BlockPos roof = new BlockPos(0, y + 30, 0);

	private InvasionScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		switch (Played.part("")) {
			case "views" -> twice(ctx, InvasionScenes::views, null);
			case "cast" -> twice(ctx, InvasionScenes::cast, null);
			case "save" -> twice(ctx, InvasionScenes::leaveInTheMiddle, InvasionScenes::comeBack);
			case "break" -> twice(ctx, scenes -> {
				scenes.city();
				scenes.command("gamemode survival @a");
				scenes.command("effect give @a resistance infinite 4 true");
				scenes.command("tick rate 80");
				scenes.command("fill 2 " + (scenes.y + 4) + " 30 22 " + (scenes.y + 4) + " 50 glass");
				scenes.command("summon mcu:leviathan 12 " + (scenes.y + 30) + " 0");
				scenes.skimmed();
			}, null);
			default -> twice(ctx, InvasionScenes::waves, null);
		}
	}

	/** Plays one part, saves, and looks at the world again after opening it. */
	private static void twice(ClientGameTestContext ctx, Consumer<InvasionScenes> first, Consumer<InvasionScenes> again) {
		int ground, failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			InvasionScenes scenes = new InvasionScenes(ctx, sp, ground);
			for (String command : new String[]{"time set noon", "weather clear", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule fall_damage false", "difficulty normal", "gamemode creative @a"}) scenes.command(command);
			first.accept(scenes);
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		if (again != null) try (TestSingleplayerContext sp = save.open()) {
			InvasionScenes scenes = new InvasionScenes(ctx, sp, ground);
			scenes.failures = failures;
			again.accept(scenes);
			failures = scenes.failures;
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** A few towers, the highest in the middle. */
	private void city() {
		int[][] towers = {{0, 0, 6, 29}, {26, 14, 5, 18}, {-24, 20, 6, 22}, {-30, -16, 5, 14}, {20, -28, 6, 24}, {48, -8, 5, 12}, {-6, 44, 6, 16}, {4, -56, 5, 20}, {-54, 6, 6, 10}};
		String[] walls = {"light_gray_concrete", "gray_concrete", "stone_bricks", "white_concrete", "bricks"};
		command("tp @a 0.5 " + (y + 60) + " 0.5");
		settle();
		for (int i = 0; i < towers.length; i++) {
			int[] t = towers[i];
			String box = (t[0] - t[2]) + " " + y + " " + (t[1] - t[2]) + " " + (t[0] + t[2]) + " " + (y + t[3]) + " " + (t[1] + t[2]);
			command("fill " + box + " minecraft:" + walls[i % walls.length]);
			for (int level = 2; level < t[3] - 1; level += 4) command("fill " + (t[0] - t[2]) + " " + (y + level) + " " + (t[1] - t[2]) + " " + (t[0] + t[2]) + " " + (y + level + 1) + " " + (t[1] + t[2]) + " minecraft:light_blue_stained_glass");
		}
		settle();
	}

	/** In the air, looking at that point. */
	private void fly(double x, double y, double z, Vec3 at) {
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			Vec3 to = at.subtract(x, y + 1.62, z);
			float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
			p.connection.teleport(x, y, z, yaw, pitch);
		});
		ctx.waitTicks(30);
	}

	private void hole(SkyHole.Phase phase, int ago, float from) {
		sp.getServer().runOnServer(s -> s.overworld().setAttached(InvasionModule.SKY_HOLE,
				new SkyHole(roof, SkyHole.planeAbove(roof.getY()), phase, s.overworld().getGameTime() - ago, from)));
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ the hole

	private void views() {
		city();
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		command("gamemode spectator @a");
		ctx.getInput().resizeWindow(1280, 720);
		Vec3 centre = new Vec3(0.5, SkyHole.planeAbove(roof.getY()), 0.5);
		hole(SkyHole.Phase.OPEN, 400, 1);
		for (String time : new String[]{"noon", "midnight"}) {
			command("time set " + time);
			fly(10, y + 0.2, 70, centre.subtract(0, 30, 0));
			shot("v1_" + time + "_street");
			fly(4, y + 31, 8, centre);
			shot("v2_" + time + "_under");
			fly(150, y + 0.2, 150, centre.subtract(0, 36, 0));
			shot("v3_" + time + "_far");
			fly(100, centre.y - 14, 20, centre);
			shot("v4_" + time + "_side");
			fly(70, centre.y + 45, 40, centre);
			shot("v5_" + time + "_above");
		}
		command("time set 13000");
		fly(-60, y + 24, 60, centre.subtract(0, 26, 0));
		shot("v6_dusk");
		command("time set noon");
		fly(420, y + 40, 60, centre);
		shot("v7_beyond_the_land");
		fly(20, y + 0.2, 74, centre.subtract(0, 36, 0));
		hole(SkyHole.Phase.RISING, 20, 0);
		shot("w1_rising");
		hole(SkyHole.Phase.RISING, 46, 0);
		shot("w2_strikes");
		for (int ago : new int[]{12, 50, 80, 110}) {
			hole(SkyHole.Phase.OPENING, ago, 0);
			shot("w3_opening_" + (100 + ago));
		}
		for (int ago : new int[]{20, 50, 66, 76, 84}) {
			hole(SkyHole.Phase.CLOSING, ago, 1);
			shot("w4_closing_" + (100 + ago));
		}
	}

	// ------------------------------------------------------------------------------------------------ who comes out of it

	private <T extends Mob> void stand(EntityType<T> type, double x, double y, double z, float yaw, Consumer<T> more) {
		sp.getServer().runOnServer(s -> {
			T one = type.create(s.overworld(), EntitySpawnReason.COMMAND);
			one.snapTo(x, y, z, yaw, 0);
			one.yHeadRot = one.yBodyRot = yaw;
			one.setNoAi(true);
			more.accept(one);
			s.overworld().addFreshEntity(one);
		});
	}

	/** Portraits, still. */
	private void cast() {
		if (!ctx.computeOnClient(mc -> mc.gui.hud.isHidden())) ctx.runOnClient(mc -> mc.gui.hud.toggle());
		command("gamemode spectator @a");
		ctx.getInput().resizeWindow(1280, 720);
		int[] poses = {Trooper.NONE, Trooper.AIM, Chitauri.DIVE, Chitauri.SLASH, Chitauri.CROUCH, Chitauri.LEAP};
		for (int i = 0; i < 6; i++) {
			int pose = poses[i];
			stand(i < 3 ? InvasionEntities.CHITAURI_SOLDIER : InvasionEntities.CHITAURI_LANCER, -4.5 + i * 1.9, y, 0, 180 + (i - 2) * 12, one -> one.act(pose));
		}
		fly(0.5, y + 0.2, -5.2, new Vec3(0.3, y + 1.1, 0));
		shot("c1_soldiers");
		fly(3, y + 0.8, 4.4, new Vec3(1, y + 1.1, 0));
		shot("c2_from_behind");
		command("kill @e[type=!player]");
		stand(InvasionEntities.CHITAURI_CHARIOT, 0, y + 3, 0, 150, one -> { });
		fly(3.4, y + 3.4, -4.6, new Vec3(0, y + 4, 0));
		shot("c3_chariot");
		fly(-5, y + 5.4, 3.4, new Vec3(0, y + 3.8, 0));
		shot("c4_chariot_behind");
		command("kill @e[type=!player]");
		stand(InvasionEntities.LEVIATHAN, 0, y + 12, 0, 140, one -> { });
		fly(14, y + 8, -20, new Vec3(-4, y + 14, 6));
		shot("c5_leviathan");
		fly(34, y + 20, 6, new Vec3(12, y + 12, 16));
		shot("c6_leviathan_side");
		fly(6, y + 13, -9, new Vec3(0, y + 14, 0));
		shot("c7_leviathan_head");
		command("kill @e[type=!player]");
		ctx.waitTicks(30);
		command("setblock 0 " + y + " 0 mcu:portal_device[content=empty]");
		command("setblock 2 " + y + " 0 mcu:portal_device[content=tesseract]");
		command("setblock 4 " + y + " 0 mcu:portal_device[content=lent]");
		command("setblock 1 " + (y + 2) + " 3 stone");
		fly(2.5, y + 0.4, -2.6, new Vec3(2.5, y + 0.4, 0.5));
		shot("c8_device");
		command("clear @a");
		command("gamemode creative @a");
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		for (String item : new String[]{"chitauri_rifle", "chitauri_lance", "leviathan_trophy", "chitauri_metal", "portal_device"}) command("give @a mcu:" + item);
		ctx.waitTicks(20);
		shot("c9_items");
		command("item replace entity @a weapon.mainhand with mcu:chitauri_lance");
		ctx.waitTicks(20);
		shot("c9_lance");
	}

	// ------------------------------------------------------------------------------------------------ an invasion

	private <T> T level(Function<ServerLevel, T> what) {
		return sp.getServer().computeOnServer(s -> what.apply(s.overworld()));
	}

	private InvasionState state() {
		return level(l -> l.getAttached(InvasionModule.INVASION));
	}

	private boolean until(int ticks, Predicate<InvasionState> what) {
		for (int i = 0; i < ticks; i++) {
			if (level(l -> what.test(l.getAttached(InvasionModule.INVASION)))) return true;
			ctx.waitTick();
		}
		return false;
	}

	/** In how many directions out of 32 the ground is simulated that far from the player: one that nobody called can only come down there. */
	private int alive(double far) {
		return sp.getServer().computeOnServer(s -> {
			Vec3 at = s.getPlayerList().getPlayers().getFirst().position();
			int n = 0;
			for (int turn = 0; turn < 32; turn++) {
				double angle = turn * Math.PI / 16;
				if (s.overworld().isPositionEntityTicking(BlockPos.containing(at.x + Math.cos(angle) * far, at.y, at.z + Math.sin(angle) * far))) n++;
			}
			return n;
		});
	}

	private int invaders() {
		return level(l -> l.getEntities(EntityTypeTest.forClass(LivingEntity.class), e -> Invader.isOne(e) && e.isAlive()).size());
	}

	/** Tesseracts anywhere: carried, dropped, or in the machine. */
	private int tesseracts() {
		return sp.getServer().computeOnServer(s -> {
			int all = s.getPlayerList().getPlayers().stream().mapToInt(p -> p.getInventory().countItem(Phase1Blocks.TESSERACT_ITEM)).sum();
			for (ItemEntity e : s.overworld().getEntities(EntityTypeTest.forClass(ItemEntity.class), e -> e.getItem().is(Phase1Blocks.TESSERACT_ITEM))) all += e.getItem().getCount();
			var there = s.overworld().getBlockState(roof);
			return all + (there.is(InvasionBlocks.PORTAL_DEVICE) && there.getValue(PortalDeviceBlock.CONTENT) == PortalDeviceBlock.Content.TESSERACT ? 1 : 0);
		});
	}

	private void use() {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(4);
	}

	private void hold(String item) {
		command("item replace entity @a weapon.mainhand with " + item);
		ctx.waitTicks(4);
	}

	/** On the roof, in front of the machine. */
	private void before() {
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		command("tp @a 0.5 " + roof.getY() + " 2.8 180 38");
		ctx.waitTicks(10);
	}

	/** All who are there fall by the player's hand. */
	private void slay() {
		server(p -> {
			for (LivingEntity e : p.level().getEntities(EntityTypeTest.forClass(LivingEntity.class), e -> e instanceof Invader && e.isAlive())) {
				e.damageCooldownTime = 0;
				e.hurtServer(p.level(), p.damageSources().playerAttack(p), 5000);
			}
		});
		ctx.waitTicks(2);
	}

	private double cost() {
		ctx.waitTicks(100);
		return sp.getServer().computeOnServer(s -> s.getAverageTickTimeNanos() / 1.0e6);
	}

	/** The machine, the Tesseract in it, and the two clicks. */
	private void begin() {
		city();
		command("clear @a");
		command("setblock 0 " + roof.getY() + " 0 mcu:portal_device");
		before();
		hold("mcu:tesseract");
		use();
		check("the Tesseract goes into the machine, in creative too", tesseracts() == 1 && level(l -> l.getBlockState(roof).getValue(PortalDeviceBlock.CONTENT)) == PortalDeviceBlock.Content.TESSERACT);
		use();
		check("one click only warns", state() == null);
		use();
		check("the second starts it", state() != null && state().stage() == Stage.NOTICE);
	}

	private void waves() {
		ctx.getInput().resizeWindow(1280, 720);
		double quiet = cost();
		begin();
		int city = blocks(null);
		check("an alert says so", ctx.computeOnClient(mc -> AlertBanner.shown() != null));
		check("only one at a time", !level(l -> Invasions.start(l, roof)));
		shot("i01_alert");
		fly(30, y + 26, 34, new Vec3(0.5, roof.getY() + 20, 0.5));
		ctx.waitTicks(40);
		shot("i02_charging");
		check("the beam rises", until(200, s -> s.stage() == Stage.RISING));
		ctx.waitTicks(30);
		fly(30, y + 26, 40, new Vec3(0.5, roof.getY() + 50, 0.5));
		shot("i03_beam");
		check("the sky opens", until(200, s -> s.stage() == Stage.OPENING));
		check("the client has the hole too", ctx.computeOnClient(mc -> mc.level.hasAttached(InvasionModule.SKY_HOLE)));
		ctx.waitTicks(60);
		shot("i04_opening");
		check("the first wave", until(300, s -> s.stage() == Stage.WAVES && s.wave() == 1));
		boolean fell = false, fromTheHole = true;
		for (int i = 0; i < 260; i++) {
			Double high = level(l -> l.getEntities(EntityTypeTest.forClass(Chitauri.class), e -> e.isFalling() && e.tickCount < 4).stream().map(e -> e.getY()).findFirst().orElse(null));
			if (high != null) {
				fromTheHole &= high > SkyHole.planeAbove(roof.getY()) - 12;
				if (!fell) {
					ctx.waitTicks(12);
					shot("i05_they_fall");
				}
				fell = true;
			}
			ctx.waitTick();
		}
		check("they come out of the hole", fell && fromTheHole);
		check("all six are through (" + state().alive().size() + ")", state().alive().size() == 6 && state().toCome().size() == 0);
		check("and on their feet", level(l -> l.getEntities(EntityTypeTest.forClass(Chitauri.class), e -> !e.isFalling() && e.getY() < roof.getY() + 6).size()) >= 5);

		// In reach of them.
		command("tp @a 12.5 " + y + " 40.5 180 0");
		server(p -> {
			p.getAbilities().flying = false;
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			p.setHealth(p.getMaxHealth());
			p.getFoodData().setFoodLevel(10);
		});
		boolean hurt = false;
		for (int i = 0; i < 500 && !hurt; i++) {
			hurt = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth() < 20);
			ctx.waitTick();
		}
		check("they fight", hurt);
		shot("i06_on_the_ground");
		command("effect give @a resistance infinite 4 true");

		slay();
		check("the second wave, with chariots", until(200, s -> s.wave() == 2) && until(500, s -> s.toCome().size() == 0));
		ctx.waitTicks(60);
		shot("i07_chariots");
		boolean fires = false;
		for (int i = 0; i < 900 && !fires; i++) {
			fires = level(l -> !l.getEntities(InvasionEntities.CHITAURI_CHARIOT, e -> e.action() == Flyer.STRIKE).isEmpty());
			ctx.waitTick();
		}
		check("chariots fire", fires);
		check("chariots stay above the roofs", level(l -> l.getEntities(InvasionEntities.CHITAURI_CHARIOT, e -> l.getBlockState(e.blockPosition()).isSolidRender())).isEmpty());
		before();
		hold("mcu:loki_scepter");
		use();
		check("too soon for the scepter", state().stage() == Stage.WAVES);
		slay();
		check("the third", until(300, s -> s.wave() == 3) && until(600, s -> s.toCome().size() == 0));
		slay();
		check("the last", until(300, s -> s.wave() == 4));
		check("a Leviathan", until(300, s -> level(l -> !l.getEntities(InvasionEntities.LEVIATHAN, e -> true).isEmpty())));
		command("gamemode spectator @a");
		fly(26, roof.getY() + 40, 40, new Vec3(0.5, SkyHole.planeAbove(roof.getY()) - 14, 0.5));
		shot("i08_leviathan_comes_out");
		ctx.waitTicks(30);
		shot("i08b_leviathan_comes_out");
		fly(10, y + 1, 60, new Vec3(0.5, roof.getY() + 24, 0.5));
		ctx.waitTicks(50);
		shot("i09_leviathan");
		command("gamemode survival @a");
		command("tp @a 12.5 " + y + " 40.5 180 -20");
		boolean dives = false;
		for (int i = 0; i < 1400 && !dives; i++) {
			dives = level(l -> !l.getEntities(InvasionEntities.LEVIATHAN, e -> e.action() == Flyer.STRIKE).isEmpty());
			ctx.waitTick();
		}
		check("it dives", dives);
		Vec3 at = level(l -> l.getEntities(InvasionEntities.LEVIATHAN, e -> true).getFirst().position());
		sp.getServer().runOnServer(s -> look(s.getPlayerList().getPlayers().getFirst(), at));
		ctx.waitTicks(6);
		shot("i10_it_dives");
		check("its body can be hit", sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			Leviathan one = s.overworld().getEntities(InvasionEntities.LEVIATHAN, e -> true).getFirst();
			float before = one.getHealth();
			var parts = s.overworld().getEntities(InvasionEntities.LEVIATHAN_PART, e -> true);
			for (LeviathanPart part : parts) part.hurtServer(s.overworld(), p.damageSources().playerAttack(p), 20);
			McuMod.LOGGER.info("[check] {} parts, health {} -> {}", parts.size(), before, one.getHealth());
			return parts.size() == 5 && one.getHealth() < before && one.getHealth() > before - 20.5;
		}));
		double busy = cost();
		McuMod.LOGGER.info("[check] a tick takes {} ms before, {} ms with {} of them", quiet, busy, invaders());
		check("all through", until(400, s -> s.toCome().size() == 0));
		check("never more than the cap (" + state().alive().size() + ")", state().alive().size() <= InvasionRules.cap(1, 0));

		check("not one block of the city is missing (" + city + ", " + blocks(null) + ")", blocks(null) == city);

		// The machine holds while it is on.
		command("summon tnt 0 " + (roof.getY() + 1) + " 1 {fuse:1}");
		ctx.waitTicks(10); // on purpose: the charge goes off at the next tick
		check("an explosion does nothing to it", level(l -> l.getBlockState(roof).is(InvasionBlocks.PORTAL_DEVICE)));
		check("nobody mines it", sp.getServer().computeOnServer(s -> s.overworld().getBlockState(roof).getDestroyProgress(s.getPlayerList().getPlayers().getFirst(), s.overworld(), roof)) == 0);
		command("fill -5 " + roof.getY() + " -5 5 " + (roof.getY() - 1) + " 5 light_gray_concrete replace air");
		command("fill -5 " + roof.getY() + " -5 5 " + (roof.getY() + 3) + " 5 air replace light_gray_concrete");

		command("gamemode creative @a");
		before();
		hold("mcu:loki_scepter_empty"); // there is only one stone in a world: it may be elsewhere
		shot("i11_before_the_machine");
		use();
		check("the scepter shuts it, even without its stone", state() != null && state().stage() == Stage.CLOSING);
		ctx.waitTicks(3);
		fly(26, roof.getY() + 4, 44, new Vec3(0.5, SkyHole.planeAbove(roof.getY()) - 20, 0.5));
		shot("i12_closing");
		check("then nothing is left of it", until(200, s -> s == null) && !level(l -> l.hasAttached(InvasionModule.SKY_HOLE)));
		ctx.waitTicks(200);
		soon(200, () -> invaders() == 0);
		check("nor of them (" + invaders() + ")", invaders() == 0 && level(l -> l.getEntities(EntityTypeTest.forClass(LivingEntity.class), Invader::isOne)).isEmpty());
		check("the client sees nothing more", !ctx.computeOnClient(mc -> mc.level.hasAttached(InvasionModule.SKY_HOLE)));
		check("the Tesseract is still there", tesseracts() == 1);
		before();
		command("clear @a");
		command("tp @a 0.5 " + roof.getY() + " 2.8 180 20"); // the eyes are lower, crouching
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(6);
		use();
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("and comes back into the hand", tesseracts() == 1 && level(l -> l.getBlockState(roof).getValue(PortalDeviceBlock.CONTENT)) == PortalDeviceBlock.Content.EMPTY);
		lent();
		crowd(quiet);
	}

	/** Of the city and the ground under it; of one kind only, or all. */
	private int blocks(Block kind) {
		return level(l -> {
			int all = 0;
			for (BlockPos pos : BlockPos.betweenClosed(-62, y - 1, -64, 56, y + 40, 52)) if (kind == null ? !l.getBlockState(pos).isAir() : l.getBlockState(pos).is(kind)) all++;
			return all;
		});
	}

	/** As many as there can ever be, and what they cost; then the rule that lets them break things. */
	private void crowd(double quiet) {
		command("gamemode survival @a");
		command("effect give @a resistance infinite 4 true");
		command("tp @a 12.5 " + y + " 40.5 180 0");
		command("fill 2 " + (y + 4) + " 30 22 " + (y + 4) + " 50 glass");
		String[] kinds = {"chitauri_soldier", "chitauri_lancer", "chitauri_chariot", "leviathan"};
		int[] many = {17, 10, 4, 1};
		for (int k = 0; k < kinds.length; k++) for (int i = 0; i < many[k]; i++) command("summon mcu:" + kinds[k] + " " + (i * 3 - 24) + " " + (k < 2 ? y : y + 30) + " " + (30 - k * 12));
		ctx.waitTicks(60);
		double busy = cost();
		McuMod.LOGGER.info("[check] a tick takes {} ms before, {} ms with {} of them, the most there can be", quiet, busy, invaders());
		int glass = blocks(Blocks.GLASS);
		until(700, s -> false);
		check("the glass holds (" + glass + ", " + blocks(Blocks.GLASS) + ")", blocks(Blocks.GLASS) == glass);
		skimmed();
	}

	/** A pane of glass around somebody the big one dives on, where the rule lets it break what it skims. */
	private void skimmed() {
		int glass = blocks(Blocks.GLASS);
		// It does not see whoever is under a roof, even of glass, and dives on nobody it does not see.
		command("fill 9 " + (y + 4) + " 37 16 " + (y + 4) + " 44 air");
		glass = blocks(Blocks.GLASS);
		command("gamerule mcu:event_damage true");
		boolean broken = false;
		double lowest = 999;
		for (int i = 0; i < 250 && !broken; i++) {
			// Thrown out from under it by every dive: back there, or the next one is for somewhere else.
			if (i % 25 == 0) command("tp @a 12.5 " + y + " 40.5 180 0");
			ctx.waitTicks(4);
			lowest = Math.min(lowest, level(l -> l.getEntitiesOfClass(com.mcumod.phases.invasion.entity.Leviathan.class, new net.minecraft.world.phys.AABB(2, y, 30, 23, y + 60, 51)).stream()
					.mapToDouble(e -> e.getY() - y - 5).min().orElse(999)));
			if (i % 5 == 0) broken = blocks(Blocks.GLASS) < glass;
		}
		McuMod.LOGGER.info("[check] the head came {} above the glass", lowest);
		check("unless the rule lets it break", broken);
	}

	private static void look(ServerPlayer p, Vec3 at) {
		Vec3 to = at.subtract(p.getEyePosition());
		p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
	}

	/** The one of the story starts empty; and all the ways it ends without a winner. */
	private void lent() {
		command("clear @a");
		ctx.waitTicks(4); // on purpose: what is asked is answered at once, and the bag is empty by then
		check("an empty machine starts when the story asks", level(l -> Invasions.start(l, roof)) && level(Invasions::isActive));
		check("with a Tesseract that is nobody's", tesseracts() == 0 && level(l -> l.getBlockState(roof).getValue(PortalDeviceBlock.CONTENT)) == PortalDeviceBlock.Content.LENT);
		check("up to the first wave", until(900, s -> s.stage() == Stage.WAVES && s.alive().size() > 2));
		command("difficulty peaceful");
		check("Peaceful ends it", until(400, s -> s == null) && invaders() == 0);
		check("it does not start again there", !level(l -> Invasions.start(l, roof)));
		command("difficulty normal");
		check("the machine is as it was, and cannot be robbed", tesseracts() == 0 && !level(l -> l.getBlockState(roof).getValue(PortalDeviceBlock.ACTIVE)));
		check("it can be tried again", level(l -> Invasions.start(l, roof)));
		until(900, s -> s.stage() == Stage.WAVES && s.alive().size() > 2);
		command("setblock 0 " + roof.getY() + " 0 air");
		check("without its machine it ends", until(400, s -> s == null) && invaders() == 0);
		command("setblock 0 " + roof.getY() + " 0 mcu:portal_device");
		command("setblock 0 " + (roof.getY() + 5) + " 0 stone");
		check("not under a roof", !level(l -> Invasions.start(l, roof)));
	}

	// ------------------------------------------------------------------------------------------------ saving

	private void leaveInTheMiddle() {
		begin();
		command("effect give @a resistance infinite 4 true");
		check("first wave", until(900, s -> s.stage() == Stage.WAVES && s.toCome().size() == 0));
		slay();
		check("second wave under way", until(500, s -> s.wave() == 2 && s.toCome().size() < 5 && s.alive().size() > 2));
		InvasionState now = state();
		McuMod.LOGGER.info("[check] saved with {} there, {} to come", now.alive().size(), now.toCome().size());
	}

	private void comeBack() {
		ctx.waitTicks(20);
		InvasionState now = state();
		check("still the second wave", now != null && now.stage() == Stage.WAVES && now.wave() == 2);
		check("the hole is there again", ctx.computeOnClient(mc -> mc.level.hasAttached(InvasionModule.SKY_HOLE)));
		ctx.waitTicks(60);
		soon(100, () -> invaders() == state().alive().size() && invaders() > 2);
		check("and all of them (" + invaders() + " of " + state().alive().size() + ")", invaders() == state().alive().size() && invaders() > 2);
		check("it goes on", until(600, s -> s.toCome().size() == 0));
		shot("r1_after_reopening");
		// Everybody leaves, and it goes with them.
		command("gamemode creative @a");
		command("tp @a 2000.5 " + (y + 20) + " 0.5");
		ctx.waitTicks(20); // on purpose: it must not end as soon as they have gone
		check("it waits a while", state() != null);
		check("then ends by itself", until(2700, s -> s == null)); // the server follows the client here: no sprint
		command("tp @a 0.5 " + roof.getY() + " 6.5");
		settle();
		ctx.waitTicks(60);
		soon(100, () -> invaders() == 0);
		check("they are gone too (" + invaders() + ")", invaders() == 0);
		check("the machine is off, the Tesseract in it", tesseracts() == 1 && !level(l -> l.getBlockState(roof).getValue(PortalDeviceBlock.ACTIVE)));
		command("clear @a");
		command("gamemode survival @a");
		command("setblock 0 " + roof.getY() + " 0 air destroy");
		ctx.waitTicks(10);
		soon(40, () -> tesseracts() == 1);
		check("broken, it gives the Tesseract back once (" + tesseracts() + ")", tesseracts() == 1);
		command("kill @e[type=item]");

		// Nobody asked for that one.
		command("setworldspawn 3000 " + y + " 3000");
		command("tp @a 20.5 " + y + " 70.5");
		ctx.waitTicks(40);
		McuMod.LOGGER.info("[alive] {} directions of 32 at 104 blocks, {} at 128", alive(104), alive(128));
		// It comes down further than what these scenes load around the player.
		int[] kept = ctx.computeOnClient(mc -> new int[]{mc.options.renderDistance().get(), mc.options.simulationDistance().get()});
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(10);
			mc.options.simulationDistance().set(10);
		});
		for (int i = 0; i < 1200 && alive(130) < 32; i++) ctx.waitTick();
		check("the ground is alive that far (" + alive(130) + " of 32)", alive(130) == 32);
		check("one comes by itself", sp.getServer().computeOnServer(s -> Invasions.unbidden(s.overworld(), s.getPlayerList().getPlayers().getFirst())));
		InvasionState far = state();
		check("a hundred blocks away at least", far != null && sp.getServer().computeOnServer(s -> Math.sqrt(s.getPlayerList().getPlayers().getFirst().distanceToSqr(Vec3.atCenterOf(far.device())))) >= 99);
		ctx.waitTicks(10);
		shot("r2_far_away");
		sp.getServer().runOnServer(s -> Invasions.stop(s.overworld()));
		check("its machine goes with it", until(200, s -> s == null) && level(l -> l.getBlockState(far.device()).isAir()));
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(kept[0]);
			mc.options.simulationDistance().set(kept[1]);
		});
	}
}
