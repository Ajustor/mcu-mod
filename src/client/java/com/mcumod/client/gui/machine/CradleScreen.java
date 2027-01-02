package com.mcumod.client.gui.machine;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.synth.CradleBlock;
import com.mcumod.phases.phase2.synth.CradleMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Who lies in the cradle, and every way there is to wake them. */
public class CradleScreen extends MachineScreen<CradleMenu> {

	private static final int GOLD = 0xFFFFCF5A, WAYS_X = 92, WAYS_Y = 30;

	public CradleScreen(CradleMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, CradleMenu.INVENTORY_Y, GOLD);
	}

	@Override
	protected ItemStack wanted(int place) {
		if (place == CradleMenu.STONE) return menu.content() == CradleBlock.ULTRON ? ItemStack.EMPTY : new ItemStack(Phase2Items.MIND_STONE);
		return new ItemStack(Util.getMillis() / 2000 % 2 == 0 ? Phase2Items.VIBRANIUM_BODY : Phase2Items.ULTRON_BODY);
	}

	/** Used on the cradle itself; the rod stands for lightning. */
	private List<Item> ways() {
		return switch (menu.content()) {
			case CradleBlock.BODY -> List.of(Phase2Items.NEURAL_LINK, Phase1Items.ARC_REACTOR);
			case CradleBlock.STONE -> List.of(Phase2Items.NEURAL_LINK, Items.LIGHTNING_ROD.weathering().unaffected());
			case CradleBlock.ULTRON -> List.of(Phase1Items.ARC_REACTOR);
			default -> List.of();
		};
	}

	@Override
	protected void drawing(GuiGraphicsExtractor g) {
		List<Item> ways = ways();
		for (int i = 0; i < ways.size(); i++) {
			int x = leftPos + WAYS_X + i * 26, y = topPos + WAYS_Y;
			g.fill(x - 3, y - 3, x + 19, y + 19, Sheet.WELL);
			g.outline(x - 3, y - 3, 22, 22, GOLD);
			g.fakeItem(new ItemStack(ways.get(i)), x, y);
		}
	}

	@Override
	protected void words(GuiGraphicsExtractor g) {
		Sheet.paragraph(g, font, Component.translatable("message.mcu.cradle_" + menu.content()), 8, 58, 160, 48, Sheet.INK);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		super.extractTooltip(g, mouseX, mouseY);
		List<Item> ways = ways();
		int x = mouseX - leftPos - WAYS_X, y = mouseY - topPos - WAYS_Y;
		if (x >= 0 && y >= 0 && y < 16 && x / 26 < ways.size() && x % 26 < 16) g.setTooltipForNextFrame(font, new ItemStack(ways.get(x / 26)).getHoverName(), mouseX, mouseY);
	}
}
