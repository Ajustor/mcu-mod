package com.mcumod.phases.story.world;

import com.mcumod.core.world.Sketch;
import com.mcumod.phases.story.entity.Baron;
import com.mcumod.phases.story.entity.HydraAgent;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.UltronEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Puts soldiers where they are needed. */
public final class Garrison {

	/** No more than that around one who calls. */
	private static final int CROWD = 8;

	private Garrison() {
	}

	public static EntityType<? extends Trooper> type(Post.Guard guard) {
		return switch (guard) {
			case FURY -> StoryEntities.NICK_FURY;
			case AGENT -> StoryEntities.SHIELD_AGENT;
			case RIFLEMAN -> StoryEntities.HYDRA_RIFLEMAN;
			case HEAVY -> StoryEntities.HYDRA_HEAVY;
			case OFFICER -> StoryEntities.HYDRA_OFFICER;
			case THRALL -> StoryEntities.ENTHRALLED_AGENT;
			case SENTINEL -> UltronEntities.ULTRON_SENTINEL;
			case STRIKER -> UltronEntities.ULTRON_STRIKER;
		};
	}

	/** One who is there as soon as the place is, and whom its transmitter counts as his: see {@link Layout}. All of it from where he stands. */
	public static Sketch.Touch stands(Post.Guard guard, BlockPos radio, int radius, List<BlockPos> rounds) {
		return (level, pos, turn) -> {
			ServerLevel world = level.getLevel();
			// They would be gone at once: the transmitter sends for them the day it changes.
			if (world.getDifficulty() == Difficulty.PEACEFUL || !(type(guard).create(world, EntitySpawnReason.STRUCTURE) instanceof HydraAgent one)) return;
			float yaw = RandomSource.create(pos.asLong()).nextFloat() * 360;
			one.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
			one.setYHeadRot(yaw);
			one.setYBodyRot(yaw);
			one.station(pos.offset(radio), pos, radius);
			one.watches(rounds.stream().map(pos::offset).toList());
			level.addFreshEntity(one);
		};
	}

	static Trooper enlist(ServerLevel level, Post.Guard guard, Vec3 at, BlockPos base, BlockPos post, int radius) {
		Trooper one = type(guard).create(level, EntitySpawnReason.STRUCTURE);
		if (one == null) return null;
		one.snapTo(at.x, at.y, at.z, guard == Post.Guard.FURY ? 0 : level.getRandom().nextFloat() * 360, 0);
		one.setYHeadRot(one.getYRot());
		one.setYBodyRot(one.getYRot());
		if (base != null) one.station(base, post, radius);
		return level.addFreshEntity(one) ? one : null;
	}

	/** Riflemen come running, unless the radio of the base is off. */
	public static void reinforce(ServerLevel level, Trooper caller, LivingEntity target, int count) {
		if (caller.base() != null && level.getBlockEntity(caller.base()) instanceof TransmitterBlockEntity radio && radio.getBlockState().getValue(TransmitterBlock.SILENT)) {
			caller.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 1f, 0.6f);
			return;
		}
		int crowd = level.getEntitiesOfClass(HydraAgent.class, new AABB(caller.blockPosition()).inflate(32), one -> !(one instanceof Baron)).size();
		for (int i = 0; i < count && crowd + i < CROWD; i++) {
			Vec3 at = spot(level, caller.position(), 2, 7, 40);
			if (at == null) return;
			Trooper one = enlist(level, Post.Guard.RIFLEMAN, at, caller.base(), caller.blockPosition(), 12);
			if (one == null) return;
			com.mcumod.phases.contract.Contracts.follow(level, caller, one);
			one.setTarget(target);
			level.sendParticles(new DustParticleOptions(0x57B8FF, 1.4f), at.x, at.y + 1, at.z, 30, 0.3, 0.7, 0.3, 0);
			one.playSound(SoundEvents.RAID_HORN.value(), 0.4f, 1.6f);
		}
	}

	/** Somewhere to stand at that distance, on the same floor or nearly. Null if there is no room. */
	public static Vec3 spot(ServerLevel level, Vec3 around, double min, double max, int tries) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < tries; i++) {
			double angle = random.nextDouble() * Math.PI * 2, away = min + random.nextDouble() * (max - min);
			BlockPos column = BlockPos.containing(around.x + Math.cos(angle) * away, around.y, around.z + Math.sin(angle) * away);
			if (!level.isLoaded(column)) continue;
			for (int step = 0; step <= 8; step++) {
				BlockPos feet = column.above(step % 2 == 0 ? -step / 2 : (step + 1) / 2);
				if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)) continue;
				Vec3 at = Vec3.atBottomCenterOf(feet);
				if (level.noCollision(new AABB(at.x - 0.4, at.y, at.z - 0.4, at.x + 0.4, at.y + 2, at.z + 0.4)) && level.getFluidState(feet).isEmpty()) return at;
			}
		}
		return null;
	}
}
