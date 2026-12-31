package com.mcumod.client.gui;

import com.mcumod.client.assistant.mind.Mind;
import com.mcumod.client.assistant.Assistant;
import com.mcumod.client.assistant.voice.Dictionary;
import com.mcumod.client.assistant.voice.Listener;
import com.mcumod.client.assistant.voice.ListeningModel;
import com.mcumod.client.assistant.voice.OsVoice;
import com.mcumod.client.assistant.voice.Speaker;
import com.mcumod.client.compat.voicechat.HelmetVoicesClient;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.ModLanguage;
import com.mcumod.client.gui.jarvis.PlayerNamesScreen;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The settings each player has for themselves: the language of the mod, and the assistant, its name, its voice and its ears. */
public class AssistantScreen extends Screen {

	/** One more row along with Simple Voice Chat: the others move closer, the sheet already fills the smallest window. */
	private static final int CHAT = HelmetVoicesClient.PRESENT ? 1 : 0;
	private static final int WIDTH = 304, HEIGHT = 232, ROW = 19 - 2 * CHAT, TALL = 16, FIELDS = 100, SMALL = 62;
	private static final int LISTENING = 6 + CHAT, MICROPHONE = 7 + CHAT, LEVEL = 8 + CHAT;

	private final Screen parent;
	private final ClientSettings settings = ClientSettings.get();
	private EditBox name;
	private Sheet.Press voice, listening, test, use;
	/** What came of the test of the name, and what could be listened for instead. */
	private Component verdict = Component.empty();
	private String instead;
	private boolean known;
	private List<String> microphones = List.of();

