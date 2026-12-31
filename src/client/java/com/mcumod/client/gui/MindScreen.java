package com.mcumod.client.gui;

import com.mcumod.assistant.mind.MindAddress;
import com.mcumod.assistant.mind.MindClient;
import com.mcumod.assistant.mind.MindClient.Message;
import com.mcumod.assistant.mind.MindClient.MindException;
import com.mcumod.client.assistant.mind.MindKey;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The language model a player lets their assistant think with: where it is, which one, and a try. Nothing goes there before it is turned on or tried. */
public class MindScreen extends Screen {

	private static final int WIDTH = 304, HEIGHT = 208, ROW = 21, TALL = 16, FIELDS = 74, SMALL = 74;
	private static final String OLLAMA = "http://localhost:11434/v1", STUDIO = "http://localhost:1234/v1";

	private final Screen parent;
	private final ClientSettings settings = ClientSettings.get();
	private final ClientSettings.Mind mind = settings.mind();
	private EditBox address, model, key;
	private Sheet.Press on, choose, test;
	private List<String> models = List.of();
	private Component verdict = Component.empty();
	private boolean good, busy;
	/** Counts what was asked: an answer to something else is of no use. */
	private int asked;

	public MindScreen(Screen parent) {
		super(Component.translatable("settings.mcu.mind"));
		this.parent = parent;
	}

	private int left() {
		return (width - WIDTH) / 2;
	}

	private int top() {
		return Math.max(2, (height - HEIGHT) / 2);
	}

	private int row(int i) {
		return top() + 28 + i * ROW;
	}

	@Override
	protected void init() {
		int x = left() + FIELDS, wide = WIDTH - FIELDS - 10, most = wide - SMALL - 4, side = x + most + 4, half = (wide - 4) / 2;
		on = addRenderableWidget(new Sheet.Press(x, row(0), wide, TALL, Component.empty(), 0, b -> {
			mind.on = !mind.on;
			settings.save();
			refresh();
		}));
		addRenderableWidget(new Sheet.Press(x, row(1), half, TALL, Component.literal("Ollama"), 0, b -> preset(OLLAMA)));
		addRenderableWidget(new Sheet.Press(x + half + 4, row(1), half, TALL, Component.literal("LM Studio"), 0, b -> preset(STUDIO)));
		address = field(address, x, row(2), wide, 200, mind.address, "mind_address");
		address.setHint(Component.literal(OLLAMA).withColor(Sheet.SOFT));
		address.setResponder(value -> {
			mind.address = value.strip();
			models = List.of();
			refresh();
		});
		model = field(model, x, row(3), most, 120, mind.model, "mind_model");
		model.setResponder(value -> {
			mind.model = value.strip();
			refresh();
		});
		choose = addRenderableWidget(new Sheet.Press(side, row(3), SMALL, TALL, Component.translatable("settings.mcu.mind_models"), 0, b -> models()));
		key = field(key, x, row(4), wide, 400, MindKey.get(), "mind_key");
		key.setHint(Component.translatable("settings.mcu.mind_key_none").withColor(Sheet.SOFT));
		key.addFormatter((text, from) -> net.minecraft.util.FormattedCharSequence.forward("•".repeat(text.length()), net.minecraft.network.chat.Style.EMPTY));
		key.setResponder(value -> refresh());
		test = addRenderableWidget(new Sheet.Press(x, row(5), wide, TALL, Component.translatable("settings.mcu.mind_test"), settings.assistant.color, b -> test()));
		refresh();
	}

	private EditBox field(EditBox before, int x, int y, int wide, int most, String value, String name) {
		EditBox box = new EditBox(font, x + 5, y + 4, wide - 10, 10, Component.translatable("settings.mcu." + name));
		box.setBordered(false);
		box.setMaxLength(most);
		box.setValue(before == null ? value : before.getValue());
		return addRenderableWidget(box);
	}

	private void preset(String where) {
		address.setValue(where);
		models();
	}

	private interface Question {
		Component ask(MindClient client) throws MindException, InterruptedException;
	}

