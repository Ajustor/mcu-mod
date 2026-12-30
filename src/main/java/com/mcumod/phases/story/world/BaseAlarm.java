package com.mcumod.phases.story.world;

import com.mcumod.core.McuSounds;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.Trooper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * The alarm of a base, one for everybody: lamps, sirens, and all who are left go where somebody was last seen. Nobody is made for it. It ends
 * once they have seen nobody for a while, or at a switch.
 */
public final class BaseAlarm {

	/** After the last time somebody was seen; and once a switch was pulled, how long nobody can raise it again. */
	public static final int LASTS = 600, QUIET = 100;
	private static final double NEAR = 48;

	private final TransmitterBlockEntity radio;
	private long until, quiet;
	private BlockPos seen = BlockPos.ZERO;
	/** Whether the lamps may not show what is. True after a pause: one of them may not have been there when it ended. */
	private boolean stale = true;
	private int beats;

	BaseAlarm(TransmitterBlockEntity radio) {
		this.radio = radio;
	}

	/** Only a base that has something to ring. */
	private boolean exists() {
		return radio.layout() != null;
	}

	public boolean isOn() {
		return radio.getLevel() != null && until > radio.getLevel().getGameTime();
	}

	public BlockPos seen() {
		return seen;
	}

	/** Whether it is of any use to call. */
	public boolean canRing() {
		return exists() && !isOn() && !radio.isOff() && radio.getLevel().getGameTime() >= quiet;
	}

	/** Because of that one, unless they are at home here. */
	public void raise(ServerLevel level, Player one) {
		if (radio.hunts(one)) raise(level, one.blockPosition());
	}

	public void raise(ServerLevel level, BlockPos where) {
		if (!isOn() && !canRing()) return;
		boolean first = !isOn();
		until = level.getGameTime() + LASTS;
		seen = where;
		radio.setChanged();
		if (!first) return;
		beats = 0;
		show(level, true);
		ring(level);
		call(level);
		tell(level, true);
	}

	/** Pulled by hand. */
	public void calm(ServerLevel level) {
		if (!isOn()) return;
		until = 0;
		quiet = level.getGameTime() + QUIET;
		show(level, false);
		radio.setChanged();
		tell(level, false);
	}

	/** Every second, for as long as the place is loaded. */
	void tick(ServerLevel level, List<Trooper> people) {
		if (!exists()) return;
		if (isOn()) {
			for (Trooper one : people) if (one.getTarget() instanceof Player player && one.getSensing().hasLineOfSight(player)) raise(level, player);
			call(level, people);
			if (++beats % 3 == 0) ring(level);
		}
		if (stale || shown != isOn()) show(level, isOn());
	}

	private boolean shown;

	private void show(ServerLevel level, boolean on) {
		shown = on;
		stale = false;
		for (BlockPos one : radio.layout().lamps()) {
			BlockPos at = radio.getBlockPos().offset(one);
			if (!level.isLoaded(at)) {
				stale = true;
				continue;
			}
			BlockState state = level.getBlockState(at);
			if (state.hasProperty(BlockStateProperties.LIT) && state.getBlock() instanceof AlarmBlock && state.getValue(BlockStateProperties.LIT) != on) level.setBlock(at, state.setValue(BlockStateProperties.LIT, on), Block.UPDATE_CLIENTS);
		}
		light(level, on ? seen : null);
	}

	private void light(ServerLevel level, BlockPos at) {
		BlockPos light = radio.getBlockPos().offset(radio.layout().light());
		if (level.isLoaded(light) && level.getBlockEntity(light) instanceof SearchlightBlockEntity one) one.follow(at);
	}

	private void ring(ServerLevel level) {
		for (BlockPos one : radio.layout().sirens()) level.playSound(null, radio.getBlockPos().offset(one), McuSounds.SIREN, SoundSource.BLOCKS, 2.2f, 1f);
	}

	private void call(ServerLevel level) {
		call(level, radio.people(level));
	}

	private void call(ServerLevel level, List<Trooper> people) {
		light(level, seen);
		for (Trooper one : people) if (one instanceof HydraAgent agent) agent.comes(seen);
	}

	/** Those at home hear it as well, but nobody is after them. */
	private void tell(ServerLevel level, boolean on) {
		for (ServerPlayer player : level.players()) {
			if (player.position().distanceTo(Vec3.atCenterOf(radio.getBlockPos())) < NEAR) player.sendOverlayMessage(Component.translatable(!on ? "message.mcu.alarm_off" : radio.hunts(player) ? "message.mcu.alarm" : "message.mcu.alarm_home"));
		}
		level.playSound(null, radio.getBlockPos(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, 0.7f);
	}

	long until() {
		return until;
	}

	void load(long until, BlockPos seen) {
		this.until = until;
		this.seen = seen;
		this.stale = true;
	}
}
