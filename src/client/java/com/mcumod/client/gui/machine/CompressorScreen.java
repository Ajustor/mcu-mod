package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.space.CompressorMenu;
import com.mcumod.phases.phase3.space.Oxygen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How full each bottle is, and what the ice still gives. */
public class CompressorScreen extends MachineScreen<CompressorMenu> {

	private static final int AIR = 0xFFA6E4F2;
	private static final ItemStack BOTTLE = new ItemStack(Phase3Items.OXYGEN_TANK), ICE = new ItemStack(Items.ICE);

	public CompressorScreen(CompressorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, CompressorMenu.INVENTORY_Y, AIR);
	}

	@Override
	protected ItemStack wanted(int place) {
		return place == CompressorMenu.ICE ? ICE : BOTTLE;
	}

	private int full(int place) {
		return menu.getSlot(place).getItem().getOrDefault(Oxygen.LEFT, 0);
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		for (int i = 0; i < CompressorMenu.ICE; i++) bar(g, leftPos + 16 + i * 40, topPos + 52, 32, (double) full(i) / Oxygen.FULL, AIR);
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		boolean any = false, work = false;
		for (int i = 0; i < CompressorMenu.ICE; i++) {
			if (!menu.getSlot(i).hasItem()) continue;
			any = true;
			work |= full(i) < Oxygen.FULL;
			String part = full(i) * 100 / Oxygen.FULL + " %";
			g.text(font, part, 32 + i * 40 - font.width(part) / 2, 61, Sheet.INK, false);
		}
		int melted = menu.shown(CompressorMenu.MELTED);
		if (melted > 0) g.text(font, "+" + melted + " %", 144 - font.width("+" + melted + " %") / 2, 52, Sheet.SOFT, false);
		boolean airless = menu.shown(CompressorMenu.AIRLESS) != 0, dry = airless && melted == 0 && !menu.getSlot(CompressorMenu.ICE).hasItem(), current = menu.shown(CompressorMenu.CURRENT) != 0;
		Component said = !any ? Component.translatable("message.mcu.oxygen_empty") : !work ? Component.translatable("screen.mcu.compressor.full") : dry ? Component.translatable("message.mcu.oxygen_needs_ice")
				: !current ? Component.translatable("message.mcu.no_current") : Component.translatable(airless ? "screen.mcu.compressor.ice" : "screen.mcu.compressor.air");
		Sheet.paragraph(g, font, said, 8, 76, 160, 30, any && work && (dry || !current) ? Sheet.REFUSED : Sheet.SOFT);
	}
}