	/** On a thread of its own: the screen never waits. */
	private void ask(Question question) {
		int now = ++asked;
		busy = true;
		good = true;
		verdict = Component.translatable("settings.mcu.mind_asking");
		String at = mind.address, secret = key.getValue(), which = mind.model;
		refresh();
		Thread.ofVirtual().name("MCU conversation test").start(() -> {
			Component said;
			boolean well = false;
			try {
				said = question.ask(new MindClient(at, secret, which));
				well = true;
			} catch (MindException e) {
				said = Component.translatable("settings.mcu.mind_fault." + e.fault.name().toLowerCase(Locale.ROOT));
				if (!e.detail.isEmpty()) said = said.copy().append(" (" + e.detail + ")");
			} catch (InterruptedException e) {
				return;
			}
			Component told = said;
			boolean fine = well;
			Minecraft.getInstance().execute(() -> {
				if (now != asked) return;
				busy = false;
				good = fine;
				verdict = told;
				refresh();
			});
		});
	}

	/** The next one each time, once they are known. */
	private void models() {
		if (!models.isEmpty()) {
			model.setValue(models.get((models.indexOf(mind.model) + 1) % models.size()));
			return;
		}
		ask(client -> {
			List<String> found = client.models();
			if (found.isEmpty()) return Component.translatable("settings.mcu.mind_models_none");
			Minecraft.getInstance().execute(() -> {
				models = found;
				if (!found.contains(mind.model)) model.setValue(found.getFirst());
			});
			return Component.translatable("settings.mcu.mind_models_found", found.size());
		});
	}

	private void test() {
		boolean french = ModLanguage.french();
		ask(client -> Component.translatable("settings.mcu.mind_works", client.ask(List.of(new Message("system", "You are " + settings.name() + ", the assistant of Iron Man. Answer in " + (french ? "French" : "English") + ", in one short sentence."),
				new Message("user", french ? "Es-tu là ?" : "Are you there?"))).words()));
	}

	/** What came of the last try. */
	public Component verdict() {
		return verdict;
	}

	private void refresh() {
		boolean whole = MindAddress.base(mind.address) != null;
		on.setMessage(Component.translatable(mind.on ? "settings.mcu.mind_on" : "settings.mcu.mind_off"));
		on.color = mind.on ? settings.assistant.color : 0;
		choose.active = whole && !busy;
		test.active = whole && !busy && !mind.model.isBlank();
		test.color = test.active ? settings.assistant.color : 0;
		test.ink = test.active ? Sheet.INK : Sheet.SOFT;
		choose.ink = choose.active ? Sheet.INK : Sheet.SOFT;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int x = left() + 10, fields = left() + FIELDS, wide = WIDTH - FIELDS - 10;
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		Sheet.title(g, font, title, x, top() + 7, WIDTH - 40, settings.assistant.color);
		String[] rows = {"mind_state", "mind_preset", "mind_address", "mind_model", "mind_key"};
		for (int i = 0; i < rows.length; i++) g.text(font, Component.translatable("settings.mcu." + rows[i]), x, row(i) + 4, Sheet.INK, false);
		box(g, address, fields, row(2), wide);
		box(g, model, fields, row(3), wide - SMALL - 4);
		box(g, key, fields, row(4), wide);
		Sheet.paragraph(g, font, verdict, x, row(6), WIDTH - 20, 20, good ? Sheet.INK : Sheet.REFUSED);
		String base = MindAddress.base(mind.address);
		Sheet.paragraph(g, font, Component.translatable(base != null && !MindAddress.isLocal(base) ? "settings.mcu.mind_privacy_far" : "settings.mcu.mind_privacy"), x, row(7) + 4, WIDTH - 20, 30, Sheet.SOFT);
	}

	private void box(GuiGraphicsExtractor g, EditBox field, int x, int y, int w) {
		g.fill(x, y, x + w, y + TALL, Sheet.WELL);
		g.outline(x, y, w, TALL, field.isFocused() ? Sheet.WHITE : Sheet.EDGE);
	}

	@Override
	public void removed() {
		asked++;
		MindKey.set(key.getValue());
		settings.save();
	}

	@Override
	public void onClose() {
		minecraft.setScreenAndShow(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
