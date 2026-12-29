package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** A line to write on, in the look of a sheet. It is never made again while the screen is open: what is in it stays. */
final class Field extends EditBox {

	static final int TALL = 16;

	private final Runnable enter;
	/** The list it is in; null for none. */
	private final Pane pane;

	Field(Pane pane, int width, int most, Component hint, Runnable enter) {
		super(Minecraft.getInstance().font, 0, 0, width - 10, 10, hint);
		this.pane = pane;
		this.enter = enter;
		setBordered(false);
		setMaxLength(most);
		setHint(hint.copy().withStyle(ChatFormatting.GRAY));
	}

	/** With its frame around. */
	void place(int x, int y) {
		if (getX() != x + 5) setX(x + 5);
		if (getY() != y + 4) setY(y + 4);
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return isActive() && mouseX >= getX() - 5 && mouseX < getRight() + 5 && mouseY >= getY() - 4 && mouseY < getY() - 4 + TALL && (pane == null || pane.contains(mouseX, mouseY));
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (isFocused() && event.isConfirmation()) {
			enter.run();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		int x = getX() - 5, y = getY() - 4;
		g.fill(x, y, x + getWidth() + 10, y + TALL, Sheet.WELL);
		g.outline(x, y, getWidth() + 10, TALL, isFocused() ? Sheet.WHITE : Sheet.EDGE);
		super.extractWidgetRenderState(g, mouseX, mouseY, delta);
	}
}
