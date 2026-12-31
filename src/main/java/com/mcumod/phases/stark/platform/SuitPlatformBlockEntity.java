package com.mcumod.phases.stark.platform;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.PlatformCells;
import com.mcumod.core.suit.PlatformSequence.Manner;
import com.mcumod.core.suit.PlatformSequence.Phase;
import com.mcumod.core.suit.PlatformSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.power.CableNetworks;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The suit-up platform, kept in the middle one of its blocks: the floor it took the place of, the pieces of a suit, the current, and the clock.
 *
 * <p>The server has the clock and moves the pieces, one at a time and never copied: until its last plate has shut, a piece is here; from then
 * on it is on whoever stands there. Whatever stops it (they are hurt, gone, too far, the current fails, a block is broken, the game stops),
 * each piece is in one of the two places.
 */
public class SuitPlatformBlockEntity extends DresserBlockEntity {

	/** How far from the middle one may stand, in blocks. */
	public static final double REACH = 1.2;

	private final PlatformSequence sequence = new PlatformSequence();
	private UUID wearer;

	public SuitPlatformBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.PLATFORM_ENTITY, FloorPlan.PLATFORM, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ what it has, on both sides

	public PlatformSequence sequence() {
		return sequence;
	}

	@Override
	public boolean isBusy() {
		return sequence.isRunning();
	}

