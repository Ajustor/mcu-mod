package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.knowhere.Bounties;
import com.mcumod.phases.phase3.knowhere.DancingSaplingBlock;
import com.mcumod.phases.phase3.knowhere.Knowhere;
import com.mcumod.phases.phase3.knowhere.KnowhereEntities;
import com.mcumod.phases.phase3.knowhere.KnowhereFolk;
import com.mcumod.phases.phase3.knowhere.KnowhereItems;
import com.mcumod.phases.phase3.knowhere.KnowherePlan;
import com.mcumod.phases.phase3.knowhere.Mixtape;
import com.mcumod.phases.phase3.knowhere.Outlaw;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

/** The free port in the head of a dead god: {@code MCU_PART} says what is played there. */
final class KnowhereScenes extends HeroScenes {

	private static final int G = KnowherePlan.GROUND;

	KnowhereScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule send_command_feedback false");
		server(this::reset);
		command("gamemode survival @a");
		switch (Played.part("city")) {
			case "city" -> city();
			case "market" -> market();
			case "ship" -> ship();
			case "bounty" -> bounty();
			default -> throw new IllegalArgumentException(Played.part(""));
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void there(double x, double y, double z, float yaw, float pitch) {
		command("execute in mcu:knowhere run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
		until(200, () -> ctx.computeOnClient(mc -> mc.level != null && Knowhere.isKnowhere(mc.level)));
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
	}

	/** Seen from a place where nobody stands. */
	private void seen(double x, double y, double z, float yaw, float pitch, String name) {
		command("gamemode spectator @a");
		there(x, y, z, yaw, pitch);
		until(200, () -> ctx.computeOnClient(mc -> mc.levelRenderer.hasRenderedAllSections()));
		ctx.waitTicks(20);
		shot(name);
	}

	private void city() {
		ctx.runOnClient(mc -> mc.options.renderDistance().set(16)); // the whole head
		there(0.5, G, KnowherePlan.LAND_Z + 0.5, 180, 0);
		check("on the square, on firm ground", until(60, () -> test(p -> p.onGround() && Math.abs(p.getY() - G) < 0.1)));
		ctx.waitTicks(40); // on purpose: breath would be lost meanwhile
		check("one breathes there", test(p -> p.getAirSupply() == p.getMaxAirSupply() && p.getHealth() == p.getMaxHealth()));
		seen(0.5, G + 2, 22.5, 180, -4, "a_from_the_square");
		seen(0.5, G + 1, -6.5, 180, 0, "b_street");
		seen(4.5, G + 1, -12.5, 60, 2, "c_stalls_left");
		seen(-4.5, G + 1, -12.5, -60, 2, "d_stalls_right");
		seen(0.5, G + 2, -40.5, 180, 5, "e_tavern");
		seen(0.5, G + 30, 20.5, 180, 32, "f_above");
		seen(0.5, G + 12, -28.5, 0, 0, "g_the_eyes");
		seen(10.5, 135, 190.5, 178, 6, "h_the_face");
		seen(-150.5, 150, 110.5, -126, 10, "i_three_quarters");
	}

	private java.util.List<KnowhereFolk> folk(KnowhereFolk.Role role) {
		return sp.getServer().computeOnServer(s -> java.util.List.copyOf(s.getLevel(Knowhere.KEY).getEntities(KnowhereEntities.FOLK, one -> one.role() == role)));
	}

	/** Whoever keeps that stall, face to face. */
	private void visit(KnowherePlan.Place place) {
		double side = place == KnowherePlan.Place.BARKEEP ? 0 : Math.signum(place.x);
		there(place.x + 0.5 - side * 3.2, G, place.z + 0.5 + (side == 0 ? 2.8 : 0), side == 0 ? 180 : (float) side * -90, 8);
		ctx.waitTicks(25);
	}

	private net.minecraft.world.item.trading.MerchantOffers offers() {
		return ctx.computeOnClient(mc -> mc.player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu ? menu.getOffers() : new net.minecraft.world.item.trading.MerchantOffers());
	}

	private void market() {
		there(0.5, G, -8.5, 180, 0);
		for (KnowhereFolk.Role role : KnowhereFolk.Role.values()) {
			if (role.sells()) check("one " + role.getSerializedName() + " at their stall", until(400, () -> folk(role).size() == 1));
		}
		ctx.waitTicks(210); // on purpose: a second round of the keeper must not double them
		check("and never two", java.util.Arrays.stream(KnowhereFolk.Role.values()).filter(KnowhereFolk.Role::sells).allMatch(role -> folk(role).size() == 1));
		for (KnowherePlan.Place place : KnowherePlan.Place.values()) {
			visit(place);
			shot("m1_" + place.name().toLowerCase(java.util.Locale.ROOT));
			ctx.getInput().pressKey(options -> options.keyUse);
			check("one trades with the " + place, until(40, () -> !offers().isEmpty()));
			if (place == KnowherePlan.Place.MECHANIC) check("dear things cost what was written", offers().stream().anyMatch(one -> one.getBaseCostA().getCount() == 90));
			check(place + " asks and pays units, nothing else", offers().stream().allMatch(one -> one.getBaseCostA().is(KnowhereItems.UNITS) != one.getResult().is(KnowhereItems.UNITS)));
			check(place + " sells no Infinity Stone", offers().stream().noneMatch(one -> one.getResult().getItem().toString().endsWith("_stone") && one.getResult().getItem().toString().startsWith("mcu:")));
			shot("m2_" + place.name().toLowerCase(java.util.Locale.ROOT));
			if (place == KnowherePlan.Place.VICTUALLER) buy();
			ctx.setScreen(() -> null);
			ctx.waitTicks(3);
		}
		String first = rarities();
		server(p -> p.level().getServer().getLevel(Knowhere.KEY).getServer().getWorldData().overworldData().setGameTime(p.level().getGameTime() + 24000));
		visit(KnowherePlan.Place.ANTIQUARY);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("other rarities the next day", until(40, () -> !rarities().equals(first) && !offers().isEmpty()));
		ctx.setScreen(() -> null);
		command("damage @e[type=mcu:knowhere_folk,limit=1,sort=nearest] 50");
		check("nobody is rid of whoever sells", folk(KnowhereFolk.Role.ANTIQUARY).getFirst().isAlive());
		music();
	}

	private String rarities() {
		KnowhereFolk one = folk(KnowhereFolk.Role.ANTIQUARY).getFirst();
		return sp.getServer().computeOnServer(s -> one.getOffers().stream().map(offer -> offer.getResult().getItem().toString()).sorted().toList().toString());
	}

	/** Two skewers for three units. */
	private void buy() {
		server(p -> p.getInventory().add(new net.minecraft.world.item.ItemStack(KnowhereItems.UNITS, 20)));
		int which = ctx.computeOnClient(mc -> {
			var all = ((net.minecraft.world.inventory.MerchantMenu) mc.player.containerMenu).getOffers();
			for (int i = 0; i < all.size(); i++) if (all.get(i).getResult().is(KnowhereItems.ORLONI_SKEWER)) return i;
			return -1;
		});
		ctx.runOnClient(mc -> {
			mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundSelectTradePacket(which));
		});
		ctx.waitTicks(4);
		server(p -> p.containerMenu.clicked(2, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, p));
		check("bought, and paid for", until(20, () -> test(p -> p.getInventory().countItem(KnowhereItems.ORLONI_SKEWER) >= 2 && p.getInventory().countItem(KnowhereItems.UNITS) < 20)));
	}

	private int step() {
		return sp.getServer().computeOnServer(s -> s.getLevel(Knowhere.KEY).getBlockState(new net.minecraft.core.BlockPos(4, G + 1, -46)).getValue(DancingSaplingBlock.STEP));
	}

	private void music() {
		visit(KnowherePlan.Place.BARKEEP);
		check("there is music in the tavern, and somebody dances to it", until(100, () -> step() > 1));
		command("execute in mcu:knowhere run tp @a 3.2 " + G + " -43.6 200 12");
		ctx.waitTicks(20);
		shot("m3_dance_a");
		ctx.waitTicks(6);
		shot("m3_dance_b");
		command("execute in mcu:knowhere run tp @a 0.5 " + G + " 24.5 180 0");
		check("nobody listens any more: it stands still", until(120, () -> step() == 0));
		server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(KnowhereItems.CASSETTE_PLAYER)));
		ctx.waitTicks(3);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("one's own tape plays", until(20, () -> test(Mixtape::plays)));
		ctx.waitTicks(15);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("and stops", until(20, () -> test(p -> !Mixtape.plays(p))));
	}

	private void ship() {
		there(0.5, G, 22.5, 180, 0);
		server(p -> {
			var ship = new com.mcumod.phases.phase3.space.Benatar(com.mcumod.phases.phase3.entity.Phase3Entities.BENATAR, p.level());
			ship.snapTo(0.5, G, 18.5, 180, 0);
			p.level().addFreshEntity(ship);
			p.getInventory().clearContent();
			for (var part : java.util.List.of(KnowhereItems.SHIP_PLATING, KnowhereItems.SHIP_ENGINE, KnowhereItems.SHIP_HOLD, KnowhereItems.SHIP_HOLD)) p.getInventory().add(new net.minecraft.world.item.ItemStack(part));
		});
		ctx.waitTicks(20);
		shot("s1_ship");
		for (int i = 0; i < 4; i++) {
			int slot = i;
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
			ctx.waitTicks(3);
			ctx.getInput().pressKey(options -> options.keyUse);
			ctx.waitTicks(8);
		}
		check("all three are fitted", until(20, () -> parts() == 3));
		check("the second hold is not wasted", test(p -> p.getInventory().countItem(KnowhereItems.SHIP_HOLD) == 1 && p.getInventory().countItem(KnowhereItems.SHIP_ENGINE) == 0));
		check("a harder hull", hull() == com.mcumod.phases.phase3.space.Benatar.PLATED_HULL);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(4);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("the hold opens", until(20, () -> test(p -> p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu)));
		ctx.getInput().releaseKey(options -> options.keyShift);
		server(p -> p.containerMenu.getSlot(5).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7)));
		ctx.waitTicks(5);
		shot("s2_hold");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		// Into another world: it is another entity there, with the same things in it.
		command("execute in mcu:titan run tp @e[type=mcu:benatar] 0.5 70 64.5");
		command("execute in mcu:titan run tp @a 0.5 72 70.5 180 20");
		until(200, () -> ctx.computeOnClient(mc -> com.mcumod.phases.phase3.titan.Titan.isTitan(mc.level)));
		check("it keeps its parts from one world to the next", until(100, () -> parts() == 3 && hull() == com.mcumod.phases.phase3.space.Benatar.PLATED_HULL));
		check("and what it carries", ships().getFirst().carried().countItem(net.minecraft.world.item.Items.DIAMOND) == 7);
	}

	private java.util.List<com.mcumod.phases.phase3.space.Benatar> ships() {
		return sp.getServer().computeOnServer(s -> {
			java.util.List<com.mcumod.phases.phase3.space.Benatar> all = new java.util.ArrayList<>();
			for (var level : s.getAllLevels()) all.addAll(level.getEntities(com.mcumod.phases.phase3.entity.Phase3Entities.BENATAR, one -> true));
			return all;
		});
	}

	private long parts() {
		return ships().isEmpty() ? 0 : java.util.Arrays.stream(com.mcumod.phases.phase3.space.Benatar.Part.values()).filter(ships().getFirst()::has).count();
	}

	private float hull() {
		return ships().isEmpty() ? 0 : ships().getFirst().hull();
	}

	/** In front of the board, and the real key on it. */
	private void board() {
		there(KnowherePlan.BOARD_X + 0.5, G, KnowherePlan.BOARD_Z + 3, 180, 0);
		ctx.waitTicks(20);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("the board opens", until(40, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.mcumod.client.gui.BountyScreen)));
	}

	private void press(String key) {
		press(key, 0);
	}

	private void press(String key, int skip) {
		ctx.runOnClient(mc -> mc.gui.screen().children().stream().filter(one -> one instanceof net.minecraft.client.gui.components.Button button && button.active
				&& button.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text && text.getKey().equals(key)).skip(skip).findFirst()
				.ifPresent(one -> ((net.minecraft.client.gui.components.Button) one).onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0))));
	}

	private void bounty() {
		board();
		shot("b1_board");
		press("screen.mcu.bounty_take", 1);
		check("taken on", until(40, () -> test(p -> Bounties.taken(p) != null)));
		ctx.waitTicks(5);
		shot("b2_taken");
		ctx.setScreen(() -> null);
		check("the second one: it has two with it", test(p -> Bounties.taken(p).tier() == 1));
		String world = sp.getServer().computeOnServer(s -> Bounties.taken(s.getPlayerList().getPlayers().getFirst()).planet().world);
		// Where one arrives there: whatever the planet, above its ground.
		command("effect give @a minecraft:resistance infinite 255 true"); // lands from high up, and is shot at
		command("execute in " + world + " run spreadplayers 0 150 0 30 false @a");
		check("the outlaw is near", until(600, () -> test(p -> Bounties.found(p) != null)));
		check("with two others", until(40, () -> outlaws() == 3));
		check("neither on top of one, nor out of reach", test(p -> p.distanceTo(Bounties.found(p)) > 15 && p.distanceTo(Bounties.found(p)) < 70));
		ctx.waitTicks(45);
		shot("b3_way");
		server(p -> {
			Outlaw one = Bounties.found(p);
			net.minecraft.world.phys.Vec3 at = one.position();
			p.teleportTo(p.level(), at.x + 6, at.y + 1, at.z, java.util.Set.of(), 90, 5, false);
		});
		check("it goes for its hunter", until(200, () -> test(p -> Bounties.found(p) != null && Bounties.found(p).getTarget() == p)));
		ctx.runOnClient(mc -> {
			for (var one : mc.level.entitiesForRendering()) if (one instanceof Outlaw outlaw && outlaw.hasCustomName()) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.getEyePosition());
		});
		ctx.waitTicks(3);
		shot("b4_fight");
		server(p -> Bounties.found(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 1000));
		check("it is down", until(40, () -> test(p -> Bounties.book(p).slain())));
		check("the others run", until(60, () -> outlaws() == 0));
		ctx.waitTicks(60); // on purpose: nobody comes back once it is settled
		check("and nobody comes back", outlaws() == 0);
		board();
		ctx.waitTicks(5);
		shot("b5_claim");
		press("screen.mcu.bounty_claim");
		check("paid", until(40, () -> test(p -> p.getInventory().countItem(KnowhereItems.UNITS) == 48 && Bounties.taken(p) == null)));
		ctx.waitTicks(5);
		shot("b6_paid");
		ctx.setScreen(() -> null);
		elsewhere(0);
		elsewhere(0); // the one that is left: the first was settled
		check("the three of the day are settled", test(p -> p.getInventory().countItem(KnowhereItems.UNITS) == 24 + 48 + 96));
	}

	/** The same on another planet, without looking. */
	private void elsewhere(int skip) {
		board();
		press("screen.mcu.bounty_take", skip);
		check("taken on", until(40, () -> test(p -> Bounties.taken(p) != null)));
		ctx.setScreen(() -> null);
		String world = sp.getServer().computeOnServer(s -> Bounties.taken(s.getPlayerList().getPlayers().getFirst()).planet().world);
		command("execute in " + world + " run spreadplayers 0 150 0 30 false @a");
		check("there on " + world + " too", until(600, () -> test(p -> Bounties.found(p) != null)));
		ctx.waitTicks(20);
		shot("c_" + world.substring(4));
		server(p -> Bounties.found(p).hurtServer(p.level(), p.damageSources().playerAttack(p), 1000));
		check("down", until(40, () -> test(p -> Bounties.book(p).slain())));
		board();
		press("screen.mcu.bounty_claim");
		check("and paid", until(40, () -> test(p -> Bounties.taken(p) == null)));
		ctx.setScreen(() -> null);
	}

	private int outlaws() {
		return sp.getServer().computeOnServer(s -> {
			int count = 0;
			for (var level : s.getAllLevels()) count += level.getEntities(KnowhereEntities.OUTLAW, one -> one.isAlive()).size();
			return count;
		});
	}
}
