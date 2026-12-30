package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.SuitUpFx;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuSounds;
import com.mcumod.core.suit.CaseRig;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.ability.SuitCall;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The Mark V suitcase of whoever puts it on or stores it, on the clock of its {@link SuitCarrier}: how they are drawn, what is heard, and one's
 * own feet staying where they are meanwhile.
 */
public final class CaseStep {

	/** Ticks it goes on without the entity, which may come back: one's own game loses sight of it when one is sent elsewhere, until the ground there has come. */
	private static final int GRACE = 5;
	/** Ticks it may be ahead of the server, rather than go back. */
	private static final int AHEAD = 10;
	/** How far the head turns before the body follows, and how fast that does, in degrees. */
	private static final float NECK = 50f, TURNS = 14f;

	private static final List<CaseStep> ALL = new ArrayList<>();
	/** Ticks of this game: the time of the world is said by the server now and then, and goes back when that comes late. */
	private static long now;

	private final SuitCarrier carrier;
	private UUID wearer;
	/** When it was lost sight of, or less than 0. */
	private long gone = -1;
	/** The last time there was no ground yet under them, since then. */
	private long lost = -1;
	/** Ticks it is ahead of its entity, which has come back a little behind what was shown without it; less than 0 until that is known. */
	private int ahead = -1;
	/** Its clock on the last tick, and which way the body is held. */
	private float was = -1f, yaw = Float.NaN;

	private CaseStep(SuitCarrier carrier) {
		this.carrier = carrier;
	}

