package com.mcumod.gametest;

import net.minecraft.client.KeyMapping;
import net.minecraft.server.level.ServerPlayer;
import com.mcumod.McuMod;
import com.mcumod.client.fx.InfraredScan;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HoverFlight;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.entity.MicroMissile;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** What each suit can do that the others cannot, played by somebody who has not bought a single skill. */
final class ArsenalScenes extends HeroScenes {

	ArsenalScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		if (part("weapons")) weapons();
		if (part("defences")) defences();
		if (part("helmet")) helmet();
		if (part("flight")) flight();
		if (part("late")) {
			mark42();
			mark43();
			hulkbuster();
		}
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	/** One part at a time with MCU_PART, everything without it. */
	private static boolean part(String name) {
		String only = Played.part();
		return only == null || only.isEmpty() || only.equals(name);
	}

	/** In that suit, in place, with a golem in front. */
	private void wear(SuitDefinition suit, double golem, CameraType camera) {
		server(p -> {
			reset(p);
			p.removeAllEffects();
			HeroPowers.grantPath(p, "iron_man");
			dress(p, suit);
		});
		if (golem == 0) clearTargets();
		else target(golem);
		view(camera, 180, 4);
		ctx.waitTicks(25);
		refill();
		ctx.waitTicks(3);
	}

	private void fires(SuitDefinition suit, String name, com.mcumod.core.abilities.ActionSlot place, int hold, double golem, double atLeast) {
		wear(suit, golem, CameraType.THIRD_PERSON_BACK);
		KeyMapping key = place.isKey() ? Keys.of(place) : Reserve.key(ctx, place);
		float hp = health();
		ctx.getInput().holdKey(key);
		ctx.waitTicks(hold);
		if (hold > 1) shot("40_" + name);
		ctx.getInput().releaseKey(key);
		if (hold == 1) {
			ctx.waitTicks(3);
			shot("40_" + name);
		}
		ctx.waitTicks(55);
		boolean hurts = until(100, () -> hp - health() >= atLeast);
		check(name + " on the " + suit.id() + " hurts (" + (hp - health()) + ")", hurts);
	}

	private void weapons() {
		fires(Phase1Suits.MARK_I, "scrap_rocket", com.mcumod.core.abilities.ActionSlot.SECONDARY, 1, -9, 10);
		fires(Phase1Suits.MARK_III, "shoulder_guns", com.mcumod.core.abilities.ActionSlot.SECONDARY, 40, -9, 15);
		fires(Phase1Suits.MARK_III, "wrist_missile", com.mcumod.core.abilities.ActionSlot.SLOT_7, 1, -9, 15);
		fires(Phase1Suits.MARK_VI, "grenades", com.mcumod.core.abilities.ActionSlot.SLOT_6, 1, -8, 6);
		fires(Phase1Suits.MARK_VII, "hand_lasers", com.mcumod.core.abilities.ActionSlot.SLOT_7, 1, -9, 12);
		fires(Phase1Suits.MARK_X, "flank_repulsors", com.mcumod.core.abilities.ActionSlot.SLOT_6, 1, 5, 6);
		fires(Phase2Suits.MARK_43, "bunker_buster", com.mcumod.core.abilities.ActionSlot.SLOT_7, 1, -9, 20);

		fires(Phase1Suits.MARK_VI, "wrist_lasers", com.mcumod.core.abilities.ActionSlot.SLOT_7, 1, -9, 25);
		check("the cartridges are spent", test(p -> p.getItemBySlot(EquipmentSlot.CHEST).has(Phase1Items.SPENT_LASERS)));
		refill();
		float hp = health();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 10);
		check("they only fire once", health() == hp);

