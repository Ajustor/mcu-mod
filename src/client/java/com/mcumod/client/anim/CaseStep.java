package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.SuitUpFx;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuSounds;
import com.mcumod.core.suit.CaseClock;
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
public final class CaseStep extends CaseClock<Player> {

	/** How far the head turns before the body follows, and how fast that does, in degrees. */
	private static final float NECK = 50f, TURNS = 14f;

	private static final List<CaseStep> ALL = new ArrayList<>();
	/** Ticks of this game: the time of the world is said by the server now and then, and goes back when that comes late. */
	private static long now;

	private final SuitCarrier carrier;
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
			for (CaseStep step : ALL) if (step.left() != null && level.getPlayerByUUID(step.left()) instanceof Player player && !level.getChunkSource().hasChunk(player.chunkPosition().x(), player.chunkPosition().z())) step.isLost(now);
			ALL.removeIf(step -> step.isOver(now));
			for (Player player : level.players()) {
				CaseStep step = of(player);
				if (step != null) step.tick(level, player);
			}
		});
		OldWorld.forget(ALL::clear);
	}

	private static CaseStep of(Player player) {
		CaseStep last = of(ALL, player, now);
		return player.isAlive() ? last : null;
	}

	@Override
	protected float played(float partial) {
		return carrier.played(partial);
	}

	@Override
	protected boolean isStoring() {
		return carrier.isStoring();
	}

	@Override
	protected boolean isGone() {
		return carrier.isRemoved();
	}

	@Override
	protected boolean isNear(Player player) {
		return carrier.level() == player.level();
	}

	@Override
	protected boolean isWornBy(Player player) {
		return carrier.wearerId() == player.getId();
	}

	@Override
	protected UUID id(Player player) {
		return player.getUUID();
	}

	private float at(float partial) {
		return CaseSequence.at(ticks(partial, now), carrier.isStoring());
	}

	/** The case is unfolding on that player, or folding back; or the pod of the Mark VII has them. */
	public static boolean isPlaying(Player player) {
		return of(player) != null || PodStep.isPlaying(player);
	}

	/** One's feet stay where they are. */
	public static boolean holds(LocalPlayer player) {
		CaseStep step = of(player);
		return step != null && step.ticks(0f, now) < CaseSequence.LENGTH;
	}

	/** Null when there is nothing of the kind on them. */
	public static CasePose.Frame frame(Player player, float partial) {
		CaseStep step = of(player);
		return step == null ? null : new CasePose.Frame(step.at(partial), step.carrier.isStoring(), step.carrier.arm(), step.carrier.pieces(), step.carrier.enchanted());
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
		float t = at(0f);
		if (was < 0f) was = ticks(0f, now) > 3f ? t : CaseSequence.at(0f, carrier.isStoring());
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
