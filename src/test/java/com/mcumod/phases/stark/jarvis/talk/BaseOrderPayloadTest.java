package com.mcumod.phases.stark.jarvis.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class BaseOrderPayloadTest {

	private static BaseRequest sent(BaseRequest request) {
		ByteBuf wire = Unpooled.buffer();
		BaseOrderPayload.CODEC.encode(wire, new BaseOrderPayload(request));
		return BaseOrderPayload.CODEC.decode(wire).request();
	}

	@Test
	void arrivesAsItWasSent() {
		for (Kind kind : Kind.values()) {
			BaseRequest request = new BaseRequest(kind, List.of("Porte du hangar", "Forêt"), kind == Kind.ON, kind == Kind.LEVEL ? 20 : BaseRequest.NONE, kind == Kind.SUITS ? "mark43" : "");
			assertEquals(request, sent(request));
		}
	}

	/** The words of a sentence stay with the game that heard them. */
	@Test
	void doesNotTellWhatWasCalled() {
		BaseRequest nowhere = new BaseRequest(Kind.NOWHERE, List.of(), false, BaseRequest.NONE, "something said at home, and far longer than there is room for");
		assertEquals("", sent(nowhere).about());
	}
}
