package com.mcumod.client.gui.jarvis;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** What a reading says on the screen: in a row, the one thing that matters; under it, everything. No world here, unit-tested. */
final class Told {

	/** Between thousands. The font of the game has none that thin: ours only has that. */
	static final String THIN = "\u202f";
	private static final FontDescription FONT = new FontDescription.Resource(McuMod.id("thin"));
	/** Things that fill up: how full is all that can be read at a glance. */
	private static final List<Identifier> STORES = List.of(Probes.ENERGY, Probes.ITEMS, Probes.CHARGE, Probes.CONDITION);

	private Told() {
	}

	static MutableComponent number(long value) {
		String digits = String.valueOf(value);
		int first = value < 0 ? 1 : 0, at = first + (digits.length() - first - 1) % 3 + 1;
		MutableComponent all = Component.literal(digits.substring(0, at));
		for (; at < digits.length(); at += 3) all.append(Component.literal(THIN).withStyle(style -> style.withFont(FONT))).append(digits.substring(at, at + 3));
		return all;
	}

	/** Without the space of our font, for what is drawn without its style. */
	static String plain(Component text) {
		return text.getString().replace(THIN, " ");
	}

	/** The same words as {@link Measure#words}, with numbers one can read. */
	static Component words(Measure measure) {
		if (measure.form() == Measure.Form.FLAG) return measure.words();
		return Component.translatable(measure.id().toLanguageKey("measure"), number(measure.value()), number(measure.most()), measure.percent(), measure.text().orElse(Component.empty()));
	}

	/** Of something known: what is wrong with it, if anything is; else the first thing it says. */
	static Component row(Reading reading) {
		for (Identifier trouble : reading.troubles()) if (trouble(trouble, reading) instanceof Component words) return words;
		if (reading.measures().isEmpty()) return Component.empty();
		Measure first = reading.measures().getFirst();
		return first.most() > 0 && STORES.contains(first.id()) ? Component.translatable("screen.mcu.jarvis_percent", first.percent()) : words(first);
	}

	/** Null for a trouble only another mod knows. */
	private static Component trouble(Identifier what, Reading reading) {
		if (what.equals(JarvisAlert.PALLADIUM_LOW) && reading.measure(Probes.PALLADIUM) instanceof Measure left) return words(left);
		if (what.equals(JarvisAlert.SUIT_DAMAGED) && reading.measure(Probes.CONDITION) instanceof Measure state) return Component.translatable("screen.mcu.jarvis_damaged", state.percent());
		if (what.equals(JarvisAlert.STORAGE_EMPTY)) return Component.translatable("screen.mcu.jarvis_empty");
		if (what.equals(JarvisAlert.LINE_LACKS)) return Component.translatable("screen.mcu.jarvis_line_lacks");
		return what.equals(JarvisAlert.OVERSTRESSED) ? Component.translatable("screen.mcu.jarvis_overstressed") : null;
	}
}
