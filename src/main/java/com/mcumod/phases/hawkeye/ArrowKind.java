package com.mcumod.phases.hawkeye;

import com.mcumod.core.abilities.AbilityId;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What the bow lets go, in the order its key goes through them. All of them look for their target. The order travels, it is not saved. */
public enum ArrowKind {
	PLAIN("hawk_arrow", 7f, 12), EXPLOSIVE("explosive_arrow", 9f, 24), SHOCK("shock_arrow", 5f, 24), NET("net_arrow", 2f, 24), GRAPPLE("grapple_arrow", 2f, 20),
	/** With a mind on its head: for the eye of Ultron. It looks for nobody. */
	PARASITE("parasite_arrow", 6f, 40);

	static final ArrowKind[] ALL = values();

	public final AbilityId id;
	/** What it does to whoever it hits; and ticks before the next one. */
	public final float damage;
	final int reload;

	ArrowKind(String name, float damage, int reload) {
		id = AbilityId.mcu(name);
		this.damage = damage;
		this.reload = reload;
	}

	public static ArrowKind at(int index) {
		return ALL[Math.floorMod(index, ALL.length)];
	}

	/** What one of them is, in a bag. */
	public Item item() {
		return switch (this) {
			case PLAIN -> Items.ARROW;
			case EXPLOSIVE -> HawkeyeItems.EXPLOSIVE;
			case SHOCK -> HawkeyeItems.SHOCK;
			case NET -> HawkeyeItems.NET;
			case GRAPPLE -> HawkeyeItems.GRAPPLE;
			case PARASITE -> HawkeyeItems.PARASITE;
		};
	}
}
