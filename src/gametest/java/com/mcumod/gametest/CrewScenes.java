package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.CrewScreen;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.crew.CrewMate;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.CrewRules.Order;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.knowhere.Knowhere;
import com.mcumod.phases.phase3.knowhere.KnowhereEntities;
import com.mcumod.phases.phase3.knowhere.KnowhereFolk;
import com.mcumod.phases.phase3.knowhere.KnowherePlan;
import com.mcumod.phases.phase3.space.Benatar;
import com.mcumod.phases.phase3.space.Planet;
import com.mcumod.phases.phase3.space.Space;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.story.item.StoryItems;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The crew: met at the tavern, on foot, and aboard. {@code MCU_PART} says which. */
final class CrewScenes extends HeroScenes {

	private static final int G = KnowherePlan.GROUND;

	CrewScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		switch (Played.part("tavern")) {
			case "tavern" -> tavern();
			case "land" -> land();
			case "ship" -> aboard();
			default -> throw new IllegalArgumentException(Played.part(""));
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void there(double x, double y, double z, float yaw, float pitch) {
		command("execute in mcu:knowhere run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		until(200, () -> ctx.computeOnClient(mc -> mc.level != null && Knowhere.isKnowhere(mc.level)));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private Order order(Member one) {
		return sp.getServer().computeOnServer(s -> Crews.book(s.getPlayerList().getPlayers().getFirst()).order(one));
	}

	private boolean has(Member one) {
		return test(p -> Crews.book(p).has(one));
	}

	private boolean out(Member one) {
		return test(p -> Crews.mate(p, one) != null && Crews.mate(p, one).level() == p.level());
	}

	/** How many there are in all the worlds. */
	private int mates() {
		return sp.getServer().computeOnServer(s -> {
			int count = 0;
			for (ServerLevel level : s.getAllLevels()) count += level.getEntities(KnowhereEntities.CREW, one -> one.isAlive()).size();
			return count;
		});
	}

	private void press(String key, int skip) {
		ctx.runOnClient(mc -> mc.gui.screen().children().stream().filter(one -> one instanceof Button button && button.active && button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(key))
				.skip(skip).findFirst().ifPresent(one -> ((Button) one).onPress(new MouseButtonInfo(0, 0))));
	}

	private boolean isOpen() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof CrewScreen);
	}

	private void use() {
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(8);
	}

	private void give(Item item, int count) {
		server(p -> p.getInventory().add(new ItemStack(item, count)));
	}

	private void joined() {
		server(p -> {
			for (Member one : Member.values()) Crews.enlist(p, one);
		});
	}

	// ------------------------------------------------------------------------------------------------ the tavern

	private void face(Member one) {
		int[] at = KnowherePlan.crew().get(one.ordinal());
		there(at[0] + 0.5 - Math.signum(at[0]) * 2.4, G, at[1] + 0.5, at[0] > 0 ? -90 : 90, 6);
		ctx.waitTicks(25);
	}