	/** Where one stands. */
	@Override
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(worldPosition.above());
	}

	@Override
	public boolean isInMiddle(Player player) {
		Vec3 off = player.position().subtract(middle());
		return off.horizontalDistance() <= REACH && Math.abs(off.y) < 0.75;
	}

	/** Whoever stands between its arms, or stood there a moment ago; null if they are not around. */
	@Override
	public Player wearer() {
		return level == null || wearer == null ? null : level.getPlayerByUUID(wearer);
	}

	// ------------------------------------------------------------------------------------------------ what one does with it

	public boolean tryStart(ServerPlayer player) {
		Ready ready = ready(player, false);
		if (ready == Ready.LACKS || ready == Ready.UNDRESS && lacks() > 0 && !isEmpty()) player.sendOverlayMessage(lacking(lacks(), ready == Ready.UNDRESS));
		else if (!ready.goes() && ready != Ready.BUSY) player.sendOverlayMessage(why(ready).copy().withStyle(ChatFormatting.RED));
		if (!ready.goes()) return false;
		start(player, ready);
		return true;
	}

	private void start(ServerPlayer player, Ready how) {
		boolean rough = false;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = how == Ready.DRESS ? piece(piece) : worn(player, piece);
			rough |= stack.getItem() instanceof MarkSuitPieceItem one && one.suit() == Phase1Suits.MARK_I;
		}
		wearer = player.getUUID();
		forgetCall();
		sequence.start(how == Ready.DRESS ? Phase.ASSEMBLING : Phase.DISASSEMBLING, rough ? Manner.ROUGH : Manner.FINE);
		sound(SoundEvents.PISTON_EXTEND, 0.8f, 0.6f);
		changed();
	}

	/** Somebody wants their suit: at once if they stand there, or as soon as they do. */
	@Override
	public Ready call(ServerPlayer player) {
		Ready ready = ready(player, true);
		if (ready != Ready.DRESS) return ready;
		if (isInMiddle(player)) start(player, ready);
		else await(player);
		return ready;
	}

	/** Takes the arc reactor out of the chest of whoever stands there, unless what they wear lives on it. */
	public boolean tryRemoveReactor(ServerPlayer player) {
		if (sequence.isRunning() || !isInMiddle(player)) return false;
		ItemStack reactor = ArcReactorItem.installed(player);
		if (reactor.isEmpty() || ArmorGantryBlockEntity.needsReactor(player) && !HeroPowers.isReopened(player)) return false;
		ArcReactorItem.uninstall(player);
		player.getInventory().placeItemBackInInventory(reactor, Prediction.SERVER_ONLY);
		sound(SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.6f);
		return true;
	}

	// ------------------------------------------------------------------------------------------------ every tick

	void tick(ServerLevel level) {
		if (!lookAfter(level)) return;
		if (awaited != null && !sequence.isRunning()) await();
		if (sequence.isRunning()) run();
		if (sequence.isRunning() || age % LOOKS == 0) hatches(level);
	}

	private void await() {
		if (level.getPlayerByUUID(awaited) instanceof ServerPlayer player && isInMiddle(player) && ready(player, false) == Ready.DRESS) {
			start(player, Ready.DRESS);
		} else if (--waits <= 0) {
			forgetCall();
			changed();
		}
	}

	private void run() {
		ServerPlayer player = (ServerPlayer) wearer();
		if (sequence.holdsWearer() && (player == null || !player.isAlive() || player.isSpectator() || player.hurtTime > 0 || !isInMiddle(player))) giveUp();
		for (SuitPiece piece : sequence.tick()) {
			if (move(player, piece)) continue;
			giveUp();
			break;
		}
		if (!sequence.isComplete()) return;
		sound(SoundEvents.IRON_DOOR_CLOSE, 0.8f, 1.4f);
		boolean off = sequence.phase() == Phase.DISASSEMBLING;
		UUID whose = wearer;
		sequence.stop();
		wearer = null;
		changed();
		if (off) putAway((ServerLevel) level, whose);
	}

	private void giveUp() {
		sequence.giveUp();
		sound(SoundEvents.PISTON_CONTRACT, 0.8f, 0.5f);
		changed();
	}

	/** @return false if it cannot go on */
	private boolean move(ServerPlayer player, SuitPiece piece) {
		if (sequence.phase() == Phase.ASSEMBLING) return putOn(player, piece);
		takeOff(player, piece);
		return true;
	}

	@Override
	void stop() {
		sequence.stop();
	}

	/** One falls into those that gape, and is lifted by those that no longer do. */
	private void hatches(ServerLevel level) {
		float beat = sequence.beat(0f);
		for (int i = 0; i < plan.count(); i++) {
			int hatch = PlatformCells.hatch(PlatformCells.x(i), PlatformCells.z(i), SuitPlatformBlock.quarters(facing()));
			BlockPos pos = cell(i);
			if (hatch < 0 || !CableNetworks.isThere(level, pos)) continue;
			BlockState now = level.getBlockState(pos), then = block(i).setValue(SuitPlatformBlock.OPEN, sequence.isRunning() && PlatformCells.gapes(hatch, beat));
			if (now == then || !isOwn(now, pos)) continue;
			if (!then.getValue(SuitPlatformBlock.OPEN)) Block.pushEntitiesUp(now, then, level, pos);
			level.setBlock(pos, then, QUIETLY);
		}
	}

	// ------------------------------------------------------------------------------------------------ for others to see

	/** Client: the same clock, between two words of the server. */
	@Override
	void follow() {
		if (sequence.isRunning()) sequence.tick();
		super.follow();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		Phase phase = phase(input.getStringOr("phase", ""));
		int ticks = input.getIntOr("ticks", 0);
		boolean here = level != null && level.isClientSide();
		// A tick or two of difference is only the way it has come: no need to jump back.
		if (!here || phase != sequence.phase() || Math.abs(ticks - sequence.ticks()) > 3) {
			sequence.restore(phase, input.getBooleanOr("rough", false) ? Manner.ROUGH : Manner.FINE, ticks, input.getFloatOr("from", 0f));
		}
		wearer = input.read("wearer", UUIDUtil.CODEC).orElse(null);
	}

	private static Phase phase(String name) {
		for (Phase phase : Phase.values()) if (phase.name().equals(name)) return phase;
		return Phase.IDLE;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("phase", sequence.phase().name());
		output.putBoolean("rough", sequence.manner() == Manner.ROUGH);
		output.putInt("ticks", sequence.ticks());
		output.putFloat("from", sequence.from());
		output.storeNullable("wearer", UUIDUtil.CODEC, wearer);
	}
}
