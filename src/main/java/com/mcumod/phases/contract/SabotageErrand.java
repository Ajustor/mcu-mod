package com.mcumod.phases.contract;

import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The radio of a base, to be turned off: somebody sets about it and stays with it, while more of them come. The radio is only lent to the contract, see
 * {@link TransmitterBlockEntity#lend}: no mission has moved on, and it works again a little later.
 */
final class SabotageErrand extends BaseErrand {

	static final Type TYPE = new Type() {
		@Override
		public Errand make(Job job) {
			return new SabotageErrand(job);
		}
	};

	/** Ticks it takes, and how close one stays; for how long it is quiet afterwards. */
	private static final int NEEDED = 160, QUIET = 1200;
	private static final double CLOSE = 3.5;

	private final Hold hold = new Hold(NEEDED);
	/** Somebody has touched it: they know. */
	private boolean alarm;
	/** The radio is not there any more, whoever took it. */
	private boolean gone;

	private SabotageErrand(Job job) {
		super(job);
	}

	private TransmitterBlockEntity machine() {
		return radio != null && job.level().isPositionEntityTicking(radio) && job.level().getBlockEntity(radio) instanceof TransmitterBlockEntity one ? one : null;
	}

	/** Whether somebody who may do that is with it. */
	private boolean isAttended() {
		return job.near(radio, CLOSE).stream().anyMatch(p -> p.position().distanceTo(Vec3.atBottomCenterOf(radio)) <= CLOSE);
	}

	@Override
	protected void act() {
		TransmitterBlockEntity machine = machine();
		if (machine == null) {
			gone = job.level().isPositionEntityTicking(radio) && !hold.isDone();
			return;
		}
		if (!hold.isDone()) machine.lend(job.id());
		ServerLevel level = job.level();
		if (alarm) {
			Mob one = muster.send(1, this::come);
			if (one != null) one.setTarget(job.nearest(Vec3.atCenterOf(radio), 64));
		}
		if (hold.tick(isAttended())) {
			machine.hush(level.getGameTime() + QUIET);
			sparks(40);
			level.playSound(null, radio, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.4f);
			Contracts.save(level);
		} else if (hold.isOn() && level.getGameTime() % 10 == 0) {
			sparks(5);
			level.playSound(null, radio, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6f, 0.6f + 1.2f * hold.done() / NEEDED);
		}
	}

	private void sparks(int count) {
		job.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, radio.getX() + 0.5, radio.getY() + 1.1, radio.getZ() + 0.5, count, 0.3, 0.3, 0.3, 0.1);
	}

	@Override
	public boolean use(ServerPlayer player, BlockPos at) {
		if (!at.equals(radio)) return false;
		if (!job.isThere() || hold.isDone() || hold.isOn()) return true;
		hold.begin();
		alarm = true;
		job.level().playSound(null, radio, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8f, 0.8f);
		job.foes().stream().filter(one -> one.distanceTo(player) < 32 && one.getTarget() == null).forEach(one -> one.setTarget(player));
		Contracts.save(job.level());
		job.online().forEach(Contracts::refresh);
		return true;
	}

	@Override
	public BlockPos goal() {
		return radio == null ? job.place() : radio;
	}

	@Override
	public String task() {
		return job.isThere() && hold.isOn() ? "contract.mcu.task.sabotage.hold" : super.task();
	}

	@Override
	public int count() {
		return hold.seconds();
	}

	@Override
	public int total() {
		return hold.isOn() ? hold.total() : 0;
	}

	@Override
	public boolean finished() {
		return hold.isDone();
	}

	@Override
	public boolean lost() {
		return gone || super.lost();
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = super.save();
		saved.putInt("held", hold.done());
		saved.putBoolean("alarm", alarm);
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		super.load(saved);
		hold.resume(saved.getIntOr("held", 0));
		alarm = saved.getBooleanOr("alarm", false);
	}
}
