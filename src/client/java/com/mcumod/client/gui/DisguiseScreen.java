package com.mcumod.client.gui;

import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.client.render.SynthezoidRenderer;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Whose looks Vision takes: the name of any player, completed with those who are there. The last one is there already, the others a click away. */
public class DisguiseScreen extends Screen {

	private static final int WIDTH = 240, HEIGHT = 106, ACCENT = 0xFF000000 | SynthezoidRenderer.MIND;

	private EditBox name;
	private Sheet.Press take;

	public DisguiseScreen() {
		super(Component.translatable("screen.mcu.disguise"));
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return (height - tall()) / 2;
	}

	private List<String> names() {
		return minecraft.player == null ? List.of() : Disguise.names(minecraft.player);
	}

	private int tall() {
		return names().isEmpty() ? HEIGHT : HEIGHT + 2 * 22 - (names().size() > 2 ? 0 : 22);
	}

	private Component worn() {
		return minecraft.player == null ? null : Disguise.name(minecraft.player);
	}

	@Override
	protected void init() {
		int x = left(), y = top();
		String typed = name != null ? name.getValue() : names().isEmpty() ? "" : names().getFirst();
		boolean opens = name == null;
		name = new EditBox(font, x + 15, y + 51, 122, 10, Component.translatable("screen.mcu.disguise_name"));
		name.setBordered(false);
		name.setMaxLength(Disguise.MAX_NAME);
		name.setHint(Component.translatable("screen.mcu.disguise_name").withStyle(ChatFormatting.GRAY));
		take = new Sheet.Press(x + WIDTH - 88, y + 46, 78, 18, Component.translatable("screen.mcu.disguise_take"), ACCENT, b -> take());
		name.setResponder(text -> {
			name.setSuggestion(completed(text).substring(text.length()));
			take.active = Disguise.isName(text.strip());
			take.color = take.active ? ACCENT : 0;
		});
		name.setValue(typed);
		take.active = Disguise.isName(typed.strip());
		take.color = take.active ? ACCENT : 0;
		addRenderableWidget(name);
		addRenderableWidget(take);
		if (worn() != null) addRenderableWidget(new Sheet.Press(x + WIDTH - 88, y + 24, 78, 18, Component.translatable("screen.mcu.disguise_drop"), 0, b -> ask("")));
		for (int i = 0; i < names().size(); i++) {
			String one = names().get(i);
			addRenderableWidget(new Sheet.Press(x + 10 + i % 2 * 112, y + 100 + i / 2 * 22, 108, 18, Component.literal(one), 0, b -> ask(one)));
		}
		setInitialFocus(name);
		// What is typed takes its place.
		if (opens) {
			name.moveCursorToEnd(false);
			name.setHighlightPos(0);
		}
	}

	public String typed() {
		return name.getValue();
	}

	/** What was typed, up to the end of the name of somebody who is there. */
	private String completed(String text) {
		if (text.isEmpty() || minecraft.getConnection() == null || minecraft.player == null) return text;
		String own = minecraft.player.getGameProfile().name();
		return minecraft.getConnection().getOnlinePlayers().stream().map(info -> info.getProfile().name())
				.filter(one -> one.regionMatches(true, 0, text, 0, text.length()) && !one.equals(own))
				.sorted().findFirst().map(one -> text + one.substring(text.length())).orElse(text);
	}

	private void take() {
		String whole = completed(name.getValue().strip());
		if (Disguise.isName(whole)) ask(whole);
	}

	private void ask(String who) {
		ClientPlayNetworking.send(new Disguise.Wish(who));
		onClose();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left(), y = top();
		Sheet.sheet(g, x, y, WIDTH, tall());
		Sheet.title(g, font, title, x + 10, y + 7, WIDTH - 40, ACCENT);
		Component worn = worn();
		if (worn != null) g.text(font, Component.translatable("screen.mcu.disguise_worn", worn), x + 10, y + 30, Sheet.INK);
		g.fill(x + 10, y + 46, x + 142, y + 64, Sheet.WELL);
		g.outline(x + 10, y + 46, 132, 18, name.isFocused() ? Sheet.WHITE : Sheet.EDGE);
		Sheet.paragraph(g, font, Component.translatable("screen.mcu.disguise_hint"), x + 14, y + 72, WIDTH - 24, 28, Sheet.SOFT);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name.isFocused() && event.isConfirmation()) {
			take();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void tick() {
		if (minecraft.player == null || !minecraft.player.isAlive()) onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
