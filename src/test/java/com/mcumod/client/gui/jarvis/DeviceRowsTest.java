package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.gui.jarvis.DeviceRows.Part;
import com.mcumod.client.gui.jarvis.DeviceRows.Row;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.JarvisPayloads.Entry;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.RelayMode;
import com.mcumod.phases.stark.jarvis.RelaySignal;
import com.mcumod.phases.stark.jarvis.talk.Departures;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DeviceRowsTest {

	@BeforeAll
	static void startRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static BlockPos pos(int x) {
		return new BlockPos(x, 64, 0);
	}

	private static Entry relay(int x, RelayMode mode) {
		return new Entry(new Device(DeviceKind.RELAY, pos(x), "", true), Optional.of(RelaySignal.NEW.with(mode)), Reading.NOTHING);
	}

	private static Entry sensor(int x, int measures, boolean trouble) {
		Reading reading = Reading.of(Probes.STORAGE, Collections.nCopies(measures, Measure.amount(Probes.ENERGY, 1, 2)), trouble ? List.of(JarvisAlert.STORAGE_EMPTY) : List.of());
		return new Entry(new Device(DeviceKind.SENSOR, pos(x), "Sensor " + x, true), Optional.empty(), reading);
	}

	private static Entry other(int x, DeviceKind kind) {
		return new Entry(new Device(kind, pos(x), "", true), Optional.empty(), Reading.NOTHING);
	}

	private static Entry away(int x, DeviceKind kind) {
		return new Entry(new Device(kind, pos(x), "Away", false), Optional.empty(), Reading.UNKNOWN);
	}

	private static List<Integer> places(List<Entry> entries) {
		return entries.stream().map(entry -> entry.device().pos().getX()).toList();
	}

	@Test
	void troublesFirstThenByKind() {
		List<Entry> all = List.of(other(1, DeviceKind.SPEAKER), sensor(2, 1, false), other(3, DeviceKind.STATION), relay(4, RelayMode.LEVER), sensor(5, 1, true), relay(6, RelayMode.LEVEL), away(7, DeviceKind.SENSOR));
		assertEquals(List.of(5, 4, 6, 2, 7, 3, 1), places(DeviceRows.order(all, entry -> true)));
		assertEquals(List.of(4, 6), places(DeviceRows.order(all, entry -> entry.device().kind() == DeviceKind.RELAY)));
	}

	@Test
	void whatCannotBeReadIsNoTrouble() {
		assertFalse(DeviceRows.isTrouble(new Entry(new Device(DeviceKind.SENSOR, pos(1), "", true), Optional.empty(), Reading.OFF)));
		assertTrue(DeviceRows.isTrouble(sensor(1, 1, true)));
	}

	@Test
	void lookedForByNameHoweverItIsWritten() {
		assertTrue(DeviceRows.matches("", "Porte"));
		assertTrue(DeviceRows.matches("  !", "Porte"));
		assertTrue(DeviceRows.matches("ELEV", "Élévateur"));
		assertFalse(DeviceRows.matches("grille", "Porte"));
		assertFalse(DeviceRows.hasFilter(8));
		assertTrue(DeviceRows.hasFilter(9));
	}

	@Test
	void eachMayDoWhatTheyMay() {
		assertEquals(List.of(Part.NAME, Part.MODE), DeviceRows.parts(relay(1, RelayMode.LEVER), true));
		assertEquals(List.of(Part.NAME, Part.MODE, Part.PULSE), DeviceRows.parts(relay(1, RelayMode.PULSE), true));
		assertEquals(List.of(Part.NAME, Part.MODE, Part.LEVEL), DeviceRows.parts(relay(1, RelayMode.LEVEL), true));
		assertEquals(List.of(), DeviceRows.parts(relay(1, RelayMode.PULSE), false));
		assertEquals(List.of(Part.LEVEL), DeviceRows.parts(relay(1, RelayMode.LEVEL), false));
		assertEquals(List.of(Part.NAME, Part.MEASURES), DeviceRows.parts(sensor(1, 3, false), true));
		assertEquals(List.of(Part.MEASURES), DeviceRows.parts(sensor(1, 3, false), false));
		assertEquals(List.of(), DeviceRows.parts(other(1, DeviceKind.SPEAKER), true));
		assertEquals(List.of(), DeviceRows.parts(away(1, DeviceKind.RELAY), true));
	}

	@Test
	void aPodStationHasItsRoutines() {
		Entry ramp = new Entry(new Device(DeviceKind.POD_STATION, pos(1), "", true), Optional.empty(), sensor(1, 2, false).reading(), Optional.of(new Departures.Chosen("Toit", "", true)));
		assertEquals(List.of(Part.LEAVES, Part.RETURNS, Part.MEASURES), DeviceRows.parts(ramp, true));
		assertEquals(List.of(Part.MEASURES), DeviceRows.parts(ramp, false));
		assertEquals(DeviceRows.ROW + 2 * DeviceRows.LINE + 2 * DeviceRows.MEASURE + 5, DeviceRows.height(DeviceRows.lay(List.of(ramp), pos(1), true)));
	}

	@Test
	void theOpenOnePushesTheOthers() {
		List<Entry> all = List.of(relay(1, RelayMode.LEVER), sensor(2, 16, false), relay(3, RelayMode.LEVER));
		assertEquals(60, DeviceRows.height(DeviceRows.lay(all, null, true)));
		List<Row> rows = DeviceRows.lay(all, pos(2), true);
		int measures = 16 * DeviceRows.MEASURE + 5;
		assertEquals(20, rows.get(1).y());
		assertEquals(20 + DeviceRows.NAME + measures, rows.get(1).height());
		assertEquals(40 + DeviceRows.NAME + measures, rows.get(2).y());
		assertEquals(40 + DeviceRows.NAME, rows.get(1).y(Part.MEASURES));
		assertEquals(rows.get(2).y() + 20, DeviceRows.height(rows));
		assertEquals(0, DeviceRows.height(List.of()));
	}

	@Test
	void anOpenOneThatIsGoneOrOutOfReachTakesNoRoom() {
		assertEquals(20, DeviceRows.height(DeviceRows.lay(List.of(relay(1, RelayMode.LEVER)), pos(9), true)));
		assertEquals(20, DeviceRows.height(DeviceRows.lay(List.of(away(1, DeviceKind.RELAY)), pos(1), true)));
		assertNull(DeviceRows.at(DeviceRows.lay(List.of(relay(1, RelayMode.LEVER)), null, true), pos(9)));
	}

	@Test
	void ofManyOnlyAFewAreDrawn() {
		List<Entry> many = new ArrayList<>();
		for (int i = 0; i < 64; i++) many.add(relay(i, RelayMode.LEVER));
		List<Row> rows = DeviceRows.lay(many, null, true);
		assertEquals(1280, DeviceRows.height(rows));
		assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 7), DeviceRows.seen(rows, 0, 145).stream().map(row -> row.pos().getX()).toList());
		assertEquals(List.of(1, 2, 3), DeviceRows.seen(rows, 20, 60).stream().map(row -> row.pos().getX()).toList());
		assertEquals(63, DeviceRows.seen(rows, 1135, 145).getLast().pos().getX());
	}

	@Test
	void nameAndValueShareTheRow() {
		assertArrayEquals(new int[] {200, 50}, DeviceRows.share(250, 100, 50));
		assertArrayEquals(new int[] {100, 150}, DeviceRows.share(250, 100, 400));
		assertArrayEquals(new int[] {200, 50}, DeviceRows.share(250, 400, 50));
		assertArrayEquals(new int[] {125, 125}, DeviceRows.share(250, 400, 400));
	}

	@Test
	void whatDoesNotFitIsCut() {
		assertEquals("Porte", DeviceRows.cut("Porte", 5, String::length));
		assertEquals("Port…", DeviceRows.cut("Porte du hangar", 5, String::length));
		assertEquals("Porte…", DeviceRows.cut("Porte du hangar", 7, String::length));
		assertEquals("…", DeviceRows.cut("Porte", 0, String::length));
		assertEquals("a…", DeviceRows.cut("a😀bc", 3, String::length));
	}

	@Test
	void lengthsOfAPulse() {
		assertEquals(40, DeviceRows.length(20, true));
		assertEquals(10, DeviceRows.length(20, false));
		assertEquals(40, DeviceRows.length(37, true));
		assertEquals(20, DeviceRows.length(37, false));
		assertEquals(1200, DeviceRows.length(1200, true));
		assertEquals(2, DeviceRows.length(1, false));
		assertEquals("1", DeviceRows.seconds(20, ','));
		assertEquals("0,5", DeviceRows.seconds(10, ','));
		assertEquals("0.1", DeviceRows.seconds(2, '.'));
		assertEquals("0.05", DeviceRows.seconds(1, '.'));
		assertEquals("1.85", DeviceRows.seconds(37, '.'));
	}

	@Test
	void levelUnderTheMouse() {
		assertEquals(0, DeviceRows.level(-30, 10, 150));
		assertEquals(0, DeviceRows.level(12, 10, 150));
		assertEquals(7, DeviceRows.level(80, 10, 150));
		assertEquals(15, DeviceRows.level(159, 10, 150));
		assertEquals(15, DeviceRows.level(900, 10, 150));
	}
}
