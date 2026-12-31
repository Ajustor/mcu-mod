package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearSlot;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.levelgen.Heightmap;

/** The hero equipment, filled and used with the mouse and the keyboard. */
final class GearScenes extends HeroScenes {

	private GearScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void run(ClientGameTestContext ctx) {
		int ground;
		int failures;
		TestWorldSave save;
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			GearScenes scenes = new GearScenes(ctx, sp, ground);
			scenes.first();
			failures = scenes.failures;
			save = sp.getWorldSave();
		}
		try (TestSingleplayerContext sp = save.open()) {
			GearScenes scenes = new GearScenes(ctx, sp, ground);
			scenes.failures = failures;
			sp.getConnection().waitForChunksRender();
			ctx.waitTicks(10);
			scenes.check("still worn in a world opened again, on both sides", scenes.worn(GearSlot.NECK, Phase2Items.EYE_OF_AGAMOTTO)
					&& scenes.seen(Phase2Items.EYE_OF_AGAMOTTO) && scenes.keyOnClient());
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private static void drop(net.minecraft.server.level.ServerPlayer p, Item item) {
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) p.getInventory().setItem(i, ItemStack.EMPTY);
	}

	/** From the first one to the best, by hand then through the screen. */
	private void reactors() {
		var repulsor = com.mcumod.core.McuCore.ABILITIES.get(com.mcumod.phases.phase1.ability.IronManAbilities.REPULSOR).orElseThrow();
		float cost = sp.getServer().computeOnServer(s -> new com.mcumod.core.abilities.PlayerCaster(s.getPlayerList().getPlayers().getFirst()).adjustCost(repulsor, repulsor.cost()).amount());
		var values = com.mcumod.core.progression.ArcReactor.values();
		for (int i = 1; i < values.length; i++) {
			var reactor = values[i];
			Item item = Phase1Items.reactor(reactor), before = Phase1Items.reactor(values[i - 1]);
			server(p -> {
				p.getInventory().setSelectedSlot(0); // what their game holds
				p.getInventory().setItem(0, new ItemStack(item));
			});
			ctx.waitTicks(3);
			ctx.getInput().pressKey(options -> options.keyUse);
			ctx.waitTicks(4);
			check(reactor.id + " takes the place of the one before", soon(20, () -> test(p -> com.mcumod.core.progression.ArcReactor.of(p) == reactor
					&& p.getInventory().countItem(item) == 0 && p.getInventory().countItem(before) == 1)));
			check(reactor.id + " gives more energy and hits harder", test(p -> Math.abs(new com.mcumod.core.abilities.PlayerCaster(p).adjustCost(repulsor, repulsor.cost()).amount() - cost / reactor.output) < 0.01f
					&& Math.abs(HeroPowers.damage(p, HeroProfile.IRON_MAN, 10f) - 10f * (1f + reactor.power)) < 0.01f));
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			ctx.waitTicks(6);
			shot("61_" + reactor.id);
			ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			server(p -> drop(p, before));
		}
		server(p -> p.getInventory().add(new ItemStack(Phase1Items.ARC_REACTOR)));
		ctx.waitTicks(3);
		open();
		ctx.waitTicks(2);
		shot("62_reactor_slot");
		click(slotOf(Phase1Items.ARC_REACTOR));
		click(place(GearSlot.REACTOR));
		ctx.waitTicks(3);
		check("swapped on the screen", soon(20, () -> test(p -> com.mcumod.core.progression.ArcReactor.of(p) == values[0] && p.containerMenu.getCarried().is(Phase1Items.ARC_REACTOR_NANOTECH))));
		click(place(GearSlot.REACTOR));
		ctx.waitTicks(3);
		check("and back", soon(20, () -> test(p -> com.mcumod.core.progression.ArcReactor.of(p) == values[3] && p.containerMenu.getCarried().is(Phase1Items.ARC_REACTOR))));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		server(p -> {
			Phase1Items.reactors().forEach(item -> drop(p, item));
			p.setAttached(McuAttachments.ARC_REACTOR, 0);
		});
	}