	public static void register() {
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof SuitCarrier carrier) ALL.add(new CaseStep(carrier));
		});
		ClientTickEvents.START_LEVEL_TICK.register(level -> {
			if (!ForeignWorlds.isActing()) now++;
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (CaseStep step : ALL) if (step.gone >= 0 && step.wearer != null && level.getPlayerByUUID(step.wearer) instanceof Player player && !level.getChunkSource().hasChunk(player.chunkPosition().x(), player.chunkPosition().z())) step.lost = now;
			ALL.removeIf(step -> step.isOver(now));
			for (Player player : level.players()) {
				CaseStep step = of(player);
				if (step != null) step.tick(level, player);
			}
		});
		OldWorld.forget(ALL::clear);
	}

	private boolean isOver(long time) {
		if (!carrier.isRemoved()) return false;
		if (gone < 0) gone = time;
		return isTooLate(time);
	}

	private boolean isTooLate(long time) {
		return Math.abs(time - Math.max(gone, lost)) > GRACE;
	}

	/** The one that began last. */
	private static CaseStep of(Player player) {
		CaseStep last = null;
		for (CaseStep step : ALL) if (step.isOn(player) && (last == null || (last.gone < 0 == step.gone < 0 ? step.ticks(player, 0f) < last.ticks(player, 0f) : step.gone < 0))) last = step;
		return last;
	}

	private boolean isOn(Player player) {
		if (!carrier.isRemoved() && carrier.level() == player.level()) {
			if (carrier.wearerId() != player.getId()) return false;
			wearer = player.getUUID();
			gone = lost = -1;
			if (ahead < 0) goesOn(player);
		} else {
			if (!player.getUUID().equals(wearer)) return false;
			if (gone < 0) gone = now;
			if (isTooLate(now)) return false;
		}
		return player.isAlive() && ticks(player, 0f) - Math.max(0, ahead) < CaseSequence.LENGTH + CaseSequence.LINGER;
	}

	/** From what was shown of it while its entity was not there. */
	private void goesOn(Player player) {
		ahead = 0;
		for (CaseStep step : ALL) {
			if (step == this || step.gone < 0 || !player.getUUID().equals(step.wearer) || step.carrier.isStoring() != carrier.isStoring()) continue;
			int behind = Math.round(step.ticks(player, 0f) - ticks(player, 0f));
			if (behind > 0 && behind <= AHEAD) ahead = behind;
		}
	}

	private float ticks(Player player, float partial) {
		return carrier.played(partial) + Math.max(0, ahead) + (gone < 0 ? 0f : now - gone);
	}

	private float at(Player player, float partial) {
		return CaseSequence.at(ticks(player, partial), carrier.isStoring());
	}

	/** The case is unfolding on that player, or folding back; or the pod of the Mark VII has them. */
	public static boolean isPlaying(Player player) {
		return of(player) != null || PodStep.isPlaying(player);
	}

	/** One's feet stay where they are. */
	public static boolean holds(LocalPlayer player) {
		CaseStep step = of(player);
		return step != null && step.ticks(player, 0f) < CaseSequence.LENGTH;
	}

	/** Null when there is nothing of the kind on them. */
	public static CasePose.Frame frame(Player player, float partial) {
		CaseStep step = of(player);
		return step == null ? null : new CasePose.Frame(step.at(player, partial), step.carrier.isStoring(), step.carrier.arm(), step.carrier.pieces(), step.carrier.enchanted());
	}

	/** The case somebody holds while the suit it has become is on them: there is nothing in that hand. */
	public static boolean isWorn(Player player, ItemStack held) {
		return held.is(Phase2Items.MARK_5_CASE) && !SuitCarrierItem.isLoaded(held) && SuitCall.wears(player, Phase1Suits.MARK_V);
	}

	/** In one's own eyes: the hand is back on the screen before a suit being stored is off it, and before the game says that it is off. */
	public static boolean isStillWorn(Player player, float partial) {
		CasePose.Frame frame = frame(player, partial);
		return frame != null && frame.storing && frame.t > CaseSequence.HELMET;
	}

	/** The breastplate to show on one's own arms. */
	public static ItemStack sleeves(Player player, ItemStack chest, float partial) {
		return isStillWorn(player, partial) ? new ItemStack(Phase1Items.piece(Phase1Suits.MARK_V, SuitPiece.CHEST)) : chest;
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private void tick(ClientLevel level, Player player) {
		float t = at(player, 0f);
		if (was < 0f) was = ticks(player, 0f) > 3f ? t : CaseSequence.at(0f, carrier.isStoring());
		hear(level, player, Math.min(was, t), Math.max(was, t));
		was = t;
		// It is set down where one looks. Then, on the ground in front of the body, a foot in it: only the head turns.
		if (Float.isNaN(yaw)) yaw = player.yBodyRot;
		float turned = Mth.wrapDegrees(player.getYHeadRot() - yaw);
		if (carrier.isStoring() ? t > CaseSequence.GRIP + 1f && t < CaseSequence.UNFOLD + 6f : t < CaseSequence.DOWN) yaw += Mth.clamp(turned, -TURNS, TURNS) * 0.6f;
		else if ((t < 1f || t > CaseSequence.GRIP + 1f) && Math.abs(turned) > NECK) yaw += Mth.clamp(turned - Math.copySign(NECK, turned), -TURNS, TURNS);
		player.yBodyRot = yaw;
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	/** The same moments both ways. */
	private void hear(ClientLevel level, Player player, float from, float to) {
		if (from == to) return;
		boolean storing = carrier.isStoring();
		if (passes(CaseSequence.DOWN, from, to)) CastFxHandler.sound(level, player, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6f, 1.2f);
		if (passes(CaseSequence.STEP + 1f, from, to)) CastFxHandler.sound(level, player, SoundEvents.PISTON_EXTEND, 0.5f, 1.7f);
		if (passes(CaseSequence.GRIP + 1f, from, to)) CastFxHandler.sound(level, player, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.8f, 1.2f);
		if (passes(CaseSequence.CLAMP, from, to)) {
			CastFxHandler.sound(level, player, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 1.1f);
			if (!storing) SuitUpFx.clamp(level, player, SuitPart.TORSO.place(player));
		}
		for (int i = 0; i <= CaseRig.CLICKS; i++) if (passes(CaseRig.beat(i), from, to) && carrier.pieces().contains(shutting(i).piece())) SuitUpFx.click(level, player, shutting(i).place(player));
		if (!carrier.pieces().contains(SuitPiece.HELMET)) return;
		if (passes(CaseSequence.VISOR, from, to)) CastFxHandler.sound(level, player, McuSounds.HELMET, 1f, 1f);
		if (passes(CaseSequence.LOCK, from, to)) CastFxHandler.sound(level, player, SoundEvents.IRON_DOOR_CLOSE, 0.5f, 1.7f);
		if (passes(CaseSequence.EYES, from, to) && !storing && carrier.pieces().size() == SuitPiece.values().length) SuitUpFx.complete(level, player);
	}

	/** Where a plate shuts on that beat: from the foot and from the chest in turn. */
	private static SuitPart shutting(int beat) {
		if (beat > 10) return SuitPart.HELMET;
		if (beat % 2 == 0) return beat < 8 ? SuitPart.LEGS : SuitPart.BOOTS;
		return beat < 5 ? SuitPart.TORSO : beat < 7 ? SuitPart.RIGHT_ARM : SuitPart.LEFT_GLOVE;
	}
}
