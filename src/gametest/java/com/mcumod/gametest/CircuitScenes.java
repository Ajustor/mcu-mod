package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkItems;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;

/** The three circuits and a chestplate of each level, made with the mouse on a crafting table; then all of them in a bag. */
final class CircuitScenes extends HeroScenes {

	private static final int RESULT = 0, GRID = 1, BAG = 10;

	private CircuitScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			int ground = sp.getServer().computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
			CircuitScenes scenes = new CircuitScenes(ctx, sp, ground);
			scenes.table();
			scenes.bag();
			McuMod.LOGGER.info("[check] finished, {} failure(s)", scenes.failures);
		}
	}

	private void table() {
		command("gamerule spawn_mobs false");
		command("time set noon");
		command("gamemode survival @a");
		command("setblock 60 " + y + " -2 minecraft:crafting_table");
		Item red = Items.DYE.pick(DyeColor.RED), alloy = Phase1Items.GOLD_TITANIUM_INGOT, emitter = Phase1Items.REPULSOR_EMITTER, vibranium = Phase1Items.VIBRANIUM_INGOT, plate = Items.DIAMOND_CHESTPLATE;
		// Not one circuit among them, and just enough of what only circuits take.
		give(new ItemStack(Items.COPPER_INGOT, 4), new ItemStack(Items.REDSTONE, 4), new ItemStack(Items.QUARTZ, 4), new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.COMPARATOR, 3),
				new ItemStack(Items.DIAMOND, 5), new ItemStack(vibranium, 3), new ItemStack(alloy, 8), new ItemStack(emitter, 4), new ItemStack(red, 3), new ItemStack(plate), new ItemStack(plate));
		view(CameraType.FIRST_PERSON, 180, 29);
		ctx.getInput().pressKey(options -> options.keyUse);
		check("the table opens", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof CraftingScreen)));

		for (int i = 1; i <= 4; i++) craft(StarkItems.CIRCUIT, 2 * i, Items.COPPER_INGOT, Items.REDSTONE, Items.QUARTZ);
		for (int i = 1; i <= 3; i++) craft(StarkItems.ADVANCED_CIRCUIT, i, StarkItems.CIRCUIT, StarkItems.CIRCUIT, null, Items.GOLD_INGOT, Items.COMPARATOR);
		craft(StarkItems.STARK_CIRCUIT, 1, null, Items.DIAMOND, null, StarkItems.ADVANCED_CIRCUIT, vibranium, StarkItems.ADVANCED_CIRCUIT);
		check("two simple ones, an advanced one and one of Stark's are left", counts(2, 1, 1));

		craft(Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.CHEST), 1, alloy, null, alloy, alloy, emitter, alloy, StarkItems.CIRCUIT, alloy, red);
		check("one simple circuit in the Mark III", counts(1, 1, 1));
		craft(Phase1Items.piece(Phase2Suits.MARK_43, SuitPiece.CHEST), 1, red, alloy, red, StarkItems.ADVANCED_CIRCUIT, plate, Items.DIAMOND, alloy, emitter, alloy);
		check("one advanced circuit in the Mark 43", counts(1, 0, 1));
		craft(Phase1Items.piece(Phase3Suits.MARK_50, SuitPiece.CHEST), 1, vibranium, Items.DIAMOND, vibranium, emitter, plate, emitter, Items.DIAMOND, StarkItems.STARK_CIRCUIT, Items.DIAMOND);
		check("one of Stark's in the Mark 50", counts(1, 0, 0));
		check("and everything else went in: " + left(), left().isEmpty());
		ctx.getInput().pressKey(options -> options.keyInventory);
		check("the table closes", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
	}

	/** Beside what they are most often next to, one of each then many. */
	private void bag() {
		give(new ItemStack(StarkItems.CIRCUIT), new ItemStack(StarkItems.ADVANCED_CIRCUIT), new ItemStack(StarkItems.STARK_CIRCUIT), new ItemStack(Phase1Items.REPULSOR_EMITTER),
				new ItemStack(Phase1Items.PALLADIUM_INGOT), new ItemStack(Phase1Items.VIBRANIUM_INGOT), new ItemStack(Items.COMPARATOR), new ItemStack(Phase3Items.ENERGY_CONDENSER), new ItemStack(StarkItems.NEW_ELEMENT),
				new ItemStack(StarkItems.CIRCUIT, 64), new ItemStack(StarkItems.ADVANCED_CIRCUIT, 16), new ItemStack(StarkItems.STARK_CIRCUIT, 5));
		ctx.getInput().pressKey(options -> options.keyInventory);
		check("the bag opens", until(60, () -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen)));
		check("each has a name of its own", StarkItems.circuits().stream().map(item -> ctx.computeOnClient(mc -> new ItemStack(item).getHoverName().getString()))
				.filter(name -> !name.contains("mcu.")).distinct().count() == 3);
		shot("20_icons");
	}

	// ------------------------------------------------------------------------------------------------ tools

	/** Those and nothing else, on both sides. */
	private void give(ItemStack... stacks) {
		server(p -> {
			p.getInventory().clearContent();
			for (int i = 0; i < stacks.length; i++) p.getInventory().setItem(i, stacks[i].copy());
		});
		until(60, () -> ctx.computeOnClient(mc -> mc.player.getInventory().getItem(stacks.length - 1).is(stacks[stacks.length - 1].getItem())));
	}

	/** By hand: each ingredient taken from the bag, one left in each of its cells, and the result put away. @param total how many of them there are then */
	private void craft(Item result, int total, Item... cells) {
		for (Item item : new LinkedHashSet<>(java.util.Arrays.stream(cells).filter(Objects::nonNull).toList())) {
			int from = find(slot -> slot.is(item));
			if (from < 0) {
				check("there is some " + item + " for " + result, false);
				return;
			}
			click(from, InputConstants.MOUSE_BUTTON_LEFT);
			until(40, () -> carries(item));
			for (int i = 0; i < cells.length; i++) {
				if (cells[i] != item) continue;
				int cell = GRID + i;
				click(cell, InputConstants.MOUSE_BUTTON_RIGHT);
				until(40, () -> at(cell, item));
			}
			if (!carries(null)) click(from, InputConstants.MOUSE_BUTTON_LEFT);
			until(40, () -> carries(null));
		}
		boolean made = until(60, () -> at(RESULT, result));
		if (total == 1) shot("10_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result).getPath());
		check("the table makes " + result, made);
		if (!made) return;
		click(RESULT, InputConstants.MOUSE_BUTTON_LEFT);
		until(40, () -> carries(result));
		int same = find(slot -> slot.is(result)), to = same >= 0 ? same : find(ItemStack::isEmpty);
		click(to, InputConstants.MOUSE_BUTTON_LEFT);
		check(total + " of them now", until(60, () -> carries(null) && test(p -> p.getInventory().countItem(result) == total)));
	}

	private boolean counts(int simple, int advanced, int stark) {
		return test(p -> p.getInventory().countItem(StarkItems.CIRCUIT) == simple && p.getInventory().countItem(StarkItems.ADVANCED_CIRCUIT) == advanced && p.getInventory().countItem(StarkItems.STARK_CIRCUIT) == stark);
	}

	/** What is in the bag besides the circuits and the suits. */
	private List<String> left() {
		return sp.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getInventory().getNonEquipmentItems().stream()
				.filter(stack -> !stack.isEmpty() && !StarkItems.circuits().contains(stack.getItem()) && !(stack.getItem() instanceof com.mcumod.phases.phase1.item.MarkSuitPieceItem))
				.map(ItemStack::toString).toList());
	}

	private int find(Predicate<ItemStack> which) {
		return ctx.computeOnClient(mc -> {
			for (Slot slot : mc.player.containerMenu.slots) if (slot.index >= BAG && which.test(slot.getItem())) return slot.index;
			return -1;
		});
	}

	private boolean at(int slot, Item item) {
		return ctx.computeOnClient(mc -> mc.player.containerMenu.getSlot(slot).getItem().is(item));
	}

	/** @param item null for nothing at all */
	private boolean carries(Item item) {
		return ctx.computeOnClient(mc -> item == null ? mc.player.containerMenu.getCarried().isEmpty() : mc.player.containerMenu.getCarried().is(item));
	}

	private void click(int index, int button) {
		double[] at = ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			Slot slot = screen.getMenu().slots.get(index);
			double scale = mc.getWindow().getGuiScale();
			return new double[]{(field(screen, "leftPos") + slot.x + 8) * scale, (field(screen, "topPos") + slot.y + 8) * scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(1);
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(1);
	}

	/** The recipe book pushes the table aside: only the screen knows where it is. */
	private static int field(Object screen, String name) {
		try {
			var field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
