package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mcumod.phases.stark.jarvis.Answer;
import com.mcumod.phases.stark.jarvis.talk.Routine.Kind;
import com.mcumod.phases.stark.jarvis.talk.Routine.Step;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RoutinesTest {

	private static final BlockPos DOOR = new BlockPos(1, 2, 3);
	private int saved;
	private final Routines routines = new Routines(() -> saved++);

	private static Routine routine(String name) {
		return new Routine(name, List.of(Step.relay(Kind.OFF, DOOR)));
	}

	private Answer save(String which, Routine routine) {
		return routines.save(which, routine, name -> false);
	}

	@Test
	void keepsThemInOrder() {
		assertEquals(Answer.DONE, save("", routine("Mode nuit")));
		assertEquals(Answer.DONE, save("", routine("Alerte")));
		assertEquals(List.of("Mode nuit", "Alerte"), routines.names());
		assertEquals(2, saved);
		assertEquals("Mode nuit", routines.named("MODE NUIT").name());
		assertNull(routines.named("Mode"));
		assertNull(routines.named(""));
		assertEquals(Answer.DONE, save("mode nuit", routine("Nuit")));
		assertEquals(List.of("Nuit", "Alerte"), routines.names());
		assertEquals(Answer.DONE, routines.remove("nuit"));
		assertEquals(Answer.GONE, routines.remove("nuit"));
		assertEquals(List.of("Alerte"), routines.names());
	}

	@Test
	void aNameSaysOneThing() {
		save("", routine("Mode nuit"));
		save("", routine("Alerte"));
		assertEquals(Answer.NAME_TAKEN, save("", routine("mode  NUIT")));
		assertEquals(Answer.NAME_TAKEN, save("Alerte", routine("Mode nuit")));
		assertEquals(Answer.NAME_TAKEN, routines.save("", routine("Porte"), "Porte"::equals));
		assertEquals(Answer.NAME_BAD, save("", routine("!!")));
		assertEquals(Answer.GONE, save("Autre", routine("Autre")));
		assertEquals(Answer.ALREADY, save("Alerte", routine("Alerte")));
		assertEquals(Answer.DONE, save("Alerte", routine("ALERTE"))); // only written in another way
		assertEquals(3, saved);
	}

	@Test
	void thereIsAnEndToIt() {
		for (int i = 0; i < Routines.MOST; i++) assertEquals(Answer.DONE, save("", routine("Routine " + i)));
		assertEquals(Answer.FULL, save("", routine("Une de plus")));
		assertEquals(Answer.DONE, save("Routine 0", routine("Une autre")));
		assertEquals(Routine.STEPS, new Routine("Longue", Collections.nCopies(40, Step.level(DOOR, 7))).steps().size());
	}

	@Test
	void aStepIsOnlyWhatItCanBe() {
		assertEquals(15, Step.level(DOOR, 99).level());
		assertEquals(0, new Step(Kind.ON, DOOR, 9, "mark43").level());
		assertEquals("", new Step(Kind.ON, DOOR, 9, "mark43").suit());
		assertEquals(BlockPos.ZERO, new Step(Kind.SUIT_CALL, DOOR, 0, "mark43").relay());
		assertEquals("mark43", Step.suit(Kind.SUIT_CALL, "mark43").suit());
		assertEquals("", Step.suit(Kind.SUIT_HOME, "../../etc").suit());
	}

	@Test
	void isReadAsItWasWritten() {
		Routine all = new Routine("Tout", List.of(Step.relay(Kind.ON, DOOR), Step.level(DOOR, 7), Step.suit(Kind.SUIT_PROTECT, "mark7"), Step.suit(Kind.SUIT_HOME, "")));
		assertEquals(all, Routine.CODEC.parse(JsonOps.INSTANCE, Routine.CODEC.encodeStart(JsonOps.INSTANCE, all).getOrThrow()).getOrThrow());
		ByteBuf wire = Unpooled.buffer();
		Routine.STREAM_CODEC.encode(wire, all);
		assertEquals(all, Routine.STREAM_CODEC.decode(wire));
	}

	/** By hand, or by another version. */
	@Test
	void whatWasSavedIsNotTrusted() {
		List<Routine> many = new ArrayList<>(List.of(routine(""), routine("Nuit"), routine("nuit")));
		for (int i = 0; i < 40; i++) many.add(routine("Routine " + i));
		routines.load(many);
		assertEquals(Routines.MOST, routines.all().size());
		assertEquals(List.of("Nuit", "Routine 0"), routines.names().subList(0, 2));
	}
}
