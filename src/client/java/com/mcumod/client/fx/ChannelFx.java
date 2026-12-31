package com.mcumod.client.fx;

import com.mcumod.client.OldWorld;
import com.mcumod.client.render.skull.SkullClient;
import com.mcumod.client.anim.GunHold;
import com.mcumod.client.anim.OwnSight.Mount;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.core.McuSounds;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ChanneledAbility;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.ability.Artillery;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.ThorTactics;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Draws held abilities every tick for every player, from the synced {@link ChannelState}. */
public final class ChannelFx {

	/** @param tick negative while charging (counts up to 0), then 1, 2, 3... */
	@FunctionalInterface
	public interface Effect {
		void tick(ClientLevel level, Player player, int tick);
	}

	private static final Map<String, Effect> EFFECTS = new HashMap<>();

	/** The recorded unibeam swells for that long before it bursts; a new take starts before it dies away. */
	private static final int UNIBEAM_SWELL = 9;
	static final int UNIBEAM_LASTS = 24;
	private static final Map<Player, List<HeldSound>> BEAMS = new HashMap<>();

	private ChannelFx() {
	}

	public static void add(AbilityId ability, Effect effect) {
		EFFECTS.put(ability.toString(), effect);
	}

	public static void register() {
		add(IronManAbilities.FLAMETHROWER, ChannelFx::flames);
		add(IronManAbilities.UNIBEAM, ChannelFx::unibeam);
		add(ThorAbilities.STORM, ChannelFx::storm);
		add(ThorTactics.WHIRL, ChannelFx::whirl);
		add(SoldierAbilities.CHARGE, (level, p, tick) -> {
			if (SkullClient.surges(p)) SkullClient.trail(level, p);
			else level.addParticle(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 0, 0.02, 0);
		});
		OldWorld.forget(BEAMS::clear);
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (ForeignWorlds.isActing()) return;
			BEAMS.keySet().removeIf(Player::isRemoved);
			for (Player player : level.players()) {
				ChannelState state = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE);
				if (!state.isActive()) continue;
				Effect effect = EFFECTS.get(state.ability());
				if (effect != null) effect.tick(level, player, ticksSinceCharged(state, level.getGameTime()));
			}
		});
	}

	public static int ticksSinceCharged(ChannelState state, long now) {
		int charge = McuCore.ABILITIES.get(AbilityId.parse(state.ability()))
				.map(a -> a instanceof ChanneledAbility c ? c.chargeTicks() : 0).orElse(0);
		return (int) (now - state.start()) - charge;
	}

	/** Point on the side of the arm that shoots, in front of the body. */
	public static Vec3 hand(Player player, double forward) {
		return hand(player, forward, SuitParts.isLeftHanded(player));
	}

	/** The same for a power that comes out of a weapon: on the side of the arm that has it. */
	public static Vec3 weapon(Player player, AbilityId power, double forward) {
		HumanoidArm arm = GunHold.arm(player, power.toString());
		return hand(player, forward, arm == null ? SuitParts.isLeftHanded(player) : arm == HumanoidArm.LEFT);
	}

	/** The same for a pistol: from the end of it when it is one's own. */
	public static Vec3 pistol(Player player, AbilityId power, double forward) {
		HumanoidArm arm = GunHold.arm(player, power.toString());
		Vec3 others = weapon(player, power, forward);
		return arm == null ? others : OwnWeapons.pistol(player, arm == HumanoidArm.LEFT, others);
	}

	private static Vec3 hand(Player player, double forward, boolean left) {
		Vec3 look = player.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		double scale = player.getScale();
		return player.getEyePosition().add(look.scale(forward * scale)).add(right.scale((left ? -0.35 : 0.35) * scale)).add(0, -0.35 * scale, 0);
	}

	private static void flames(ClientLevel level, Player player, int tick) {
		RandomSource random = level.getRandom();
		Vec3 usual = hand(player, 0.7), from = OwnWeapons.hand(player, usual);
		// From an arm at the edge of the screen it still goes where one looks.
		Vec3 look = from == usual ? player.getLookAngle() : player.getEyePosition().add(player.getLookAngle().scale(6)).subtract(from).normalize();
		for (int i = 0; i < 10; i++) {
			Vec3 v = look.add((random.nextDouble() - 0.5) * 0.45, (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.45)
					.scale(0.35 + random.nextDouble() * 0.25);
			level.addParticle(i % 5 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, from.x, from.y, from.z, v.x, v.y, v.z);
		}
		if (tick % 4 == 0) sound(level, player, SoundEvents.FIRECHARGE_USE, 0.6f, 0.6f);
	}

	private static void unibeam(ClientLevel level, Player player, int tick) {
		Vec3 chest = player.position().add(0, player.getBbHeight() * 0.72, 0).add(player.getLookAngle().scale(0.35));
		if (tick >= -UNIBEAM_SWELL) hum(player, Math.floorMod(tick + UNIBEAM_SWELL, UNIBEAM_LASTS) == 0);
		if (tick <= 0) {
			RandomSource random = level.getRandom();
			for (int i = 0; i < 3; i++) {
				Vec3 off = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(0.9);
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, chest.x + off.x, chest.y + off.y, chest.z + off.z,
						-off.x * 0.12, -off.y * 0.12, -off.z * 0.12);
			}
			if (tick < -UNIBEAM_SWELL && tick % 8 == 0) sound(level, player, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.6f + tick * 0.01f);
			return;
		}
		Vec3 end = Artillery.beamEnd(player);
		BeamRenderer.add(OwnWeapons.from(player, Mount.CHEST, chest), end, 0x5FE6FF, 0.42f, 3);
		if (Artillery.pierces(player)) {
			pierced(level, player.getEyePosition(), end, tick);
			return;
		}
		level.addParticle(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 0, 0, 0);
		if (tick % 5 == 1) CastFxHandler.impact(level, end, 0x5FE6FF, 6);
	}

	/** A beam nothing stops burns wherever it enters a wall and comes out of it, and on the dome that does stop it. */
	static void pierced(ClientLevel level, Vec3 from, Vec3 end, int tick) {
		if (tick % 3 != 1) return;
		Vec3 way = end.subtract(from).normalize();
		double length = end.distanceTo(from);
		boolean inside = false;
		int burns = 0;
		for (double d = 0.3; d < length && burns < 6; d += 0.2) {
			Vec3 at = from.add(way.scale(d));
			BlockPos pos = BlockPos.containing(at);
			boolean solid = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
			if (solid != inside) {
				CastFxHandler.impact(level, at.subtract(way.scale(solid ? 0.25 : -0.1)), 0x5FE6FF, 6);
				burns++;
			}
			inside = solid;
		}
		if (length < IronManAbilities.UNIBEAM_RANGE - 0.1) CastFxHandler.impact(level, end, 0x5FE6FF, 8);
	}

	/** The recorded beam, one take over the end of the other, all of them cut when the channel is. */
	static void hum(Player player, boolean again) {
		List<HeldSound> takes = BEAMS.computeIfAbsent(player, p -> new ArrayList<>());
		takes.removeIf(take -> !take.isPlaying());
		if (again && !ForeignWorlds.isActing()) takes.add(HeldSound.play(player, McuSounds.UNIBEAM, 1.2f, 1f, false));
		takes.forEach(take -> take.hold(1.2f, 1f));
	}

	private static void storm(ClientLevel level, Player player, int tick) {
		RandomSource random = level.getRandom();
		for (int i = 0; i < 6; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 0.6 + random.nextDouble() * 1.6;
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, player.getX() + Math.cos(a) * r, player.getY() + random.nextDouble() * 2.4,
					player.getZ() + Math.sin(a) * r, -Math.sin(a) * 0.3, 0.1, Math.cos(a) * 0.3);
		}
		if (tick % 6 == 0) BeamRenderer.add(hand(player, 0.2).add(0, 0.8, 0),
				player.position().add(random.nextGaussian() * 2, 14, random.nextGaussian() * 2), 0xBFD8FF, 0.12f, 3);
	}

	/** The trail of the hammer, a third of a turn each tick. */
	private static void whirl(ClientLevel level, Player player, int tick) {
		double reach = ThorTactics.WHIRL_REACH * 0.8, turn = tick * Math.PI * 2 / 3;
		Vec3 middle = player.position().add(0, 1.1, 0);
		Vec3 before = null;
		for (int i = 0; i <= 5; i++) {
			double a = turn + i * Math.PI * 2 / 15;
			Vec3 at = middle.add(Math.cos(a) * reach, 0.15 * Math.sin(a * 2), Math.sin(a) * reach);
			if (before != null) BeamRenderer.add(before, at, 0xBFD8FF, 0.1f, 4);
			before = at;
		}
		level.addParticle(ParticleTypes.ELECTRIC_SPARK, before.x, before.y, before.z, 0, 0.05, 0);
		if (tick % 5 == 0) sound(level, player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 0.6f);
	}

	private static void sound(ClientLevel level, Player player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		level.playLocalSound(player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
	}
}
