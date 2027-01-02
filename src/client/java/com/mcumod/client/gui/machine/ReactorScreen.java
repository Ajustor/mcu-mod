package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.menu.ReactorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The reactor, its palladium, and how much of what it can give is taken. */
public class ReactorScreen extends MachineScreen<ReactorMenu> {

	private static final int ARC = 0xFF7FD8FF;
	private static final ItemStack REACTOR = new ItemStack(Phase1Items.ARC_REACTOR), PALLADIUM = new ItemStack(Phase1Items.PALLADIUM_INGOT);

	public ReactorScreen(ReactorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, ReactorMenu.INVENTORY_Y, ARC);
	}

	private boolean has(int place) {
		return menu.getSlot(place).hasItem();
	}

	@Override
	protected ItemStack wanted(int place) {
		return place == ReactorMenu.REACTOR ? REACTOR : has(ReactorMenu.REACTOR) && menu.shown(ReactorMenu.BURNS) == 0 ? ItemStack.EMPTY : PALLADIUM;
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		int most = menu.shown(ReactorMenu.MOST);
		bar(g, leftPos + 84, topPos + 46, 84, most == 0 ? 0 : (double) menu.shown(ReactorMenu.NOW) / most, ARC);
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		String unit = menu.shown(ReactorMenu.TURNS) != 0 ? "screen.mcu.reactor.turns" : "screen.mcu.reactor.current";
		boolean there = has(ReactorMenu.REACTOR), burns = menu.shown(ReactorMenu.BURNS) != 0, hungry = burns && menu.shown(ReactorMenu.MINUTES) == 0 && !has(ReactorMenu.FUEL), held = menu.shown(ReactorMenu.HELD) != 0;
		if (there) g.text(font, Component.translatable(unit, menu.shown(ReactorMenu.NOW), menu.shown(ReactorMenu.MOST)), 84, 34, Sheet.INK, false);
		Component said = !there ? Component.translatable("screen.mcu.reactor.empty") : held ? Component.translatable("screen.mcu.accelerator.held") : hungry ? Component.translatable("screen.mcu.reactor.hungry")
				: burns ? Component.translatable("screen.mcu.reactor.minutes", menu.shown(ReactorMenu.MINUTES)) : Component.translatable("screen.mcu.reactor.clean");
		Sheet.paragraph(g, font, said, 8, 66, 160, 30, there && (held || hungry) ? Sheet.REFUSED : Sheet.SOFT);
	}
}
