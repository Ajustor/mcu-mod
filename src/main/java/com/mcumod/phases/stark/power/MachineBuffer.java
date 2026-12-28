package com.mcumod.phases.stark.power;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/** The current a machine keeps for its own use: it goes in by every side but the top, and never comes out. */
public final class MachineBuffer extends SimpleEnergyStorage {

	/** A machine that has one. */
	public interface Owner {
		MachineBuffer power();
	}

	private final Runnable changed;

	/** @param changed called when it has received some, for the machine to be saved */
	public MachineBuffer(long capacity, Runnable changed) {
		super(capacity, capacity, 0);
		this.changed = changed;
	}

	public static <T extends BlockEntity & Owner> void register(BlockEntityType<T> type) {
		EnergyStorage.SIDED.registerForBlockEntity((machine, side) -> side == Direction.UP ? null : machine.power(), type);
	}

	/** All or nothing. */
	public boolean use(long much) {
		if (amount < much) return false;
		amount -= much;
		return true;
	}

	@Override
	protected void onFinalCommit() {
		changed.run();
	}

	public void write(ValueOutput out) {
		out.putLong("Energy", amount);
	}

	/** Empty in a machine from before the current. */
	public void read(ValueInput in) {
		amount = Math.clamp(in.getLongOr("Energy", 0), 0, capacity);
	}

	public static Component noneWords() {
		return Component.translatable("message.mcu.no_current").withStyle(ChatFormatting.RED);
	}
}
