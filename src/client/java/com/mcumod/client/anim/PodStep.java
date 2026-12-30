package com.mcumod.client.anim;

import com.mcumod.client.OldWorld;
import com.mcumod.client.anim.PodPose.Base;
import com.mcumod.client.anim.PodPose.Frame;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.SuitUpFx;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuSounds;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PodHeading;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The pod of the Mark VII around whoever called it, on the clock of its {@link SuitCarrier}: how it follows them, when it goes on its own, how
 * far they lie in the air, and what is heard. Nothing of theirs is taken over: they look around and move as they like.
 */
public final class PodStep {

	/** Ticks it goes on without the entity, which may come back: one's own game loses sight of it when one is sent elsewhere, until the ground there has come. */
	private static final int GRACE = 5;
	/** Ticks it may be ahead of the server, rather than go back. */
	private static final int AHEAD = 10;
	/** Ticks it takes to lie flat, or to be on one's feet again; what a pod on its own keeps of its speed each tick. */
	private static final float TIPS = 8f, KEEPS = 0.88f;

	private static final List<PodStep> ALL = new ArrayList<>();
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
	/** Its clock on the last tick. */
	private float was = -1f;
	private float prone, before;
	private PodHeading heading;
	private Alone alone;

	/** A pod that has let go of its owner: it goes on as they went, less and less. */
	private static final class Alone {
		private final float yaw, lean, scale;
		private Vec3 at, before, speed;

		Alone(Vec3 at, Vec3 speed, float yaw, float lean, float scale) {
			this.at = before = at;
			this.speed = speed;
			this.yaw = yaw;
			this.lean = lean;
			this.scale = scale;
		}

		/** @param owner null when it is on its own from the start: they brake as their suit wakes up, and it is above them */
		void tick(Player owner) {
			before = at;
			speed = speed.scale(KEEPS);
			if (owner != null) speed = new Vec3(speed.x, Math.max(speed.y, Math.min(0, owner.getY() - owner.yo)), speed.z);
			at = at.add(speed);
		}

		Base base(float partial) {
			return new Base(before.lerp(at, partial), yaw, lean, scale);
		}
	}

	private PodStep(SuitCarrier carrier) {
		this.carrier = carrier;
	}

