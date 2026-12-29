package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.jarvis.talk.AlertBook.Entry;
import com.mcumod.phases.stark.jarvis.talk.AlertBook.Now;
import com.mojang.serialization.JsonOps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class AlertBookTest {

	private static final Identifier LOW = Identifier.parse("mcu:low"), OUT = Identifier.parse("mcu:out");
	private int changes;
	private final AlertBook book = new AlertBook(() -> changes++);
	/** What each trouble has become; wrong for those that are not in there. */
	private final Map<Identifier, Now> now = new HashMap<>();

	private static JarvisAlert alert(Identifier what, int x) {
		return new JarvisAlert(what, new BlockPos(x, 0, 0), new Device(DeviceKind.SENSOR, new BlockPos(x, 1, 0), "", true), Reading.NOTHING);
	}

	private List<Entry> look(boolean somebody) {
		return book.toSay(somebody, one -> now.getOrDefault(one.what(), Now.WRONG));
	}

	/** Each as its trouble, and where. */
	private List<String> say(boolean somebody) {
		return look(somebody).stream().map(one -> one.what().getPath() + one.source().getX()).toList();
	}

	@Test
	void eachIsSaidOnce() {
		book.begins(alert(LOW, 1));
		assertEquals(List.of("low1"), say(true));
		for (int i = 0; i < 20; i++) assertEquals(List.of(), say(true));
	}

	@Test
	void whatComesAndGoesIsNotSaidAgain() {
		book.begins(alert(LOW, 1));
		say(true);
		now.put(LOW, Now.BETTER);
		assertEquals(List.of(), say(true));
		now.clear();
		book.begins(alert(LOW, 1));
		assertEquals(List.of(), say(true));
		now.put(LOW, Now.OVER);
		say(true);
		assertTrue(book.isEmpty());
		now.clear();
		book.begins(alert(LOW, 1));
		assertEquals(List.of("low1"), say(true));
	}

	@Test
	void itWaitsForSomebody() {
		book.begins(alert(LOW, 1));
		book.begins(alert(OUT, 1));
		for (int i = 0; i < 20; i++) assertEquals(List.of(), say(false));
		now.put(OUT, Now.BETTER); // by the time they come home, that one is over
		assertEquals(List.of("low1"), say(true));
		assertEquals(List.of(), say(true));
	}

	@Test
	void whatIsOutOfSightWaitsToBeSeen() {
		book.begins(alert(LOW, 1));
		now.put(LOW, Now.UNSEEN);
		assertEquals(List.of(), say(true));
		now.clear();
		assertEquals(List.of("low1"), say(true));
		now.put(LOW, Now.UNSEEN);
		say(true);
		now.clear();
		assertEquals(List.of(), say(true));
	}

	@Test
	void eachMachineHasItsOwn() {
		book.begins(alert(LOW, 1));
		assertEquals(List.of("low1"), say(true));
		book.begins(alert(LOW, 2));
		book.begins(alert(OUT, 1));
		assertEquals(List.of("low2", "out1"), say(true));
	}

	@Test
	void whatWaitsIsSavedAndSoIsWhatWasTold() {
		book.begins(alert(LOW, 1));
		say(true);
		book.begins(alert(OUT, 1));
		book.begins(new JarvisAlert(OUT, new BlockPos(9, 0, 0), null, Reading.NOTHING));
		var written = Entry.CODEC.listOf().encodeStart(JsonOps.INSTANCE, book.save()).getOrThrow();
		AlertBook after = new AlertBook(() -> {
		});
		after.load(Entry.CODEC.listOf().parse(JsonOps.INSTANCE, written).getOrThrow());
		assertEquals(book.save(), after.save());
		after.begins(alert(LOW, 1));
		assertEquals(List.of("out1", "out9"), after.toSay(true, one -> Now.WRONG).stream().map(one -> one.what().getPath() + one.source().getX()).toList());
		assertEquals(List.of(), after.toSay(true, one -> Now.WRONG));
	}

	@Test
	void onlyWhatChangesIsSaved() {
		assertFalse(changes > 0);
		book.begins(alert(LOW, 1));
		book.begins(alert(LOW, 1));
		assertEquals(1, changes);
		say(false);
		assertEquals(1, changes);
		say(true);
		assertEquals(2, changes);
		say(true);
		assertEquals(2, changes);
		now.put(LOW, Now.OVER);
		say(false);
		assertEquals(3, changes);
	}
}
