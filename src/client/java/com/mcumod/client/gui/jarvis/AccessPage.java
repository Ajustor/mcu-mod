package com.mcumod.client.gui.jarvis;

import com.mcumod.client.gui.Sheet;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Act;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.View;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

/** Whose the server is, who may command the base, and who is in it. */
final class AccessPage extends JarvisPage {

	private static final int ROW = 13, LIST = 14, SHOWN = 5, ADD = 78, UNDER = LIST + SHOWN * ROW + 5, CHOICE = UNDER + 40;

	private final Pane pane = new Pane();
	private final Map<String, Key> crosses = new HashMap<>();
	private final List<Key> assistants = new ArrayList<>();
	private final Field name;
	private final Key add;
	/** What was in the field when somebody was asked for; null once the server has answered. */
	private String asked;

	AccessPage(JarvisServerScreen screen) {
		super(screen);
		name = new Field(null, WIDTH - ADD - 6, 16, Component.translatable("screen.mcu.dome_name"), this::invite);
		name.setResponder(text -> suggest());
		add = new Key(ADD, Field.TALL, Component.translatable("screen.mcu.dome_add"), this::invite);
		int wide = (WIDTH - 6 * (JarvisRules.ASSISTANTS.size() - 1)) / JarvisRules.ASSISTANTS.size();
		for (String id : JarvisRules.ASSISTANTS) assistants.add(new Key(wide, 16, Component.literal(JarvisServerScreen.name(id)), () -> screen.ask(Act.ASSISTANT, id)));
	}

	@Override
	Component title() {
		return Component.translatable("screen.mcu.jarvis_access");
	}

	private List<Friend> friends() {
		return screen.view().friends();
	}

	/** What was typed, up to the end of the name of somebody who is there. */
	private String completed(String text) {
		var connection = Minecraft.getInstance().getConnection();
		if (text.isEmpty() || connection == null) return text;
		return connection.getOnlinePlayers().stream().map(info -> info.getProfile().name())
				.filter(one -> one.regionMatches(true, 0, text, 0, text.length()) && !one.equals(screen.view().owner()) && friends().stream().noneMatch(friend -> friend.name().equals(one)))
				.sorted().findFirst().map(one -> text + one.substring(text.length())).orElse(text);
	}

	private void suggest() {
		name.setSuggestion(completed(name.getValue()).substring(name.getValue().length()));
	}

	private void invite() {
		if (name.getValue().isBlank()) return;
		asked = name.getValue();
		screen.ask(Act.INVITE, completed(asked.strip()));
	}

	@Override
	void told(View now) {
		if (asked != null && now.answer().isPresent()) {
			// Refused, or more was typed since: it stays.
			if (now.answer().get().isDone() && name.getValue().equals(asked)) name.setValue("");
			asked = null;
		}
		suggest();
		crosses.keySet().removeIf(one -> now.friends().stream().noneMatch(friend -> friend.name().equals(one)));
		for (Friend friend : now.friends()) {
			crosses.computeIfAbsent(friend.name(), one -> new Key(ROW, ROW - 1, Component.translatable("screen.mcu.jarvis_dismiss", one), () -> screen.ask(Act.DISMISS, one)).in(pane)
					.look((g, key, lit) -> Pictogram.CROSS.draw(g, key.getX(), key.getY(), key.getWidth(), key.getHeight(), lit ? Sheet.REFUSED : Sheet.SOFT)));
		}
	}

	@Override
	void arrange() {
		pane.place(x, y + LIST, WIDTH, SHOWN * ROW);
		pane.content(friends().size() * ROW);
		if (!screen.manages()) return;
		for (Friend friend : friends()) screen.take(crosses.get(friend.name()));
		name.place(x, y + UNDER);
		screen.take(name);
		add.place(x + WIDTH - ADD, y + UNDER);
		screen.take(add);
		for (int i = 0; i < assistants.size(); i++) {
			assistants.get(i).place(x + i * (assistants.get(i).getWidth() + 6), y + CHOICE);
			screen.take(assistants.get(i));
		}
		place();
	}

	private void place() {
		for (int i = 0; i < friends().size(); i++) crosses.get(friends().get(i).name()).place(pane.x() + WIDTH - 20, pane.screen(i * ROW));
	}

	@Override
	void wheel(double mouseX, double mouseY, double down) {
		if (pane.contains(mouseX, mouseY)) pane.by(down);
	}

	@Override
	void focused(GuiEventListener widget) {
		for (int i = 0; i < friends().size(); i++) if (crosses.get(friends().get(i).name()) == widget) pane.reveal(i * ROW, ROW);
	}

	@Override
	void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		boolean manage = screen.manages();
		line(g, Component.translatable("screen.mcu.jarvis_owner", screen.view().owner()), x + 4, y + 2, WIDTH - 8, Sheet.INK, mouseX, mouseY);
		open(g, pane);
		place();
		if (friends().isEmpty()) g.text(font, Component.translatable("screen.mcu.dome_nobody"), x + 10, pane.y() + 2, Sheet.SOFT, false);
		for (int i = 0; i < friends().size(); i++) {
			int at = pane.screen(i * ROW);
			if (at + ROW <= pane.y() || at >= pane.y() + pane.height()) continue;
			if (pane.contains(mouseX, mouseY) && mouseY >= at && mouseY < at + ROW) g.fill(x, at, x + WIDTH - 6, at + ROW - 1, Sheet.HOVER);
			g.text(font, friends().get(i).name(), x + 10, at + 2, Sheet.INK, false);
			if (manage) crosses.get(friends().get(i).name()).extractRenderState(g, mouseX, mouseY, delta);
		}
		close(g, pane);
		if (manage) {
			name.extractRenderState(g, mouseX, mouseY, delta);
			add.extractRenderState(g, mouseX, mouseY, delta);
			g.text(font, Component.translatable("screen.mcu.jarvis_assistant"), x + 4, y + CHOICE - 11, Sheet.SOFT, false);
			for (int i = 0; i < assistants.size(); i++) {
				assistants.get(i).color = JarvisRules.ASSISTANTS.get(i).equals(screen.view().assistant()) ? screen.accent() : 0;
				assistants.get(i).extractRenderState(g, mouseX, mouseY, delta);
			}
		}
		Sheet.paragraph(g, font, Component.translatable("screen.mcu.jarvis_rights"), x + 4, y + (manage ? CHOICE + 21 : UNDER), WIDTH - 8, 20, Sheet.SOFT);
	}
}
