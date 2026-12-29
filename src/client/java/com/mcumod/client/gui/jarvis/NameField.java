package com.mcumod.client.gui.jarvis;

import com.mcumod.client.assistant.voice.NameCheck;
import com.mcumod.client.assistant.voice.NameCheck.State;
import com.mcumod.client.assistant.voice.NameCheck.Verdict;
import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.jarvis.DeviceNames;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A name to write, and under it whether the assistant can hear it said. */
public final class NameField {

	/** What says so: replaced where there are no ears. */
	public static Function<String, Verdict> judge = NameCheck::of;

	private static final int UNDER = 30, KEY = 84;
	/** With what is under it. */
	static final int HEIGHT = Field.TALL + 2 + UNDER;
	/** Ticks before what may change by itself is asked again. */
	private static final int AGAIN = 10;

	final Field field;
	/** Fills the field with a name it can hear, when there is one. */
	final Key instead;
	private final int width;
	private String judged;
	private Verdict verdict;
	private int wait;

	/** @param width of all of it; side: what is left free at the right of the field */
	NameField(Pane pane, int width, int side, Runnable enter) {
		this.width = width;
		field = new Field(pane, width - side, DeviceNames.LENGTH, Component.translatable("screen.mcu.jarvis_name"), enter);
		instead = new Key(KEY, 14, Component.empty(), this::fill).in(pane);
		instead.visible = false;
	}

	String text() {
		return field.getValue();
	}

	void text(String text) {
		if (!field.getValue().equals(text)) field.setValue(text);
	}

	private void fill() {
		if (verdict != null && verdict.instead() != null) text(verdict.instead());
	}

	void tick() {
		String name = DeviceNames.clean(text());
		boolean same = name.equals(judged);
		if (same && (verdict == null || verdict.state() != State.READING && verdict.state() != State.NO_MODEL || --wait > 0)) return;
		wait = AGAIN;
		judged = name;
		verdict = name.isEmpty() ? null : judge.apply(name);
		instead.visible = verdict != null && verdict.instead() != null && !verdict.instead().equals(name);
		if (instead.visible) instead.setMessage(Component.translatable("screen.mcu.jarvis_instead", verdict.instead()));
	}

	void place(int x, int y) {
		field.place(x, y);
		instead.place(x + width - KEY, y + Field.TALL + 3);
	}

	void draw(GuiGraphicsExtractor g, String assistant, int mouseX, int mouseY, float delta) {
		field.extractRenderState(g, mouseX, mouseY, delta);
		instead.extractRenderState(g, mouseX, mouseY, delta);
		if (verdict == null) return;
		Font font = Minecraft.getInstance().font;
		Component words = switch (verdict.state()) {
			case HEARD -> Component.translatable("screen.mcu.jarvis_heard", assistant);
			case UNHEARD -> Component.translatable("screen.mcu.jarvis_unheard", assistant, verdict.unknown().isEmpty() ? judged : String.join(", ", verdict.unknown()));
			case TAKEN -> Component.translatable("screen.mcu.jarvis_taken", assistant);
			case NO_MODEL -> Component.translatable("screen.mcu.jarvis_no_ears");
			case READING -> Component.translatable("screen.mcu.jarvis_reading");
		};
		int color = switch (verdict.state()) {
			case HEARD -> JarvisPage.GREEN;
			case UNHEARD, TAKEN -> JarvisServerScreen.AMBER;
			case NO_MODEL, READING -> Sheet.SOFT;
		};
		Sheet.paragraph(g, font, words, field.getX() - 5, field.getY() + Field.TALL, width - (instead.visible ? KEY + 6 : 0), UNDER, color);
	}
}
