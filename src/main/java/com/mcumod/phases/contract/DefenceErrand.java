package com.mcumod.phases.contract;

import com.mcumod.phases.contract.entity.FieldBeacon;
import com.mcumod.phases.side.Side;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** A transmitter in the wild that has to stand until three waves have broken on it. Those who come are after it, and after whoever strikes them; and so are the rivals, on whose side they are. */
final class DefenceErrand extends Errand {

	static final Type TYPE = new Type() {
		@Override
		public Errand make(Job job) {
			return new DefenceErrand(job);
		}

		@Override
		public boolean isPossible(Contract contract) {
			if (!contract.where().equals(Contract.WILD)) return false;
			for (int wave = 1; wave <= Waves.COUNT; wave++) if (!Muster.isPossible(contract, wave)) return false;
			return true;
		}

		@Override
		public boolean mayBeDisputed(Contract contract) {
			return contract.where().equals(Contract.WILD);
		}
	};

	private static final int PATIENCE = 100;
	/** From how far they come, and how wide the side is they come from. */
	private static final double FROM = 34, UNTIL = 64, WIDTH = 0.5;
	/** They see the thing from there. */
	private static final double SIGHT = 80;
	/** For how many ticks they mind whoever struck them. */
	private static final int MINDS = 160;
	/** How close one stays to repair it, and what that is worth each second, as a share of the whole. */
	private static final double CLOSE = 4;
	private static final float REPAIRS = 0.015f;
	/** The bar is seen from there. */
	private static final double SEEN = 64;

	private final Muster muster;
	private final ServerBossEvent bar;
	private Waves waves = new Waves();
	private UUID beacon;
	private double first;
	private final Map<UUID, Approach> ways = new HashMap<>();
	private boolean lost;
	private int waited, stuck;

	private DefenceErrand(Job job) {
		super(job);
		muster = new Muster(job);
		first = job.level().getRandom().nextDouble() * Math.PI * 2;
		bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.mcu.field_beacon"), holder() == Side.HYDRA ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
	}

	/** Whose position it is. */
	private Side holder() {
		return job.contract().side();
	}

	private FieldBeacon beacon() {
		return beacon != null && job.level().getEntity(beacon) instanceof FieldBeacon one && one.isAlive() ? one : null;
	}

	@Override
	public boolean ready() {
		return beacon != null;
	}

