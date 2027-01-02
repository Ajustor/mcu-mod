package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.menu.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The sheet all machines share: their places, with a shade of what goes there, and the inventory below. */
public abstract class MachineScreen<T extends MachineMenu> extends AbstractContainerScreen<T> {

	protected final int accent;
	private final int inventoryY;

	protected MachineScreen(T menu, Inventory inventory, Component title, int inventoryY, int accent) {
		super(menu, inventory, title, 176, inventoryY + 82);
		this.inventoryY = inventoryY;
		this.accent = accent;
	}

	/** What goes in that place, or nothing. */
	protected abstract ItemStack wanted(int place);

	/** Under the places. */
	protected void drawing(GuiGraphicsExtractor g) {
	}

	protected abstract void words(GuiGraphicsExtractor g);

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		Sheet.sheet(g, leftPos, topPos, imageWidth, imageHeight, 6);
		drawing(g);
		for (Slot slot : menu.slots) {
			int x = leftPos + slot.x, y = topPos + slot.y;
			boolean ours = slot instanceof MachineMenu.Place;
			g.fill(x - 1, y - 1, x + 17, y + 17, Sheet.WELL);
			g.outline(x - 1, y - 1, 18, 18, ours ? slot.hasItem() ? accent : Sheet.EDGE : Sheet.FAINT);
			if (ours && !slot.hasItem() && !wanted(slot.index).isEmpty()) g.fakeItem(wanted(slot.index), x, y);
		}
		g.nextStratum();
		for (Slot slot : menu.slots) {
			if (slot instanceof MachineMenu.Place && !slot.hasItem()) g.fill(leftPos + slot.x, topPos + slot.y, leftPos + slot.x + 16, topPos + slot.y + 16, 0xB00B1219);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		g.text(font, title, 8, 7, accent, false);
		g.text(font, playerInventoryTitle, 8, inventoryY - 11, Sheet.SOFT, false);
		words(g);
	}

	/** Its name, for whoever does not know the shade. */
	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		if (hoveredSlot instanceof MachineMenu.Place && !hoveredSlot.hasItem() && menu.getCarried().isEmpty() && !wanted(hoveredSlot.index).isEmpty()) {
			g.setTooltipForNextFrame(font, wanted(hoveredSlot.index).getHoverName(), mouseX, mouseY);
		}
	}

	protected void bar(GuiGraphicsExtractor g, int x, int y, int w, double part, int color) {
		g.fill(x, y, x + w, y + 6, Sheet.WELL);
		g.fill(x, y, x + (int) Math.round(w * Math.clamp(part, 0, 1)), y + 6, color);
		g.outline(x, y, w, 6, Sheet.EDGE);
	}
}