	private void tavern() {
		there(0.5, G, -36.5, 180, 0);
		for (Member one : Member.values()) {
			check("one " + one + " at their table", until(400, () -> sp.getServer().computeOnServer(s -> s.getLevel(Knowhere.KEY).getEntities(KnowhereEntities.FOLK, folk -> folk.role().member() == one).size()) == 1));
		}
		for (Member one : Member.values()) {
			face(one);
			shot("t1_" + one.id);
			use();
			check(one + " says what they want", until(20, () -> test(p -> Crews.book(p).isAsked(one))));
			use();
			check(one + " does not come for nothing", !has(one));
		}
		shot("t2_waits");
		give(Phase1Items.TITANIUM_INGOT, 14);
		give(StarkItems.ADVANCED_CIRCUIT, 3);
		give(StoryItems.TESSERACT_CELL, 1);
		face(Member.MECHANIC);
		use();
		check("one thing short is not enough, and nothing is taken", !has(Member.MECHANIC) && test(p -> p.getInventory().countItem(Phase1Items.TITANIUM_INGOT) == 14));
		give(StoryItems.TESSERACT_CELL, 1);
		use();
		check("the mechanic joins", until(20, () -> has(Member.MECHANIC)));
		check("and takes what was asked, no more", test(p -> p.getInventory().countItem(Phase1Items.TITANIUM_INGOT) == 2 && p.getInventory().countItem(StoryItems.TESSERACT_CELL) == 0));
		check("there at once", until(40, () -> out(Member.MECHANIC)));
		check("for their captain the chair is empty", until(40, () -> ctx.computeOnClient(mc -> {
			for (var one : mc.level.entitiesForRendering()) if (one instanceof KnowhereFolk folk && folk.role().member() == Member.MECHANIC) return folk.isGone();
			return false;
		})));
		ctx.waitTicks(30);
		shot("t3_joined");
		server(p -> Crews.hunted(p));
		server(p -> Crews.hunted(p));
		face(Member.BRUISER);
		use();
		check("the bruiser joins for two bounties", until(20, () -> has(Member.BRUISER)));
		for (String world : List.of("vormir", "titan", "morag")) {
			command("effect give @a minecraft:resistance infinite 255 true");
			command("execute in mcu:" + world + " run spreadplayers 0 150 0 30 false @a");
			until(300, () -> ctx.computeOnClient(mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals(world)));
			ctx.waitTicks(20); // on purpose: worlds are looked at twice a second
		}
		check("three worlds seen", test(p -> Crews.book(p).seen() == 3));
		check("those who joined came along", until(100, () -> out(Member.MECHANIC) && out(Member.BRUISER)));
		face(Member.PILOT);
		use();
		check("the pilot joins for three worlds", until(20, () -> has(Member.PILOT)));
		give(com.mcumod.phases.phase3.vormir.VormirBlocks.SAND.asItem(), 8);
		give(com.mcumod.phases.phase3.space.SpaceBlocks.CRUST.asItem(), 8);
		give(net.minecraft.world.item.Items.GLOW_BERRIES, 8);
		face(Member.HEALER);
		use();
		check("the healer joins for three things", until(20, () -> has(Member.HEALER)));
		check("four of them, and no more", until(60, () -> mates() == 4));
		ctx.waitTicks(40); // on purpose: nobody is doubled at the next look
		check("still four", mates() == 4);
	}

	// ------------------------------------------------------------------------------------------------ on foot

	private CrewMate mate(Member one) {
		return sp.getServer().computeOnServer(s -> Crews.mate(s.getPlayerList().getPlayers().getFirst(), one));
	}

