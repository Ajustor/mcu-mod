package com.mcumod.gametest;

import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Plays every hero ability through its key and checks its effect on the server ({@code [check] ok/FAIL} in the log). */
class HeroScenes {

	final ClientGameTestContext ctx;
	final TestSingleplayerContext sp;
	final int y;
	int failures;

	HeroScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		this.ctx = ctx;
		this.sp = sp;
		this.y = y;
	}

	void run() {
		command("gamerule spawn_mobs false");
		command("gamemode survival @a");
		ironMan();
		skillScreen();
		captain();
		thor();
		hulk();
		tesseract();
		structures();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	// ---------------------------------------------------------------------------------------------- scenes

	private void ironMan() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			maxOut(p, "iron_man");
			p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
			for (SuitPiece piece : SuitPiece.values()) {
				p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(Phase1Suits.MARK_III, piece)));
			}
		});
		target(-6);
		view(CameraType.FIRST_PERSON, 180, 2);
		ctx.waitTicks(30);
		shot("10a_gauntlet_first_person");

		float hp = health();
		tap(Keys.PRIMARY, 2);
		shot("10b_repulsor_beam");
		ctx.waitTicks(3);
		check("repulsor hurts", health() < hp);

		// The salvo came with later suits than the Mark III.
		server(p -> dress(p, Phase1Suits.MARK_VII));
		target(-10);
		ctx.waitTicks(10);
		hp = health();
		tap(Keys.SECONDARY, 6);
		shot("10c_missiles");
		ctx.waitTicks(50);
		check("missiles hurt", health() < hp);

		target(-8);
		view(CameraType.THIRD_PERSON_BACK, 200, 0);
		command("time set midnight");
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 2);
		hp = health();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(12);
		shot("10d_unibeam_charge");
		check("unibeam waits for its charge", health() == hp);
		ctx.waitTicks(17);
		ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT)); // from behind, the body hides the beam
		ctx.waitTicks(4);
		shot("10e_unibeam_fire_night_light");
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(5);
		check("unibeam hurts at every pulse (" + (hp - health()) + ")", health() < hp - 12);
		check("channel ends on release", !channelling());
		command("time set noon");

		// Mark I flamethrower, reached through the loadout.
		server(p -> {
			dress(p, Phase1Suits.MARK_I); // sealed again: the Mark VII does not need it, and it is gone
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.SLOT_5, IronManAbilities.FLAMETHROWER.toString()));
		});
		refill();
		target(-4);
		view(CameraType.THIRD_PERSON_BACK, 180, 4);
		hp = health();
		ctx.getInput().holdKey(Keys.SLOT_5);
		ctx.waitTicks(16);
		shot("10f_flamethrower_assigned_to_slot_5");
		ctx.getInput().releaseKey(Keys.SLOT_5);
		ctx.waitTicks(5);
		check("flamethrower on an assigned key hurts at every pulse (" + (hp - health()) + ")", health() < hp - 7);
	}

	/** Only the heroes one is: nobody, then Iron Man, then a super soldier too, then without the reactor. */
	void skillScreen() {
		server(this::reset);
		tabs("11a_skills_human", "");
		server(p -> HeroPowers.grantPath(p, "iron_man"));
		tabs("11b_skills_iron_man", "iron_man");
		server(p -> HeroPowers.grantPath(p, "soldier"));
		tabs("11c_skills_iron_man_and_soldier", "iron_man,soldier");
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS,
				HeroPowers.progress(p).assign(ActionSlot.SLOT_5, IronManAbilities.REPULSOR.toString())));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with("soldier")));
		tabs("11d_skills_soldier", "soldier");
		check("keys of a lost path are ignored", test(p -> new com.mcumod.core.abilities.PlayerCaster(p).assigned(ActionSlot.SLOT_5).isEmpty()));
		tap(Keys.SKILLS, 3);
		check("the key of the skills opens their screen", ctx.computeOnClient(mc -> mc.gui.screen() instanceof SkillScreen));
		ctx.setScreen(() -> null);
	}

	/** Puts abilities on other keys with the mouse and the keyboard, as a player does, then uses them. */
	void assign() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			dress(p, Phase1Suits.MARK_VII);
		});
		target(-6);
		view(CameraType.FIRST_PERSON, 180, 2);
		tap(Keys.SKILLS, 4);
		check("the key of the skills opens the screen", ctx.computeOnClient(mc -> mc.gui.screen() instanceof SkillScreen));
		click(s -> s.centre("repulsor_shot"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("50a_picked");
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		shot("50b_on_the_fifth");
		check("two clicks put it on slot 5", on(ActionSlot.SLOT_5, "repulsor_shot"));
		hover(s -> s.centre("repulsor_shot"));
		tap(Keys.UTILITY, 4);
		check("hovering and pressing the third key moves it there", on(ActionSlot.UTILITY, "repulsor_shot") && !on(ActionSlot.SLOT_5, "repulsor_shot"));
		shot("50c_on_the_third");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		float hp = health();
		tap(Keys.UTILITY, 6);
		check("the third key fires", health() < hp);
		check("and the first is free: everything else has a key", now(ActionSlot.PRIMARY).isEmpty() && now(ActionSlot.SLOT_6).equals("hand_lasers"));
		ctx.runOnClient(mc -> {
			for (var key : mc.options.keyMappings) {
				if (key.getName().startsWith("key.mcu.")) continue;
				for (ActionSlot slot : ActionSlot.keys()) {
					if (key.same(Keys.of(slot))) McuMod.LOGGER.info("[check] note: {} shares its key with {}", slot, key.getName());
				}
				if (key.same(com.mcumod.client.input.McuKeyMappings.gearKey())) McuMod.LOGGER.info("[check] note: gear shares its key with {}", key.getName());
			}
		});

		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW));
		ctx.waitTicks(3);
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(3);
		drag(ActionSlot.PRIMARY, ActionSlot.SECONDARY);
		check("dragged onto a used key, both are exchanged", does(ActionSlot.SECONDARY, "repulsor_shot") && does(ActionSlot.PRIMARY, "micro_missiles"));
		drag(ActionSlot.SLOT_6, ActionSlot.PRIMARY);
		check("a weapon of the suit that is no skill moves too", does(ActionSlot.PRIMARY, "hand_lasers") && does(ActionSlot.SLOT_6, "micro_missiles"));
		shot("50d_rearranged");
		undress(); // to have a key that does nothing
		click(s -> s.centre(ActionSlot.ULTIMATE), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre("repulsor_shot"), InputConstants.MOUSE_BUTTON_LEFT);
		check("the key first, then the skill", until(20, () -> on(ActionSlot.ULTIMATE, "repulsor_shot")));
		server(p -> dress(p, Phase1Suits.MARK_VII));
		check("there it is with the suit", until(20, () -> does(ActionSlot.ULTIMATE, "repulsor_shot")));
		click(s -> s.centre(ActionSlot.ULTIMATE), InputConstants.MOUSE_BUTTON_RIGHT);
		click(s -> s.centre(ActionSlot.PRIMARY), InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(4);
		check("right-click gives the keys back to the suit", does(ActionSlot.PRIMARY, "repulsor_shot") && does(ActionSlot.SLOT_6, "hand_lasers")
				&& does(ActionSlot.SECONDARY, "micro_missiles"));

		// The Mark VII has no flamethrower: the choice is kept, and told apart.
		click(s -> s.centre("flamethrower"), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(ActionSlot.SECONDARY), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		hover(s -> s.centre(ActionSlot.SECONDARY));
		shot("50e_needs_another_suit");
		check("the suit keeps the key meanwhile", on(ActionSlot.SECONDARY, "flamethrower") && does(ActionSlot.SECONDARY, "micro_missiles"));
		click(s -> s.centre("flamethrower"), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(ActionSlot.SLOT_6), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		check("another key falls back on what had none", on(ActionSlot.SLOT_6, "flamethrower") && does(ActionSlot.UTILITY, "hand_lasers"));
		server(p -> dress(p, Phase1Suits.MARK_I));
		ctx.waitTicks(5);
		check("with a Mark I it works", does(ActionSlot.SLOT_6, "flamethrower"));

		// A bought skill of another hero takes a key of the suit, which gets its own in return, or finds room on the side.
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "soldier");
			HeroPowers.grantPath(p, "iron_man");
			dress(p, Phase1Suits.MARK_VII);
			p.setAttached(McuAttachments.HERO_PROGRESS, com.mcumod.core.progression.HeroProgress.NEW);
			p.setAttached(McuAttachments.HERO_PROGRESS, new com.mcumod.core.progression.HeroProgress(java.util.Map.of("soldier", 9000), java.util.Map.of(), java.util.List.of()));
		});
		ctx.waitTicks(4);
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> ((SkillScreen) mc.gui.screen()).select("soldier"));
		click(s -> s.centre("soldier_charge"), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		check("a click on a skill only tells about it", test(p -> HeroPowers.rank(p, "soldier_charge") == 0));
		hover(SkillScreen::learnButton);
		shot("50h_about_to_learn");
		click(SkillScreen::learnButton, InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("the button learns it", test(p -> HeroPowers.rank(p, "soldier_charge") == 1));
		server(p -> maxOut(p, "soldier"));
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> ((SkillScreen) mc.gui.screen()).select("soldier"));
		click(s -> s.centre("soldier_charge"), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(ActionSlot.PRIMARY), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		check("a soldier's skill on a key of the suit", does(ActionSlot.PRIMARY, "soldier_charge"));
		check("the repulsor takes the key it had, that the suit leaves free", does(ActionSlot.UTILITY, "repulsor_shot"));
		server(p -> {
			dress(p, Phase1Suits.MARK_I); // V is its own
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.PRIMARY, "").assign(ActionSlot.UTILITY, ""));
		});
		ctx.waitTicks(4);
		click(s -> s.centre("soldier_charge"), InputConstants.MOUSE_BUTTON_LEFT);
		click(s -> s.centre(ActionSlot.PRIMARY), InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
		hover(s -> s.centre(ActionSlot.PRIMARY));
		shot("50g_flamethrower_without_a_key");
		check("on a suit without a free key too", does(ActionSlot.PRIMARY, "soldier_charge") && does(ActionSlot.UTILITY, "rocket_jump"));
		check("whose flamethrower waits for one", test(p -> com.mcumod.core.McuCore.INPUT_ROUTER.withoutKey(new com.mcumod.core.abilities.PlayerCaster(p))
				.toString().contains("flamethrower")));
		ctx.setScreen(() -> null);
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private String now(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot));
	}

	private boolean does(ActionSlot slot, String ability) {
		return now(slot).equals(ability);
	}

	/** Opens the wheel of the stones by its real key, which stays down. */
	void openStones() {
		ctx.getInput().holdKey(Keys.UTILITY);
		check("held, the wheel of the stones opens", until(40, () -> ctx.computeOnClient(mc -> com.mcumod.client.hud.Wheel.isOpen())));
	}

	/** From the middle of the wheel to that stone. */
	void pointAt(int stone) {
		double turn = stone * 2 * Math.PI / 6, far = 50 * ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().moveCursor(Math.sin(turn) * far, -Math.cos(turn) * far);
		ctx.waitTicks(2);
		check("it points at stone " + stone, ctx.computeOnClient(mc -> com.mcumod.client.hud.Wheel.pointed()) == stone);
	}

	/** A click in the middle of the wheel, and the key let go of. */
	void clickSnap() {
		openStones();
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(Keys.UTILITY);
	}

	boolean snapping() {
		return test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).ability().equals(com.mcumod.phases.phase2.stone.GauntletAbilities.SNAP.toString()));
	}

	private void drag(ActionSlot from, ActionSlot to) {
		hover(s -> s.centre(from));
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		hover(s -> s.centre(to));
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
	}

	boolean on(ActionSlot slot, String ability) {
		return test(p -> HeroPowers.progress(p).assigned(slot).equals("mcu:" + ability));
	}

	void hover(java.util.function.Function<SkillScreen, int[]> where) {
		double[] at = ctx.computeOnClient(mc -> {
			int[] c = where.apply((SkillScreen) mc.gui.screen());
			double scale = mc.getWindow().getGuiScale();
			return new double[]{c[0] * scale, c[1] * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(2);
	}

	void click(java.util.function.Function<SkillScreen, int[]> where, int button) {
		hover(where);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(2);
	}

	private void tabs(String shot, String expected) {
		ctx.waitTicks(3);
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
		shot(shot);
		String shown = ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).paths().stream()
				.map(com.mcumod.core.progression.HeroPath::id).collect(java.util.stream.Collectors.joining(",")));
		check("skill screen shows only [" + expected + "]", shown.equals(expected));
		ctx.setScreen(() -> null);
	}

	private void captain() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "soldier");
			maxOut(p, "soldier");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.VIBRANIUM_SHIELD));
		});
		clearTargets();
		for (int x = -2; x <= 2; x += 2) golem(60.5 + x, -4 + Math.abs(x) * 0.3);
		view(CameraType.THIRD_PERSON_BACK, 180, 10);
		float total = health();
		tap(Keys.SECONDARY, 6);
		shot("12a_shield_slam");
		check("shield slam hurts", health() < total);

		clearTargets();
		golem(60.5, -8);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		double z = playerZ();
		ctx.getInput().holdKey(Keys.UTILITY);
		ctx.waitTicks(10);
		shot("12b_charge");
		ctx.getInput().releaseKey(Keys.UTILITY);
		check("charge moves forward", playerZ() < z - 2);
	}

	int resting() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).size());
	}

	private void thor() {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
		});
		ctx.waitTicks(30);
		check("the unworthy cannot hold Mjolnir", !holds(Phase1Items.MJOLNIR));
		check("it stands on the ground, not as an item", resting() == 1 && test(p -> p.level().getEntities(EntityTypes.ITEM, e -> true).isEmpty()
				&& p.level().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).getFirst().onGround()));
		server(p -> p.level().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).getFirst().setPos(60.5, y, -1.5));
		clearTargets();
		view(CameraType.FIRST_PERSON, 180, 30);
		ctx.waitTicks(20);
		shot("12a_mjolnir_on_the_ground");
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(3);
		shot("12b_mjolnir_trembles");
		check("the unworthy cannot lift it", resting() == 1 && !holds(Phase1Items.MJOLNIR));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000)));
		ctx.waitTicks(3);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(5);
		check("the worthy lift it", resting() == 0 && holds(Phase1Items.MJOLNIR) && test(p -> HeroPowers.has(p, "thor")));
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(30);
		shot("12c_mjolnir_dropped");
		check("dropped, it stands there again", resting() == 1 && !holds(Phase1Items.MJOLNIR));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).forEach(Entity::discard));

		server(p -> {
			reset(p);
			p.level().getEntities(EntityTypes.ITEM, e -> true).forEach(Entity::discard);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			HeroPowers.grantPath(p, "thor");
			maxOut(p, "thor");
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
		});
		clearTargets();
		golem(60.5, -9);
		golem(62.5, -10);
		view(CameraType.FIRST_PERSON, 180, 3);
		ctx.waitTicks(30);
		check("the worthy can hold Mjolnir", holds(Phase1Items.MJOLNIR));
		shot("13a_mjolnir_first_person");
		view(CameraType.THIRD_PERSON_FRONT, 180, 3);
		shot("13a_mjolnir_third_person");
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		float hp = health();
		tap(Keys.PRIMARY, 4);
		shot("13b_lightning");
		ctx.waitTicks(6);
		check("lightning hurts", health() < hp);
		refill();
		hp = health();
		throwHeld(4);
		ctx.runOnClient(mc -> mc.player.setYRot(150f));
		ctx.waitTicks(1);
		shot("13c_hammer_throw");
		ctx.waitTicks(50);
		check("hammer hurts", health() < hp);
		check("hammer comes back", holds(Phase1Items.MJOLNIR));
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		// The storm spares neutral mobs: only monsters count.
		command("summon minecraft:ravager 60.5 " + y + " -9 {NoAI:1b,Tags:[storm]}");
		ctx.waitTicks(2);
		hp = ravagerHealth();
		float golems = health();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		ctx.waitTicks(45);
		shot("13d_storm");
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		ctx.waitTicks(5);
		check("storm hurts monsters", ravagerHealth() < hp);
		check("storm spares neutral mobs", health() == golems);
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).forEach(Entity::discard));
		refill();
		view(CameraType.THIRD_PERSON_BACK, 180, -40);
		double before = playerY();
		float own = ownHealth();
		tap(Keys.UTILITY, 8);
		shot("13e_hammer_flight");
		check("hammer flight lifts", playerY() > before + 2);
		ctx.waitTicks(60);
		check("no fall damage after hammer flight", ownHealth() >= own);
	}

	/** Its owner calls the hammer from everywhere, then from a world saved and opened again. */
	static void hammerCalls(ClientGameTestContext ctx) {
		int ground;
		int failures;
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, 0, 0));
			HeroScenes scenes = new HeroScenes(ctx, sp, ground);
			scenes.calls();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			HeroScenes scenes = new HeroScenes(ctx, sp, ground);
			scenes.failures = failures;
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(30);
			scenes.check("not in hand after reopening", !scenes.holds(Phase1Items.MJOLNIR));
			scenes.called("a world opened again");
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void calls() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
		});
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.waitTicks(15);
		check("the one who carries it owns it", test(p -> p.getUUID().equals(p.getMainHandItem().get(Phase1Items.HAMMER_OWNER))));

		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(20);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 " + y + " -14.5");
		ctx.waitTicks(25);
		shot("40a_standing_far_away");
		float stamina = stamina();
		tap(Keys.SECONDARY, 4);
		shot("40b_flying_to_the_hand");
		ctx.waitTicks(25);
		shot("40c_in_hand");
		check("it comes when called", holds(Phase1Items.MJOLNIR) && resting() == 0);
		check("for free", stamina() >= stamina);

		refill();
		throwHeld(4);
		tap(Keys.SECONDARY, 14);
		check("called in mid-flight, it turns back at once", holds(Phase1Items.MJOLNIR));

		// Someone else's
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(20);
		sp.getServer().runOnServer(s -> s.overworld().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).forEach(e ->
				e.getItem().set(Phase1Items.HAMMER_OWNER, new java.util.UUID(1, 2))));
		ctx.waitTicks(40);
		tap(Keys.SECONDARY, 40);
		check("another's hammer does not come", resting() == 1 && !holds(Phase1Items.MJOLNIR));
		sp.getServer().runOnServer(s -> s.overworld().getEntities(Phase1Entities.RESTING_MJOLNIR, e -> true).forEach(e ->
				e.getItem().set(Phase1Items.HAMMER_OWNER, s.getPlayerList().getPlayers().getFirst().getUUID())));
		ctx.waitTicks(30);

		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(0)));
		tap(Keys.SECONDARY, 40);
		check("nor to the unworthy", resting() == 1 && !holds(Phase1Items.MJOLNIR));
		server(p -> p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000)));

		command("tp @a 1500.5 " + y + " 0.5 180 0");
		settle();
		check("its chunk sleeps", until(400, () -> resting() == 0));
		called("a sleeping chunk");

		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(25);
		command("execute in minecraft:the_nether run tp @a 0.5 128 0.5 180 0");
		ctx.waitTicks(40);
		settle();
		check("in the Nether without it", test(p -> p.level().dimension() == net.minecraft.world.level.Level.NETHER) && !holds(Phase1Items.MJOLNIR));
		called("another dimension");
		command("execute in minecraft:overworld run tp @a 60.5 " + y + " 0.5 180 5");
		ctx.waitTicks(40);
		settle();

		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(20);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 -75 -6.5"); // under the bedrock
		ctx.waitTicks(100);
		check("the void does not swallow it", resting() == 1);
		called("the void");

		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(30);
		check("left standing before closing", resting() == 1);
	}

	private void called(String from) {
		tap(Keys.SECONDARY, 0);
		check("it comes from " + from, until(250, () -> holds(Phase1Items.MJOLNIR)));
		ctx.waitTicks(15);
		check("only one of them", test(p -> p.getInventory().countItem(Phase1Items.MJOLNIR) == 1) && resting() == 0);
	}

	/** Waits until the reactor has just given its share: there is a moment before the next one hides what is spent. */
	void afterTheReactor() {
		int period = com.mcumod.phases.phase1.Phase1SuitRules.PERIOD;
		for (int i = 0; i < period && !test(p -> p.level().getServer().getTickCount() % period == 1); i++) ctx.waitTicks(1);
	}

	boolean until(int ticks, java.util.function.BooleanSupplier done) {
		for (int t = 0; t < ticks; t += 5) {
			if (done.getAsBoolean()) return true;
			ctx.waitTicks(5);
		}
		return done.getAsBoolean();
	}

	/** Sent up there, and only falling once the land is there and their own game has begun to fall: what comes next starts from the same height on any line. */
	void drop(double x, double up, double z, float yaw, float pitch) {
		server(p -> p.setNoGravity(true));
		command("tp @a " + x + " " + (y + up) + " " + z + " " + yaw + " " + pitch);
		sp.getConnection().waitForChunksRender();
		server(p -> p.setNoGravity(false));
		if (!soon(60, () -> ctx.computeOnClient(mc -> mc.player.getDeltaMovement().y < 0))) McuMod.LOGGER.info("[check] note: does not fall from there");
	}

	/** Looks at every tick, unlike {@link #until}, and stops at the first one that will do. */
	boolean soon(int limit, java.util.function.BooleanSupplier done) {
		for (int i = 0; i < limit; i++) {
			if (done.getAsBoolean()) return true;
			ctx.waitTicks(1);
		}
		return done.getAsBoolean();
	}

	float stamina() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst()
				.getAttachedOrCreate(McuAttachments.RESOURCES).ratio(com.mcumod.core.abilities.ResourceType.STAMINA));
	}

	private void hulk() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "hulk");
			maxOut(p, "hulk");
		});
		ctx.waitTicks(30);
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		tap(Keys.ULTIMATE, 5);
		check("no transformation without rage", !transformed());
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(HulkAbilities.RAGE, 100f)));
		ctx.waitTicks(45);
		tap(Keys.ULTIMATE, 12);
		check("transformation", transformed());
		check("he grows little by little", test(p -> p.getScale() > 1.05f && p.getScale() < 1.5f));
		ctx.waitTicks(30);
		check("up to his full size", test(p -> Math.abs(p.getScale() - 1.55f) < 0.001f));
		shot("14a_hulk_front");
		view(CameraType.FIRST_PERSON, 180, 5);
		shot("14b_hulk_fist_first_person");
		clearTargets();
		golem(60.5, -4);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		float hp = health();
		tap(Keys.PRIMARY, 4);
		shot("14c_thunderclap");
		check("thunderclap hurts", health() < hp);
		target(-3);
		hp = health();
		tap(Keys.SECONDARY, 6);
		shot("14d_smash");
		check("smash hurts", health() < hp);
		double before = playerY();
		tap(Keys.UTILITY, 10);
		shot("14e_leap");
		check("leap", playerY() > before + 3);
		ctx.waitTicks(60);
		server(HulkAbilities::calm);
		ctx.waitTicks(10);
		check("and shrinks the same way", !transformed() && test(p -> p.getScale() > 1.05f && p.getScale() < 1.5f));
		ctx.waitTicks(25);
		check("back to an ordinary size", test(p -> p.getScale() == 1f));
		costumes();
	}

	private void costumes() {
		for (var suit : java.util.stream.Stream.concat(com.mcumod.phases.phase1.item.Costumes.ALL.stream(), com.mcumod.phases.phase3.item.Phase3Suits.ALL.stream())
				.toList()) {
			server(p -> {
				reset(p);
				HeroPowers.grantPath(p, HeroProfile.IRON_MAN);
				for (SuitPiece piece : suit.pieces()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
			});
			ctx.waitTicks(12);
			if ((suit.id().startsWith("space_") || suit.id().equals("smart_glasses") || suit.id().equals("loki"))) continue; // made to breathe, not to fight
			// A headdress, and plates a little better than netherite: neither lends any strength.
			int plates = suit.id().equals("hela") ? 3 : suit.id().equals("thanos") ? 24 : 0;
			if (plates > 0) check(suit.id() + " protects, and only that", test(p -> p.getArmorValue() == plates && p.getMaxHealth() == 20));
			else check(suit.id() + " protects and lends health", test(p -> p.getArmorValue() >= 8 && p.getArmorValue() <= 22 && p.getMaxHealth() >= 24 && p.getMaxHealth() <= 34));
			if (suit.id().equals("war_machine")) check("war_machine needs the reactor, like those of Stark", test(ArmorGantryBlockEntity::needsReactor));
			else if (!suit.id().startsWith("mark")) check(suit.id() + " does not need the reactor, nor lets one fly", test(p -> !ArmorGantryBlockEntity.needsReactor(p) && !p.getAbilities().mayfly));
			boolean helmet = suit.pieces().contains(SuitPiece.HELMET);
			tap(Keys.HELMET, 12);
			check(suit.id() + (helmet ? " opens its helmet, still worn" : " has no helmet to open"),
					test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false) == helmet && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty() != helmet));
			if (helmet) {
				ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
				ctx.waitTicks(30);
				shot("helmet_open_" + suit.id());
			}
		}
		server(this::reset);
		ctx.waitTicks(5);
	}

	private void tesseract() {
		server(p -> {
			reset(p);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Blocks.TESSERACT_ITEM));
		});
		clearTargets();
		command("time set midnight");
		view(CameraType.THIRD_PERSON_FRONT, 180, 5);
		ctx.waitTicks(10);
		shot("15a_tesseract_held_dynamic_light");
		view(CameraType.FIRST_PERSON, 180, 5);
		shot("15b_tesseract_first_person");
		double z = playerZ();
		tap(Keys.UTILITY, 5);
		check("tesseract blink", playerZ() < z - 5);
		command("time set noon");
	}

	private void structures() {
		server(this::reset);
		command("time set noon");
		structure("mjolnir_crater", 200, Phase1Blocks.MJOLNIR_ROCK);
		structure("tesseract_shrine", 240, Phase1Blocks.TESSERACT);
		structure("vibranium_meteorite", 280, Phase1Blocks.VIBRANIUM_ORE);
		server(p -> {
			Block[] row = {Phase1Blocks.PALLADIUM_ORE, Phase1Blocks.DEEPSLATE_PALLADIUM_ORE, Phase1Blocks.TITANIUM_ORE,
					Phase1Blocks.DEEPSLATE_TITANIUM_ORE, Phase1Blocks.VIBRANIUM_ORE, Phase1Blocks.TESSERACT, Phase1Blocks.MJOLNIR_ROCK};
			for (int i = 0; i < row.length; i++) p.level().setBlockAndUpdate(new BlockPos(117 + i, y, -4), row[i].defaultBlockState());
			p.teleportTo(120.5, y, 0.5);
		});
		view(CameraType.FIRST_PERSON, 120.5, 180, 15);
		ctx.waitTicks(20);
		shot("16_blocks");
	}

	void structure(String feature, int x, Block marker) {
		command("tp @a " + x + ".5 " + (y + 14) + " 14.5 180 45");
		command("gamemode creative @a");
		settle();
		server(p -> {
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		command("execute in minecraft:overworld run place feature mcu:" + feature + " " + x + " " + y + " 0");
		command("tp @a " + x + ".5 " + (y + 9) + " 11.5 180 42");
		settle();
		ctx.waitTicks(10);
		shot("16_" + feature);
		boolean found = sp.getServer().computeOnServer(s -> BlockPos.betweenClosedStream(x - 24, y - 12, -24, x + 24, y + 30, 24)
				.anyMatch(pos -> s.overworld().getBlockState(pos).is(marker)));
		check("structure " + feature, found);
		command("gamemode survival @a");
	}

	/** Counts what really generates in a normal world. */
	/** 400 blocks at 40 blocks a second over new land. Chunks within 5 of the player when they stop, out of 121. */
	private static int flight(ClientGameTestContext ctx, TestSingleplayerContext sp, String dimension, int z) {
		sp.getServer().runCommand("execute in " + dimension + " run tp @a 0 140 " + z + " -90 25");
		for (int waited = 0; waited < 600 && around(ctx) < 121; waited += 20) ctx.waitTicks(20);
		McuMod.LOGGER.info("[check] {} {} appears ({} chunks)", around(ctx) == 121 ? "ok" : "FAIL", dimension, around(ctx));
		float slowest = 0;
		for (int step = 0; step < 100; step++) {
			sp.getServer().runCommand("execute as @a at @s run tp @s ~4 ~ ~");
			ctx.waitTicks(2);
			if (step % 10 == 9) slowest = Math.max(slowest, sp.getServer().computeOnServer(s -> s.getAverageTickTimeNanos() / 1e6f));
		}
		int there = around(ctx);
		long start = System.nanoTime();
		for (int waited = 0; waited < 600 && around(ctx) < 121; waited += 5) ctx.waitTicks(5);
		McuMod.LOGGER.info("[check] {} flight: {} ms a tick at worst, {} chunks, all of them {} ms later", dimension, slowest, there, (System.nanoTime() - start) / 1_000_000);
		ctx.waitTicks(20);
		ctx.takeScreenshot(dimension.replace(':', '_') + "_after_flight");
		return there;
	}

	private static int around(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> {
			int n = 0;
			for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (mc.level.hasChunk(mc.player.chunkPosition().x() + x, mc.player.chunkPosition().z() + z)) n++;
			return n;
		});
	}

	private static final Block[] MARKS = {Phase1Blocks.MJOLNIR_ROCK, Phase1Blocks.TESSERACT, Phase1Blocks.VIBRANIUM_ORE, Blocks.GOLD_BLOCK, Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED), Blocks.ROOTED_DIRT,
			com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER, com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER, com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER, com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER,
			com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER, com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER};
	private static final String[] RUINS = {"mjolnir_crater", "tesseract_shrine", "vibranium_meteorite", "sanctum", "hydra_base", "benatar_wreck",
			"shield_outpost", "hydra_outpost", "hydra_laboratory", "hydra_fortress", "pegasus", "glass_tower"};
	/** Of other worlds: known to the game, but nowhere on Earth. */
	private static final String[] ELSEWHERE = {"morag_vault", "dark_monolith"};

	/** Many of each ruin: one announced where nothing stands is too rare to be met by looking at a single one. */
	static void ruins(TestSingleplayerContext sp) {
		long seed = sp.getServer().computeOnServer(s -> s.overworld().getSeed());
		McuMod.LOGGER.info("[check] seed {}", seed);
		for (int i = 0; i < RUINS.length; i++) {
			String name = RUINS[i];
			Block mark = MARKS[i];
			int wide = mark == com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER ? 20 : 9; // those are bigger, and not in the middle
			java.util.Set<BlockPos> seen = new java.util.HashSet<>();
			int missing = 0;
			for (int j = 0; j < 24; j++) {
				int away = j < 12 ? 5000 : 9000;
				BlockPos from = BlockPos.containing(Math.cos(j * 0.524) * away, 0, Math.sin(j * 0.524) * away);
				String wrong = sp.getServer().computeOnServer(s -> {
					var level = s.overworld();
					var ruin = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
							.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id(name)));
					var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(ruin), from, 100, false);
					if (found == null || !seen.add(found.getFirst())) return "";
					int x = middle(found.getFirst()).getX(), z = middle(found.getFirst()).getZ();
					level.getChunk(found.getFirst());
					for (BlockPos pos : BlockPos.betweenClosed(x - wide, level.getMinY(), z - wide, x + wide, level.getMaxY(), z + wide)) if (level.getBlockState(pos).is(mark)) return "";
					BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z));
					StringBuilder column = new StringBuilder(top.toShortString() + " in " + level.getBiome(top).getRegisteredName() + ":");
					for (int d = 1; d < 24; d++) column.append(' ').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(top.below(d)).getBlock()).getPath());
					return column.toString();
				});
				if (wrong.isEmpty()) continue;
				missing++;
				McuMod.LOGGER.info("[check] missing {} at {}", name, wrong);
			}
			McuMod.LOGGER.info("[check] {} {}: {} seen, {} missing", missing == 0 && !seen.isEmpty() ? "ok" : "FAIL", name, seen.size(), missing);
		}
	}

	/** Of what was found: the game knows no height for those that stand in the middle of their chunk. */
	static BlockPos middle(BlockPos found) {
		return found.getY() != 0 ? found : new BlockPos((found.getX() & ~15) + 8, 0, (found.getZ() & ~15) + 8);
	}

	static void worldgen(ClientGameTestContext ctx, TestSingleplayerContext sp) {
		int radius = 5;
		int[] counts = sp.getServer().computeOnServer(s -> {
			int[] n = new int[Phase1Blocks.ores().size()];
			for (int cx = -radius; cx <= radius; cx++) {
				for (int cz = -radius; cz <= radius; cz++) {
					for (var section : s.overworld().getChunk(cx, cz).getSections()) {
						for (int i = 0; i < n.length; i++) {
							Block ore = Phase1Blocks.ores().get(i);
							if (!section.maybeHas(state -> state.is(ore))) continue;
							for (int b = 0; b < 4096; b++) if (section.getBlockState(b & 15, b >> 8, b >> 4 & 15).is(ore)) n[i]++;
						}
					}
				}
			}
			return n;
		});
		// Ruins are too rare to be met in a few chunks: asked for as /locate does, then looked at.
		for (int i = 0; i < RUINS.length; i++) {
			var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id(RUINS[i]));
			Block mark = MARKS[i];
			int wide = mark == com.mcumod.phases.story.world.StoryBlocks.TRANSMITTER ? 20 : 9; // those are bigger, and not in the middle
			String where = sp.getServer().computeOnServer(s -> {
				var level = s.overworld();
				var ruin = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(key);
				var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(ruin), BlockPos.ZERO, 100, false);
				if (found == null) return "nowhere";
				BlockPos at = found.getFirst();
				level.getChunk(at); // draws it
				BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, middle(at));
				// The top is that of a roof, for the church: what it hides is in its crypt.
				boolean there = BlockPos.betweenClosedStream(top.offset(-wide, -34, -wide), top.offset(wide, 14, wide)).anyMatch(pos -> level.getBlockState(pos).is(mark));
				return (there ? "found at " : "announced but missing at ") + top.toShortString();
			});
			McuMod.LOGGER.info("[check] {} locate {}: {}", where.startsWith("found") ? "ok" : "FAIL", RUINS[i], where);
		}
		for (String name : ELSEWHERE) {
			boolean nowhere = sp.getServer().computeOnServer(s -> {
				var ruin = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, McuMod.id(name)));
				var level = s.overworld();
				return level.getChunkSource().getGeneratorState().getPlacementsForStructure(ruin).isEmpty() && level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(ruin), BlockPos.ZERO, 100, false) == null;
			});
			McuMod.LOGGER.info("[check] {} no {} on Earth", nowhere ? "ok" : "FAIL", name);
		}
		// The mirror of a real landscape, reached where neither world exists yet: each needs the other to be made.
		String mirrored = sp.getServer().computeOnServer(s -> {
			var mirror = s.getLevel(com.mcumod.phases.phase2.world.MirrorDimension.KEY);
			long start = System.nanoTime();
			var there = mirror.getChunk(300, 300);
			long ms = (System.nanoTime() - start) / 1_000_000;
			int same = 0, all = 0;
			for (BlockPos pos : BlockPos.betweenClosed(4800, 0, 4800, 4815, 120, 4815)) {
				all++;
				if (there.getBlockState(pos).is(s.overworld().getBlockState(pos).getBlock())) same++;
			}
			return (same > all * 0.99 ? "ok" : "FAIL") + " the mirror of a landscape nobody has seen (" + same + "/" + all + " blocks alike, " + ms + " ms)";
		});
		McuMod.LOGGER.info("[check] {}", mirrored);
		sp.getServer().runCommand("gamemode spectator @a");
		int plain = flight(ctx, sp, "minecraft:overworld", 6000), mirror = flight(ctx, sp, "mcu:mirror_world", 9000);
		McuMod.LOGGER.info("[check] {} the mirror keeps up with a fast flight ({} chunks around, {} in the real world)", mirror > plain / 2 ? "ok" : "FAIL", mirror, plain);
		float chunks = (2 * radius + 1) * (2 * radius + 1);
		for (int i = 0; i < counts.length; i++) {
			McuMod.LOGGER.info("[check] worldgen {}: {} per chunk", Phase1Blocks.ores().get(i), counts[i] / chunks);
		}
		McuMod.LOGGER.info("[check] {} ores generate", counts[0] + counts[1] > 0 && counts[2] + counts[3] > 0 && counts[5] > 0 ? "ok" : "FAIL");
	}

	// ---------------------------------------------------------------------------------------------- helpers

	void check(String what, boolean ok) {
		if (!ok) failures++;
		McuMod.LOGGER.info("[check] {} {}", ok ? "ok" : "FAIL", what);
	}

	void command(String command) {
		sp.getServer().runCommand(command);
	}

	void server(Consumer<ServerPlayer> action) {
		sp.getServer().runOnServer(s -> action.accept(s.getPlayerList().getPlayers().getFirst()));
	}

	boolean test(Predicate<ServerPlayer> predicate) {
		return sp.getServer().computeOnServer(s -> predicate.test(s.getPlayerList().getPlayers().getFirst()));
	}

	void reset(ServerPlayer p) {
		p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE);
		p.setAttached(McuAttachments.SUIT_LOCK, SuitLock.NONE);
		p.setAttached(McuAttachments.UNDER_SUIT, com.mcumod.core.attachment.GearContents.EMPTY);
		for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		p.getInventory().clearContent();
		p.setHealth(p.getMaxHealth());
		fill(p);
	}

	static void dress(ServerPlayer p, com.mcumod.core.suit.SuitDefinition suit) {
		p.setAttached(McuAttachments.SUIT_LOCK, new SuitLock(0b1111));
		for (SuitPiece piece : SuitPiece.values()) if (suit.pieces().contains(piece)) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), new ItemStack(Phase1Items.piece(suit, piece)));
	}

	void refill() {
		server(this::fill);
	}

	void fill(ServerPlayer p) {
		var pool = p.getAttachedOrCreate(McuAttachments.RESOURCES);
		pool = pool.add(com.mcumod.core.abilities.ResourceType.ARC_ENERGY, 100000f)
				.add(com.mcumod.core.abilities.ResourceType.STAMINA, 100000f)
				.add(com.mcumod.core.abilities.ResourceType.OVERHEAT, -100000f)
				.add(com.mcumod.core.abilities.ResourceType.MYSTIC_MANA, 100000f)
				.add(com.mcumod.phases.phase2.ability.StoneAbilities.OVERLOAD, -100000f);
		p.setAttached(McuAttachments.RESOURCES, pool);
	}

	static void maxOut(ServerPlayer p, String path) {
		HeroPowers.addXp(p, path, 1_000_000);
		var progress = HeroPowers.progress(p);
		for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(path)) progress = progress.buy(node);
		p.setAttached(McuAttachments.HERO_PROGRESS, progress);
	}

	void clearTargets() {
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true).forEach(Entity::discard));
	}

	void golem(double x, double z) {
		command("summon minecraft:iron_golem " + x + " " + y + " " + z + " {NoAI:1b}");
	}

	void target(double z) {
		clearTargets();
		golem(60.5, z);
	}

	float health() {
		return sp.getServer().computeOnServer(s -> {
			float sum = 0;
			for (LivingEntity e : s.overworld().getEntities(EntityTypes.IRON_GOLEM, e -> true)) sum += e.getHealth();
			return sum;
		});
	}

	boolean holds(net.minecraft.world.item.Item item) {
		return test(p -> p.getMainHandItem().is(item));
	}

	boolean transformed() {
		return test(HulkAbilities::isHulk);
	}

	float ownHealth() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth());
	}

	float ravagerHealth() {
		return sp.getServer().computeOnServer(s -> {
			float sum = 0;
			for (LivingEntity e : s.overworld().getEntities(EntityTypes.RAVAGER, e -> true)) sum += e.getHealth();
			return sum;
		});
	}

	boolean channelling() {
		return test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, com.mcumod.core.attachment.ChannelState.NONE).isActive());
	}

	double playerY() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getY());
	}

	double playerZ() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getZ());
	}

	void tap(KeyMapping key, int waitAfter) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(waitAfter);
	}

	/** For what no player can put elsewhere: Escape, and the digits of a panel. */
	void tap(int key, int waitAfter) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(waitAfter);
	}

	/** The key the player has for that: a scene presses what a key does, never a letter, for players put their keys elsewhere. */
	static net.minecraft.client.KeyMapping key(com.mcumod.core.abilities.ActionSlot slot) {
		return Keys.of(slot);
	}

	void press(net.minecraft.client.KeyMapping key, int waitAfter) {
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(key);
		ctx.waitTicks(waitAfter);
	}

	/** Holds it, crouching, until {@link #stand}. */
	void crouch(net.minecraft.client.KeyMapping key) {
		ctx.getInput().holdKey(options -> options.keyShift);
		until(20, () -> test(net.minecraft.world.entity.player.Player::isShiftKeyDown));
		ctx.getInput().holdKey(key);
		ctx.waitTicks(1);
	}

	void stand(net.minecraft.client.KeyMapping key) {
		ctx.getInput().releaseKey(key);
		ctx.getInput().releaseKey(options -> options.keyShift);
		until(20, () -> !test(net.minecraft.world.entity.player.Player::isShiftKeyDown));
	}

	// The Mark 42 that is away

	com.mcumod.phases.phase2.entity.SuitSentry mark42Away() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(com.mcumod.phases.phase2.entity.Phase2Entities.SUIT_SENTRY, e -> !e.isRemoved() && e.isRemote()).stream().findFirst().orElse(null));
	}

	/** Wearing it: the key of slot 8 sends it off, then steers it, whatever else has been learnt for that key. */
	void sendAway(String learnt) {
		view(CameraType.FIRST_PERSON, 90, 12); // west
		press(Reserve.key(ctx, ActionSlot.SLOT_8), 2);
		check("the key of slot 8 sends the Mark 42 off, " + learnt + " learnt", until(40, () -> mark42Away() != null && test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty())));
		until(200, () -> sp.getServer().computeOnServer(s -> !mark42Away().isBusy()));
		steers("the same key steers it", true);
	}

	/** To the ground some blocks west or east of them. */
	void steers(String what, boolean west) {
		view(CameraType.FIRST_PERSON, west ? 90 : -90, 12);
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		double x = sp.getServer().computeOnServer(s -> mark42Away().getX());
		press(Reserve.key(ctx, ActionSlot.SLOT_8), 2);
		check(what, until(200, () -> (x - sp.getServer().computeOnServer(s -> mark42Away().getX())) * (west ? 1 : -1) > 3));
	}

	/** Out of any suit, the key of the call brings it back onto them. */
	void comesBack() {
		undress();
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.waitTicks(2);
		press(key(ActionSlot.SLOT_5), 2);
		check("called, the Mark 42 is back", until(400, () -> mark42Away() == null && test(p -> !p.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false))));
	}

	void undress() {
		server(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
		});
		ctx.waitTicks(3);
	}

	/** What the Mark 50 has just made is still out when a Mark 85 takes its place: there is nothing to draw it with, and the game goes on. */
	void replaced(ActionSlot slot, String what, CameraType camera) {
		java.util.function.BooleanSupplier out = () -> ctx.computeOnClient(mc -> slot == ActionSlot.SLOT_8
				? com.mcumod.client.anim.BodyAnim.thrusters(mc.player, 1f) > 0.01f : com.mcumod.client.anim.BodyAnim.tool(mc.player, 1f) != null);
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			maxOut(p, IronManAbilities.PATH);
			p.setAttached(McuAttachments.ARC_REACTOR, com.mcumod.core.progression.ArcReactor.NANOTECH.ordinal());
			p.setAttached(McuAttachments.NANO_WEAPON, com.mcumod.phases.phase3.ability.NanoSuit.Weapon.BLADE.ordinal());
			dress(p, com.mcumod.phases.phase3.item.Phase3Suits.MARK_50);
		});
		view(camera, 180, 5);
		ctx.waitTicks(40);
		refill();
		server(p -> {
			p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(com.mcumod.phases.phase3.ability.NanoSuit.NANITES, 100));
		});
		ctx.waitTicks(2);
		press(slot.isKey() ? key(slot) : Reserve.key(ctx, slot), 1);
		boolean made = until(40, out);
		ItemStack chest = new ItemStack(Phase1Items.piece(com.mcumod.phases.phase3.item.Phase3Suits.MARK_85, SuitPiece.CHEST));
		server(p -> p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest.copy()));
		int both = 0;
		for (int i = 0; i < 20; i++) {
			ctx.waitTicks(1);
			if (out.getAsBoolean() && ctx.computeOnClient(mc -> mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(chest.getItem()))) both++;
		}
		check("a Mark 85 takes the place of a Mark 50 whose " + what + " out, in " + camera.name().toLowerCase(java.util.Locale.ROOT) + ": the game goes on (" + both + " ticks with both)",
				made && both > 0 && !out.getAsBoolean() && test(p -> p.isAlive() && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(chest.getItem())));
	}

	/** Sneak + left click, as a player throws a weapon. */
	void throwHeld(int waitAfter) {
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(waitAfter);
	}

	/** To take off or to land. Each press must last a tick, or the game never sees the key down. */
	void jumpTwice() {
		for (int i = 0; i < 2; i++) tap(Keys.JUMP, 1);
	}

	void view(CameraType camera, float yaw, float pitch) {
		view(camera, 60.5, yaw, pitch);
	}

	void view(CameraType camera, double x, float yaw, float pitch) {
		command("tp @a " + x + " " + y + " 0.5 " + yaw + " " + pitch);
		ctx.runOnClient(mc -> mc.options.setCameraType(camera));
		settle();
	}

	void settle() {
		sp.getConnection().waitForChunksRender();
		ctx.waitTicks(6);
	}

	/** From that place towards that one, without the hand, the crosshair and the panels: for a spectator, F1 pressed. */
	void closeUp(String name, double x, double up, double z, double atX, double atUp, double atZ, int fov) {
		double dx = atX - x, dy = atUp - up, dz = atZ - z;
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		command("tp @a " + x + " " + (y + up - 1.62) + " " + z + " " + yaw + " " + pitch);
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(fov);
			mc.gui.toastManager().clear();
			mc.gui.hud.getChat().clearMessages(false);
		});
		ctx.waitTicks(12);
		shot(name);
	}

	void shot(String name) {
		ctx.takeScreenshot(name);
	}
}
