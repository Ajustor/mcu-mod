package com.mcumod.phases.combo;

import com.mcumod.core.combo.Deed;
import com.mcumod.core.combo.TeamCombo;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** What two players make together: what it asks for, and what comes of it. Every one of them is in the list of {@link TeamCombos}. */
public interface ComboEffect {

	/** Where one sees that it is ready. */
	enum Shown {
		/** On whoever it was prepared on. */
		TARGET,
		GROUND,
		/** On the shield that is held up. */
		SHIELD
	}

	TeamCombo combo();

	default Shown shown() {
		return Shown.TARGET;
	}

	/** Whether that ally, as they are now, could complete it: else nothing is shown to be ready. */
	boolean offers(ServerPlayer first, ServerPlayer ally, Deed deed);

	/** It has just been made ready for that ally. */
	default void prepared(ServerPlayer first, ServerPlayer ally) {
	}

	/** Whether it makes sense as things are; else the next one that fits is tried. */
	default boolean fits(Moment moment) {
		return true;
	}

	/** Nothing done in here is told to the combos: none sets off another. @return those it was for, in order, for whoever draws it */
	List<? extends Entity> go(Moment moment);

	/** Of the server: for what lasts. */
	default void tick(MinecraftServer server) {
	}

	/** The world closes. */
	default void clear() {
	}
}