	public AssistantScreen(Screen parent) {
		super(Component.translatable("screen.mcu.settings"));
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

	private int fields() {
		return left() + FIELDS;
	}

	private ListeningModel model() {
		return ListeningModel.of(ModLanguage.french());
	}

	@Override
	protected void init() {
		int x = fields(), wide = WIDTH - FIELDS - 10, most = wide - SMALL - 4, side = x + most + 4, accent = settings.assistant.color;
		addRenderableWidget(new Sheet.Press(x, row(0), wide, TALL, settings.language.isEmpty() ? Component.translatable("settings.mcu.language_game") : ModLanguage.name(settings.language), 0, b -> {
			List<String> all = new ArrayList<>(List.of(""));
			all.addAll(ModLanguage.available());
			ModLanguage.choose(after(all, settings.language));
			verdict = Component.empty();
			rebuildWidgets();
		}));
		addRenderableWidget(new Sheet.Press(x, row(1), most, TALL, Component.literal(settings.assistant.title), accent, b -> {
			settings.assistant = Assistant.values()[(settings.assistant.ordinal() + 1) % Assistant.values().length];
			settings.save();
			verdict = Component.empty();
			name = null;
			rebuildWidgets();
		}));

		addRenderableWidget(new Sheet.Press(side, row(1), SMALL, TALL, Component.translatable("settings.mcu.mind_open"), settings.mind().on ? accent : 0, b -> minecraft.setScreenAndShow(new MindScreen(this))));

		String typed = name == null ? settings.name() : name.getValue();
		name = new EditBox(font, x + 5, row(2) + 4, most - 10, 10, Component.translatable("settings.mcu.name"));
		name.setBordered(false);
		name.setMaxLength(ClientSettings.MAX_NAME);
		name.setValue(typed);
		name.setResponder(value -> {
			String kept = value.strip().equalsIgnoreCase(settings.assistant.title) ? "" : value.strip();
			if (kept.equals(settings.own().name)) return;
			settings.own().name = kept;
			settings.own().heardAs = "";
			verdict = Component.empty();
			use.visible = false;
		});
		addRenderableWidget(name);
		addRenderableWidget(new Sheet.Press(side, row(2), SMALL, TALL, Component.translatable("settings.mcu.name_try"), 0, b -> tryName()));
		use = addRenderableWidget(new Sheet.Press(side - 40, row(3), SMALL + 40, TALL, Component.empty(), accent, b -> {
			settings.own().heardAs = instead;
			settings.save();
			verdict = Component.translatable("settings.mcu.name_heard_as", settings.name(), instead);
			known = true;
			use.visible = false;
		}));
		use.visible = false;

		voice = addRenderableWidget(new Sheet.Press(x, row(4), most, TALL, Component.empty(), 0, b -> {
			List<String> all = new ArrayList<>(List.of("", ClientSettings.NO_VOICE));
			List<OsVoice> voices = Speaker.voices();
			if (voices != null) voices.forEach(v -> all.add(v.name()));
			settings.own().voice = after(all, settings.own().voice);
			settings.save();
		}));
		addRenderableWidget(new Sheet.Press(side, row(4), SMALL, TALL, Component.translatable("settings.mcu.voice_try"), 0, b -> {
			Speaker.silence();
			Speaker.say(Component.translatable("assistant.mcu." + settings.assistant.id() + ".hello").getString());
		}));
		addRenderableWidget(new Percent(x, row(5), wide, accent, settings.volume, null, value -> settings.volume = value));

		listening = addRenderableWidget(new Sheet.Press(x, row(LISTENING), most, TALL, Component.empty(), 0, b -> {
			if (model().installed() == null) {
				model().fetch();
				settings.listening = true; // that is what it was fetched for
			} else {
				settings.listening = !settings.listening;
			}
			settings.save();
		}));
		addRenderableWidget(new Sheet.Press(side, row(LISTENING), SMALL, TALL, Component.translatable("settings.mcu.players"), 0, b -> minecraft.setScreenAndShow(new PlayerNamesScreen(this))));
		microphones = Listener.microphones();
		addRenderableWidget(new Sheet.Press(x, row(MICROPHONE), most, TALL, microphones.isEmpty() ? Component.translatable("settings.mcu.microphone_none")
				: settings.microphone.isEmpty() ? Component.translatable("settings.mcu.microphone_default") : Component.literal(settings.microphone), 0, b -> {
			if (microphones.isEmpty()) return;
			List<String> all = new ArrayList<>(List.of(""));
			all.addAll(microphones);
			settings.microphone = after(all, settings.microphone);
			settings.save();
			rebuildWidgets();
		}));
		test = addRenderableWidget(new Sheet.Press(side, row(MICROPHONE), SMALL, TALL, Component.empty(), 0, b -> Listener.test(!Listener.testing())));
		test.active = !microphones.isEmpty();
		if (CHAT > 0) {
			Percent suits = addRenderableWidget(new Percent(x, row(6), wide, accent, settings.suitVoices, Component.translatable("settings.mcu.suit_voices_off"), value -> settings.suitVoices = value));
			suits.setTooltip(Tooltip.create(Component.translatable("settings.mcu.suit_voices_hint")));
		}
		refresh();
	}

	/** The next one, the first after the last or after one that is gone. */
	private static String after(List<String> all, String now) {
		return all.get((all.indexOf(now) + 1) % all.size());
	}

	private void tryName() {
		use.visible = false;
		known = false;
		Path path = model().installed();
		if (path == null) {
			verdict = Component.translatable("settings.mcu.name_no_model");
			return;
		}
		try {
			Dictionary words = Listener.dictionary(path);
			String asked = settings.name();
			known = words.knowsAll(asked);
			instead = known ? null : words.closest(asked);
			if (known) {
				settings.own().heardAs = "";
				verdict = Component.translatable("settings.mcu.name_known", asked);
			} else if (instead == null) {
				verdict = Component.translatable("settings.mcu.name_hopeless", asked);
			} else {
				verdict = Component.translatable("settings.mcu.name_unknown", asked, instead);
				use.setMessage(Component.translatable("settings.mcu.name_use", instead));
				use.setWidth(font.width(use.getMessage()) + 12);
				use.setX(left() + WIDTH - 10 - use.getWidth());
				use.visible = true;
			}
		} catch (IOException e) {
			verdict = Component.literal(e.getMessage());
		}
	}

	@Override
	public void tick() {
		refresh();
	}

	private void refresh() {
		List<OsVoice> voices = Speaker.voices();
		String chosen = settings.own().voice;
		voice.setMessage(chosen.equals(ClientSettings.NO_VOICE) ? Component.translatable("settings.mcu.voice_off")
				: voices != null && voices.isEmpty() ? Component.translatable("settings.mcu.voice_none")
				: chosen.isEmpty() ? Component.translatable("settings.mcu.voice_auto") : Component.literal(chosen.replaceFirst("^Microsoft ", "")));
		ListeningModel model = model();
		boolean there = model.installed() != null, fetching = model.progress() != ListeningModel.IDLE;
		listening.active = !fetching && !Listener.impossible();
		listening.color = there && settings.listening && !Listener.impossible() ? settings.assistant.color : 0;
		listening.setMessage(Listener.impossible() ? Component.translatable("settings.mcu.listening_impossible")
				: fetching ? Component.translatable("settings.mcu.listening_getting", Math.round(100 * model.progress()))
				: !there ? model.failed() ? Component.translatable("settings.mcu.listening_failed") : Component.translatable("settings.mcu.listening_get", model.size)
				: Component.translatable(settings.listening ? "settings.mcu.listening_on" : "settings.mcu.listening_off"));
		test.setMessage(Component.translatable(Listener.testing() ? "settings.mcu.microphone_stop" : "settings.mcu.microphone_try"));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		int accent = settings.assistant.color, x = left() + 10;
		Sheet.sheet(g, left(), top(), WIDTH, HEIGHT);
		Sheet.title(g, font, title, x, top() + 7, WIDTH - 40, accent);
		List<String> rows = new ArrayList<>(Arrays.asList("language", "assistant", "name", null, "voice", "volume", "listening", "microphone"));
		if (CHAT > 0) rows.add(6, "suit_voices");
		for (int i = 0; i < rows.size(); i++) if (rows.get(i) != null) g.text(font, Component.translatable("settings.mcu." + rows.get(i)), x, row(i) + 4, Sheet.INK, false);
		int box = WIDTH - FIELDS - 10 - SMALL - 4;
		g.fill(fields(), row(2), fields() + box, row(2) + TALL, Sheet.WELL);
		g.outline(fields(), row(2), box, TALL, name.isFocused() ? Sheet.WHITE : Sheet.EDGE);
		int room = use.visible ? use.getX() - x - 6 : WIDTH - 20;
		Sheet.paragraph(g, font, verdict, x, row(3), room, 18, known ? Sheet.SOFT : Sheet.REFUSED);

		int y = row(LEVEL) + 2;
		g.fill(fields(), y, left() + WIDTH - 10, y + 4, Sheet.WELL);
		if (Listener.open()) g.fill(fields(), y, fields() + Math.round((WIDTH - FIELDS - 10) * Listener.level()), y + 4, accent);
		Component below = Listener.failed() ? Component.translatable("settings.mcu.microphone_error") : Listener.loading() ? Component.translatable("settings.mcu.listening_loading")
				: Listener.testing() && !Listener.heard().isEmpty() ? Component.translatable("settings.mcu.heard", Listener.heard()) : null;
		if (below != null) g.text(font, font.plainSubstrByWidth(below.getString(), WIDTH - FIELDS - 10), fields(), y + 7, Listener.failed() ? Sheet.REFUSED : Sheet.INK, false);
		Sheet.paragraph(g, font, Component.translatable(Mind.isOn() ? "settings.mcu.privacy_mind" : "settings.mcu.privacy"), left() + 14, y + 19, WIDTH - 24, 20, Sheet.SOFT);
	}

	/** Also when another screen takes its place. */
	@Override
	public void removed() {
		Listener.test(false);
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

	/** From nothing, which may have a name of its own, to all of it. */
	private static final class Percent extends AbstractSliderButton {

		private final int color;
		private final Component nothing;
		private final IntConsumer set;

		Percent(int x, int y, int w, int color, int now, Component nothing, IntConsumer set) {
			super(x, y, w, TALL, Component.empty(), now / 100.0);
			this.color = color;
			this.nothing = nothing;
			this.set = set;
			updateMessage();
		}

		@Override
		protected void updateMessage() {
			setMessage(percent() == 0 && nothing != null ? nothing : Component.literal(percent() + " %"));
		}

		@Override
		protected void applyValue() {
			set.accept(percent());
		}

		private int percent() {
			return (int) Math.round(value * 100);
		}

		@Override
		public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
			Font font = Minecraft.getInstance().font;
			int bar = width - 36, at = getX() + (int) Math.round(value * (bar - 4)), y = getY() + height / 2;
			g.fill(getX(), y - 1, getX() + bar, y + 1, Sheet.EDGE);
			g.fill(getX(), y - 1, at, y + 1, color);
			g.fill(at, y - 5, at + 4, y + 5, isHoveredOrFocused() ? Sheet.WHITE : Sheet.INK);
			g.text(font, getMessage(), getX() + width - font.width(getMessage()), y - 4, Sheet.INK, false);
		}
	}
}
