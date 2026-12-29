package com.mcumod.client.anim;

import com.mcumod.client.fx.NanoFx;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.matter.MovingMatter;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase3.ability.NanoMatter;
import com.mcumod.phases.phase3.ability.NanoSharing;
import com.mcumod.phases.phase3.ability.NanoSuit;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;

/**
 * Where the nanites of every player are, worked out from what the server tells of them ({@link NanoMatter}): the same on every screen.
 * How far they have spread when a suit is put on is another matter, see {@link BodyAnim#nano}.
 */
public final class MatterView {

	private static final int PARTS = SuitPart.values().length;
	private static final Map<Player, MovingMatter> ALL = new WeakHashMap<>();

	private MatterView() {
	}

	public static void register() {
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (Player player : level.players()) tick(level, player);
		});
	}

	private static void tick(ClientLevel level, Player player) {
		int there = SuitPart.mask(NanoSuit.worn(player));
		if (there == 0) {
			ALL.remove(player);
			return;
		}
		NanoMatter.State state = NanoMatter.of(player);
		MovingMatter matter = ALL.computeIfAbsent(player, p -> NanoSharing.matter());
		matter.tick(NanoSharing.left(state.missing()), NanoSharing.wanted(state.needs()), there);
		for (SuitPart part : SuitPart.values()) {
			if (BodyAnim.nano(player, part, 0f) < 1f) matter.stir(part.ordinal());
			if ((there >> part.ordinal() & 1) != 0 && matter.gathers(part.ordinal()) && BodyAnim.nano(player, part, 0f) >= 1f) NanoFx.gather(level, player, part);
		}
	}

	/** How much of that part has nanites over it, exactly 1 for all of it. */
	public static float cover(Player player, SuitPart part, float partial) {
		MovingMatter matter = ALL.get(player);
		return matter == null ? 1f : matter.cover(part.ordinal(), partial);
	}

	/** Whether they are seen to move along the edges of that part, and how much: exactly 0 at rest. */
	public static float stirs(Player player, SuitPart part, float partial) {
		MovingMatter matter = ALL.get(player);
		return matter == null ? 0f : matter.stirs(part.ordinal(), partial);
	}

	/** The same for all of them. */
	public static float[] stirs(Player player, float partial) {
		float[] all = new float[PARTS];
		for (int i = 0; i < PARTS; i++) all[i] = stirs(player, SuitPart.values()[i], partial);
		return all;
	}

	/** How much of all of them is covered, or null for a suit without a hole. */
	public static float[] covers(Player player, float partial) {
		MovingMatter matter = ALL.get(player);
		if (matter == null) return null;
		float[] all = new float[PARTS];
		boolean whole = true;
		for (int i = 0; i < PARTS; i++) {
			all[i] = matter.cover(i, partial);
			whole &= all[i] >= 1f;
		}
		return whole ? null : all;
	}
}
