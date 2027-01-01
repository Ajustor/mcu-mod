package com.mcumod.gametest;

import com.mcumod.client.gui.SkillScreen;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.network.ActivateSlotPayload;
import com.mcumod.core.network.SkillActionPayload;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.phases.FiveKeys;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Six keys for whatever one can do: what goes there by itself, what is put there, and the saves of those who had eight. */
final class KeysScenes extends HydraFights {

	private static final List<String> SAID = new ArrayList<>();

	static {
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) SAID.add(message.getString());
		});
	}

	private KeysScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, KeysScenes::new, KeysScenes::all, KeysScenes::openedAgain);
	}

	private void all() {
		mappings();
		alone();
		tooMany();
		stranger();
		human();
		// For the game opened again: a sorcerer with a full hand, and two more where there are no keys any longer.
		old("mystic", "", "", "", "", "", "mcu:astral_form", "", "mcu:sling_portal");
	}

	private String now(ActionSlot slot) {
		return sp.getServer().computeOnServer(s -> Reserve.now(s.getPlayerList().getPlayers().getFirst(), slot));
	}

	private boolean spare(String ability) {
		return ctx.computeOnClient(mc -> ((SkillScreen) mc.gui.screen()).centreOfSpare(ability)) != null;
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	private void size(int width, int height) {
		ctx.getInput().resizeWindow(width, height);
		ctx.waitTicks(4);
	}

	private void drag(Function<SkillScreen, int[]> from, Function<SkillScreen, int[]> to) {
		hover(from);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(1);
		hover(to);
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(4);
	}

	private void screen() {
		ctx.setScreen(SkillScreen::new);
		ctx.waitTicks(4);
	}

	private void closed() {
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------------------------------------ the keys themselves

	private void mappings() {
		List<String> ours = ctx.computeOnClient(mc -> Stream.of(mc.options.keyMappings).filter(key -> key.getCategory() == McuKeyMappings.CATEGORY).map(KeyMapping::getName).toList());
		check("six keys, no seventh, among " + ours, ours.stream().noneMatch(name -> name.matches("key\\.mcu\\.slot_[78]")) && ours.contains("key.mcu.slot_6"));
		check("N and J are free", ctx.computeOnClient(mc -> Stream.of(mc.options.keyMappings).filter(key -> key.getCategory() == McuKeyMappings.CATEGORY)
				.noneMatch(key -> Set.of(InputConstants.KEY_N, InputConstants.KEY_J).contains(key.getDefaultKey().getValue()))));
		// What the options file of an older version still says.
		boolean read = ctx.computeOnClient(mc -> {
			try {
				Path file = mc.gameDirectory.toPath().resolve("options.txt");
				mc.options.save();
				Files.writeString(file, Files.readString(file) + "\nkey_key.mcu.slot_7:key.keyboard.r\nkey_key.mcu.slot_8:key.keyboard.unknown\n");
				mc.options.load();
				mc.options.save();
				return !Files.readString(file).contains("slot_7");
			} catch (IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		});
		check("the keys of an older version are read without harm, then forgotten", read && Keys.PRIMARY.getDefaultKey().getName().equals(Keys.PRIMARY.saveString()));
	}

	// ------------------------------------------------------------------------------------------------ what goes there by itself

	private void alone() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, "agent");
			maxOut(p, "agent");
		});
		view(CameraType.FIRST_PERSON, 180, 5);
		refill();
		check("an agent finds stealth on the sixth key", until(40, () -> now(ActionSlot.SLOT_6).equals("stealth")));
		shot("a_agent");
		tap(Keys.SLOT_6, 5);
		check("and it works, without opening anything", test(AgentAbilities::isHidden));
		tap(Keys.SLOT_6, 5);
		server(this::reset);
	}

	// ------------------------------------------------------------------------------------------------ a suit that does more than there are keys

	private void tooMany() {
		server(p -> {
			reset(p);
			HeroPowers.grantPath(p, IronManAbilities.PATH);
			p.setAttached(McuAttachments.ARC_REACTOR, ArcReactor.NANOTECH.ordinal());
			dress(p, Phase3Suits.MARK_85);
		});
		view(CameraType.FIRST_PERSON, 180, 5);
		refill();
		check("the shield of the Mark 85 is on the sixth, its repairs take the key that is free", until(40, () -> now(ActionSlot.SLOT_6).equals("forearm_shield") && now(ActionSlot.UTILITY).equals("nano_repair")));
		cost();
		for (String code : new String[]{"fr_fr", "en_us"}) {
			language(code);
			size(1920, 1080);
			shot("b_hud_" + code);
			screen();
			check("what has no key is there: " + code, spare("lightning_collector") && !spare("nano_repair") && !spare("forearm_shield"));
			hover(s -> s.centre(ActionSlot.UTILITY));
			shot("b_keys_" + code);
			hover(s -> s.centreOfSpare("lightning_collector"));
			shot("b_spare_" + code);
			size(640, 480);
			hover(s -> s.centreOfSpare("lightning_collector"));
			shot("b_spare_" + code + "_small");
			closed();
			shot("b_hud_" + code + "_small");
		}
		size(1920, 1080);
		screen();
		drag(s -> s.centreOfSpare("lightning_collector"), s -> s.centre(ActionSlot.UTILITY));
		check("what it takes the place of is told in its turn", until(40, () -> now(ActionSlot.UTILITY).equals("lightning_collector") && spare("nano_repair")));
		drag(s -> s.centreOfSpare("nano_repair"), s -> s.centre(ActionSlot.UTILITY));
		check("dragged onto a key, it is there", now(ActionSlot.UTILITY).equals("nano_repair") && !spare("nano_repair"));
		check("and the other way round", spare("lightning_collector"));
		hover(s -> s.centreOfSpare("lightning_collector"));
		tap(Keys.SLOT_5, 4);
		check("pointed at, a key takes it", now(ActionSlot.SLOT_5).equals("lightning_collector"));
		check("what a tree has is taken from there, and is not told twice", !spare("suit_call"));
		shot("c_given");
		click(s -> s.centre(ActionSlot.SLOT_5), InputConstants.MOUSE_BUTTON_RIGHT);
		check("a right click gives the key back", until(40, () -> now(ActionSlot.SLOT_5).equals("suit_call") && spare("lightning_collector")));
		drag(s -> s.centre("suit_call"), s -> s.centre(ActionSlot.PRIMARY));
		check("dragged from the tree onto a key, it is there", until(40, () -> now(ActionSlot.PRIMARY).equals("suit_call")));
		click(s -> s.centre(ActionSlot.PRIMARY), InputConstants.MOUSE_BUTTON_RIGHT);
		check("and gives it back", until(40, () -> now(ActionSlot.SLOT_5).equals("suit_call")));
		closed();
		server(p -> {
			for (var piece : com.mcumod.core.suit.SuitPiece.values()) p.getItemBySlot(com.mcumod.phases.phase1.block.ArmorGantryBlockEntity.slotOf(piece)).setDamageValue(200);
		});
		tap(Keys.UTILITY, 6);
		check("pressed, it mends the suit", test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getDamageValue() < 200));

		server(p -> dress(p, com.mcumod.phases.phase1.item.Phase1Suits.MARK_III));
		check("in a suit that has none, the key does not pretend: " + now(ActionSlot.UTILITY), until(40, () -> !now(ActionSlot.UTILITY).equals("nano_repair") && now(ActionSlot.SLOT_6).equals("flares")));
		check("the choice is kept", test(p -> HeroPowers.progress(p).assigned(ActionSlot.UTILITY).equals("mcu:nano_repair")));
		server(p -> dress(p, Phase3Suits.MARK_85));
		check("and is there again with the first one", until(40, () -> now(ActionSlot.UTILITY).equals("nano_repair")));
	}

	/** What the panel of the keys looks up for each picture, in the suit that offers the most, once the game has warmed up; then a press. Only told: other games may be running. */
	private void cost() {
		double[] cost = ctx.computeOnClient(mc -> {
			double[] best = {Double.MAX_VALUE, Double.MAX_VALUE};
			for (int round = 0; round < 12; round++) {
				long from = System.nanoTime();
				for (int i = 0; i < 500; i++) com.mcumod.client.hud.HeroHud.shown(mc.player);
				best[0] = Math.min(best[0], (System.nanoTime() - from) / 500e6);
				from = System.nanoTime();
				for (int i = 0; i < 500; i++) McuCore.INPUT_ROUTER.resolve(new PlayerCaster(mc.player), ActionSlot.ULTIMATE);
				best[1] = Math.min(best[1], (System.nanoTime() - from) / 500e6);
			}
			return best;
		});
		com.mcumod.McuMod.LOGGER.info("[check] note: the keys cost {} ms a picture, {} ms a press", "%.4f".formatted(cost[0]), "%.4f".formatted(cost[1]));
	}

	/** A game that was changed asks for what is no key. */
	private void stranger() {
		HeroProgress before = sp.getServer().computeOnServer(s -> HeroPowers.progress(s.getPlayerList().getPlayers().getFirst()));
		server(p -> p.setAttached(McuAttachments.COOLDOWNS, com.mcumod.core.abilities.CooldownTracker.EMPTY));
		ctx.runOnClient(mc -> {
			for (ActionSlot place : ActionSlot.reserve()) {
				ClientPlayNetworking.send(new SkillActionPayload(SkillActionPayload.ASSIGN, "mcu:repulsor_shot", place.ordinal()));
				ClientPlayNetworking.send(new ActivateSlotPayload(place));
			}
		});
		ctx.waitTicks(10); // on purpose: nothing must happen
		check("nothing can be put where there is no key, nor pressed there", test(p -> HeroPowers.progress(p).equals(before)
				&& p.getAttachedOrCreate(McuAttachments.COOLDOWNS).equals(com.mcumod.core.abilities.CooldownTracker.EMPTY)) && !channelling());
	}

	/** No tree, but the Tesseract in hand. */
	private void human() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, HeroProgress.NEW);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Phase1Blocks.TESSERACT_ITEM));
		});
		ctx.waitTicks(10);
		boolean some = test(p -> !McuCore.INPUT_ROUTER.offers(new PlayerCaster(p)).isEmpty());
		screen();
		shot("d_human");
		String first = now(ActionSlot.SECONDARY);
		drag(s -> s.centre(ActionSlot.SECONDARY), s -> s.centre(ActionSlot.ULTIMATE));
		check("an ordinary human puts what they hold on the keys they like: " + first, some && !first.isEmpty() && until(20, () -> now(ActionSlot.ULTIMATE).equals(first)));
		closed();
		server(p -> p.getInventory().clearContent());
		ctx.waitTicks(5);
		screen();
		shot("d_nobody");
		closed();
	}

	// ------------------------------------------------------------------------------------------------ the saves of those who had eight

	private void old(String path, String... loadout) {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(path));
			maxOut(p, path);
			HeroProgress all = HeroPowers.progress(p);
			p.setAttached(McuAttachments.HERO_PROGRESS, new HeroProgress(all.xp(), all.ranks(), List.of(loadout)));
		});
		ctx.waitTicks(5);
		SAID.clear();
	}

	private List<String> told() {
		String mark = ctx.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable("message.mcu.five_keys", "", "").getString().substring(0, 20));
		return SAID.stream().filter(line -> line.startsWith(mark)).toList();
	}

	private void joins() {
		server(FiveKeys::joined);
		ctx.waitTicks(5);
	}

	private void openedAgain() {
		check("told on the way in: " + told(), until(100, () -> told().size() == 1) && told().getFirst().contains("K"));
		shot("e_told");
		check("nothing is left where there is no key", test(p -> ActionSlot.reserve().stream().allMatch(place -> HeroPowers.progress(p).assigned(place).isEmpty())));
		SAID.clear();
		joins();
		check("once", told().isEmpty());

		old("soldier", "", "", "", "", "", "", "", "mcu:soldier_charge");
		joins();
		check("what finds a free key moves there without a word", told().isEmpty() && test(p -> ActionSlot.keys().stream().anyMatch(key -> HeroPowers.progress(p).assigned(key).equals("mcu:soldier_charge"))));

		old("mystic");
		joins();
		check("whoever had chosen nothing hears nothing", told().isEmpty());

		old("mystic", "", "", "", "", "", "", "mcu:astral_form", "");
		language("fr_fr");
		joins();
		check("in French too: " + told(), told().size() == 1);
		shot("e_told_fr");
		language("en_us");
	}
}
