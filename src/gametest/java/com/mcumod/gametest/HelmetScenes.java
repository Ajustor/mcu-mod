package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.compat.voicechat.HelmetVoicesClient;
import com.mcumod.client.hud.HelmetHud;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.ReactorCells;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mcumod.phases.stark.platform.FloorItem;
import com.mcumod.phases.stark.platform.FloorPlan;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** What is read in the helmet and on the glasses, and the reactor that fills up on its own terms. */
final class HelmetScenes extends HeroScenes {

	HelmetScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int ground) {
		super(ctx, sp, ground);
	}

	void play() {
		command("gamerule spawn_mobs false");
		command("gamerule advance_time false");
		command("time set noon");
		command("difficulty normal");
		command("gamemode survival @a");
		if ("fr".equals(Played.part())) { // the pictures for French readers, and whether the words fit
			language("fr_fr");
			helmet();
			glasses();
			language("en_us");
			McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
			return;
		}
		reactor();
		helmet();
		first();
		glasses();
		McuMod.LOGGER.info("[check] finished, {} failure(s)", failures);
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	private float energy() {
		float[] out = new float[1];
		server(p -> out[0] = p.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY));
		return out[0];
	}

	private void empty() {
		server(p -> p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 0)));
	}

	/** What comes back in five seconds. */
	private float gain() {
		empty();
		ctx.waitTicks(100);
		return energy();
	}

	private void reactor() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
			p.setAttached(McuAttachments.REACTOR_CELLS, ReactorCells.NONE);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(10);
		float free = gain();
		check("fills up fast without a suit (" + free + ")", free > 130 && free < 170);
		for (Item cell : new Item[]{Phase3Items.REACTOR_STORE, Phase3Items.REACTOR_COIL, Phase3Items.REACTOR_TRICKLE}) {
			server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(cell, 4)));
			ctx.waitTicks(5);
			for (int i = 0; i < 4; i++) {
				ctx.getInput().pressKey(o -> o.keyUse);
				ctx.waitTicks(8);
			}
			check("three of them go in, the fourth stays", test(p -> p.getMainHandItem().getCount() == 1));
		}
		shot("a_cells");
		check("all of them count", test(p -> p.getAttachedOrElse(McuAttachments.REACTOR_CELLS, ReactorCells.NONE).equals(new ReactorCells(3, 3, 3))));
		float better = gain();
		check("faster with the coils (" + better + ")", better > free * 2.2);
		server(p -> {
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			dress(p, Phase1Suits.MARK_III);
		});
		ctx.waitTicks(10);
		float worn = gain();
		check("faster still in a suit with the generators (" + worn + ")", worn > 190 && worn < 225);
		server(p -> p.setAttached(McuAttachments.REACTOR_CELLS, ReactorCells.NONE));
		float bare = gain();
		check("a minute for all of it without them (" + bare + ")", bare > 75 && bare < 92);
	}

	private boolean gauges() {
		return ctx.computeOnClient(mc -> Assistants.available(mc.player));
	}

	private void helmet() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
			maxOut(p, HeroProfile.IRON_MAN);
			dress(p, Phase1Suits.MARK_III);
			ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST), boots = p.getItemBySlot(EquipmentSlot.FEET);
			chest.setDamageValue(chest.getMaxDamage() * 6 / 10);
			boots.setDamageValue(boots.getMaxDamage() * 9 / 10);
			fill(p);
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		command("execute at @p run summon husk ~ ~ ~-7 {NoAI:1b,Silent:1b}");
		command("execute at @p run summon husk ~6 ~ ~ {NoAI:1b,Silent:1b}");
		command("execute at @p run summon husk ~-3 ~ ~12 {NoAI:1b,Silent:1b}");
		command("execute at @p run summon cow ~3 ~ ~-9 {NoAI:1b,Silent:1b}");
		ctx.waitTicks(20);
		check("three threats, not the cow (" + HelmetHud.threats() + ")", HelmetHud.threats() == 3);
		check("the one ahead is looked at", ctx.computeOnClient(mc -> HelmetHud.target() != null));
		check("gauges in the helmet", gauges());
		shot("b_helmet");
		check("nothing is used up at rest", HelmetHud.autonomy() == -1);
		crowded();

		command("kill @e[type=husk]");
		tap(Keys.JUMP, 2);
		tap(Keys.JUMP, 2);
		ctx.getInput().holdKey(o -> o.keyJump);
		ctx.waitTicks(20);
		ctx.getInput().releaseKey(o -> o.keyJump);
		ctx.getInput().holdKey(o -> o.keyUp);
		ctx.waitTicks(60);
		check("flying", test(p -> p.getAbilities().flying));
		int left = HelmetHud.autonomy();
		check("time left in the air (" + left + " s)", left > 400 && left < 1000);
		shot("c_flight");
		wide("c_full");
		ctx.getInput().releaseKey(o -> o.keyUp);
		server(p -> {
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		ctx.waitTicks(60);

		check("the helmet was still closed", !test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		server(p -> check("it opens", com.mcumod.phases.phase1.ability.SuitTraits.toggleHelmet(p) && p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		ctx.waitTicks(10);
		if (gauges()) McuMod.LOGGER.info("[check] still closed here; open on the server: {}", test(p -> p.getAttachedOrElse(McuAttachments.HELMET_OPEN, false)));
		check("no gauges with the helmet open", !gauges());
		shot("d_open");
	}

	/** The Mark I, out of a cave: a box of iron on the head, with nobody in it but its wearer. Its front lifts, the rest stays on. */
	private void first() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
			dress(p, Phase1Suits.MARK_I);
			p.setAttached(McuAttachments.RESOURCES, p.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.ARC_ENERGY, 600));
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		command("execute at @p run summon husk ~ ~ ~-7 {NoAI:1b,Silent:1b}");
		ctx.waitTicks(60); // on purpose: a visor would have come on by then, and seen the husk
		check("the Mark I is on, and shut", test(p -> SuitTraits.isFaceShut(p)));
		check("there is nothing to read in it, and nobody to talk to", !gauges() && HelmetHud.threats() == 0 && ctx.computeOnClient(mc -> HelmetHud.target() == null && !Assistants.available(mc.player))
				&& test(p -> !Assistants.available(p)));
		check("nor does it change a voice", ctx.computeOnClient(mc -> HelmetVoicesClient.closed(mc.player) == null));
		shot("g_mark1");
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		check("smart glasses work in there as anywhere", until(40, () -> gauges() && HelmetHud.threats() == 1));
		ctx.waitTicks(15);
		shot("h_mark1_glasses");
		server(p -> Gear.set(p, GearSlot.FACE, ItemStack.EMPTY));
		command("kill @e[type=husk]");
		ctx.waitTicks(10);
		tap(Keys.HELMET, 5);
		shot("i_mark1_lifting");
		check("opened with the same key as the others", until(20, () -> test(p -> !SuitTraits.isFaceShut(p))));
		ctx.waitTicks(20);
		shot("i_mark1_open");
		ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(5);
		shot("j_mark1_inventory");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.waitTicks(10);
		shot("k_mark1_open");
		tap(Keys.HELMET, 30);
		shot("k_mark1_shut");
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}

	/** Everything that may be on the screen at once, as large as it gets. */
	private void crowded() {
		int before = ctx.computeOnClient(mc -> mc.options.guiScale().get());
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
			com.mcumod.client.assistant.AssistantHud.show("JARVIS", "Three hostiles, sir. The nearest is six blocks away, straight ahead.");
		});
		command("bossbar add mcu:one \"Red Skull\"");
		command("bossbar set mcu:one players @a");
		command("bossbar set mcu:one value 60");
		server(p -> com.mcumod.core.alert.Alerts.send(p, new com.mcumod.core.alert.Alert(net.minecraft.network.chat.Component.literal("Chitauri invasion"),
				net.minecraft.network.chat.Component.literal("A portal is opening above the tower"), com.mcumod.core.alert.Alert.HOSTILE, net.minecraft.sounds.SoundEvents.BELL_BLOCK, 100)));
		ctx.waitTicks(25);
		shot("b_crowded");
		command("bossbar remove mcu:one");
		ctx.waitTicks(100);
		shot("b_large");
		ctx.runOnClient(mc -> com.mcumod.client.assistant.AssistantHud.clear());
		wide("b_full");
		ctx.runOnClient(mc -> {
			com.mcumod.client.assistant.AssistantHud.clear();
			mc.options.guiScale().set(before);
			mc.resizeGui();
		});
		ctx.waitTicks(5);
	}

	/** As on a real screen. */
	private void wide(String name) {
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.waitTicks(4);
		shot(name);
		ctx.getInput().resizeWindow(854, 480);
		ctx.waitTicks(4);
	}

	private void glasses() {
		server(p -> {
			reset(p);
			p.setAttached(McuAttachments.HERO_PROFILE, HeroProfile.NONE.with(HeroProfile.IRON_MAN));
			fill(p);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece)));
			pieces.getFirst().setDamageValue(pieces.getFirst().getMaxDamage() / 4);
			ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
			bracelets.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			Gear.set(p, GearSlot.WRISTS, bracelets);
			var at = p.blockPosition().offset(5, -1, -4);
			FloorItem.set(FloorPlan.PLATFORM, p.level(), at, Direction.SOUTH);
			if (p.level().getBlockEntity(at) instanceof SuitPlatformBlockEntity platform) {
				for (SuitPiece piece : SuitPiece.values()) platform.hang(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_II, piece)));
			}
		});
		view(CameraType.FIRST_PERSON, 180, 0);
		ctx.waitTicks(60);
		check("nothing without them", !gauges() && ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SUIT_REPORT, SuitReport.NONE).suits().isEmpty()));
		server(p -> Gear.set(p, GearSlot.FACE, new ItemStack(Phase1Items.piece(Phase3Suits.SMART_GLASSES, SuitPiece.HELMET))));
		ctx.waitTicks(60);
		check("gauges on the glasses", gauges());
		List<SuitReport.Entry> suits = ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SUIT_REPORT, SuitReport.NONE).suits());
		check("both suits are found: " + suits, suits.size() == 2 && suits.getFirst().suit().equals("mark7") && suits.getFirst().state() == 75
				&& suits.get(1).suit().equals("mark2") && suits.get(1).place() == SuitReport.Place.PLATFORM && suits.get(1).pieces() == 4);
		shot("e_glasses");
		check("seen on the face", ctx.computeOnClient(mc -> mc.player.getAttachedOrElse(McuAttachments.SPECTACLED, false)));
		view(CameraType.THIRD_PERSON_FRONT, 180, 0);
		ctx.runOnClient(mc -> mc.options.fov().set(30));
		ctx.waitTicks(15);
		shot("f_face");
		ctx.runOnClient(mc -> mc.options.fov().set(70));
	}
}