	private Mob foe(double x, double z) {
		return sp.getServer().computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			Mob husk = EntityTypes.HUSK.create(player.level(), EntitySpawnReason.COMMAND);
			husk.snapTo(x, y, z, 0, 0);
			husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
			husk.setHealth(100);
			player.level().addFreshEntity(husk);
			husk.setTarget(player);
			return husk;
		});
	}

	private void land() {
		command("difficulty normal");
		command("time set midnight");
		command("tp @a 0.5 " + y + " 0.5 0 0");
		ctx.waitTicks(20);
		joined();
		check("they come to their captain", until(60, () -> Arrays.stream(Member.values()).allMatch(this::out)));
		server(p -> {
			for (Member one : Member.values()) {
				CrewMate mate = Crews.mate(p, one);
				mate.setNoAi(true);
				mate.teleportTo(p.level(), (one.ordinal() - 1.5) * 1.5 + 0.5, y, 4.5, java.util.Set.of(), 180, 0, true);
				mate.setYHeadRot(180);
				mate.setYBodyRot(180);
			}
		});
		command("time set noon");
		ctx.waitTicks(10);
		shot("l1_the_four");
		server(p -> {
			for (Member one : Member.values()) Crews.mate(p, one).setNoAi(false);
		});
		command("time set midnight");
		command("tp @a 0.5 " + y + " -14.5 180 0");
		check("they follow", until(200, () -> Arrays.stream(Member.values()).allMatch(one -> test(p -> Crews.mate(p, one).distanceTo(p) < 7))));
		command("tp @a 200.5 " + y + " 0.5 0 0");
		check("and catch up from far away", until(200, () -> Arrays.stream(Member.values()).allMatch(one -> out(one) && test(p -> Crews.mate(p, one).distanceTo(p) < 12))) && mates() == 4);
		command("tp @a 0.5 " + y + " 0.5 0 0");
		until(200, () -> Arrays.stream(Member.values()).allMatch(one -> out(one) && test(p -> Crews.mate(p, one).distanceTo(p) < 12)));
		// Orders, with the real key on one of them.
		server(p -> {
			CrewMate mate = Crews.mate(p, Member.BRUISER);
			mate.setNoAi(true);
			mate.teleportTo(p.level(), 0.5, y, 2.7, java.util.Set.of(), 180, 0, true);
			for (Member one : Member.values()) if (one != Member.BRUISER) Crews.mate(p, one).teleportTo(p.level(), one.ordinal() - 2, y, -3, java.util.Set.of(), 0, 0, true);
		});
		ctx.waitTicks(6);
		use();
		check("a right click opens the list", until(30, this::isOpen));
		shot("l2_screen");
		press("screen.mcu.crew.guard", 3);
		check("the healer guards", until(20, () -> order(Member.HEALER) == Order.GUARD));
		press("screen.mcu.crew.port", 0);
		check("the pilot goes home", until(20, () -> order(Member.PILOT) == Order.PORT && !out(Member.PILOT)));
		press("screen.mcu.crew.with", 0);
		ctx.waitTicks(10); // on purpose: nobody is to come
		check("and has to be fetched there", order(Member.PILOT) == Order.PORT);
		ctx.setScreen(() -> null);
		server(p -> Crews.mate(p, Member.BRUISER).setNoAi(false));
		command("tp @a 24.5 " + y + " 0.5 0 0");
		check("who guards stays", until(160, () -> test(p -> Crews.mate(p, Member.MECHANIC).distanceTo(p) < 7)) && test(p -> Crews.mate(p, Member.HEALER).getX() < 10));
		command("tp @a 0.5 " + y + " 0.5 0 0");
		server(p -> Crews.enlist(p, Member.HEALER));
		server(p -> Crews.enlist(p, Member.PILOT));
		until(60, () -> out(Member.PILOT));
		// Trouble.
		server(p -> p.setHealth(8));
		Mob husk = foe(0.5, 12.5);
		check("the bruiser draws it away from the captain", until(200, () -> sp.getServer().computeOnServer(s -> husk.getTarget() instanceof CrewMate mate && mate.member() == Member.BRUISER)));
		check("the healer roots it", until(100, () -> sp.getServer().computeOnServer(s -> husk.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) || !husk.isAlive())));
		check("the mechanic sets a turret up", until(100, () -> test(p -> com.mcumod.phases.phase2.entity.ShieldTurret.has(p.level(), p))));
		shot("l3_fight");
		check("and it is done for", until(400, () -> sp.getServer().computeOnServer(s -> !husk.isAlive())));
		check("the healer heals the captain", until(300, () -> test(p -> p.getHealth() > 9)));
		CrewMate pilot = mate(Member.PILOT);
		float before = sp.getServer().computeOnServer(s -> pilot.getHealth());
		server(p -> pilot.hurtServer(p.level(), p.damageSources().playerAttack(p), 20));
		check("no player hurts them", sp.getServer().computeOnServer(s -> pilot.getHealth()) >= before);
		server(p -> pilot.hurtServer(p.level(), p.damageSources().generic(), 1000));
		check("struck down, back at the port, and still of the crew", until(40, () -> order(Member.PILOT) == Order.PORT && has(Member.PILOT) && mates() == 3));
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 1000));
		until(40, () -> test(p -> !p.isAlive()));
		ctx.runOnClient(mc -> mc.player.respawn());
		check("the crew outlives its captain", until(200, () -> test(p -> p.isAlive() && Crews.book(p).joined() == 15)) && until(200, () -> out(Member.MECHANIC) && mates() == 3));
	}

	// ------------------------------------------------------------------------------------------------ aboard

	private Benatar ship() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getVehicle() instanceof Benatar ship ? ship : null);
	}

	private Planet planet() {
		return sp.getServer().computeOnServer(s -> Space.planet(s.getPlayerList().getPlayers().getFirst().level()));
	}

	private boolean isAboard(Member one) {
		return test(p -> Crews.mate(p, one) != null && p.getVehicle() instanceof Benatar ship && ship.hasPassenger(Crews.mate(p, one)));
	}

	private void course(Planet to) {
		ctx.getInput().pressKey(key(com.mcumod.core.abilities.ActionSlot.PRIMARY));
		check("the first power key opens the list", until(30, this::isOpen));
		ctx.waitTicks(4);
		shot("s2_screen_" + to.name().toLowerCase(java.util.Locale.ROOT));
		press("planet.mcu." + to.name().toLowerCase(java.util.Locale.ROOT), 0);
		check("course set for " + to, until(30, () -> ship() != null && ship().course() == to.ordinal()));
	}

	private void aboard() {
		command("effect give @a minecraft:resistance infinite 255 true");
		command("tp @a 0.5 " + y + " 6.5 180 10");
		server(p -> {
			Benatar ship = new Benatar(Phase3Entities.BENATAR, p.level());
			ship.snapTo(0.5, y, 0.5, 180, 0);
			p.level().addFreshEntity(ship);
		});
		joined();
		check("they are there", until(60, () -> Arrays.stream(Member.values()).allMatch(this::out)));
		ctx.waitTicks(20);
		command("tp @a 0.5 " + y + " 4.5 180 20");
		ctx.waitTicks(5);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("all five aboard", until(60, () -> ship() != null && Arrays.stream(Member.values()).allMatch(this::isAboard)));
		check("with the captain at the helm", test(p -> ((Benatar) p.getVehicle()).getControllingPassenger() == p));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(10);
		shot("s1_aboard");
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server(p -> p.getVehicle().hurtServer(p.level(), p.damageSources().generic(), 60));
		float hurt = ship().hull();
		check("the hull was hit", hurt < ship().maxHull());
		check("the mechanic mends it", until(80, () -> ship().hull() > hurt));
		server(p -> p.setHealth(6));
		check("the healer looks after those aboard", until(100, () -> test(p -> p.getHealth() >= 9)));
		command("difficulty normal");
		command("time set midnight");
		Mob husk = foe(0.5, 20.5);
		check("the bruiser fires the ship's gun at whoever comes for them", until(200, () -> sp.getServer().computeOnServer(s -> husk.getHealth() < husk.getMaxHealth())));
		command("kill @e[type=minecraft:husk]");
		command("time set noon");
		flies(Planet.TITAN);
		check("the crew is still four", mates() == 4 && Arrays.stream(Member.values()).allMatch(this::isAboard));
		flies(Planet.KNOWHERE);
		course(Planet.VORMIR);
		ctx.waitTicks(20);
		ctx.getInput().holdKeyFor(options -> options.keyUp, 5);
		check("a touch of the keys takes the helm back", until(20, () -> ship() != null && ship().course() < 0));
	}

	private void flies(Planet to) {
		Planet from = planet();
		course(to);
		ctx.waitTicks(60);
		shot("s3_leaves_" + from.name().toLowerCase(java.util.Locale.ROOT));
		check("out into space from " + from, until(1400, () -> test(p -> Space.isSpace(p.level()))));
		ctx.waitTicks(40);
		shot("s4_space_" + to.name().toLowerCase(java.util.Locale.ROOT));
		check("there: " + to, until(2400, () -> planet() == to));
		check("and the helm given back", until(600, () -> ship() != null && ship().course() < 0));
		shot("s5_" + to.name().toLowerCase(java.util.Locale.ROOT));
		check("in one piece", ship() != null && !ship().isWreck());
	}
}
