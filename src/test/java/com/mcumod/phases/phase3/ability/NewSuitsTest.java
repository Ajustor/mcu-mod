package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The rules of the new suits that need no world. */
class NewSuitsTest {

	@Test
	void dartsAreShared() {
		assertEquals(List.of(), Mark45Weapons.share(0));
		assertEquals(List.of(0, 0, 0), Mark45Weapons.share(1)); // never the whole volley for one
		assertEquals(List.of(0, 1, 0, 1, 0, 1), Mark45Weapons.share(2));
		for (int targets = 3; targets <= Mark45Weapons.VOLLEY; targets++) {
			List<Integer> share = Mark45Weapons.share(targets);
			assertEquals(Mark45Weapons.VOLLEY, share.size());
			for (int i = 0; i < targets; i++) {
				int each = Collections.frequency(share, i);
				assertTrue(each >= 1 && each <= Mark45Weapons.EACH, targets + " targets, " + each + " for number " + i);
			}
		}
	}

	@Test
	void theBeamGrowsThenStops() {
		assertEquals(1f, Mark45Weapons.focused(0));
		assertTrue(Mark45Weapons.focused(20) > Mark45Weapons.focused(10));
		assertEquals(3f, Mark45Weapons.focused(40));
		assertEquals(3f, Mark45Weapons.focused(400));
	}

	@Test
	void gadgetsGoRoundBothWays() {
		assertEquals(SpiderGadgets.Gadget.ELECTRIC_WEB, SpiderGadgets.Gadget.at(0));
		assertEquals(SpiderGadgets.Gadget.SCOUT_DRONE, SpiderGadgets.Gadget.at(-1));
		assertEquals(SpiderGadgets.Gadget.ELECTRIC_WEB, SpiderGadgets.Gadget.at(3));
		assertEquals("web_grenade", SpiderGadgets.Gadget.WEB_GRENADE.id.path());
	}

	@Test
	void playersGetOutSooner() {
		assertEquals(60, SpiderGadgets.hold(false, 60));
		assertEquals(30, SpiderGadgets.hold(true, 60));
	}

	@Test
	void fourLegsOnOneAreNotFourTimesOne() {
		assertEquals(0f, IronSpider.stab(0));
		assertTrue(IronSpider.stab(4) > IronSpider.stab(1) && IronSpider.stab(4) < 4 * IronSpider.stab(1));
	}

	@Test
	void theWebWingsNeverClimb() {
		Vec3 speed = new Vec3(0, 0.8, -1);
		double risen = 0;
		for (int i = 0; i < 60; i++) {
			speed = WebWings.brake(speed);
			risen += Math.max(0, speed.y);
		}
		assertTrue(risen < 4, "rose " + risen);
		assertTrue(WebWings.brake(new Vec3(0, -1, -3)).length() < 1.2);
		assertEquals(-0.4, WebWings.brake(new Vec3(0.1, -0.4, 0)).y, 1e-9); // falls as anything does
	}
}
