package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ParticleAcceleratorBlockEntity;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.stark.menu.AcceleratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The ring fills with light as the beam goes on. */
public class AcceleratorScreen extends MachineScreen<AcceleratorMenu> {

	private static final int BEAM = 0xFF7FD8FF, DOTS = 72;
	private static final ItemStack VIBRANIUM = new ItemStack(Phase1Items.VIBRANIUM_INGOT), DIAMOND = new ItemStack(Items.DIAMOND), ELEMENT = new ItemStack(StarkItems.NEW_ELEMENT);

	public AcceleratorScreen(AcceleratorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, AcceleratorMenu.INVENTORY_Y, BEAM);
	}

	@Override
	protected ItemStack wanted(int place) {
		return place == ParticleAcceleratorBlockEntity.VIBRANIUM ? VIBRANIUM : place == ParticleAcceleratorBlockEntity.ELEMENT ? ELEMENT : DIAMOND;
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		int x = leftPos + 54, y = topPos + 61;
		boolean done = menu.state() == AcceleratorMenu.State.DONE;
		for (int i = 0; i < DOTS; i++) {
			double a = Math.PI * 2 * i / DOTS - Math.PI / 2;
			int px = x + (int) Math.round(Math.cos(a) * 26), py = y + (int) Math.round(Math.sin(a) * 26);
			g.fill(px - 1, py - 1, px + 1, py + 1, done || i * 100 < menu.percent() * DOTS ? BEAM : Sheet.FAINT);
		}
		bar(g, leftPos + 92, topPos + 58, 32, done ? 1 : menu.percent() / 100.0, BEAM);
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		AcceleratorMenu.State state = menu.state();
		boolean wrong = state == AcceleratorMenu.State.NO_CURRENT || state == AcceleratorMenu.State.HELD;
		Component said = Component.translatable("screen.mcu.accelerator." + state.name().toLowerCase(java.util.Locale.ROOT));
		Sheet.paragraph(g, font, said, 92, 78, 78, 30, wrong ? Sheet.REFUSED : Sheet.INK);
		g.text(font, (state == AcceleratorMenu.State.DONE ? 100 : menu.percent()) + " %", 92, 45, state == AcceleratorMenu.State.WORKS ? Sheet.WHITE : Sheet.SOFT, false);
		if (menu.rate() > 0) g.text(font, Component.translatable("screen.mcu.rate", menu.rate()), 92, 30, Sheet.SOFT, false);
	}
}
