package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.client.gui.JournalScreen;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.client.input.ShortKey;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A player who has put every key of the mod elsewhere, one of them on a button of the mouse, and attack, sneak and jump too: all of it works with
 * the new keys, the screen names them, and the old ones do nothing any more.
 */
final class ReboundScenes extends HeroScenes {

	/** None of them does anything in the game to begin with. */
	private static final Map<KeyMapping, InputConstants.Key> MOVED = new LinkedHashMap<>();

	static {
		MOVED.put(Keys.PRIMARY, InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_4));
		put(Keys.SECONDARY, InputConstants.KEY_COMMA);
		put(Keys.UTILITY, InputConstants.KEY_M);
		put(Keys.ULTIMATE, InputConstants.KEY_F7);
		put(Keys.SLOT_5, InputConstants.KEY_F9);
		put(Keys.SKILLS, InputConstants.KEY_F8);
		put(Keys.GEAR, InputConstants.KEY_PAGEUP);
		put(Keys.HELMET, InputConstants.KEY_PAGEDOWN);
		put(Keys.JOURNAL, InputConstants.KEY_HOME);
		put(Keys.ATTACK, InputConstants.KEY_INSERT);
		put(Keys.SNEAK, InputConstants.KEY_END);
		put(Keys.JUMP, InputConstants.KEY_DELETE);
	}

	private static void put(KeyMapping what, int key) {
		MOVED.put(what, InputConstants.Type.KEYBOARD.getOrCreate(key));
	}

	private ReboundScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		Map<KeyMapping, String> before = new LinkedHashMap<>();
		MOVED.keySet().forEach(what -> before.put(what, what.saveString()));
		ctx.runOnClient(mc -> {
			MOVED.forEach(KeyMapping::setKey);
			KeyMapping.resetMapping();
		});
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ReboundScenes scenes = new ReboundScenes(ctx, sp, sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0)));
			scenes.command("gamerule spawn_mobs false");
			scenes.command("time set noon");
			scenes.command("gamemode survival @a");
			scenes.everyKey();
			scenes.suit();
			scenes.screens();
			scenes.hammer();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		} finally {
			ctx.runOnClient(mc -> {
				before.forEach((what, key) -> what.setKey(InputConstants.getKey(key)));
				KeyMapping.resetMapping();
			});
		}
	}

	// ------------------------------------------------------------------------------------------------ tools

	private AbilityId on(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> McuCore.INPUT_ROUTER.resolve(new PlayerCaster(s.getPlayerList().getPlayers().getFirst()), slot).map(AbilityProvider.Grant::ability).orElse(null));
	}

	private boolean isReady(AbilityId ability) {
		return test(p -> p.getAttachedOrElse(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY).isReady(ability.toString(), p.level().getGameTime()));
	}

	private boolean channels(AbilityId ability) {
		return test(p -> p.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ability.toString()));
	}

	private boolean opened() {
		return test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false));
	}

	private boolean flying() {
		return test(p -> p.getAbilities().flying) && ctx.computeOnClient(mc -> mc.player.getAbilities().flying);
	}

	private boolean shows(Class<? extends Screen> screen) {
		return ctx.computeOnClient(mc -> screen == null ? mc.gui.screen() == null : screen.isInstance(mc.gui.screen()));
	}

	/** All there is to read on the screen: what the game is about to draw. */
	private List<String> written() {
		return ctx.computeOnClient(mc -> {
			mc.gui.extractRenderState(DeltaTracker.ONE, true, true);
			GuiRenderState drawn = mc.gameRenderer.gameRenderState().guiRenderState;
			List<String> words = new ArrayList<>();
			drawn.forEachText(text -> {
				StringBuilder said = new StringBuilder();
				letters(text).accept((index, style, point) -> {
					said.appendCodePoint(point);
					return true;
				});
				words.add(said.toString());
			});
			return words;
		});
	}

	private static FormattedCharSequence letters(GuiTextRenderState text) {
		try {
			var field = GuiTextRenderState.class.getDeclaredField("text");
			field.setAccessible(true);
			return (FormattedCharSequence) field.get(text);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Cut where the place is narrow. */
	private static boolean names(List<String> words, String key) {
		return words.stream().anyMatch(word -> word.equals(key) || word.equals(ShortKey.of(key)));
	}

	private static String named(ActionSlot slot) {
		return Keys.of(slot).getTranslatedKeyMessage().getString();
	}

	private static String old(ActionSlot slot) {
		return Keys.of(slot).getDefaultKey().getDisplayName().getString();
	}

	private void again() {
		refill();
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, CooldownTracker.EMPTY));
		ctx.waitTicks(2);
	}

	// ------------------------------------------------------------------------------------------------ all of it

	private void everyKey() {
		List<String> left = ctx.computeOnClient(mc -> Stream.of(mc.options.keyMappings).filter(key -> key.getCategory() == com.mcumod.client.input.McuKeyMappings.CATEGORY)
				.filter(key -> !MOVED.containsKey(key) || key.isDefault()).map(KeyMapping::getName).toList());
		check("every key of the mod is elsewhere, but " + left, left.isEmpty());
		List<String> shared = ctx.computeOnClient(mc -> MOVED.keySet().stream().filter(key -> Stream.of(mc.options.keyMappings).anyMatch(other -> other != key && other.same(key))).map(KeyMapping::getName).toList());
		check("alone on its key, but " + shared, shared.isEmpty());
	}

	// ------------------------------------------------------------------------------------------------ a suit

	private void suit() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "iron_man");
			HeroPowers.addXp(p, "iron_man", 1_000_000);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).buy(SkillTree.get(Artillery.GUNNER)));
			maxOut(p, "iron_man");
			dress(p, Phase1Suits.MARK_X);
		});
		target(-8);
		view(CameraType.FIRST_PERSON, 180, 2);
		ctx.waitTicks(30);
		again();

		List<ActionSlot> used = ActionSlot.keys().stream().filter(slot -> on(slot) != null).toList();
		check("its powers are on " + used, used.contains(ActionSlot.PRIMARY) && used.contains(ActionSlot.ULTIMATE) && used.contains(ActionSlot.UTILITY));
		List<String> words = written();
		shot("rb_hud");
		McuMod.LOGGER.info("[check] note: on the screen, {}", words);
		for (ActionSlot slot : used) check("next to " + on(slot).path() + " stands " + named(slot) + ", not " + old(slot), names(words, named(slot)) && !words.contains(old(slot)));

		oldOnes(used);

		float whole = health();
		press(Keys.PRIMARY, 0);
		check("the button of the mouse fires", until(40, () -> health() < whole));
		again();
		float before = health();
		ctx.getInput().holdKey(Keys.ULTIMATE);
		check("held, the beam gathers, then hurts", until(100, () -> channelling()) && until(200, () -> health() < before));
		check("for as long as it is held", channelling());
		ctx.getInput().releaseKey(Keys.ULTIMATE);
		check("and no longer", until(40, () -> !channelling()));

		again();
		target(-10);
		crouch(Reserve.key(ctx, ActionSlot.SLOT_8));
		check("crouching, the eighth is the barrage", until(40, () -> channels(Artillery.BARRAGE)));
		stand(Reserve.last(ActionSlot.SLOT_8));
		check("let go, it leaves", until(100, () -> !channelling()));

		press(Keys.HELMET, 0);
		check("the helmet opens", until(40, this::opened));
		press(Keys.HELMET, 0);
		check("and shuts", until(40, () -> !opened()));

		clearTargets();
		jumpTwice();
		check("jumping twice takes off", until(20, this::flying));
		jumpTwice();
		check("and stops it", until(20, () -> !flying()));
		until(200, () -> test(p -> p.onGround()));
	}

	/** Each of them pressed in turn, where it did something before. */
	private void oldOnes(List<ActionSlot> used) {
		float whole = health();
		double ground = playerY();
		for (KeyMapping what : MOVED.keySet()) {
			InputConstants.Key old = what.getDefaultKey();
			boolean attack = what == Keys.ATTACK;
			for (int i = 0; i < 2; i++) { // twice: it is how one takes off
				if (attack) ctx.getInput().holdMouse(old.getValue());
				else ctx.getInput().holdKey(old);
				ctx.waitTicks(1);
				if (what == Keys.SNEAK) check("the old key of sneak does nothing", !test(p -> p.isShiftKeyDown()) && !ctx.computeOnClient(mc -> mc.player.isShiftKeyDown()));
				if (attack) ctx.getInput().releaseMouse(old.getValue());
				else ctx.getInput().releaseKey(old);
				ctx.waitTicks(1);
			}
			ctx.waitTicks(4); // on purpose: what a key does shows by then
			check(what.getName() + ": its old key, " + old.getName() + ", does nothing", shows(null) && !channelling() && !opened() && !flying() && playerY() == ground && health() == whole
					&& used.stream().allMatch(slot -> isReady(on(slot))) && !ctx.computeOnClient(mc -> mc.player.isSwinging()));
		}
	}

	// ------------------------------------------------------------------------------------------------ the screens

	private void screens() {
		opens(Keys.SKILLS, SkillScreen.class, "skills", true);
		opens(Keys.GEAR, GearScreen.class, "gear", false);
		opens(Keys.JOURNAL, JournalScreen.class, "journal", false);
	}

	private void opens(KeyMapping key, Class<? extends Screen> screen, String name, boolean slots) {
		press(key, 0);
		check("the " + name + " open by the new key", until(40, () -> shows(screen)));
		if (slots) {
			List<String> words = written();
			shot("rb_skills");
			List<String> missing = ActionSlot.keys().stream().filter(slot -> words.contains(old(slot)) || !names(words, named(slot)))
					.map(ActionSlot::name).toList();
			check("each slot is under its new key, but " + missing, missing.isEmpty());
		}
		ctx.getInput().pressKey(key.getDefaultKey());
		ctx.waitTicks(6); // on purpose: what a key does shows by then
		check("the old key of the " + name + " does not close it", shows(screen));
		press(key, 0);
		check("the new one does", until(40, () -> shows(null)));
	}

	// ------------------------------------------------------------------------------------------------ the hammer

	private int inTheAir() {
		return sp.getServer().computeOnServer(s -> s.overworld().getEntities(Phase1Entities.THROWN_MJOLNIR, e -> true).size());
	}

	private void hammer() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "thor");
			p.setAttached(McuAttachments.HERO_PROFILE, HeroPowers.profile(p).withValor(1000));
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Items.MJOLNIR));
		});
		target(-8);
		view(CameraType.THIRD_PERSON_BACK, 180, 3);
		ctx.waitTicks(10);
		again();
		float whole = health();
		ctx.getInput().holdKey(Keys.SNEAK);
		check("the new key of sneak crouches", until(20, () -> test(p -> p.isShiftKeyDown())));
		ctx.getInput().holdMouse(Keys.ATTACK.getDefaultKey().getValue());
		ctx.waitTicks(2);
		ctx.getInput().releaseMouse(Keys.ATTACK.getDefaultKey().getValue());
		ctx.waitTicks(4); // on purpose: a hammer that is thrown has left the hand by then
		check("the left button does not throw it", holds(Phase1Items.MJOLNIR) && inTheAir() == 0 && health() == whole);
		ctx.getInput().releaseKey(Keys.SNEAK);
		until(20, () -> !test(p -> p.isShiftKeyDown()));
		throwHeld(0);
		check("sneak and attack throw it", until(20, () -> !holds(Phase1Items.MJOLNIR)));
		check("it strikes and comes back", until(200, () -> holds(Phase1Items.MJOLNIR)) && health() < whole);
		clearTargets();

		// Dropped before the client has it back, it would stay in its hand: the game itself takes that for done.
		until(40, () -> ctx.computeOnClient(mc -> mc.player.getMainHandItem().is(Phase1Items.MJOLNIR)));
		ctx.getInput().pressKey(options -> options.keyDrop);
		until(100, () -> resting() == 1);
		command("tp @e[type=mcu:resting_mjolnir] 60.5 " + y + " -24.5");
		ctx.waitTicks(25);
		check("the call is on the second key", soon(60, () -> Optional.ofNullable(on(ActionSlot.SECONDARY)).map(AbilityId::path).filter("mjolnir_call"::equals).isPresent()));
		List<String> words = written();
		shot("rb_call");
		McuMod.LOGGER.info("[check] note: on the screen, {}", words);
		check("and the screen says " + named(ActionSlot.SECONDARY), names(words, named(ActionSlot.SECONDARY)));
		again();
		ctx.getInput().pressKey(Keys.SECONDARY.getDefaultKey());
		ctx.waitTicks(30); // on purpose: a hammer that is called has left the ground by then
		check("its old key does not call it", !holds(Phase1Items.MJOLNIR) && resting() == 1);
		press(Keys.SECONDARY, 0);
		check("the new one does", until(200, () -> holds(Phase1Items.MJOLNIR)) && resting() == 0);
	}
}
