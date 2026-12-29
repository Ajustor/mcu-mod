package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A strength of redstone from 0 to 15, set with the mouse or the arrows, and written at its right. */
final class Bar extends AbstractWidget {

	static final int TALL = 12;
	/** For the number. */
	private static final int NUMBER = 16;

	private final Pane pane;
	private final IntSupplier value;
	private final IntConsumer set;
	int color;

	/** @param width with the number */
	Bar(Pane pane, int width, Component name, IntSupplier value, IntConsumer set) {
		super(0, 0, width, TALL, name);
		this.pane = pane;
		this.value = value;
		this.set = set;
	}

	void place(int x, int y) {
		setX(x);
		setY(y);
	}

	private int bar() {
		return width - NUMBER;
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return super.isMouseOver(mouseX, mouseY) && pane.contains(mouseX, mouseY);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubled) {
		set.accept(DeviceRows.level(event.x(), getX(), bar()));
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dx, double dy) {
		onClick(event, false);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!isActive() || !event.isLeft() && !event.isRight()) return false;
		set.accept(Math.clamp(value.getAsInt() + (event.isRight() ? 1 : -1), 0, RelaySignal.FULL));
		return true;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Font font = Minecraft.getInstance().font;
		boolean lit = isHovered() || isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
		int level = value.getAsInt(), x = getX(), y = getY() + 1, tall = TALL - 2;
		for (int i = 0; i < RelaySignal.FULL; i++) {
			int from = x + bar() * i / RelaySignal.FULL, to = x + bar() * (i + 1) / RelaySignal.FULL - 1;
			g.fill(from, y, to, y + tall, i < level ? color : lit ? Sheet.HOVER : Sheet.WELL);
			g.fill(from, y + tall - 1, to, y + tall, i < level ? color : Sheet.EDGE);
		}
		String number = String.valueOf(level);
		g.text(font, number, x + width - font.width(number), y + 1, lit ? Sheet.WHITE : Sheet.INK, false);
		handleCursor(g);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