	public static void register() {
		ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof SuitCarrier carrier) ALL.add(new PodStep(carrier));
		});
		ClientTickEvents.START_LEVEL_TICK.register(level -> {
			if (!ForeignWorlds.isActing()) now++;
		});
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			for (PodStep step : ALL) if (step.gone >= 0 && step.wearer != null && level.getPlayerByUUID(step.wearer) instanceof Player player && !level.getChunkSource().hasChunk(player.chunkPosition().x(), player.chunkPosition().z())) step.lost = now;
			ALL.removeIf(step -> step.isOver());
			for (Player player : level.players()) if (of(player) instanceof PodStep step) step.tick(level, player);
			for (PodStep step : ALL) if (step.carrier.isAlone() && !step.carrier.isRemoved() && step.carrier.level() == level) step.tick(level, null);
		});
		OldWorld.forget(ALL::clear);
		PodSight.register(); // after this one every tick: it looks at where the pod is then
	}

	private boolean isOver() {
		if (carrier.isAlive() && !carrier.isRemoved()) return !carrier.isPod();
		if (gone < 0) gone = now;
		return isTooLate();
	}

	private boolean isTooLate() {
		return now - Math.max(gone, lost) > GRACE;
	}

	/** The one that began last. */
	private static PodStep of(Player player) {
		PodStep last = null;
		for (PodStep step : ALL) if (step.isOn(player) && (last == null || (last.gone < 0 == step.gone < 0 ? step.ticks(player, 0f) < last.ticks(player, 0f) : step.gone < 0))) last = step;
		return last;
	}

	private boolean isOn(Player player) {
		if (!carrier.isPod()) return false;
		if (!carrier.isRemoved() && carrier.level() == player.level()) {
			if (carrier.podWearerId() != player.getId()) return false;
			wearer = player.getUUID();
			gone = lost = -1;
			if (ahead < 0) goesOn(player);
		} else {
			if (!player.getUUID().equals(wearer)) return false;
			if (gone < 0) gone = now;
			if (isTooLate()) return false;
		}
		return player.isAlive() && !player.isSpectator() && ticks(player, 0f) * carrier.pace() < PodSequence.GONE;
	}

	/** From what was shown of it while its entity was not there, and that is over: this one may be lost sight of in its turn. */
	private void goesOn(Player player) {
		ahead = 0;
		for (PodStep step : ALL) {
			if (step == this || !step.carrier.isRemoved() && step.carrier.level() == player.level() || !player.getUUID().equals(step.wearer) || step.carrier.isStoring() != carrier.isStoring()) continue;
			int behind = Math.round(step.ticks(player, 0f) - ticks(player, 0f));
			if (behind > 0 && behind <= AHEAD) ahead = behind;
			step.wearer = null;
		}
	}

	private float ticks(Player player, float partial) {
		return carrier.played(partial) + Math.max(0, ahead) + (gone < 0 || player == null ? 0f : now - gone);
	}

	private float at(Player player, float partial) {
		return PodSequence.at(ticks(player, partial) * carrier.pace(), carrier.isStoring());
	}

	/** The suit is shutting on that player, or coming off them. */
	public static boolean isPlaying(Player player) {
		PodStep step = of(player);
		return step != null && (step.carrier.isStoring() || step.at(player, 0f) < PodSequence.LENGTH + 2f * GRACE * step.carrier.pace()); // what it has put on is said a moment later
	}

	/** Something of it may be in sight while they are not. */
	public static boolean isAround(Entity entity) {
		return !ALL.isEmpty() && entity instanceof Player player && of(player) != null;
	}

	/** Null when there is nothing of the kind around them. */
	public static Frame frame(Player player, float partial) {
		PodStep step = of(player);
		return step == null ? null : step.late(step.frame(player, step.at(player, partial), partial), partial);
	}

	/** Of a pod that takes away a suit nobody is in; null for the others. */
	public static Frame alone(SuitCarrier carrier, float partial) {
		if (!carrier.isAlone()) return null;
		for (PodStep step : ALL) if (step.carrier == carrier) return step.late(step.frame(null, step.at(null, partial), partial), partial);
		return null;
	}

	private Frame late(Frame frame, float partial) {
		return frame.late(PodSight.late(carrier, frame, partial));
	}

	/**
	 * Whatever shows the pod of a ramp around somebody, or null.
	 *
	 * @param id     its number, or less than 0: the ramp may hear of it a moment after us
	 * @param target the number of whoever that pod goes to @param at where they are, when it comes for a suit that nobody is in
	 */
	static SuitCarrier around(Level level, int id, int target, Vec3 at) {
		for (PodStep step : ALL) {
			SuitCarrier one = step.carrier;
			if (one.level() != level || !one.isPod()) continue;
			if (id >= 0 ? one.getId() == id : target >= 0 && (one.podWearerId() == target || one.isAlone() && at != null && one.position().distanceToSqr(at) < 4)) return one;
		}
		return null;
	}

	/** Whom it is on, as long as it is what is seen around them. */
	static Player wearer(SuitCarrier carrier) {
		return carrier.level().getEntity(carrier.podWearerId()) instanceof Player player && of(player) instanceof PodStep step && step.carrier == carrier ? player : null;
	}

	/** It still draws its pod. */
	static boolean draws(Frame frame) {
		return frame != null && (frame.storing() ? frame.t() > 0f : frame.t() < PodSequence.GONE);
	}

	/** Ticks of its sequence since that was over; less than 0 until then. */
	static float over(SuitCarrier carrier, float partial) {
		for (PodStep step : ALL) if (step.carrier == carrier) return step.ticks(wearer(carrier), partial) * carrier.pace() - PodSequence.GONE;
		return 0f;
	}

	/** Where it has the pod by itself, wherever that is seen. */
	static Frame raw(SuitCarrier carrier, float partial) {
		Player wearer = wearer(carrier);
		if (wearer == null && !carrier.isAlone()) return null;
		for (PodStep step : ALL) if (step.carrier == carrier) return step.frame(wearer, step.at(wearer, partial), partial);
		return null;
	}

	private Frame frame(Player player, float t, float partial) {
		float turn = heading == null || player == null || carrier.isStoring() ? 0f : -heading.behind(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), partial) * Mth.DEG_TO_RAD;
		return new Frame(t, carrier.isStoring(), carrier.pieces(), carrier.enchanted(), drawn(player, t), carrier.reactor(), Mth.smoothstep(Mth.lerp(partial, before, prone)), turn, alone == null ? null : alone.base(partial), player == null || !BodyAnim.flies(player));
	}

	/** Until it is worn: the game may say so a moment later. */
	private Set<SuitPiece> drawn(Player player, float t) {
		Set<SuitPiece> all = carrier.pieces();
		if (carrier.isStoring() || t <= PodSequence.LENGTH) return all;
		if (player == null || t > PodSequence.LENGTH + 2f * GRACE * carrier.pace()) return EnumSet.noneOf(SuitPiece.class);
		all.removeIf(piece -> wears(player, piece));
		return all;
	}

	private static boolean wears(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem suit && suit.suit() == Phase1Suits.MARK_VII;
	}

	/** The breastplate to show on one's own arms: that of a suit being stored is off already for the game. */
	public static ItemStack sleeves(Player player, ItemStack chest, float partial) {
		Frame frame = frame(player, partial);
		return frame != null && frame.storing() && frame.t() > PodSequence.LENGTH && frame.pieces().contains(SuitPiece.CHEST) ? new ItemStack(Phase1Items.piece(Phase1Suits.MARK_VII, SuitPiece.CHEST)) : chest;
	}

	// ------------------------------------------------------------------------------------------------ every tick

	private void tick(ClientLevel level, Player player) {
		boolean storing = carrier.isStoring();
		float t = at(player, 0f), goal = carrier.isFalling() ? 1f : 0f;
		if (was < 0f) {
			boolean late = ticks(player, 0f) > 3f;
			was = late ? t : PodSequence.at(0f, storing);
			if (late) prone = goal;
			if (player != null) heading = PodSight.heading(player);
		}
		before = prone;
		prone = Mth.approach(prone, goal, Math.max(1f, carrier.pace()) / TIPS);
		if (heading != null) heading.tick(player.yBodyRot, t);
		if (alone != null) alone.tick(player);
		else if (storing ? t <= PodSequence.DOORS : t >= PodSequence.LEAVES) {
			alone = player == null ? new Alone(carrier.position(), Vec3.ZERO, carrier.getYRot(), 0f, 1f)
					: new Alone(player.position(), player.position().subtract(player.xo, player.yo, player.zo), player.yBodyRot, PodPose.lean(BodyAnim.lean(player, 1f), Mth.smoothstep(prone)), player.getScale());
		}
		Entity at = player == null ? carrier : player;
		if (t > 0f && t < PodSequence.GONE && was != t) ThrusterFx.roar(carrier, 0.5f + 0.5f * PodSequence.jets(t), 0.8f);
		hear(level, player, at, Math.min(was, t), Math.max(was, t));
		was = t;
	}

	private static boolean passes(float moment, float from, float to) {
		return from < moment && moment <= to;
	}

	/** The same moments both ways. */
	private void hear(ClientLevel level, Player player, Entity at, float from, float to) {
		if (from == to) return;
		if (passes(PodSequence.DOORS, from, to)) CastFxHandler.sound(level, at, SoundEvents.PISTON_EXTEND, 0.7f, 1.4f);
		if (passes(PodSequence.OUT, from, to)) CastFxHandler.sound(level, at, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1f, 1.1f);
		if (passes(PodSequence.UNFOLD, from, to)) CastFxHandler.sound(level, at, SoundEvents.IRON_TRAPDOOR_OPEN, 0.7f, 1.5f);
		if (passes(PodSequence.SHUTS, from, to)) CastFxHandler.sound(level, at, SoundEvents.PISTON_CONTRACT, 0.7f, 1.4f);
		if (passes(PodSequence.BACK, from, to)) {
			CastFxHandler.sound(level, at, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 1.1f);
			if (player != null && !carrier.isStoring()) SuitUpFx.clamp(level, player, SuitPart.TORSO.place(player));
		}
		if (player != null) for (Plate plate : Plate.values()) {
			if (plate != Plate.VISOR && carrier.pieces().contains(plate.piece()) && passes(PodSequence.shuts(plate) + PlateSequence.CLICK, from, to)) SuitUpFx.click(level, player, part(plate.piece()).place(player));
		}
		if (!carrier.pieces().contains(SuitPiece.HELMET)) return;
		if (passes(PodSequence.MASK, from, to)) CastFxHandler.sound(level, at, McuSounds.HELMET, 1f, 1f);
		if (passes(PodSequence.LOCK, from, to)) CastFxHandler.sound(level, at, SoundEvents.IRON_DOOR_CLOSE, 0.5f, 1.7f);
		if (passes(PodSequence.EYES, from, to) && player != null && !carrier.isStoring() && carrier.pieces().size() == SuitPiece.values().length) SuitUpFx.complete(level, player);
	}

	private static SuitPart part(SuitPiece piece) {
		return switch (piece) {
			case HELMET -> SuitPart.HELMET;
			case CHEST -> SuitPart.TORSO;
			case LEGS -> SuitPart.LEGS;
			case BOOTS -> SuitPart.BOOTS;
		};
	}
}
