package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ToldTest {

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Its key, then what goes in it. */
	private static String told(Component text) {
		if (!(text.getContents() instanceof TranslatableContents words)) return Told.plain(text);
		StringBuilder all = new StringBuilder(words.getKey());
		for (Object one : words.getArgs()) all.append('|').append(one instanceof Component part ? Told.plain(part) : one);
		return all.toString();
	}

	@Test
	void thousandsStandApart() {
		assertEquals("0", Told.plain(Told.number(0)));
		assertEquals("999", Told.plain(Told.number(999)));
		assertEquals("1 000", Told.plain(Told.number(1000)));
		assertEquals("12 345", Told.plain(Told.number(12345)));
		assertEquals("1 250 000", Told.plain(Told.number(1_250_000)));
		assertEquals("-128", Told.plain(Told.number(-128)));
		assertEquals("-1 024", Told.plain(Told.number(-1024)));
	}

	@Test
	void aRowSaysHowFullAStoreIs() {
		Measure energy = Measure.amount(Probes.ENERGY, 1_250_000, 4_000_000);
		assertEquals("screen.mcu.jarvis_percent|" + energy.percent(), told(Told.row(Reading.of(Probes.STORAGE, List.of(energy), List.of()))));
		assertEquals("measure.mcu.energy|1 250 000|4 000 000|" + energy.percent() + "|", told(Told.words(energy)));
		assertEquals("measure.mcu.signal|7|15|" + Measure.amount(Probes.SIGNAL, 7, 15).percent() + "|", told(Told.row(Reading.of(Probes.COMPARATOR, List.of(Measure.amount(Probes.SIGNAL, 7, 15)), List.of()))));
		assertEquals("measure.mcu.running.on", told(Told.row(Reading.of(Probes.ARC_GENERATOR, List.of(Measure.flag(Probes.RUNNING, true)), List.of()))));
		assertEquals("", told(Told.row(Reading.of(Probes.STORAGE, List.of(), List.of()))));
	}

	@Test
	void whatIsWrongComesFirst() {
		Measure running = Measure.flag(Probes.RUNNING, true), palladium = Measure.amount(Probes.PALLADIUM, 4, 60), condition = Measure.amount(Probes.CONDITION, 38, 100);
		assertEquals("measure.mcu.palladium|4|60|" + palladium.percent() + "|", told(Told.row(Reading.of(Probes.ARC_GENERATOR, List.of(running, palladium), List.of(JarvisAlert.PALLADIUM_LOW)))));
		assertEquals("screen.mcu.jarvis_damaged|38", told(Told.row(Reading.of(Probes.SUIT_STATION, List.of(Measure.text(Probes.SUIT, Component.literal("Mark 43")), condition), List.of(JarvisAlert.SUIT_DAMAGED)))));
		assertEquals("screen.mcu.jarvis_overstressed", told(Told.row(Reading.of(Probes.ARC_GENERATOR, List.of(running, palladium), List.of(JarvisAlert.OVERSTRESSED, JarvisAlert.PALLADIUM_LOW)))));
		assertEquals("screen.mcu.jarvis_empty", told(Told.row(Reading.of(Probes.STORAGE, List.of(Measure.amount(Probes.ENERGY, 0, 100)), List.of(JarvisAlert.STORAGE_EMPTY)))));
		assertEquals("measure.mcu.running.on", told(Told.row(Reading.of(Probes.ARC_GENERATOR, List.of(running), List.of(McuMod.id("something_else"))))));
	}
}