	private void first() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		command("gamemode survival @a");
		server(p -> {
			reset(p);
			ItemStack bracelets = new ItemStack(Phase2Items.MARK_7_BRACELETS);
			List<ItemStack> pieces = new ArrayList<>();
			for (SuitPiece piece : SuitPiece.values()) pieces.add(new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, piece)));
			bracelets.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pieces));
			for (ItemStack stack : List.of(new ItemStack(Phase1Items.ARC_REACTOR), bracelets, new ItemStack(Phase2Items.SLING_RING),
					new ItemStack(Phase2Items.EYE_OF_AGAMOTTO), new ItemStack(Phase2Items.SHIELD_BADGE), new ItemStack(Phase2Items.WIDOW_BITE),
					new ItemStack(Phase2Items.GRAPPLE_GUN), new ItemStack(Phase2Items.VERONICA_BEACON), new ItemStack(net.minecraft.world.item.Items.DIRT))) {
				p.getInventory().add(stack);
			}
			p.getInventory().setSelectedSlot(8);
		});
		target(-6);
		view(CameraType.FIRST_PERSON, 180, 2);

		tap(Keys.INVENTORY, 4);
		shot("60a_button");
		check("the inventory opens", ctx.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen));
		ctx.setScreen(() -> null);
		open();
		shot("60b_empty");

		// By hand first: the ring, then everything else with shift.
		click(slotOf(Phase2Items.SLING_RING));
		click(place(GearSlot.NECK));
		ctx.waitTicks(2); // on purpose: a place takes what it is given at once
		check("the ring does not fit around the neck", !worn(GearSlot.NECK, Phase2Items.SLING_RING));
		click(place(GearSlot.FINGER));
		ctx.waitTicks(3);
		check("the ring on the finger", soon(20, () -> worn(GearSlot.FINGER, Phase2Items.SLING_RING) && test(p -> HeroPowers.has(p, "mystic"))));
		for (Item item : List.of(Phase1Items.ARC_REACTOR, Phase2Items.MARK_7_BRACELETS, Phase2Items.EYE_OF_AGAMOTTO, Phase2Items.SHIELD_BADGE,
				Phase2Items.WIDOW_BITE, Phase2Items.GRAPPLE_GUN, Phase2Items.VERONICA_BEACON, net.minecraft.world.item.Items.DIRT)) {
			shiftClick(slotOf(item));
		}
		ctx.waitTicks(4);
		shot("60c_full");
		check("all of it is worn", worn(GearSlot.NECK, Phase2Items.EYE_OF_AGAMOTTO) && worn(GearSlot.WRISTS, Phase2Items.MARK_7_BRACELETS)
				&& worn(GearSlot.BADGE, Phase2Items.SHIELD_BADGE) && worn(GearSlot.HANDS, Phase2Items.WIDOW_BITE)
				&& worn(GearSlot.BELT_1, Phase2Items.GRAPPLE_GUN) && worn(GearSlot.BELT_2, Phase2Items.VERONICA_BEACON));
		check("and left the inventory, but for the dirt", carried() == 1);
		check("the reactor is in the chest", test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN)));
		check("the badge opens its path", test(p -> HeroPowers.has(p, "agent")));
		tap(Keys.GEAR, 3);
		check("the same key closes it", ctx.computeOnClient(mc -> mc.gui.screen() == null));

		float hp = health();
		tap(Keys.PRIMARY, 25);
		check("spells with the ring on the finger", health() < hp);
		check("the eye and the bite answer too", offered("time_stop") && offered("widow_bite") && offered("grapple"));

		tap(Keys.SLOT_5, 0);
		check("the bracelets call the Mark VII from the wrists", until(300, () -> test(p -> wearsAll(p))));
		check("and are empty meanwhile", test(p -> !SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.WRISTS))));
		ctx.waitTicks(20);
		open();
		click(place(GearSlot.REACTOR));
		ctx.waitTicks(3); // on purpose: a place gives what it has at once
		check("no reactor out of a suit", test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && p.containerMenu.getCarried().isEmpty()));
		shot("60d_in_the_suit");
		ctx.setScreen(() -> null);
		server(this::fill);
		ctx.waitTicks(50);
		tap(Keys.SLOT_5, 10);
		check("and take it back", until(100, () -> test(p -> p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty()
				&& SuitCarrierItem.isLoaded(Gear.get(p, GearSlot.WRISTS)))));

		open();
		shiftClick(place(GearSlot.REACTOR));
		ctx.waitTicks(3);
		check("the reactor out again", soon(20, () -> test(p -> !HeroPowers.has(p, HeroProfile.IRON_MAN) && p.getInventory().countItem(Phase1Items.ARC_REACTOR) == 1)));
		shiftClick(slotOf(Phase1Items.ARC_REACTOR));
		ctx.waitTicks(3);
		check("and in", soon(20, () -> test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN) && p.getInventory().countItem(Phase1Items.ARC_REACTOR) == 0)));
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		reactors();

		server(p -> p.setAttached(McuAttachments.HERO_PROGRESS, HeroPowers.progress(p).assign(ActionSlot.SLOT_5, "mcu:time_stop")));
		command("gamerule keep_inventory true");
		die();
		check("kept with keep_inventory", worn(GearSlot.NECK, Phase2Items.EYE_OF_AGAMOTTO) && seen(Phase2Items.EYE_OF_AGAMOTTO));
		check("keys too", keyOnClient());
		command("gamerule keep_inventory false");
		view(CameraType.FIRST_PERSON, 180, 2);
		die();
		check("lost otherwise", test(p -> !Gear.wears(p, Phase2Items.EYE_OF_AGAMOTTO)));
		check("the client knows", !seen(Phase2Items.EYE_OF_AGAMOTTO));
		view(CameraType.FIRST_PERSON, 180, 2); // back where they died, or thereabouts
		ctx.waitTicks(30);
		check("lying where they died", soon(100, () -> test(p -> p.getInventory().countItem(Phase2Items.EYE_OF_AGAMOTTO) + p.level().getEntities(EntityTypes.ITEM, e -> true)
				.stream().filter(e -> e.getItem().is(Phase2Items.EYE_OF_AGAMOTTO)).count() == 1)));
		check("the reactor stays in the chest", test(p -> HeroPowers.has(p, HeroProfile.IRON_MAN)));
		check("and the keys where they were", keyOnClient());
		sp.getServer().runOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> true).forEach(Entity::discard));
		server(p -> Gear.set(p, GearSlot.NECK, new ItemStack(Phase2Items.EYE_OF_AGAMOTTO)));
		ctx.waitTicks(3);
	}

	// ---------------------------------------------------------------------------------------------- helpers

	private void open() {
		tap(Keys.GEAR, 5);
		check("the key of the equipment opens it", ctx.computeOnClient(mc -> mc.gui.screen() instanceof GearScreen));
	}

	private void die() {
		server(p -> p.kill(p.level()));
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.player.respawn());
		ctx.setScreen(() -> null);
		ctx.waitTicks(15);
	}

	private boolean worn(GearSlot slot, Item item) {
		return test(p -> Gear.get(p, slot).is(item));
	}

	/** By the client. */
	private boolean seen(Item item) {
		return ctx.computeOnClient(mc -> Gear.wears(mc.player, item));
	}

	private boolean keyOnClient() {
		return ctx.computeOnClient(mc -> HeroPowers.progress(mc.player).assigned(ActionSlot.SLOT_5).equals("mcu:time_stop"));
	}

	private int carried() {
		return sp.getServer().computeOnServer(s -> (int) s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream()
				.filter(i -> !i.isEmpty()).count());
	}

	private boolean offered(String ability) {
		return test(p -> com.mcumod.core.McuCore.INPUT_ROUTER.offers(new com.mcumod.core.abilities.PlayerCaster(p))
				.contains(com.mcumod.core.abilities.AbilityId.mcu(ability)));
	}

	private static boolean wearsAll(net.minecraft.server.level.ServerPlayer p) {
		for (SuitPiece piece : SuitPiece.values()) {
			if (!p.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).is(Phase1Items.piece(Phase1Suits.MARK_VII, piece))) return false;
		}
		return true;
	}

	private int place(GearSlot slot) {
		return slot.ordinal();
	}

	/** Slot of the inventory holding it. */
	private int slotOf(Item item) {
		return ctx.computeOnClient(mc -> {
			for (Slot slot : mc.player.containerMenu.slots) if (slot.index >= GearSlot.values().length && slot.getItem().is(item)) return slot.index;
			throw new AssertionError(item + " is not in the inventory");
		});
	}

	private double[] middle(int index) {
		return ctx.computeOnClient(mc -> {
			Slot slot = mc.player.containerMenu.slots.get(index);
			return new double[]{(mc.getWindow().getGuiScaledWidth() - 176) / 2 + slot.x + 8, (mc.getWindow().getGuiScaledHeight() - 190) / 2 + slot.y + 8,
					mc.getWindow().getGuiScale()};
		});
	}

	private void click(int index) {
		double[] at = middle(index);
		ctx.getInput().setCursorPos(at[0] * at[2], at[1] * at[2]);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	/** The test input never says that shift is down when it clicks: told to the screen directly. */
	private void shiftClick(int index) {
		double[] at = middle(index);
		ctx.runOnClient(mc -> {
			var event = new net.minecraft.client.input.MouseButtonEvent(at[0], at[1],
					new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT));
			mc.gui.screen().mouseClicked(event, false);
			mc.gui.screen().mouseReleased(event);
		});
		ctx.waitTicks(3);
	}
}
