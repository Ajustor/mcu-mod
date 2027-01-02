package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase3.item.Phase3Items;
import com.mcumod.phases.phase3.nidavellir.CrucibleMenu;
import com.mcumod.phases.phase3.nidavellir.StarCrucibleBlockEntity;
import com.mcumod.phases.phase3.nidavellir.StarForge.Work;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The metal on the left, and on the right the three weapons it may become, with what each still wants. */
public class CrucibleScreen extends MachineScreen<CrucibleMenu> {

	private static final int STAR = 0xFFFFB45A, READY = 0xFF8FD694, ROWS_X = 104, ROWS_Y = 22, ROW = 26;
	private static final ItemStack URU = new ItemStack(Phase3Items.URU_INGOT);
	private final List<Work<Item>> works = StarCrucibleBlockEntity.FORGE.all();

	public CrucibleScreen(CrucibleMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, CrucibleMenu.INVENTORY_Y, STAR);
	}

	private static Map.Entry<Item, Integer> rest(Work<Item> work) {
		return work.cost().entrySet().stream().filter(part -> part.getKey() != Phase3Items.URU_INGOT).findFirst().orElseThrow();
	}

	/** One after the other, what may go with the uru. */
	@Override
	protected ItemStack wanted(int place) {
		if (place == CrucibleMenu.METAL) return URU;
		return new ItemStack(rest(works.get((int) (Util.getMillis() / 1200 % works.size()))).getKey());
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		List<Work<Item>> possible = StarCrucibleBlockEntity.FORGE.possible(menu.contents());
		Work<Item> ready = StarCrucibleBlockEntity.FORGE.ready(menu.contents());
		for (int i = 0; i < works.size(); i++) {
			int x = leftPos + ROWS_X, y = topPos + ROWS_Y + i * ROW;
			Work<Item> work = works.get(i);
			g.fill(x - 3, y - 3, x + 67, y + 19, Sheet.WELL);
			g.outline(x - 3, y - 3, 70, 22, work == ready ? STAR : possible.contains(work) ? Sheet.EDGE : Sheet.FAINT);
			g.fakeItem(new ItemStack(work.result().get()), x, y);
			g.fakeItem(new ItemStack(rest(work).getKey()), x + 26, y);
		}
		bar(g, leftPos + 20, topPos + 70, 72, menu.percent() / 100.0, STAR);
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		Map<Item, Integer> contents = menu.contents();
		List<Work<Item>> possible = StarCrucibleBlockEntity.FORGE.possible(contents);
		Work<Item> ready = StarCrucibleBlockEntity.FORGE.ready(contents);
		g.nextStratum();
		for (int i = 0; i < works.size(); i++) {
			Work<Item> work = works.get(i);
			int y = ROWS_Y + i * ROW;
			if (!possible.contains(work)) g.fill(ROWS_X - 2, y - 2, ROWS_X + 66, y + 18, 0xB00B1219);
			else count(g, ROWS_X + 46, y + 4, contents.getOrDefault(rest(work).getKey(), 0), rest(work).getValue());
		}
		count(g, 20, 55, contents.getOrDefault(Phase3Items.URU_INGOT, 0), 5);
		String said = menu.percent() > 0 ? "melts" : ready != null ? "ready" : "missing";
		Sheet.paragraph(g, font, Component.translatable("screen.mcu.crucible." + said, menu.percent()), 8, 82, 88, 30, ready != null ? Sheet.WHITE : Sheet.SOFT);
	}

	private void count(GuiGraphicsExtractor g, int x, int y, int there, int wanted) {
		g.text(font, there + "/" + wanted, x, y, there >= wanted ? READY : Sheet.REFUSED, false);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		int x = mouseX - leftPos - ROWS_X, y = mouseY - topPos - ROWS_Y;
		if (x < 0 || x >= 64 || y < 0 || y >= ROW * works.size() || y % ROW >= 16) return;
		Work<Item> work = works.get(y / ROW);
		g.setTooltipForNextFrame(font, new ItemStack(x < 21 ? work.result().get() : rest(work).getKey()).getHoverName(), mouseX, mouseY);
	}
}
