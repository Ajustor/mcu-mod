package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What a relay was told last. It stays so whatever becomes of its server: only a pulse ends by itself. */
public class JarvisRelayBlockEntity extends JarvisDeviceBlockEntity {

	private RelaySignal signal = RelaySignal.NEW;
	private final Map<Identifier, RelayOutput> outputs = RelayOutputs.make();
	/** What was saved by kinds nobody knows now. */
	private final Map<String, CompoundTag> unknown = new HashMap<>();
	private boolean told;
	/** Game time of its last tick. */
	private long ticked = -1;

	public JarvisRelayBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.JARVIS_RELAY_ENTITY, pos, state);
	}

	@Override
	public DeviceKind kind() {
		return DeviceKind.RELAY;
	}

	/** Nothing: it keeps its last state. */
	@Override
	protected void show(boolean on) {
	}

	public RelaySignal signal() {
		return signal;
	}

	/** Its own one of that kind, for those who made it; null if there is no such kind. */
	public RelayOutput output(Identifier id) {
		return outputs.get(id);
	}

	/** An output was set otherwise: it is to be saved, and to be told again what the relay gives. */
	public void outputChanged() {
		saved();
		told = false;
	}

	/** @return false if it changes nothing */
	boolean obey(RelayCommand command) {
		long now = level.getGameTime();
		return become(signal.at(now).after(command, now));
	}

	boolean become(RelaySignal to) {
		RelaySignal before = signal;
		if (to.equals(before)) return false;
		signal = to;
		saved();
		if (to.strength() == before.strength()) return true;
		BlockState state = getBlockState().setValue(JarvisRelayBlock.POWERED, to.isOn());
		if (state != getBlockState()) level.setBlock(worldPosition, state, Block.UPDATE_CLIENTS);
		JarvisRelayBlock.tellNeighbours(level, worldPosition, state);
		if (told) tell((ServerLevel) level);
		return true;
	}

	private void tell(ServerLevel here) {
		told = true;
		outputs.values().forEach(output -> output.emit(here, worldPosition, signal.strength()));
	}

	@Override
	void tick(ServerLevel here) {
		super.tick(here);
		long now = here.getGameTime();
		// Its land has slept, maybe without this one ever being removed: its outputs may have been forgotten meanwhile.
		if (now - ticked > 1) told = false;
		ticked = now;
		become(signal.at(now));
		if (!told) tell(here);
	}

	/** Only whoever manages the base may set it; a relay that is of none is anybody's, as a lever is. */
	boolean click(ServerPlayer player, ItemStack held) {
		if (outputs.isEmpty() || base() instanceof JarvisServerBlockEntity server && !server.right(player).mayManage()) return false;
		for (RelayOutput output : outputs.values()) {
			if (!output.click(player, worldPosition, held)) continue;
			outputChanged();
			return true;
		}
		return false;
	}

	@Override
	public void setRemoved() {
		if (told && level instanceof ServerLevel here) outputs.values().forEach(output -> output.gone(here, worldPosition));
		told = false;
		super.setRemoved();
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.store("signal", RelaySignal.CODEC, signal);
		ValueOutput all = out.child("outputs");
		unknown.forEach((id, saved) -> all.store(id, CompoundTag.CODEC, saved));
		outputs.forEach((id, output) -> output.save(all.child(id.toString())));
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		signal = in.read("signal", RelaySignal.CODEC).orElse(RelaySignal.NEW);
		unknown.clear();
		in.read("outputs", CompoundTag.CODEC).ifPresent(all -> {
			for (String id : all.keySet()) if (!outputs.containsKey(Identifier.tryParse(id))) all.getCompound(id).ifPresent(saved -> unknown.put(id, saved));
		});
		ValueInput all = in.childOrEmpty("outputs");
		outputs.forEach((id, output) -> output.load(all.childOrEmpty(id.toString())));
	}
}
