package com.mcumod.phases.outriders;

import com.mcumod.core.alert.Alert;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.outriders.entity.NeedleShip;
import com.mcumod.phases.outriders.entity.Outrider;
import com.mcumod.phases.outriders.entity.OutriderEntities;
import com.mcumod.phases.story.Stories;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** One ship that nobody called, far from any dome: whoever was in it comes out once, and it leaves when they have fallen. */
final class Raid {

	private static final int MISSING = 45;
	private static final double SEES = 128;

	private final ServerLevel level;
	private final BlockPos at;
	private final Set<UUID> alive = new LinkedHashSet<>();
	private final Map<UUID, Integer> unseen = new HashMap<>();
	private final int size;
	private NeedleShip ship;
	private int clock, toCome, gone;
	private boolean leaves;

	Raid(ServerLevel level, BlockPos at) {
		this.level = level;
		this.at = at;
		size = toCome = OutriderRules.raid((int) near().stream().filter(p -> Stories.takesPart(p) && !p.isCreative()).count());
		ship = NeedleShip.fall(level, at, level.getGameTime() + OutriderRules.FALLS);
		Alerts.around(level, Vec3.atCenterOf(at), SEES, new Alert(Component.translatable("alert.mcu.outriders_raid"), Component.translatable("alert.mcu.outriders_raid.text"), Alert.HOSTILE, SoundEvents.RAVAGER_ROAR, 110));
		save();
	}

	Raid(ServerLevel level, RaidState state) {
		this.level = level;
		at = state.ship();
		clock = state.clock();
		leaves = state.leaves();
		size = state.size();
		toCome = state.toCome();
		alive.addAll(state.alive());
		gone = state.gone();
	}

	private void save() {
		level.setAttached(OutriderModule.RAID, new RaidState(at, clock, leaves, size, toCome, List.copyOf(alive), gone));
	}

	boolean has(UUID one) {
		return !leaves && alive.contains(one);
	}

	boolean owns(NeedleShip one) {
		return one == ship;
	}

	void fell(UUID one) {
		if (alive.remove(one)) save();
	}

	private List<ServerPlayer> near() {
		return level.players().stream().filter(p -> Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < SEES).toList();
	}

	/** @return false once nothing of it is left */
	boolean tick() {
		if (leaves) {
			if (++clock < OutriderRules.Stage.SETTLING.lasts()) return true;
			level.removeAttached(OutriderModule.RAID);
			return false;
		}
		boolean near = near().stream().anyMatch(Stories::takesPart);
		gone = near ? 0 : gone + 1;
		if (gone >= OutriderRules.DESERTED || level.getDifficulty() == Difficulty.PEACEFUL) {
			leave();
			return true;
		}
		if (level.getGameTime() % 20 == 0) {
			if (near) for (UUID one : List.copyOf(alive)) {
				if (level.getEntity(one) != null) unseen.remove(one);
				else if (unseen.merge(one, 1, Integer::sum) >= MISSING) alive.remove(one);
			}
			if ((ship == null || ship.isRemoved()) && level.isPositionEntityTicking(at)) ship = NeedleShip.fall(level, at, level.getGameTime());
			save();
		}
		if (!near || !level.isPositionEntityTicking(at)) return true;
		clock++;
		if (toCome > 0) {
			if (clock > OutriderRules.FALLS + 30 && clock % OutriderRules.PACE == 0) send();
		} else if (alive.isEmpty() || clock > OutriderRules.LONGEST * 2) leave();
		return true;
	}

	private void send() {
		double angle = level.getRandom().nextDouble() * Math.PI * 2;
		Vec3 from = Vec3.atBottomCenterOf(at).add(Math.sin(angle) * 3.4, 6, Math.cos(angle) * 3.4);
		Outrider one = OutriderEntities.OUTRIDER.create(level, EntitySpawnReason.EVENT);
		if (one == null) return;
		one.snapTo(from.x, from.y, from.z, (float) -Math.toDegrees(angle), 0);
		one.enlist(false);
		one.fall(new Vec3(Math.sin(angle) * 0.45, 0.2, Math.cos(angle) * 0.45));
		alive.add(one.getUUID());
		toCome--;
		save();
		level.addFreshEntity(one);
	}

	void leave() {
		if (leaves) return;
		for (UUID id : alive) if (level.getEntity(id) instanceof Outrider one) {
			level.sendParticles(ParticleTypes.POOF, one.getX(), one.getY(0.5), one.getZ(), 12, 0.3, 0.6, 0.3, 0.02);
			one.discard();
		}
		alive.clear();
		toCome = 0;
		leaves = true;
		clock = 0;
		if (ship != null && !ship.isRemoved()) ship.leave();
		save();
	}
}
