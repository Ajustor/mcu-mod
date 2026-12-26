package com.mcumod.client.gui;

import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.core.network.OpenGearPayload;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.gear.GearMenu;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The hero equipment around the player, with the armour and the inventory. Empty slots show what goes there. */
public class GearScreen extends AbstractContainerScreen<GearMenu> {

	private static final int GOLD = 0xFFE4C078;

	public GearScreen(GearMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, 176, 190);
	}

	/** The screen itself, and its button above the game's own inventory. */
	public static void register() {
		MenuScreens.register(Gear.MENU, GearScreen::new);
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof InventoryScreen)) return;
			Component label = Component.translatable("screen.mcu.gear_button");
			int w = client.font.width(label) + 12;
			Screens.getWidgets(screen).add(Button.builder(label, button -> open())
					.bounds((width + 176) / 2 - w, (height - 166) / 2 - 18, w, 16).build());
		});
	}

	public static void open() {
		ClientPlayNetworking.send(OpenGearPayload.INSTANCE);
	}

	@Override
	protected void init() {
		super.init();
		Component skills = Component.translatable("screen.mcu.skills");
		int w = font.width(skills) + 10;
		addRenderableWidget(new Sheet.Press(leftPos + imageWidth - w - 10, topPos + 4, w, 14, skills, 0, button -> {
			onClose();
			minecraft.setScreenAndShow(new SkillScreen());
		}));
		Component settings = Component.translatable("screen.mcu.settings_button");
		int wide = font.width(settings) + 12;
		addRenderableWidget(new Sheet.Press(leftPos + imageWidth - wide, topPos + imageHeight + 3, wide, 14, settings, 0, button -> {
			onClose();
			minecraft.setScreenAndShow(new AssistantScreen(null));
		}));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Sheet.sheet(g, leftPos, topPos, imageWidth, imageHeight, 6);
		int x0 = leftPos + 50, y0 = topPos + GearMenu.TOP - 1, x1 = leftPos + 124, y1 = y0 + 4 * GearMenu.ROW;
		g.fill(x0, y0, x1, y1, Sheet.WELL);
		g.outline(x0, y0, x1 - x0, y1 - y0, Sheet.FAINT);
		if (minecraft.player != null) {
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0, y0, x1, y1, 30, 0.0625f, mouseX, mouseY, minecraft.player);
		}
		for (Slot slot : menu.slots) {
			int x = leftPos + slot.x, y = topPos + slot.y;
			boolean gear = slot instanceof GearMenu.Place;
			g.fill(x - 1, y - 1, x + 17, y + 17, Sheet.WELL);
			g.outline(x - 1, y - 1, 18, 18, gear ? Sheet.EDGE : Sheet.FAINT);
			if (gear && slot.hasItem()) g.fill(x - 1, y + 16, x + 17, y + 17, GOLD);
		}
		boolean ghosts = false;
		for (Slot slot : menu.slots) {
			if (!(slot instanceof GearMenu.Place place) || slot.hasItem()) continue;
			g.fakeItem(new ItemStack(place.gear.items().getFirst()), leftPos + slot.x, topPos + slot.y);
			ghosts = true;
		}
		if (!ghosts) return;
		g.nextStratum();
		for (Slot slot : menu.slots) {
			if (slot instanceof GearMenu.Place && !slot.hasItem()) g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, 0xC80B1219);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 8, 7, GOLD, false);
		g.text(font, playerInventoryTitle, 8, GearMenu.INVENTORY_Y - 11, Sheet.SOFT, false);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		if (!(hoveredSlot instanceof GearMenu.Place place) || !menu.getCarried().isEmpty()) return;
		if (hoveredSlot.hasItem()) return;
		List<Component> lines = new ArrayList<>();
		lines.add(place.gear.title());
		for (Item item : place.gear.items()) {
			lines.add(new ItemStack(item).getHoverName().copy().withStyle(ChatFormatting.GRAY));
		}
		g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (McuKeyMappings.gearKey().matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}
}
