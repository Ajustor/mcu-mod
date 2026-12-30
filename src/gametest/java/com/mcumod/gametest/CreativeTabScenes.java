package com.mcumod.gametest;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.McuTabs;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The two tabs of the mod in the creative inventory, in both languages. {@link com.mcumod.phases.McuTabs} says what is where. */
final class CreativeTabScenes extends HydraFights {

	private static final boolean CREATE = FabricLoader.getInstance().isModLoaded("create");
	private static final int WIDE = 9, HIGH = 5;

	private CreativeTabScenes(ClientGameTestContext ctx, TestSingleplayerContext sp, int y) {
		super(ctx, sp, y);
	}

	static void play(ClientGameTestContext ctx) {
		twice(ctx, CreativeTabScenes::new, CreativeTabScenes::tabs, null);
	}

	private void tabs() {
		command("gamemode creative @a");
		check("creative", until(() -> ctx.computeOnClient(mc -> mc.player.isCreative())));
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false)); // out of the pictures
		ctx.getInput().resizeWindow(1708, 960); // the pictures: as narrow, twice as sharp
		open();
		everything();
		elsewhere();
		tab(McuTabs.HEROES_TAB, "MCU: Heroes", Phase1Items.piece(Phase1Suits.MARK_III, SuitPiece.HELMET), McuTabs.HEROES.size() + 1, "en_heroes");
		tab(McuTabs.WORLD_TAB, "MCU: World", Phase1Blocks.TESSERACT_ITEM, McuTabs.WORLD.size() - (CREATE ? 0 : 1), "en_world");
		check("the full gauntlet closes the heroes", stacks(McuTabs.HEROES_TAB).getLast().is(Phase2Items.INFINITY_GAUNTLET)
				&& ItemStack.isSameItemSameComponents(stacks(McuTabs.HEROES_TAB).getLast(), InfinityGauntletItem.complete()));
		search();
		close();

		language("fr_fr");
		open();
		tab(McuTabs.HEROES_TAB, "MCU : héros", null, McuTabs.HEROES.size() + 1, "fr_heroes");
		tab(McuTabs.WORLD_TAB, "MCU : monde", null, McuTabs.WORLD.size() - (CREATE ? 0 : 1), "fr_world");
		close();
		language("en_us");
		ctx.getInput().resizeWindow(854, 480);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private boolean until(BooleanSupplier what) {
		for (int i = 0; i < 200; i++) {
			if (what.getAsBoolean()) return true;
			ctx.waitTick();
		}
		return what.getAsBoolean();
	}

	private void language(String code) {
		var loading = ctx.computeOnClient(mc -> {
			mc.getLanguageManager().setSelected(code);
			return mc.reloadResourcePacks();
		});
		ctx.waitFor(mc -> loading.isDone() && mc.gui.overlay() == null, 1200);
	}

	private void open() {
		ctx.getInput().setCursorPos(2, 2); // over nothing
		tap(Keys.INVENTORY, 1);
		check("the creative inventory opens", until(() -> ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreativeModeInventoryScreen)));
		check("the tabs are filled", until(() -> !stacks(McuTabs.HEROES_TAB).isEmpty() && !stacks(McuTabs.WORLD_TAB).isEmpty()));
	}

	private void close() {
		ctx.setScreen(() -> null);
		check("closed", until(() -> ctx.computeOnClient(mc -> mc.gui.screen() == null)));
	}

	private static CreativeModeTab get(ResourceKey<CreativeModeTab> key) {
		return BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(key);
	}

	private List<ItemStack> stacks(ResourceKey<CreativeModeTab> key) {
		return ctx.computeOnClient(mc -> List.copyOf(get(key).getDisplayItems()));
	}

	private static boolean ours(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(McuMod.MOD_ID);
	}

	private boolean select(CreativeModeTab tab) {
		return ctx.computeOnClient(mc -> {
			var screen = (FabricCreativeModeInventoryScreen) mc.gui.screen();
			screen.switchToPage(screen.getPage(tab));
			screen.setSelectedTab(tab);
			return screen.getSelectedTab() == tab;
		});
	}

	/** What the screen lists, below what is scrolled to as well. */
	private List<ItemStack> listed() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreativeModeInventoryScreen screen ? List.copyOf(screen.getMenu().items) : List.of());
	}

	private ItemStack firstShown() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreativeModeInventoryScreen screen ? screen.getMenu().getSlot(0).getItem() : ItemStack.EMPTY);
	}

	// ------------------------------------------------------------------------------------------------ what is where

	/** Of the items the game really has, what no file says. */
	private void everything() {
		Set<Item> heroes = stacks(McuTabs.HEROES_TAB).stream().map(ItemStack::getItem).collect(Collectors.toSet()), world = stacks(McuTabs.WORLD_TAB).stream().map(ItemStack::getItem).collect(Collectors.toSet());
		Set<String> lost = new TreeSet<>(), twice = new TreeSet<>();
		for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
			if (!id.getNamespace().equals(McuMod.MOD_ID)) continue;
			Item item = BuiltInRegistries.ITEM.getValue(id);
			int places = (heroes.contains(item) ? 1 : 0) + (world.contains(item) ? 1 : 0) + (McuTabs.LEFT_OUT.containsKey(id.getPath()) ? 1 : 0);
			if (places == 0) lost.add(id.getPath());
			if (places > 1) twice.add(id.getPath());
		}
		check("every item has its place, but " + lost, lost.isEmpty());
		check("and only one, but " + twice, twice.isEmpty());
		Set<String> unknown = new TreeSet<>(McuTabs.LEFT_OUT.keySet());
		unknown.removeIf(id -> BuiltInRegistries.ITEM.containsKey(McuMod.id(id)));
		check("nothing is left out that is not there, but " + unknown, unknown.isEmpty());
		check("the Arc Motor is there with Create, and only then", CREATE == world.stream().anyMatch(item -> BuiltInRegistries.ITEM.getKey(item).equals(McuMod.id("arc_motor"))));
	}

	/** The tabs of the game are left as they were. */
	private void elsewhere() {
		Set<CreativeModeTab> own = Set.of(get(McuTabs.HEROES_TAB), get(McuTabs.WORLD_TAB));
		List<String> strays = ctx.computeOnClient(mc -> CreativeModeTabs.allTabs().stream().filter(tab -> !own.contains(tab) && tab.getType() == CreativeModeTab.Type.CATEGORY)
				.flatMap(tab -> tab.getDisplayItems().stream().filter(CreativeTabScenes::ours).map(stack -> tab.getDisplayName().getString() + ": " + stack)).toList());
		check("the other tabs are filled too", ctx.computeOnClient(mc -> !get(CreativeModeTabs.COMBAT).getDisplayItems().isEmpty()));
		check("nothing of ours in the other tabs, but " + strays, strays.isEmpty());
	}

	/** @param icon null when it was looked at already */
	private void tab(ResourceKey<CreativeModeTab> key, String title, Item icon, int count, String picture) {
		check(title + ": it opens", select(get(key)));
		check(title + ": so it is called", ctx.computeOnClient(mc -> get(key).getDisplayName().getString().equals(title)));
		check(title + ": the title fits", ctx.computeOnClient(mc -> mc.font.width(get(key).getDisplayName()) < 9 * 18));
		if (icon != null) check(title + ": its icon", ctx.computeOnClient(mc -> get(key).getIconItem().is(icon)));
		List<ItemStack> stacks = stacks(key), listed = listed();
		check(title + ": " + listed.size() + " things of " + count, listed.size() == count && stacks.size() == count);
		List<ItemStack> twice = new ArrayList<>();
		for (int i = 0; i < listed.size(); i++) for (int j = 0; j < i; j++) if (ItemStack.isSameItemSameComponents(listed.get(i), listed.get(j))) twice.add(listed.get(i));
		check(title + ": none twice, but " + twice, twice.isEmpty());
		check(title + ": all of the mod", listed.stream().allMatch(CreativeTabScenes::ours));
		Set<String> names = new HashSet<>(ctx.computeOnClient(mc -> listed.stream().map(stack -> stack.getHoverName().getString()).filter(name -> name.contains(".mcu.")).toList()));
		check(title + ": all have a name, but " + names, names.isEmpty());

		int last = (count + WIDE - 1) / WIDE - HIGH;
		for (int row = 0, page = 1; ; page++) {
			int at = row * WIDE;
			check(title + ": page " + page, until(() -> ItemStack.isSameItemSameComponents(firstShown(), listed.get(at))));
			shot(picture + "_" + page);
			int next = Math.min(last, row + HIGH);
			if (next == row) return;
			for (; row < next; row++) {
				ctx.getInput().scroll(-1);
				ctx.waitTick();
			}
		}
	}

	private void search() {
		check("the search opens", select(CreativeModeTabs.searchTab()));
		for (String[] one : new String[][]{{"mjolnir", "mjolnir"}, {"pod station", "pod_station"}, {"flawed serum", "flawed_serum"}}) {
			ctx.runOnClient(mc -> ((FabricCreativeModeInventoryScreen) mc.gui.screen()).setSelectedTab(CreativeModeTabs.getDefaultTab()));
			select(CreativeModeTabs.searchTab()); // the box is empty again
			ctx.getInput().typeChars(one[0]);
			check("the search finds " + one[0], until(() -> listed().size() < 20 && listed().stream().anyMatch(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(McuMod.id(one[1])))));
		}
		shot("en_search");
	}
}
