package com.mcumod.phases.phase1.block;

import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The armour that was left in a gantry, see {@link ArmorGantryBlock}. One that was saved while it dressed somebody has what they did not wear
 * yet: a piece was always in one of the two places.
 */
public class ArmorGantryBlockEntity extends BlockEntity {

	private final NonNullList<ItemStack> rack = NonNullList.withSize(SuitPiece.values().length, ItemStack.EMPTY);

	public ArmorGantryBlockEntity(BlockPos pos, BlockState state) {
		super(Phase1Blocks.ARMOR_GANTRY_ENTITY, pos, state);
	}

	public ItemStack rackPiece(SuitPiece piece) {
		return rack.get(piece.ordinal());
	}

	public boolean rackIsEmpty() {
		return rack.stream().allMatch(ItemStack::isEmpty);
	}

	/** Everything, into their inventory or at their feet. */
	void giveBack(ServerPlayer player) {
		if (rackIsEmpty()) return;
		for (int i = 0; i < rack.size(); i++) {
			ItemStack piece = rack.set(i, ItemStack.EMPTY);
			if (!piece.isEmpty()) player.getInventory().placeItemBackInInventory(piece, Prediction.SERVER_ONLY);
		}
		setChanged();
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (level != null) Containers.dropContents(level, pos, rack);
		super.preRemoveSideEffects(pos, state);
	}

	// ---------------------------------------------------------------- for all suits

	/** Wears something the reactor powers. */
	public static boolean needsReactor(Player player) {
		for (SuitPiece p : SuitPiece.values()) {
			if (player.getItemBySlot(slotOf(p)).getItem() instanceof MarkSuitPieceItem worn && worn.suit().isPowered()) return true;
		}
		return false;
	}

	public static EquipmentSlot slotOf(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> EquipmentSlot.FEET;
			case LEGS -> EquipmentSlot.LEGS;
			case CHEST -> EquipmentSlot.CHEST;
			case HELMET -> EquipmentSlot.HEAD;
		};
	}

	// ---------------------------------------------------------------- persistence & sync

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		for (int i = 0; i < rack.size(); i++) rack.set(i, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, rack);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, rack, true);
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
