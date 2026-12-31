package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.power.CableNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A speaker, a relay or a sensor. It knows its name; which base it is of is only what the server of that base told it a moment ago. */
public abstract class JarvisDeviceBlockEntity extends BlockEntity implements NamedMachine {

	/** Ticks without a word from the server before it takes it that there is none. */
	private static final int LASTS = 30;

	private String name = "";
	private BlockPos base;
	private boolean on, known;
	private long heard;

	protected JarvisDeviceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	public abstract DeviceKind kind();

	/** What it does when its server starts or stops working. */
	protected abstract void show(boolean on);

	public Direction front() {
		return getBlockState().getValue(JarvisDeviceBlock.FACING);
	}

	/** Empty until it is given one. */
	@Override
	public String name() {
		return name;
	}

	@Override
	public void rename(String to) {
		if (to.equals(name)) return;
		name = to;
		saved();
	}

	/** Its server works. */
	public boolean isOn() {
		return on;
	}

	/** The server it is of, whether that one works or not; null without any, or if it is not loaded. */
	public JarvisServerBlockEntity base() {
		return base != null && level != null && CableNetworks.isThere(level, base) && level.getBlockEntity(base) instanceof JarvisServerBlockEntity server && server.has(worldPosition) ? server : null;
	}

	/** From its server, now and then. */
	void heed(BlockPos server, boolean works) {
		base = server;
		heard = level.getGameTime();
		if (works != on) show(on = works);
	}

	/** It is not of that server any more. */
	void leave(BlockPos server) {
		if (!server.equals(base)) return;
		base = null;
		if (on) show(on = false);
	}

	void tick(ServerLevel here) {
		if (!known) {
			known = true;
			JarvisBases.came(here, this);
			show(on); // it was saved as it looked, maybe long ago
		}
		if (base != null && here.getGameTime() - heard > LASTS) leave(base);
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (known && level instanceof ServerLevel here) JarvisBases.left(here, this);
		known = false;
	}

	/** Shows that, with nothing to tell its neighbours. */
	protected void change(BlockState to) {
		if (to != getBlockState()) level.setBlock(worldPosition, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** To be saved. */
	protected void saved() {
		if (level != null) level.blockEntityChanged(worldPosition);
	}

	/** Its name goes with the item, and comes back with it: it is the one an anvil gives. */
	@Override
	protected void applyImplicitComponents(DataComponentGetter from) {
		super.applyImplicitComponents(from);
		if (kind().isNamed() && from.get(DataComponents.CUSTOM_NAME) instanceof Component given) name = DeviceNames.clean(given.getString());
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder to) {
		super.collectImplicitComponents(to);
		if (!name.isEmpty()) to.set(DataComponents.CUSTOM_NAME, Component.literal(name));
	}

	@Override
	public void removeComponentsFromTag(ValueOutput out) {
		out.discard("name");
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		if (!name.isEmpty()) out.putString("name", name);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		name = DeviceNames.clean(in.getStringOr("name", ""));
	}
}