	@Override
	public void tick() {
		muster.tick();
		if (beacon == null) {
			put();
			return;
		}
		FieldBeacon one = beacon();
		if (job.level().getGameTime() % 10 == 0) show(one);
		// Nothing goes on where nobody is: it waits for them, and so do those who attack it.
		if (!job.isThere() || one == null || !job.level().isPositionEntityTicking(job.place())) return;
		if (waves.tick(job.roster().left() > 0 || !muster.isComplete(waves.wave()))) horn();
		if (waves.isOn()) come();
		else if (job.level().getGameTime() % 20 == 0 && one.getHealth() < one.getMaxHealth() && !job.near(job.place(), CLOSE).isEmpty()) {
			one.heal(one.getMaxHealth() * REPAIRS);
			job.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, one.getX(), one.getY(0.6), one.getZ(), 4, 0.4, 0.5, 0.4, 0);
		}
		order(one);
	}

	private void put() {
		ServerLevel level = job.level();
		if (!level.isPositionEntityTicking(job.place())) return;
		Vec3 spot = Sites.hidden(level, job.place());
		if (spot == null) {
			if (++waited % PATIENCE == 0) job.elsewhere();
			return;
		}
		if (!BlockPos.containing(spot).equals(job.place())) job.move(BlockPos.containing(spot));
		FieldBeacon one = new FieldBeacon(ContractEntities.BEACON, level);
		one.holder(holder());
		float yaw = level.getRandom().nextInt(8) * 45;
		one.snapTo(spot.x, spot.y, spot.z, yaw, 0);
		one.setYBodyRot(yaw);
		one.setYHeadRot(yaw);
		beacon = one.getUUID();
		if (!job.bring(one, false)) beacon = null;
	}

	private void show(FieldBeacon one) {
		List<ServerPlayer> see = new ArrayList<>();
		if (one != null) {
			see.addAll(job.near(job.place(), SEEN));
			see.addAll(job.rivalsNear(job.place(), SEEN));
		}
		for (ServerPlayer player : new ArrayList<>(bar.getPlayers())) if (!see.contains(player)) bar.removePlayer(player);
		if (one == null) return;
		bar.setProgress(Math.clamp(one.getHealth() / one.getMaxHealth(), 0f, 1f));
		see.forEach(bar::addPlayer);
	}

	private double way() {
		return Waves.angle(first, waves.wave());
	}

	/** Heard from where they come. */
	private void horn() {
		stuck = 0;
		ways.clear();
		job.level().playSound(null, job.place().getX() + Math.cos(way()) * 30, job.place().getY(), job.place().getZ() + Math.sin(way()) * 30, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1.1f);
		Contracts.save(job.level());
		job.refresh();
	}

	private void come() {
		for (int wave = 1; wave <= waves.wave(); wave++) {
			if (muster.isComplete(wave)) continue;
			// From elsewhere rather than not at all, if there is nothing but water that way, or somebody waits for them.
			double width = Math.min(Math.PI, WIDTH + stuck * 0.1);
			Mob one = muster.send(wave, type -> {
				Mob comes = job.put(type, true, Sites.unseen(job.level(), job.place(), way(), width, FROM, UNTIL), job.place(), 8);
				if (comes == null) stuck++;
				return comes;
			});
			if (one != null && one.getAttribute(Attributes.FOLLOW_RANGE) != null) one.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(SIGHT);
			return;
		}
	}

	/** Every tick: what they would rather shoot at is for them to forget. */
	private void order(FieldBeacon one) {
		for (Mob foe : job.foes()) {
			LivingEntity by = foe.getLastHurtByMob();
			boolean minds = by != null && by.isAlive() && foe.tickCount - foe.getLastHurtByMobTimestamp() < MINDS && foe.canAttack(by) && by.level() == foe.level() && foe.distanceTo(by) < SIGHT / 2;
			LivingEntity to = minds ? by : one;
			if (foe.getTarget() != to) foe.setTarget(to);
			if (ways.computeIfAbsent(foe.getUUID(), id -> new Approach()).isStuck(foe.distanceTo(one), minds || foe.getSensing().hasLineOfSight(one), job.level().getGameTime())) comeAgain(foe);
		}
	}

	/** Those who find no way to it, down in a cave or at the foot of a cliff, start again from anywhere around: they neither go nor come before anybody's eyes. */
	private void comeAgain(Mob foe) {
		if (Sites.isSeen(job.level(), foe.position())) return;
		Vec3 at = Sites.unseen(job.level(), job.place(), way(), Math.PI, FROM, UNTIL);
		if (at == null) return;
		foe.getNavigation().stop();
		foe.teleportTo(at.x, at.y, at.z);
	}

	@Override
	public void fell(UUID one) {
		if (one.equals(beacon)) lost = true;
	}

	@Override
	public String task() {
		if (!job.isThere() || waves.wave() == 0) return super.task();
		return "contract.mcu.task.defence." + (waves.isOn() ? "wave" : "rest");
	}

	@Override
	public int count() {
		return waves.wave();
	}

	@Override
	public int total() {
		return Waves.COUNT;
	}

	@Override
	public boolean finished() {
		return waves.isOver() && !lost;
	}

	/** Whoever of them broke it. */
	@Override
	public boolean stopped() {
		return lost;
	}

	@Override
	public boolean lost() {
		return lost;
	}

	@Override
	public void clean() {
		bar.removeAllPlayers();
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = new CompoundTag();
		muster.save(saved);
		saved.putInt("wave", waves.wave());
		saved.putInt("clock", waves.clock());
		saved.putBoolean("on", waves.isOn());
		saved.putDouble("first", first);
		if (beacon != null) saved.store("beacon", UUIDUtil.CODEC, beacon);
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		muster.load(saved);
		waves = new Waves(saved.getIntOr("wave", 0), saved.getIntOr("clock", 0), saved.getBooleanOr("on", false));
		first = saved.getDoubleOr("first", 0);
		beacon = saved.read("beacon", UUIDUtil.CODEC).orElse(null);
	}
}
