package com.mcumod.client.gui;

import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase3.ability.StonePouch;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

/** The wheel of the mouse over what holds Infinity Stones, as over a bundle; and the sockets in its tooltip. See {@link StonePouch}. */
public final class StonePouchMouse implements ItemSlotMouseAction {

	private final ScrollWheelHandler wheel = new ScrollWheelHandler();
	/** The menu only tells the number of the slot; it asked about the slot itself just before. */
	private Slot over;

	public static void register() {
		ClientTooltipComponentCallback.EVENT.register(data -> data instanceof StonePouch.Sockets sockets ? new Row(sockets.stones()) : null);
	}

	@Override
	public boolean matches(Slot slot) {
		over = slot;
		GauntletStones stones = StonePouch.stones(slot.getItem());
		return stones != null && !stones.isEmpty();
	}

	@Override
	public boolean onMouseScrolled(double dx, double dy, int index, ItemStack stack) {
		GauntletStones stones = StonePouch.stones(stack);
		Vector2i turned = wheel.onMouseScroll(dx, dy);
		int way = Integer.signum(turned.y == 0 ? -turned.x : turned.y);
		if (stones == null || way == 0 || over == null) return true;
		int next = StonePouch.beside(stones, -way);
		if (next == stones.selected()) return true;
		StonePouch.choose(over, next, Minecraft.getInstance().player);
		ClientPlayNetworking.send(new StonePouch.Choose(index, next));
		return true;
	}

	/** It stays chosen: it is also the one in use. */
	@Override
	public void onStopHovering(Slot slot) {
	}

	@Override
	public void onSlotClicked(Slot slot, ContainerInput input) {
	}

	private record Row(GauntletStones stones) implements ClientTooltipComponent {

		private static final int STEP = 20;

		@Override
		public int getHeight(Font font) {
			return STEP + 4;
		}

		@Override
		public int getWidth(Font font) {
			return STEP * GauntletStones.STONES;
		}

		@Override
		public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
			for (InfinityStone stone : InfinityStone.values()) {
				int i = stone.ordinal(), at = x + i * STEP;
				boolean set = stones.has(i), chosen = set && i == stones.selected();
				Sheet.well(g, at, y, STEP - 2, chosen ? Sheet.WHITE : Sheet.EDGE, set ? 0xFF000000 | stone.color : Sheet.EDGE);
				if (set) g.item(new ItemStack(stone.bare()), at + 1, y + 1);
			}
		}
	}
}
