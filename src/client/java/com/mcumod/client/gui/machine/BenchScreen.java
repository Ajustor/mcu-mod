package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.wakanda.block.BenchMenu;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** One thing to work on, the vibranium, a circuit if it is for a dome, and what comes of it. */
public class BenchScreen extends MachineScreen<BenchMenu> {

	private static final int WEAVE = 0xFFB79CFF, READY = 0xFF8FD694;
	private static final ItemStack PIECE = new ItemStack(Phase1Items.piece(Phase3Suits.BLACK_PANTHER, SuitPiece.CHEST)), REACTOR = new ItemStack(Phase1Items.ARC_REACTOR),
			VIBRANIUM = new ItemStack(Phase1Items.VIBRANIUM_INGOT), CIRCUIT = new ItemStack(StarkItems.STARK_CIRCUIT), DOME = new ItemStack(BaseDomes.ITEM);

	public BenchScreen(BenchMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, BenchMenu.INVENTORY_Y, WEAVE);
	}

	/** Empty, it shows both things it can do in turn. */
	private boolean dome() {
		return menu.work() == BenchMenu.Work.DOME || menu.work() == BenchMenu.Work.NONE && Util.getMillis() / 2000 % 2 == 1;
	}

	@Override
	protected ItemStack wanted(int place) {
		return switch (place) {
			case BenchMenu.SUBJECT -> dome() ? REACTOR : PIECE;
			case BenchMenu.INGOTS -> VIBRANIUM;
			case BenchMenu.CIRCUIT -> dome() ? CIRCUIT : ItemStack.EMPTY;
			default -> menu.work() == BenchMenu.Work.FULL ? ItemStack.EMPTY : dome() ? DOME : PIECE;
		};
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		int x = leftPos + 114, y = topPos + 46, color = menu.getSlot(BenchMenu.RESULT).hasItem() ? WEAVE : Sheet.EDGE;
		g.fill(x, y - 1, x + 20, y + 1, color);
		for (int i = 0; i < 5; i++) g.fill(x + 20 + i, y - 5 + i, x + 21 + i, y + 5 - i, color);
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		BenchMenu.Work work = menu.work();
		if (menu.price() > 0) count(g, 48, menu.getSlot(BenchMenu.INGOTS).getItem().getCount(), menu.price());
		if (work == BenchMenu.Work.DOME) count(g, 88, menu.getSlot(BenchMenu.CIRCUIT).getItem().getCount(), 1);
		Component said = switch (work) {
			case NONE -> Component.translatable("screen.mcu.bench.none");
			case FULL -> Component.translatable("message.mcu.bench_full");
			case WEAVE -> Component.translatable("screen.mcu.bench.weave", menu.woven() + 1, VibraniumWeave.MOST, Math.round(VibraniumWeave.MORE * 100));
			case DOME -> Component.translatable("screen.mcu.bench.dome");
		};
		Sheet.paragraph(g, font, said, 8, 74, 160, 34, work == BenchMenu.Work.FULL ? Sheet.REFUSED : work == BenchMenu.Work.NONE ? Sheet.SOFT : Sheet.INK);
	}

	private void count(GuiGraphicsExtractor g, int x, int there, int wanted) {
		g.text(font, there + "/" + wanted, x, 59, there >= wanted ? READY : Sheet.REFUSED, false);
	}
}
