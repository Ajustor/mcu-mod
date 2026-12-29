package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EchoesTest {

	private static final UUID TONY = new UUID(0, 1), STEVE = new UUID(0, 2), FAR = new UUID(0, 3);
	private static final BaseRequest TOGGLE = new BaseRequest(Kind.TOGGLE, List.of("Porte"), false, BaseRequest.NONE, ""), OTHER = new BaseRequest(Kind.TOGGLE, List.of("Lampe"), false, BaseRequest.NONE, "");
	private final Echoes echoes = new Echoes();

	@Test
	void theSameSentenceHeardTwiceIsDoneOnce() {
		assertFalse(echoes.isOne(TOGGLE, TONY, 100));
		echoes.answered(TOGGLE, TONY, List.of(TONY, STEVE), 100);
		assertTrue(echoes.isOne(TOGGLE, STEVE, 100));
		assertTrue(echoes.isOne(TOGGLE, STEVE, 100 + Echoes.LATE));
		assertFalse(echoes.isOne(TOGGLE, STEVE, 101 + Echoes.LATE));
	}

	@Test
	void whoeverRepeatsThemselvesMeansIt() {
		echoes.answered(TOGGLE, TONY, List.of(TONY, STEVE), 100);
		assertFalse(echoes.isOne(TOGGLE, TONY, 105));
	}

	@Test
	void whoeverIsElsewhereDidNotHearTheAnswer() {
		echoes.answered(TOGGLE, TONY, List.of(TONY, STEVE), 100);
		assertFalse(echoes.isOne(TOGGLE, FAR, 105));
	}

	@Test
	void aMicrophoneFurtherAwayMakesLessOfIt() {
		echoes.answered(TOGGLE, TONY, List.of(TONY, STEVE), 100);
		assertTrue(echoes.isOne(BaseRequest.unknown(), STEVE, 105));
		assertTrue(echoes.isOne(BaseRequest.hello(), STEVE, 105));
		assertFalse(echoes.isOne(OTHER, STEVE, 105)); // another door, another order
	}

	/** Going from one world to another, time may go back. */
	@Test
	void timeMayGoBack() {
		echoes.answered(TOGGLE, TONY, List.of(TONY, STEVE), 100);
		assertFalse(echoes.isOne(TOGGLE, STEVE, 5));
	}
}