		// Twelve targets in one go.
		wear(Phase2Suits.MARK_43, 0, CameraType.THIRD_PERSON_BACK);
		for (int i = 0; i < 12; i++) golem(60.5 + (i % 6 - 2.5) * 3, i < 6 ? -10 : -15);
		ctx.waitTicks(10);
		tap(Keys.SECONDARY, 3);
		shot("41_twelve_targets");
		int hit = sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, g -> g.getHealth() < g.getMaxHealth()).size());
		check("shoulder munitions reach many targets at once (" + hit + " of 12)", hit >= 9);

		// Through a wall.
		wear(Phase2Suits.MARK_43, -9, CameraType.THIRD_PERSON_BACK);
		command("fill 58 " + y + " -5 63 " + (y + 4) + " -4 minecraft:stone");
		ctx.waitTicks(5);
		hp = health();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 50);
		check("the bunker buster goes through two blocks of stone (" + (hp - health()) + ")", health() < hp - 15);
		check("and leaves the wall alone", sp.getServer().computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(60, y + 1, -4)).is(net.minecraft.world.level.block.Blocks.STONE)));
		command("fill 58 " + y + " -5 63 " + (y + 4) + " -4 minecraft:air");
	}

	/** Half of a full bar stays half, whatever goes on or off. */
	private void bar(String what, int max, java.util.function.Consumer<ServerPlayer> change) {
		server(p -> {
			change.accept(p);
			p.setHealth(p.getMaxHealth() / 2);
		});
		ctx.waitTicks(12);
		float[] now = sp.getServer().computeOnServer(s -> {
			ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			return new float[]{p.getMaxHealth(), p.getHealth()};
		});
		check(what + ": " + now[0] + " health, " + now[1] + " left", now[0] == max && Math.abs(now[1] - max / 2f) <= 1.5f);
	}

	private void lifeBars() {
		server(p -> reset(p));
		ctx.waitTicks(15);
		bar("nobody", 20, p -> { });
		bar("Mark III", 34, p -> dress(p, Phase1Suits.MARK_III));
		bar("Mark III without its chestplate", 28, p -> p.setItemSlot(EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY));
		bar("Mark X", 40, p -> dress(p, Phase1Suits.MARK_X));
		shot("41_health");
		bar("Mark X keeps Thor out: no more health", 40, p -> HeroPowers.grantPath(p, "thor"));
		bar("Thor", 40, p -> {
			p.setAttached(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE.with("thor"));
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), net.minecraft.world.item.ItemStack.EMPTY);
		});
		bar("nobody again", 20, p -> p.setAttached(McuAttachments.HERO_PROFILE, com.mcumod.core.attachment.HeroProfile.NONE));
	}

	private void defences() {
		lifeBars();
		// Mark I: the back.
		float[] lost = new float[2];
		for (int side = 0; side < 2; side++) {
			wear(Phase1Suits.MARK_I, 0, CameraType.THIRD_PERSON_BACK);
			ctx.waitTicks(12);
			float full = ownHealth();
			double z = side == 0 ? -1.5 : 2.5; // facing north: south is behind
			server(p -> {
				var foe = EntityTypes.ZOMBIE.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				foe.setPos(60.5, y, z);
				p.hurtServer((ServerLevel) p.level(), p.damageSources().mobAttack(foe), 10f);
			});
			lost[side] = full - ownHealth();
		}
		check("Mark I: worse from behind (" + lost[0] + " / " + lost[1] + ")", lost[0] > 0 && lost[1] > lost[0] * 1.4f);

		// Mark III: flares.
		wear(Phase1Suits.MARK_III, 0, CameraType.THIRD_PERSON_BACK);
		command("time set midnight");
		command("summon minecraft:zombie 60.5 " + y + " -13 {PersistenceRequired:1b,Tags:[\"foe\"]}");
		check("the zombie hunts them", until(400, this::hunted)); // it only looks around now and then
		sp.getServer().runOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			var foe = s.overworld().getEntities(EntityTypes.ZOMBIE, e -> true).getFirst();
			MicroMissile missile = new MicroMissile(s.overworld(), foe, p, 8f);
			missile.setPos(60.5, y + 6, -16);
			missile.setDeltaMovement(new Vec3(0.7, 0.1, 0)); // sideways: only homing brings it here
			s.overworld().addFreshEntity(missile);
		});
		float before = ownHealth();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		shot("42_flares");
		check("flares: it loses them", !hunted());
		ctx.waitTicks(45); // on purpose: the time the missile would take to find them
		check("flares: still lost, and the missile missed", !hunted() && ownHealth() == before);
		ctx.waitTicks(60);
		check("flares wear off", test(p -> !com.mcumod.phases.phase1.ability.SuitWeapons.isCovered(p)) && until(400, this::hunted));
		command("kill @e[type=minecraft:zombie]");
		command("time set noon");

		// Mark IV: helmet.
		wear(Phase1Suits.MARK_IV, 0, CameraType.THIRD_PERSON_FRONT);
		int armour = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getArmorValue());
		shot("43a_helmet_on");
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 15);
		shot("43b_helmet_off");
		check("helmet off: less armour", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) && p.getArmorValue() == armour - 3));
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 15);
		check("helmet back on", test(p -> !p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) && p.getArmorValue() == armour));
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 15);
		server(p -> dress(p, Phase1Suits.MARK_III));
		ctx.waitTicks(15);
		check("another suit always has its helmet", until(60, () -> test(p -> !p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false))));
		int whole = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getArmorValue());
		tap(Keys.HELMET, 4);
		shot("43c_helmet_opening");
		ctx.waitTicks(10);
		shot("43d_helmet_open");
		check("its own key opens any helmet", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) && p.getArmorValue() < whole
				&& p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(com.mcumod.phases.phase1.item.Phase1Items.piece(Phase1Suits.MARK_III, com.mcumod.core.suit.SuitPiece.HELMET))));
		tap(Keys.HELMET, 12);
		check("and closes it", test(p -> !p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) && p.getArmorValue() == whole));

		// Mark VI: under water.
		wear(Phase1Suits.MARK_VI, 0, CameraType.THIRD_PERSON_BACK);
		command("fill 58 " + y + " -2 63 " + (y + 4) + " 3 minecraft:water");
		ctx.waitTicks(60); // on purpose: long enough to lose some breath
		check("Mark VI breathes under water", test(p -> p.isUnderWater() && p.getAirSupply() == p.getMaxAirSupply()));
		server(p -> dress(p, Phase1Suits.MARK_III));
		ctx.waitTicks(110);
		check("Mark III does not", until(100, () -> test(p -> p.isUnderWater() && p.getAirSupply() < p.getMaxAirSupply())));
		command("fill 58 " + y + " -2 63 " + (y + 4) + " 3 minecraft:air");
	}

	/** What a closed helmet keeps out: water, and food. */
	private void helmet() {
		SuitDefinition[] dry = {Phase1Suits.MARK_VI, Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER,
				Phase3Suits.MARK_39, Phase3Suits.MARK_45, Phase3Suits.MARK_46, Phase3Suits.MARK_47, Phase3Suits.MARK_50, Phase3Suits.MARK_85, Phase3Suits.IRON_SPIDER};
		for (SuitDefinition suit : dry) {
			wear(suit, 0, CameraType.THIRD_PERSON_BACK);
			check(suit.id() + " keeps the water out", test(SuitTraits::isWatertight));
		}
		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_V}) {
			wear(suit, 0, CameraType.THIRD_PERSON_BACK);
			check(suit.id() + " does not", test(p -> !SuitTraits.isWatertight(p) && SuitTraits.isFaceShut(p)));
		}
		wear(Phase1Suits.MARK_VII, 0, CameraType.THIRD_PERSON_BACK);
		command("fill 58 " + y + " -2 63 " + (y + 7) + " 3 minecraft:water");
		server(p -> p.setAirSupply(100));
		ctx.waitTicks(80);
		check("Mark VII, closed: breath comes back", until(100, () -> test(p -> p.isUnderWater() && p.getAirSupply() > 250)));
		tap(Keys.HELMET, 5);
		ctx.waitTicks(100);
		boolean goes = until(100, () -> test(p -> p.isUnderWater()) && air() < 280);
		check("open: it goes (" + air() + ")", goes);
		tap(Keys.HELMET, 5);
		ctx.waitTicks(60);
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.item.ItemStack.EMPTY));
		ctx.waitTicks(100);
		boolean goesToo = until(100, () -> test(p -> p.isUnderWater()) && air() < 280);
		check("without its boots: it goes too (" + air() + ")", goesToo);
		wear(Phase3Suits.IRON_SPIDER, 0, CameraType.THIRD_PERSON_BACK);
		server(p -> p.setAirSupply(100));
		ctx.waitTicks(80);
		boolean back = until(100, () -> test(p -> p.isUnderWater()) && air() > 250);
		check("Iron Spider: breath comes back (" + air() + ")", back);
		wear(Phase3Suits.SPACE_SUIT, 0, CameraType.FIRST_PERSON);
		ctx.waitTicks(80);
		boolean without = until(100, () -> test(p -> p.isUnderWater()) && air() < 280);
		check("a space suit without bottles: it goes (" + air() + ")", without);
		server(p -> {
			p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).set(com.mcumod.phases.phase3.space.Oxygen.TANKS, java.util.List.of(100, 6000));
			p.setAirSupply(100);
		});
		long since = time();
		ctx.waitTicks(100);
		boolean breathes = until(100, () -> air() > 250);
		long[] used = sp.getServer().computeOnServer(s -> new long[] {6100 - bottles(s.getPlayerList().getPlayers().getFirst()), s.overworld().getGameTime() - since});
		check("with bottles: it comes back (" + air() + "), out of them (" + used[0] + " in " + used[1] + " ticks)", breathes && used[0] >= used[1] - 20 && used[0] <= used[1] + 40);
		shot("43e_bottles_under_water");
		server(p -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 200)));
		ctx.waitTicks(3);
		int kept = bottles();
		ctx.waitTicks(50); // on purpose: long enough to use some of them
		check("which a potion spares", bottles() == kept);
		server(p -> {
			p.removeAllEffects();
			p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).set(com.mcumod.phases.phase3.space.Oxygen.TANKS, java.util.List.of(20));
		});
		ctx.waitTicks(100);
		boolean empty = until(100, () -> bottles() == 0 && air() < 280);
		check("empty: it goes again (" + air() + ")", empty);
		command("fill 58 " + y + " -2 63 " + (y + 7) + " 3 minecraft:air");

		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_III, Phase3Suits.MARK_85}) {
			wear(suit, 0, CameraType.FIRST_PERSON);
			server(p -> {
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 3));
				p.getFoodData().setFoodLevel(10);
			});
			ctx.waitTicks(5);
			eat(45);
			check(suit.id() + ", closed: nothing to eat", apples() == 3);
			shot("44_open_to_eat_" + suit.id());
			tap(Keys.HELMET, 15);
			eat(45);
			check("open: one apple less", apples() == 2);
			ctx.getInput().holdKey(options -> options.keyUse);
			ctx.waitTicks(8);
			check("eating again", soon(20, () -> test(net.minecraft.world.entity.player.Player::isUsingItem)));
			server(SuitTraits::toggleHelmet);
			ctx.waitTicks(40);
			ctx.getInput().releaseKey(options -> options.keyUse);
			boolean stopped = until(20, () -> test(p -> !p.isUsingItem()));
			check("the helmet closed on it: not swallowed", stopped && apples() == 2);
		}
		// Drinks: still in the Mark 85, closed.
		for (net.minecraft.world.item.Item drink : new net.minecraft.world.item.Item[]{net.minecraft.world.item.Items.POTION, net.minecraft.world.item.Items.MILK_BUCKET}) {
			server(p -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(drink)));
			ctx.waitTicks(5);
			eat(45);
			check(drink + ", closed: still full", test(p -> p.getMainHandItem().is(drink)));
			tap(Keys.HELMET, 15);
			eat(45);
			check("open: drunk", test(p -> !p.getMainHandItem().is(drink)));
			tap(Keys.HELMET, 15);
		}
		// A cake, too.
		command("setblock 60 " + y + " -1 minecraft:cake");
		view(CameraType.FIRST_PERSON, 180, 50);
		server(p -> {
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
			p.getFoodData().setFoodLevel(10);
		});
		ctx.waitTicks(3);
		eat(2);
		check("nor cake", bites() == 0);
		tap(Keys.HELMET, 15);
		eat(2);
		check("unless it is open (" + bites() + ")", bites() >= 1);
		command("setblock 60 " + y + " -1 air");
	}

	private int air() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAirSupply());
	}

	private int bottles() {
		return sp.getServer().computeOnServer(s -> bottles(s.getPlayerList().getPlayers().getFirst()));
	}

	private static int bottles(ServerPlayer p) {
		return com.mcumod.phases.phase3.space.Oxygen.left(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
	}

	private long time() {
		return sp.getServer().computeOnServer(s -> s.overworld().getGameTime());
	}

	private int apples() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().getCount());
	}

	private int bites() {
		return sp.getServer().computeOnServer(s -> {
			var cake = s.overworld().getBlockState(new net.minecraft.core.BlockPos(60, y, -1));
			return cake.is(net.minecraft.world.level.block.Blocks.CAKE) ? cake.getValue(net.minecraft.world.level.block.CakeBlock.BITES) : -1;
		});
	}

	private void eat(int ticks) {
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.waitTicks(3);
	}

	private boolean hunted() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.ZOMBIE, e -> true).stream().anyMatch(z -> z.getTarget() != null));
	}

	private void fly(SuitDefinition suit, double height) {
		wear(suit, 0, CameraType.THIRD_PERSON_BACK);
		server(p -> maxOut(p, "iron_man"));
		ctx.waitTicks(12);
		server(p -> {
			p.teleportTo(60.5, height, 0.5);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(4);
	}

	/** Blocks covered in a second and a half of flight, forward key held. */
	private double range(SuitDefinition suit) {
		fly(suit, y + 30);
		ctx.getInput().holdKey(Keys.FORWARD);
		ctx.waitTicks(20);
		double from = playerZ();
		ctx.waitTicks(30);
		double covered = from - playerZ();
		ctx.getInput().releaseKey(Keys.FORWARD);
		return covered;
	}

	/** Distance pushed back by a repulsor shot in the air. */
	private double recoil(SuitDefinition suit) {
		fly(suit, y + 30);
		double from = playerZ();
		tap(Keys.PRIMARY, 15);
		return playerZ() - from;
	}

	private void flight() {
		double three = range(Phase1Suits.MARK_III), eight = range(Phase1Suits.MARK_VIII), ten = range(Phase1Suits.MARK_X);
		check("Mark X flies fastest (III " + three + ", VIII " + eight + ", X " + ten + ")", three > 3 && eight > three * 1.15 && ten > eight * 1.5);
		check("in the air", test(p -> p.getAbilities().flying));
		wear(Phase1Suits.MARK_V, 0, CameraType.THIRD_PERSON_BACK);
		ctx.waitTicks(15);
		tap(Keys.UTILITY, 5);
		tap(Keys.JUMP, 2);
		tap(Keys.JUMP, 5);
		check("the suitcase does not fly", test(p -> !p.getAbilities().flying && !p.getAbilities().mayfly));
		server(p -> reset(p));
		ctx.waitTicks(15);
		check("nobody keeps that speed", until(60, () -> test(p -> p.getAbilities().getFlyingSpeed() == 0.05f && !p.getAbilities().mayfly)));
		double push = recoil(Phase1Suits.MARK_III), none = recoil(Phase1Suits.MARK_VII);
		check("Mark VII stays put when it fires in flight (III " + push + ", VII " + none + ")", push > 0.4 && Math.abs(none) < 0.15);

		fly(Phase1Suits.MARK_IX, y + 30);
		double from = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getX());
		ctx.getInput().holdKey(Keys.RIGHT);
		ctx.waitTicks(2);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 2);
		shot("44_side_thrusters");
		ctx.waitTicks(6);
		ctx.getInput().releaseKey(Keys.RIGHT);
		double side = sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getX()) - from;
		check("Mark IX dodges to the right (" + side + ")", side > 3); // facing north, right is east

		fly(Phase1Suits.MARK_III, HoverFlight.ICING_HEIGHT + 20);
		ctx.waitTicks(110); // on purpose: long enough for the ice to come
		check("Mark III does not ice up", test(p -> p.getAbilities().flying && p.getTicksFrozen() == 0));
		fly(Phase1Suits.MARK_II, HoverFlight.ICING_HEIGHT + 20);
		check("Mark II flies up there at first", test(p -> p.getAbilities().flying));
		for (int i = 0; i < 160 && test(p -> p.getAbilities().flying); i++) ctx.waitTicks(1);
		shot("45_iced");
		check("Mark II ices up and falls", test(p -> !p.getAbilities().flying && !p.getAbilities().mayfly && p.getY() > 160));
		server(p -> p.teleportTo(60.5, HoverFlight.THAW_HEIGHT - 20, 0.5));
		ctx.waitTicks(20);
		check("and flies again lower down", until(60, () -> test(p -> p.getAbilities().mayfly)));
	}

	private SuitSentry sentry() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase2Entities.SUIT_SENTRY, e -> true).stream().findFirst().orElse(null));
	}

	private void mark42() {
		wear(Phase2Suits.MARK_42, 0, CameraType.THIRD_PERSON_BACK);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 10);
		check("Mark 42 walks off on its own", sentry() != null && test(p -> p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()));
		shot("46a_remote_out");
		ctx.waitTicks(40); // it shuts first
		view(CameraType.FIRST_PERSON, 90, 12); // west
		double x = sentry().getX();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 50);
		shot("46b_remote_sent");
		check("it goes where they look (" + (x - sentry().getX()) + ")", x - sentry().getX() > 3);
		view(CameraType.FIRST_PERSON, 0, 2);
		golem(60.5, 12);
		ctx.waitTicks(5);
		float hp = health();
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_8), 80);
		shot("46c_remote_shoots");
		check("it shoots who they look at (" + (hp - health()) + ")", health() < hp);
		clearTargets();
		tap(Keys.SLOT_5, 120);
		check("called, it comes back onto them", sentry() == null && test(p -> {
			for (SuitPiece piece : SuitPiece.values()) if (!p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase2Suits.MARK_42, piece))) return false;
			return !p.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false);
		}));
	}

	private void mark43() {
		wear(Phase2Suits.MARK_43, -9, CameraType.FIRST_PERSON);
		command("fill 57 " + y + " -5 64 " + (y + 4) + " -5 minecraft:stone");
		ctx.waitTicks(10); // on purpose: whoever stands behind the wall is known to their game by then
		check("nothing shows before the scan", !scanned());
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 8);
		shot("47_infrared");
		check("the scan finds the golem behind the wall", scanned());
		check("the server knows nothing of it", sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).stream().noneMatch(g -> g.isCurrentlyGlowing())));
		ctx.waitTicks(200);
		check("the scan ends", until(100, () -> !scanned()));
		command("fill 57 " + y + " -5 64 " + (y + 4) + " -5 minecraft:air");
	}

	private boolean scanned() {
		return ctx.computeOnClient(mc -> {
			for (var e : mc.level.entitiesForRendering()) if (e.getType() == EntityTypes.IRON_GOLEM) return InfraredScan.shows(e) && mc.shouldEntityAppearGlowing(e);
			return false;
		});
	}

	private void hulkbuster() {
		wear(Phase2Suits.HULKBUSTER, 0, CameraType.THIRD_PERSON_BACK);
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) {
				var worn = p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				worn.setDamageValue(piece == SuitPiece.LEGS ? worn.getMaxDamage() * 8 / 10 : 5);
			}
		});
		ctx.waitTicks(3);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_6), 4);
		shot("48_spare_module");
		check("the spare module replaces the worst part only", test(p -> {
			var legs = p.getItemBySlot(EquipmentSlot.LEGS);
			return legs.getDamageValue() < legs.getMaxDamage() * 0.35 && p.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() == 5;
		}));
		refill();
		command("time set midnight");
		command("summon minecraft:zombie 60.5 " + y + " -5 {PersistenceRequired:1b}");
		for (int i = 0; i < 40 && !hunted(); i++) ctx.waitTicks(1);
		tap(Reserve.key(ctx, com.mcumod.core.abilities.ActionSlot.SLOT_7), 6);
		shot("49_sleeping_gas");
		List<Double> from = where();
		ctx.waitTicks(60);
		List<Double> to = where();
		check("the gas puts the zombie to sleep", !from.isEmpty() && from.size() == to.size() && Math.abs(from.getFirst() - to.getFirst()) < 0.3);
		command("kill @e[type=minecraft:zombie]");
		command("time set noon");
	}

	private List<Double> where() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(EntityTypes.ZOMBIE, e -> true).stream().map(Mob::getZ).toList());
	}
}
