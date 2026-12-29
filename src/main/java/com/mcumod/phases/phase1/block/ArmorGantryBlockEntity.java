package com.mcumod.phases.phase1.block;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.attachment.SuitLock;
import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.power.MachineBuffer;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Armor gantry: stores a Mark suit on its rack and runs the animated equip / unequip sequence.
 *
 * <p>Server authoritative. Clients receive {@code phase/ticks/rack} through the vanilla block entity update packet
 * and interpolate the animation locally between updates (see {@code ArmorGantryRenderer}).
 *
 * <p>Interruption safety (acceptance criterion 2): pieces are MOVED one at a time (see {@link GantrySequence}).
 * Operator hurt, gone, disconnected or too far → sequence aborted, every piece is either on the rack or on the
 * player. Block broken → rack contents dropped. Never copied, never deleted.
 */
public class ArmorGantryBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	/** Max distance (blocks) from the platform centre before the sequence aborts. */
	private static final double MAX_OPERATOR_DISTANCE = 1.2;

	private final NonNullList<ItemStack> rack = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);
	private final GantrySequence sequence = new GantrySequence();
	/** Only putting a suit on uses it: nobody is ever kept in one for want of current. */
	private final MachineBuffer power = new MachineBuffer(StarkPower.GANTRY_CAPACITY, this::setChanged);
	private UUID operator;
	/** Client: the sequence being shown, which outlives the real one until the arms are folded. */
	private GantrySequence.Phase shown = GantrySequence.Phase.IDLE;
	private int shownTicks, folding;

	public ArmorGantryBlockEntity(BlockPos pos, BlockState state) {
		super(Phase1Blocks.ARMOR_GANTRY_ENTITY, pos, state);
	}

	// ---------------------------------------------------------------- queries (both sides)

	@Override
	public MachineBuffer power() {
		return power;
	}

	public GantrySequence sequence() {
		return sequence;
	}

	public ItemStack rackPiece(SuitPiece piece) {
		return rack.get(piece.ordinal());
	}

	public boolean rackIsEmpty() {
		return rack.stream().allMatch(ItemStack::isEmpty);
	}

	/** Where the operator stands: on top of the platform block. */
	public Vec3 platformCenter() {
		return Vec3.atBottomCenterOf(worldPosition.above());
	}

	// ---------------------------------------------------------------- interactions (server)

	/** Hangs a piece on the rack. Moves exactly one item out of {@code stack}. */
	public boolean hang(ItemStack stack) {
		if (sequence.isRunning() || !MarkSuitPieceItem.isStationOnly(stack)) return false;
		MarkSuitPieceItem item = (MarkSuitPieceItem) stack.getItem();
		int slot = item.piece().ordinal();
		if (!rack.get(slot).isEmpty()) return false;
		rack.set(slot, stack.split(1));
		changed();
		return true;
	}

	/** Hands the top rack piece back to someone standing beside the platform. */
	public boolean unhang(ServerPlayer player) {
		if (sequence.isRunning() || player.position().distanceTo(platformCenter()) <= MAX_OPERATOR_DISTANCE) return false;
		for (int i = rack.size() - 1; i >= 0; i--) {
			ItemStack piece = rack.get(i);
			if (piece.isEmpty()) continue;
			rack.set(i, ItemStack.EMPTY);
			player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY);
			changed();
			return true;
		}
		return false;
	}

	/** Starts assembly (rack → player) or disassembly (player → rack) depending on what is where. */
	public boolean tryStart(ServerPlayer player) {
		if (sequence.isRunning()) return false;
		if (player.position().distanceTo(platformCenter()) > MAX_OPERATOR_DISTANCE) return false;

		// Partial states (e.g. after an interrupted sequence) are resumable in both directions: transfer() skips
		// pieces that are already where they should be. Assembly wins when both are possible (finish the suit).
		// Without the current to finish it, whatever is worn already comes off instead.
		// The reactor of the suit itself is enough to put it on, and what is bolted on comes off without any.
		boolean powered = HeroPowers.has(player, HeroProfile.IRON_MAN) || HeroPowers.opens(player, SuitReactor.get(rack.get(SuitPiece.CHEST.ordinal())));
		boolean dress = powered && !rackIsEmpty() && targetSlotsFree(player), undress = wornMarkPieces(player) > 0 && rackSlotsFreeFor(player);
		long lacks = dress ? StarkPower.gantryLacks((int) rack.stream().filter(piece -> !piece.isEmpty()).count(), power.amount) : 0;
		if (lacks > 0) player.sendOverlayMessage(lacking(lacks, undress));
		GantrySequence.Phase phase;
		if (dress && lacks == 0) phase = GantrySequence.Phase.ASSEMBLING;
		else if (undress) phase = GantrySequence.Phase.DISASSEMBLING;
		else return false;

		operator = player.getUUID();
		sequence.start(phase);
		level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.6f);
		changed();
		return true;
	}

	private static Component lacking(long much, boolean undress) {
		return Component.translatable(undress ? "message.mcu.gantry_undresses" : "message.mcu.gantry_lacks", much).withStyle(ChatFormatting.RED);
	}

	/** Wears something the reactor powers. */
	public static boolean needsReactor(Player player) {
		for (SuitPiece p : SuitPiece.values()) {
			if (player.getItemBySlot(slotOf(p)).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered()) return true;
		}
		return false;
	}

	/**
	 * Takes the arc reactor out of the player's chest and gives the item back. Refused while a sequence runs or
	 * while the player wears any suit piece that depends on it (Mark pieces or the prototype harness), and has no reactor of its own.
	 */
	public boolean tryRemoveReactor(ServerPlayer player) {
		if (sequence.isRunning()) return false;
		ItemStack reactor = ArcReactorItem.installed(player);
		if (reactor.isEmpty() || needsReactor(player) && !HeroPowers.isReopened(player)) return false;
		ArcReactorItem.uninstall(player);
		player.getInventory().placeItemBackInInventory(reactor, Prediction.SERVER_ONLY);
		level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8f, 1.6f);
		return true;
	}

	// ---------------------------------------------------------------- ticking

	public static void serverTick(Level level, BlockPos pos, BlockState state, ArmorGantryBlockEntity be) {
		if (!be.sequence.isRunning()) return;
		ServerPlayer player = be.operator == null ? null : (ServerPlayer) level.getPlayerByUUID(be.operator);
		if (player == null || !player.isAlive() || player.hurtTime > 0
				|| player.position().distanceTo(be.platformCenter()) > MAX_OPERATOR_DISTANCE) {
			be.abort();
			return;
		}
		if (be.sequence.tick() == GantrySequence.Step.TRANSFER) {
			be.transfer(player, be.sequence.currentPiece());
		}
		if (be.sequence.isComplete()) {
			be.finish();
		} else if (be.sequence.ticks() % 5 == 0) {
			// Periodic resync so late joiners / lagging clients converge on the same animation frame.
			be.changed();
		}
	}

	/** Client: advance locally between server updates for a smooth animation. Never moves items. */
	public static void clientTick(Level level, BlockPos pos, BlockState state, ArmorGantryBlockEntity be) {
		if (be.sequence.isRunning()) {
			if (!be.sequence.isComplete()) be.sequence.tick();
			be.shown = be.sequence.phase();
			be.shownTicks = be.sequence.ticks();
			be.folding = 0;
		} else if (be.shown != GantrySequence.Phase.IDLE && ++be.folding >= GantrySequence.TICKS_PER_PIECE) {
			be.shown = GantrySequence.Phase.IDLE;
		}
	}

	/** Client: what the arms are doing, or have just done. */
	public GantrySequence.Phase shownPhase() {
		return shown;
	}

	public int shownTicks() {
		return shownTicks;
	}

	/** Client: ticks since the sequence ended, 0 while it runs. */
	public int foldingTicks() {
		return folding;
	}

	private void transfer(ServerPlayer player, SuitPiece piece) {
		EquipmentSlot slot = slotOf(piece);
		int i = piece.ordinal();
		SuitLock lock = player.getAttachedOrCreate(McuAttachments.SUIT_LOCK);
		if (sequence.phase() == GantrySequence.Phase.ASSEMBLING) {
			ItemStack piece0 = rack.get(i);
			if (piece0.isEmpty() || !player.getItemBySlot(slot).isEmpty()) return;
			if (!power.use(StarkPower.GANTRY_PIECE)) { // it had enough when it started: somebody meddled with it
				player.sendOverlayMessage(lacking(StarkPower.gantryLacks(1, power.amount), false));
				abort();
				return;
			}
			// Seal first, then move: the suit rule never sees an unsealed Mark piece.
			player.setAttached(McuAttachments.SUIT_LOCK, lock.seal(i));
			rack.set(i, ItemStack.EMPTY);
			piece0.remove(Phase1Items.SPENT_LASERS); // hung there by hand, after a death
			player.setItemSlot(slot, piece0);
		} else {
			ItemStack worn = player.getItemBySlot(slot);
			if (!MarkSuitPieceItem.isStationOnly(worn) || !rack.get(i).isEmpty()) return;
			player.setItemSlot(slot, ItemStack.EMPTY);
			worn.remove(Phase1Items.SPENT_LASERS); // the station fits new cartridges
			rack.set(i, worn);
			player.setAttached(McuAttachments.SUIT_LOCK, lock.unseal(i));
		}
		((ServerLevel) level).playSound(null, worldPosition, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.35f, 1.7f);
		changed();
	}

	private void finish() {
		level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 1.4f);
		reset();
	}

	private void abort() {
		level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8f, 0.5f);
		reset();
	}

	private void reset() {
		sequence.stop();
		operator = null;
		changed();
	}

	private void changed() {
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		// Abort first: nothing in flight, so every piece is either here (dropped) or on the player.
		sequence.stop();
		if (level != null) Containers.dropContents(level, pos, rack);
		super.preRemoveSideEffects(pos, state);
	}

	// ---------------------------------------------------------------- helpers

	public static EquipmentSlot slotOf(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> EquipmentSlot.FEET;
			case LEGS -> EquipmentSlot.LEGS;
			case CHEST -> EquipmentSlot.CHEST;
			case HELMET -> EquipmentSlot.HEAD;
		};
	}

	/** Every piece on the rack has an empty slot waiting for it (no other armour in the way). */
	private boolean targetSlotsFree(Player player) {
		for (SuitPiece p : SuitPiece.values()) {
			if (!rack.get(p.ordinal()).isEmpty() && !player.getItemBySlot(slotOf(p)).isEmpty()) return false;
		}
		return true;
	}

	/** Every station-only piece the player wears has an empty rack slot to go back to. */
	private boolean rackSlotsFreeFor(Player player) {
		for (SuitPiece p : SuitPiece.values()) {
			if (MarkSuitPieceItem.isStationOnly(player.getItemBySlot(slotOf(p))) && !rack.get(p.ordinal()).isEmpty()) return false;
		}
		return true;
	}

	private static int wornMarkPieces(Player player) {
		int n = 0;
		for (SuitPiece p : SuitPiece.values()) {
			if (MarkSuitPieceItem.isStationOnly(player.getItemBySlot(slotOf(p)))) n++;
		}
		return n;
	}

	// ---------------------------------------------------------------- persistence & sync

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int i = 0; i < rack.size(); i++) rack.set(i, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, rack);
		GantrySequence.Phase phase = GantrySequence.Phase.valueOf(input.getStringOr("phase", "IDLE"));
		sequence.restore(phase, input.getIntOr("ticks", 0));
		operator = input.read("operator", UUIDUtil.CODEC).orElse(null);
		power.read(input);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, rack, true);
		output.putString("phase", sequence.phase().name());
		output.putInt("ticks", sequence.ticks());
		output.storeNullable("operator", UUIDUtil.CODEC, operator);
		power.write(output);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
