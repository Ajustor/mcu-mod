package com.mcumod.compat.create;

import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.stark.ReactorBay;
import com.mcumod.phases.stark.jarvis.Measure;
import com.mcumod.phases.stark.jarvis.Probes;
import com.mcumod.phases.stark.jarvis.Reading;
import com.mcumod.phases.stark.menu.ReactorMenu;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerKineticScrollValueBehaviour;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.ticks.ContainerSingleItem;

/** The single place is for palladium: hoppers and funnels fill it, nothing takes it out. */
public class ArcMotorBlockEntity extends GeneratingKineticBlockEntity implements ContainerSingleItem, ReactorMenu.Host {

	private final ReactorBay bay = new ReactorBay();
	private ServerScrollValueBehaviour wanted;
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

	/** For a sensor. */
	Reading read() {
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		if (output == null) return Reading.of(ArcMotor.KIND, List.of(Measure.flag(Probes.REACTOR, false)), List.of());
		List<Measure> measures = new ArrayList<>(List.of(Measure.flag(Probes.RUNNING, isRunning()), Measure.amount(ArcMotor.SPEED, Math.round(Math.abs(getSpeed())), output.speed())));
		List<Identifier> troubles = new ArrayList<>();
		ShaftProbe.stress(this, measures, troubles);
		Probes.palladium(bay, output.ingot(), measures, troubles);
		return Reading.of(ArcMotor.KIND, measures, troubles);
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
			on = bay.burn(lasts);
			setChanged();
		}
		if (on == isRunning()) return;
		level.setBlock(worldPosition, getBlockState().setValue(ArcMotorBlock.LIT, on), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		updateGeneratedRotation();
		ReactorBay.startSound(level, worldPosition, on);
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
		ReactorBay.exchange(player, hand, before, which);
		plug(which);
		if (which > 0) tell(player);
	}

	@Override
	public ReactorBay bay() {
		return bay;
	}

	@Override
	public int plugged() {
		return getBlockState().getValue(ArcMotorBlock.REACTOR);
	}

	@Override
	public void plug(int which) {
		// It starts again by itself, at the speed and with the force of the new one.
		level.setBlock(worldPosition, getBlockState().setValue(ArcMotorBlock.REACTOR, which).setValue(ArcMotorBlock.LIT, false), Block.UPDATE_ALL);
		updateGeneratedRotation();
		ReactorBay.exchangeSound(level, worldPosition, which);
	}

	@Override
	public int shown(int data) {
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		if (data == ReactorMenu.TURNS) return 1;
		if (output == null) return 0;
		return switch (data) {
			case ReactorMenu.NOW -> isRunning() ? Math.min(Math.abs(wanted.getValue()), output.speed()) : 0;
			case ReactorMenu.MOST -> output.speed();
			case ReactorMenu.MINUTES -> output.ingot() > 0 ? bay.minutes(output.ingot()) : 0;
			case ReactorMenu.BURNS -> output.ingot() > 0 ? 1 : 0;
			case ReactorMenu.HELD -> held ? 1 : 0;
			default -> 0;
		};
	}

	void open(ServerPlayer player) {
		player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ReactorMenu(id, inventory, this), getBlockState().getBlock().getName()));
	}

	void feed(ServerPlayer player, ItemStack stack) {
		if (bay.feed(level, worldPosition, player, stack)) setChanged();
		tell(player);
	}

	/** In a few words, over the hotbar. */
	void tell(ServerPlayer player) {
		ArcMotor.Output output = ArcMotor.of(ArcMotorBlock.reactor(getBlockState()));
		if (output == null) {
			player.sendOverlayMessage(ReactorBay.emptyWords());
			return;
		}
		MutableComponent words = Component.translatable("message.mcu.arc_motor.speed", Math.min(Math.abs(wanted.getValue()), output.speed()), output.speed());
		bay.tell(words, output.ingot(), held);
		player.sendOverlayMessage(words);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		ReactorBay.drop(level, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ palladium

	@Override
	public ItemStack getTheItem() {
		return bay.palladium();
	}

	@Override
	public void setTheItem(ItemStack stack) {
		bay.setPalladium(stack);
		setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return ReactorBay.STOCK;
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
		bay.write(out);
	}

	@Override
	protected void read(ValueInput in, boolean fromServer) {
		super.read(in, fromServer);
		bay.read(in);
	}
}
