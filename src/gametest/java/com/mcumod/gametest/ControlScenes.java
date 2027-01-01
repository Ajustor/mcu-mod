package com.mcumod.gametest;

import com.google.gson.JsonParser;
import com.mcumod.McuMod;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.McuCodecs;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Flying and throwing, by the real keys and buttons: a double jump for one, sneak + left click for the other, and no ability
 * key for either. Whatever must not happen is also done once in a way that makes it happen.
 */
final class ControlScenes extends HeroScenes {

	/** Weapons thrown or called, blows and digs, as the server hears of them. */
	private static final AtomicInteger FLYING = new AtomicInteger(), BLOWS = new AtomicInteger(), DIGS = new AtomicInteger();
	private static boolean counting;

	private ControlScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		if (!counting) {
			ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
				if (entity.getType() == Phase1Entities.THROWN_SHIELD || entity.getType() == Phase1Entities.THROWN_MJOLNIR) FLYING.incrementAndGet();
			});
			AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
				if (!level.isClientSide()) BLOWS.incrementAndGet();
				return InteractionResult.PASS;
			});
			AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
				if (!level.isClientSide()) DIGS.incrementAndGet();
				return InteractionResult.PASS;
			});
		}
		counting = true;
		String part = Played.part("");
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			ControlScenes scenes = new ControlScenes(ctx, sp, ground);
			scenes.command("gamerule spawn_mobs false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			if (part.isEmpty() || part.equals("flight")) scenes.flight();
			if (part.isEmpty() || part.equals("shield")) scenes.shield();
			if (part.isEmpty() || part.equals("hammer")) scenes.hammer();
			if (part.isEmpty() || part.equals("keys")) scenes.keys();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	// ---------------------------------------------------------------------------------------------- flight

	private void flight() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			dress(p, Phase1Suits.MARK_III);
		});
		target(-6);
		view(CameraType.THIRD_PERSON_BACK, 180, 5);
		ctx.waitTicks(25);
		check("no skill to fly any more: utility has a weapon of the suit (" + now(ActionSlot.UTILITY) + ")", Set.of("flares", "wrist_missile").contains(now(ActionSlot.UTILITY)));
		double from = playerY();
		tap(Keys.UTILITY, 12);
		check("utility lifts nobody in a suit", !flying() && Math.abs(playerY() - from) < 0.01);
		float hp = health();
		tap(Keys.PRIMARY, 8);
		check("while primary fires", health() < hp);
		clearTargets();

		jumpTwice();
		ctx.getInput().holdKey(options -> options.keyJump);
		ctx.waitTicks(3);
		shot("ct_take_off");
		ctx.waitTicks(17);
		ctx.getInput().releaseKey(options -> options.keyJump);
		ctx.waitTicks(4);
		check("jumping twice takes off", flying() && playerY() > from + 2);
		tap(Keys.UTILITY, 12);
		check("utility does not land either", flying());
		jumpTwice();
		ctx.waitTicks(4);
		check("jumping twice again stops it", !flying());
		check("down, unhurt", until(80, () -> test(p -> p.onGround())) && test(p -> p.getHealth() == p.getMaxHealth()));

		empty();

		// Each of the others, by its boots alone: some come in parts.
		for (SuitDefinition suit : List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_II, Phase2Suits.MARK_42, Phase2Suits.HULKBUSTER, Phase3Suits.MARK_39, Phase3Suits.MARK_45, com.mcumod.phases.warmachine.WarMachine.SUIT,
				Phase3Suits.MARK_46, Phase3Suits.MARK_47, Phase3Suits.MARK_50, Phase3Suits.MARK_85)) check("the boots of " + suit.id() + " fly", boots(suit));
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_I, Phase1Suits.MARK_V, Phase3Suits.IRON_SPIDER)) check("those of " + suit.id() + " do not", !boots(suit));

		// The one jump that is left to the key of a suit is no flight.
		server(p -> {
			maxOut(p, "iron_man");
			dress(p, Phase1Suits.MARK_I);
		});
		refill();
		ctx.waitTicks(25);
		from = playerY();
		tap(Keys.UTILITY, 6);
		check("the Mark I still jumps with utility", playerY() > from + 1);
		check("and does not fly", test(p -> !p.getAbilities().mayfly));
		ctx.waitTicks(60);
	}

	/** A reactor that has run out: it fills up all the time, and what comes back at once is no reason to stay in the air. */
	private void empty() {
		energy(30);
		until(30, () -> test(p -> !p.getAbilities().mayfly) && ctx.computeOnClient(mc -> !mc.player.getAbilities().mayfly));
		jumpTwice();
		ctx.waitTicks(4); // on purpose: they must not have taken off by then
		check("with less than a twentieth, nobody leaves the ground", !flying() && test(p -> !p.getAbilities().mayfly) && ctx.computeOnClient(mc -> !mc.player.getAbilities().mayfly));
		shot("ct_no_thrust");
		energy(80);
		until(80, () -> test(p -> p.onGround()) && ctx.computeOnClient(mc -> mc.player.getAbilities().mayfly));
		jumpTwice();
		check("with a little more, they do", soon(10, this::flying));
		command("tp @a ~ " + (y + 40) + " ~");
		ctx.waitTicks(5);
		energy(0.01f);
		check("at nothing, the thrusters go out", until(30, () -> !flying() && test(p -> !p.getAbilities().mayfly && !p.onGround())));
		boolean again = false;
		int asked = 0;
		double from = playerY();
		while (asked < 120 && playerY() > y + 6) { // then no more, or they would hop as soon as they are down
			jumpTwice();
			again |= test(p -> p.getAbilities().flying || p.getAbilities().mayfly);
			asked++;
		}
		check("jumping twice again and again on the way down, " + asked + " times over " + Math.round(from - playerY()) + " blocks: they fall", asked > 5 && !again && soon(100, () -> test(p -> p.onGround())));
		check("unhurt all the same", test(p -> p.getHealth() == p.getMaxHealth()));
		command("gamemode creative @a");
		energy(0);
		ctx.waitTicks(15); // on purpose: long enough for the suit to have a look at it
		check("whoever is in creative needs none", test(p -> p.getAbilities().mayfly));
		command("gamemode survival @a");
		refill();
		check("and with a full reactor they may fly again", until(30, () -> test(p -> p.getAbilities().mayfly)));
	}

	private void energy(float left) {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, left)));
	}

	private boolean boots(SuitDefinition suit) {
		return test(p -> {
			for (SuitPiece piece : SuitPiece.values()) p.setItemSlot(ArmorGantryBlockEntity.slotOf(piece), ItemStack.EMPTY);
			p.setItemSlot(ArmorGantryBlockEntity.slotOf(SuitPiece.BOOTS), new ItemStack(Phase1Items.piece(suit, SuitPiece.BOOTS)));
			return IronManAbilities.canHover(p);
		});
	}

	private boolean flying() {
		return test(p -> p.getAbilities().flying) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	// ---------------------------------------------------------------------------------------------- shield

	private void shield() {
		Item shield = Phase1Items.VIBRANIUM_SHIELD;
		hands(shield, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		throwHeld(5);
		shot("ct_shield_in_the_air");
		check("thrown at nothing", flew(1) && !holds(shield));
		check("and back", until(100, () -> holds(shield)));

		// At a block a bare hand digs in less than a second.
		wall(Blocks.DIRT);
		hands(shield, null);
		int digs = DIGS.get();
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(80);
		check("held down, one throw only, and it came back", flew(1) && holds(shield));
		check("the block was not even scratched", stands(Blocks.DIRT) && DIGS.get() == digs);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(2);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(2);
		dig(30);
		check("standing, the same click digs", !stands(Blocks.DIRT) && DIGS.get() > digs && flew(0));
		wall(Blocks.AIR);

		// At somebody within reach.
		hands(shield, null);
		target(-1.5);
		view(CameraType.FIRST_PERSON, 180, 5);
		int blows = BLOWS.get();
		float hp = health();
		throwHeld(12);
		check("somebody near is struck by the shield, not by the fist", flew(1) && BLOWS.get() == blows && health() < hp);
		check("back again", until(100, () -> holds(shield)));
		ctx.getInput().pressKey(options -> options.keyAttack);
		ctx.waitTicks(4);
		check("standing, the same click is a blow", BLOWS.get() == blows + 1 && flew(0));

		// Out of breath: the click is spent, and says nothing.
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.STAMINA, -100000f)));
		blows = BLOWS.get();
		throwHeld(4);
		check("out of breath, no throw and no blow", flew(0) && BLOWS.get() == blows && holds(shield));
		clearTargets();

		// The other hand.
		hands(null, shield);
		view(CameraType.THIRD_PERSON_BACK, 180, 0);
		throwHeld(5);
		check("thrown from the off hand when the other is empty", flew(1) && !inOffHand(shield));
		check("and back in a hand", until(100, () -> test(p -> p.getInventory().countItem(shield) == 1)));
		wall(Blocks.STONE);
		hands(Items.DIAMOND_PICKAXE, shield);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		dig(20);
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("a pickaxe goes on digging, sneaking, the shield in the other hand", !stands(Blocks.STONE) && flew(0) && inOffHand(shield));
		wall(Blocks.AIR);

		// Sneak + right click is a right click.
		hands(shield, null);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyUse);
		ctx.waitTicks(12);
		check("sneaking, the right button guards", test(p -> p.isBlocking()) && flew(0));
		blows = BLOWS.get();
		ctx.getInput().pressKey(options -> options.keyAttack);
		ctx.waitTicks(4);
		check("and the left one does not throw meanwhile", test(p -> p.isBlocking()) && flew(0) && BLOWS.get() == blows);
		ctx.getInput().releaseKey(options -> options.keyUse);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(4);

		// Creative: one click breaks a block, unless it throws.
		command("gamemode creative @a");
		wall(Blocks.DIRT);
		hands(shield, null);
		throwHeld(6);
		check("in creative it throws too, the block stands", flew(1) && stands(Blocks.DIRT));
		until(100, () -> holds(shield));
		ctx.waitTicks(10);
		dig(2);
		check("standing, one click breaks it", !stands(Blocks.DIRT));
		command("gamemode survival @a");

		// The Tesseract is broken that very way: nothing is thrown at it.
		wall(Blocks.AIR);
		wall(Phase1Blocks.TESSERACT);
		hands(shield, null);
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().holdKey(options -> options.keyAttack);
		boolean broken = until(400, () -> !stands(Phase1Blocks.TESSERACT));
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
		check("the Tesseract still breaks sneaking, shield in hand", broken && flew(0));
		wall(Blocks.AIR);
	}

	// ---------------------------------------------------------------------------------------------- hammer

	private void hammer() {
		Item hammer = Phase1Items.MJOLNIR;
		thor();
		hands(hammer, null);
		target(-8);
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		check("secondary is free, the hammer in hand", now(ActionSlot.SECONDARY).isEmpty());
		tap(Keys.SECONDARY, 12);
		check("the key does not throw it", flew(0) && holds(hammer));
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitTicks(6);
		ctx.getInput().releaseKey(options -> options.keyShift);
		check("nor the right button", flew(0) && holds(hammer));
		float hp = health();
		throwHeld(4);
		shot("ct_hammer");
		check("the left one does", flew(1) && !holds(hammer));
		check("it strikes and comes back", until(100, () -> holds(hammer)) && health() < hp);
		clearTargets();

		// Left behind, far away.
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(20);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 " + y + " -24.5");
		ctx.waitTicks(25);
		check("secondary calls it", now(ActionSlot.SECONDARY).equals("mjolnir_call"));
		refill();
		float stamina = stamina();
		flew(0);
		tap(Keys.SECONDARY, 2);
		shot("ct_called");
		check("it comes from far away, for free", until(100, () -> holds(hammer)) && resting() == 0 && stamina() >= stamina);

		// Whoever it does not obey, the little time it stays in their hand.
		flew(1);
		server(this::reset);
		target(-1.5);
		view(CameraType.FIRST_PERSON, 180, 5);
		int blows = BLOWS.get();
		ctx.getInput().holdKey(options -> options.keyShift);
		ctx.waitTicks(3);
		server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(hammer)));
		ctx.waitTicks(1);
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(1);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.getInput().releaseKey(options -> options.keyShift);
		ctx.waitTicks(5);
		check("the unworthy do not throw it: their click stays a blow", flew(0) && BLOWS.get() == blows + 1);
		ctx.waitTicks(30);
		tap(Keys.SECONDARY, 20);
		check("nor does it come to them", flew(0) && !holds(hammer) && resting() == 1);
		command("kill @e[type=mcu:resting_mjolnir]");
		clearTargets();
	}

	// ---------------------------------------------------------------------------------------------- keys

	/** What a player had put on their keys before, and what they may put there now. */
	private void keys() {
		Item hammer = Phase1Items.MJOLNIR;
		thor();
		// PRIMARY, SECONDARY, UTILITY, ULTIMATE, then the fifth.
		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"xp": {"thor": 5000, "iron_man": 5000}, "ranks": {"hover_assist": 1, "mjolnir_throw": 1},
				 "loadout": ["", "", "mcu:shield_throw_basic", "mcu:mjolnir_throw", "mcu:hover_assist"]}""")).getOrThrow()));
		hands(hammer, null);
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		check("no dead key left of an old save: the fifth is free again (" + now(ActionSlot.SLOT_5) + "), and what comes with the hammer has the sixth", now(ActionSlot.SLOT_5).isEmpty() && now(ActionSlot.SLOT_6).equals("heimdall_call")
				&& test(p -> HeroPowers.progress(p).assigned(ActionSlot.SLOT_5).isEmpty() && HeroPowers.progress(p).assigned(ActionSlot.UTILITY).isEmpty()));
		tap(Keys.SLOT_5, 4);
		tap(Keys.ULTIMATE, 12);
		check("the key that threw the hammer throws nothing", flew(0) && holds(hammer));
		ctx.getInput().pressKey(options -> options.keyDrop);
		ctx.waitTicks(20);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 " + y + " -14.5");
		check("it is the one that calls it", until(40, () -> now(ActionSlot.ULTIMATE).equals("mjolnir_call") && now(ActionSlot.SECONDARY).isEmpty()));
		tap(Keys.ULTIMATE, 2);
		check("and it comes", until(100, () -> holds(hammer)));

		// The screen offers the call, and never a throw.
		server(p -> {
			HeroPowers.grantPath(p, "soldier");
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.ULTIMATE, ""));
		});
		ctx.waitTicks(4);
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> ((SkillScreen) mc.gui.screen()).select("thor"));
		click(s -> s.centre("mjolnir_throw"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("ct_screen_hammer");
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_LEFT);
		check("the screen puts the call on a key", until(20, () -> on(ActionSlot.SLOT_5, "mjolnir_call")));
		ctx.runOnClient(mc -> ((SkillScreen) mc.gui.screen()).select("soldier"));
		click(s -> s.centre("shield_throw_basic"), InputConstants.MOUSE_BUTTON_LEFT);
		shot("ct_screen_shield");
		click(s -> s.centre(ActionSlot.SECONDARY), InputConstants.MOUSE_BUTTON_LEFT); // the one with nothing on it
		hover(s -> s.centre("shield_throw_basic"));
		tap(Keys.ULTIMATE, 4);
		check("but not the shield", test(p -> HeroPowers.progress(p).assigned(ActionSlot.SECONDARY).isEmpty() && HeroPowers.progress(p).assigned(ActionSlot.ULTIMATE).isEmpty()));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private void thor() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
		});
	}

	/** Only that, with all their strength and no weapon still on its way. */
	private void hands(Item main, Item off) {
		until(60, () -> sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_SHIELD, e -> true).isEmpty()
				&& s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> true).isEmpty()));
		server(p -> {
			p.getInventory().clearContent();
			p.setItemInHand(InteractionHand.MAIN_HAND, main == null ? ItemStack.EMPTY : new ItemStack(main));
			p.setItemInHand(InteractionHand.OFF_HAND, off == null ? ItemStack.EMPTY : new ItemStack(off));
		});
		refill();
		ctx.waitTicks(25);
		FLYING.set(0);
	}

	/** Whether as many took to the air since last asked. */
	private boolean flew(int times) {
		return FLYING.getAndSet(0) == times;
	}

	private boolean inOffHand(Item item) {
		return test(p -> p.getOffhandItem().is(item));
	}

	private String now(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot));
	}

	/** In front of the eyes, sneaking or not. */
	private void wall(Block block) {
		command("tp @a 60.5 " + y + " 0.5 180 0");
		command("setblock 60 " + (y + 1) + " -2 " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block));
		ctx.waitTicks(3);
	}

	private boolean stands(Block block) {
		return test(p -> p.level().getBlockState(new BlockPos(60, y + 1, -2)).is(block));
	}

	private void dig(int ticks) {
		ctx.getInput().holdKey(options -> options.keyAttack);
		ctx.waitTicks(ticks);
		ctx.getInput().releaseKey(options -> options.keyAttack);
		ctx.waitTicks(3);
	}
}
