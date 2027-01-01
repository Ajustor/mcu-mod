package com.mcumod.client.assistant.mind;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.assistant.Order;
import com.mcumod.assistant.Understanding;
import com.mcumod.assistant.travel.Travel;
import com.mcumod.client.assistant.Assistant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PersonaTest {

	/** It copies them: each has to be something the game understands. */
	@Test
	void examplesAreOrders() {
		for (boolean french : new boolean[] {true, false}) {
			List<Order> orders = Persona.asked(french).stream().map(Persona.Example::order).filter(one -> one != null && Travel.read(one, french) == null)
					.map(one -> Understanding.read(one, french, List.of(), false).request().order()).toList();
			assertEquals(List.of(Order.LAND, Order.CLOSE_HELMET, Order.OPEN_HELMET), orders);
			assertEquals(1, Persona.asked(french).stream().filter(one -> one.order() != null && Travel.read(one.order(), french) instanceof Travel.Wish wish && wish.kind() == Travel.Kind.GO).count());
			for (Assistant who : Assistant.values()) {
				assertEquals(Persona.asked(french).size(), Persona.answered(who, french).size());
				String whole = Persona.of(who, "Zoe", french);
				assertEquals(who == Assistant.JARVIS, whole.contains(french ? "monsieur" : "sir."), who + " has words of its own");
				assertTrue(whole.contains(french ? "<do>atterris</do>" : "<do>land</do>"));
			}
		}
	}

	@Test
	void whatNeedsNoYes() {
		Set<Order> free = EnumSet.of(Order.ENERGY, Order.ARMOR, Order.OXYGEN, Order.POSITION, Order.STATUS, Order.ANALYSE);
		for (Order order : Order.values()) assertEquals(Persona.may(order) && !free.contains(order), Persona.asks(order), order.id());
		for (Order never : List.of(Order.ATTACK, Order.WEAR, Order.REMOTE, Order.STOP_LISTENING)) assertFalse(Persona.may(never));
		assertTrue(Arrays.stream(Order.values()).filter(Persona::asks).toList().containsAll(List.of(Order.SEND_SUIT, Order.CALL_SUIT, Order.TAKE_OFF, Order.LAND)));
	}

	@Test
	void whatIsNoLongerPossible() {
		assertFalse(Persona.isPossible(Order.SEND_SUIT, true, false));
		assertTrue(Persona.isPossible(Order.SEND_SUIT, false, true));
		assertFalse(Persona.isPossible(Order.TAKE_OFF, true, false));
		assertFalse(Persona.isPossible(Order.LAND, false, true));
		assertTrue(Persona.isPossible(Order.LAND, true, false) && Persona.isPossible(Order.LAND, false, false));
	}
}
