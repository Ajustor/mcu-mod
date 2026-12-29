package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.stark.jarvis.JarvisAlert;
import com.mcumod.phases.stark.jarvis.Reading;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class AlertBookTest {

	private static final Identifier LOW = Identifier.parse("mcu:low"), OUT = Identifier.parse("mcu:out");
	private final AlertBook book = new AlertBook();
	/** What is no longer wrong, and what is so much better that it would be news again. */
	private final Set<JarvisAlert> stopped = new HashSet<>(), over = new HashSet<>();

	private static JarvisAlert alert(Identifier what, int x) {
		return new JarvisAlert(what, new BlockPos(x, 0, 0), null, Reading.NOTHING);
	}

	private List<JarvisAlert> say(boolean somebody) {
		return book.toSay(somebody, stopped::contains, over::contains);
	}

	@Test
	void eachIsSaidOnce() {
		JarvisAlert low = alert(LOW, 1);
		book.begins(low);
		assertEquals(List.of(low), say(true));
		for (int i = 0; i < 20; i++) assertEquals(List.of(), say(true));
	}

	@Test
	void whatComesAndGoesIsNotSaidAgain() {
		JarvisAlert low = alert(LOW, 1);
		book.begins(low);
		say(true);
		// Barely better, then as bad as before.
		stopped.add(low);
		assertEquals(List.of(), say(true));
		stopped.clear();
		book.begins(low);
		assertEquals(List.of(), say(true));
		// Clearly better: the next time is news.
		over.add(low);
		say(true);
		assertTrue(book.isEmpty());
		over.clear();
		book.begins(low);
		assertEquals(List.of(low), say(true));
	}

	@Test
	void itWaitsForSomebody() {
		JarvisAlert low = alert(LOW, 1), out = alert(OUT, 1);
		book.begins(low);
		book.begins(out);
		for (int i = 0; i < 20; i++) assertEquals(List.of(), say(false));
		stopped.add(out); // by the time they come home, that one is over
		assertEquals(List.of(low), say(true));
		assertEquals(List.of(), say(true));
	}

	@Test
	void eachMachineHasItsOwn() {
		JarvisAlert one = alert(LOW, 1), two = alert(LOW, 2), other = alert(OUT, 1);
		book.begins(one);
		assertEquals(List.of(one), say(true));
		book.begins(two);
		book.begins(other);
		assertEquals(List.of(two, other), say(true));
	}
}
