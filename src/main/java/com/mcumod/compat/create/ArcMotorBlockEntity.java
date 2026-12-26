package com.mcumod.compat.create;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerKineticScrollValueBehaviour;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.ticks.ContainerSingleItem;

/** The single place is for palladium: hoppers and funnels fill it, nothing takes it out. */
public class ArcMotorBlockEntity extends GeneratingKineticBlockEntity implements ContainerSingleItem {

	private static final int STOCK = 16;

	private ServerScrollValueBehaviour wanted;
	private ItemStack fuel = ItemStack.EMPTY;
	/** Ticks left of the ingot being used. */
	private int burning;
	/** A redstone signal holds it. */
	private boolean held;

	public ArcMotorBlockEntity(BlockPos pos, BlockState state) {
		super(ArcMotor.ENTITY, pos, state);
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour<?>> behaviours) {
		super.addBehaviours(behaviours);
		wanted = new ServerKineticScrollValueBehaviour(this);
		wanted.between(-256, 256);
		wanted.setValue(32);
		wanted.withCallback(speed -> updateGeneratedRotation());
		behaviours.add(wanted);
	}

	@Override
	public void initialize() {
		super.initialize();
		if (level != null && !level.isClientSide()) held = level.hasNeighborSignal(worldPosition);
		if (!hasSource() || getGeneratedSpeed() > getTheoreticalSpeed()) updateGeneratedRotation();
	}

	/** What the block says, for lack of the rest on the other side. */
	private boolean isRunning() {
		return getBlockState().getBlock() instanceof ArcMotorBlock && getBlockState().getValue(ArcMotorBlock.LIT);
	}

	private boolean wants() {
		return ArcMotorBlock.reactor(getBlockState()) != null && !held && wanted.getValue() != 0;
	}

	@Override
	public float getGeneratedSpeed() {
		if (!isRunning()) return 0f;
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		return output == null ? 0f : convertToDirection(Math.clamp(wanted.getValue(), -output.speed(), output.speed()), getBlockState().getValue(ArcMotorBlock.FACING));
	}

	@Override
	public float calculateAddedStressCapacity() {
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		return lastCapacityProvided = output == null ? 0f : output.force();
	}

	@Override
	public void tick() {
		super.tick();
		if (level == null || level.isClientSide() || !(getBlockState().getBlock() instanceof ArcMotorBlock)) return;
		boolean on = wants();
		int lasts = on ? ArcMotor.of(ArcMotorBlock.reactor(getBlockState())).ingot() : 0;
		if (lasts > 0) {
			if (burning <= 0 && !fuel.isEmpty()) {
				fuel.shrink(1);
				burning = lasts;
			}
			on = burning > 0;
			if (on) burning--;
			setChanged();
		}
		if (on == isRunning()) return;
		level.setBlock(worldPosition, getBlockState().setValue(ArcMotorBlock.LIT, on), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		updateGeneratedRotation();
		level.playSound(null, worldPosition, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.35f, 1.7f);
	}

	/** A neighbour changed. */
	void listen() {
		held = level.hasNeighborSignal(worldPosition);
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/** Puts that reactor in and gives back the one that was there; 0 only takes it. */
	void swap(ServerPlayer player, InteractionHand hand, int which) {
		int before = getBlockState().getValue(ArcMotorBlock.REACTOR);
		if (before == which) {
			tell(player);
			return;
		}
		if (which > 0) player.getItemInHand(hand).consume(1, player);
		if (before > 0 && !player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(new ItemStack(Phase1Items.reactors().get(before - 1)), Prediction.SERVER_ONLY);
		// It starts again by itself, at the speed and with the force of the new one.
		level.setBlock(worldPosition, getBlockState().setValue(ArcMotorBlock.REACTOR, which).setValue(ArcMotorBlock.LIT, false), Block.UPDATE_ALL);
		updateGeneratedRotation();
		level.playSound(null, worldPosition, which > 0 ? SoundEvents.VAULT_INSERT_ITEM : SoundEvents.VAULT_EJECT_ITEM, SoundSource.BLOCKS, 0.8f, 1.2f);
		if (which > 0) tell(player);
	}

	void feed(ServerPlayer player, ItemStack stack) {
		int room = STOCK - fuel.getCount();
		if (room > 0) {
			int put = Math.min(player.isShiftKeyDown() ? stack.getCount() : 1, room);
			fuel = new ItemStack(Phase1Items.PALLADIUM_INGOT, fuel.getCount() + put);
			stack.consume(put, player);
			setChanged();
			level.playSound(null, worldPosition, SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, 0.6f, 1.6f);
		}
		tell(player);
	}

	/** In a few words, over the hotbar. */
	void tell(ServerPlayer player) {
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		if (output == null) {
			player.sendOverlayMessage(Component.translatable("message.mcu.arc_motor.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		MutableComponent words = Component.translatable("message.mcu.arc_motor.speed", Math.min(Math.abs(wanted.getValue()), output.speed()), output.speed());
		if (output.ingot() > 0) {
			int minutes = (burning + fuel.getCount() * output.ingot()) / 1200;
			words.append(" · ").append(fuel.isEmpty() && burning <= 0 ? Component.translatable("message.mcu.arc_motor.hungry").withStyle(ChatFormatting.RED)
					: Component.translatable("message.mcu.arc_motor.fuel", minutes, fuel.getCount()));
		}
		if (held) words.append(" · ").append(Component.translatable("message.mcu.arc_motor.held").withStyle(ChatFormatting.RED));
		player.sendOverlayMessage(words);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		int which = state.getValue(ArcMotorBlock.REACTOR);
		if (which > 0) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Phase1Items.reactors().get(which - 1)));
	}

	// ------------------------------------------------------------------------------------------------ palladium

	@Override
	public ItemStack getTheItem() {
		return fuel;
	}

	@Override
	public void setTheItem(ItemStack stack) {
		fuel = stack;
		setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return STOCK;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return stack.is(Phase1Items.PALLADIUM_INGOT);
	}

	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	protected void write(ValueOutput out, boolean toClient) {
		super.write(out, toClient);
		if (!fuel.isEmpty()) out.store("Fuel", ItemStack.CODEC, fuel);
		out.putInt("Burning", burning);
	}

	@Override
	protected void read(ValueInput in, boolean fromServer) {
		super.read(in, fromServer);
		fuel = in.read("Fuel", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		burning = in.getIntOr("Burning", 0);
	}
}
