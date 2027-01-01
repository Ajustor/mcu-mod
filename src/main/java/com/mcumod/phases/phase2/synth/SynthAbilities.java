package com.mcumod.phases.phase2.synth;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.stone.GauntletAbilities;
import com.mcumod.phases.phase2.stone.StonePanels;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a player can do from inside a synthetic body: Vision's powers, or Ultron's. */
public final class SynthAbilities {

	public static final AbilityId MIND_BEAM = AbilityId.mcu("mind_beam");
	/** The same without the stone: half of it, half as often. */
	public static final AbilityId BROW_BEAM = AbilityId.mcu("brow_beam");
	public static final AbilityId DENSITY = AbilityId.mcu("density");
	public static final AbilityId PHASE_WALK = AbilityId.mcu("phase_walk");
	public static final AbilityId RETURN = AbilityId.mcu("mind_return");
	public static final AbilityId ULTRON_BEAM = AbilityId.mcu("ultron_beam");
	public static final AbilityId MAGNETISM = AbilityId.mcu("magnetism");
	public static final AbilityId LEGION = AbilityId.mcu("ultron_legion");

	public static final double RANGE = 40;
	private static final double THROUGH = 24, PULL = 16;

	private SynthAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Beam(MIND_BEAM, SyntheticBody.VISION, 14f, 14));
		registry.register(new Beam(BROW_BEAM, SyntheticBody.VISION, 7f, 28));
		VisionStone.register(registry);
		registry.register(new NeuralLink.Transfer());
		registry.register(new Beam(ULTRON_BEAM, SyntheticBody.ULTRON, 12f, 12));
		registry.register(new Density());
		registry.register(new PhaseWalk());
		registry.register(new Return());
		registry.register(Disguise.create());
		registry.register(new Magnetism());
		registry.register(new Legion());
	}

	/** What each key does in that body, or null. */
	public static AbilityId of(Player player, ActionSlot slot) {
		int body = SyntheticBody.of(player);
		if (body == SyntheticBody.HUMAN) return null;
		boolean vision = body == SyntheticBody.VISION;
		boolean mind = VisionStone.isInUse(player);
		if (vision) return switch (slot) {
			case PRIMARY -> mind ? StonePanels.MIND_RAY : VisionStone.has(player) ? MIND_BEAM : BROW_BEAM;
			case SECONDARY -> mind ? GauntletAbilities.MIND_STORM : DENSITY;
			case UTILITY -> VisionStone.WHEEL;
			case SLOT_5 -> mind ? StonePanels.LEGION : Disguise.ID;
			case SLOT_6 -> PHASE_WALK;
			case ULTIMATE -> RETURN;
			default -> null;
		};
		return switch (slot) {
			case PRIMARY -> ULTRON_BEAM;
			case SECONDARY -> MAGNETISM;
			case UTILITY -> LEGION;
			case ULTIMATE -> RETURN;
			default -> null;
		};
	}

	/** Everything goes through them. Known by both sides. */
	public static boolean isWeightless(Player player) {
		return SyntheticBody.is(player) && player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(DENSITY.toString());
	}

	private static final class Beam extends PlayerAbility {
		private final int body;
		private final float damage;

		Beam(AbilityId id, int body, float damage, int cooldown) {
			super(id, null, AbilityCost.free(cooldown));
			this.body = body;
			this.damage = damage;
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.of(player) == body;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			// With the stone, his goes through them all.
			List<LivingEntity> met = Combat.alongBeam(player, Combat.lookEnd(player, RANGE), 0.4);
			for (LivingEntity target : id().equals(MIND_BEAM) ? met : met.subList(0, Math.min(1, met.size()))) {
				target.hurtServer(level, player.damageSources().indirectMagic(player, player), damage);
				Combat.knock(target, player.getLookAngle(), 0.6, 0.15);
			}
			return true;
		}
	}

	/** Held: as light as air, untouchable. */
	private static final class Density extends PlayerAbility.Channeled {
		Density() {
			super(DENSITY, null, AbilityCost.free(60), AbilityCost.FREE, 0, 160);
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.of(player) == SyntheticBody.VISION;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			player.clearFire();
			return true;
		}
	}

	/** Through the wall one looks at, up to its other side. */
	private static final class PhaseWalk extends PlayerAbility {
		PhaseWalk() {
			super(PHASE_WALK, null, AbilityCost.free(30));
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.of(player) == SyntheticBody.VISION;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 look = player.getLookAngle(), feet = player.position();
			AABB box = player.getBoundingBox();
			boolean wall = false;
			for (double away = 0.5; away <= THROUGH; away += 0.25) {
				Vec3 step = look.scale(away);
				BlockPos in = BlockPos.containing(player.getEyePosition().add(step));
				BlockState block = level.getBlockState(in);
				if (block.getDestroySpeed(level, in) < 0 || !level.getWorldBorder().isWithinBounds(in) || level.isOutsideBuildHeight(in)) break;
				boolean free = level.noCollision(player, box.move(step).deflate(0.01));
				if (!free) {
					wall = true;
				} else if (wall) {
					level.sendParticles(ParticleTypes.END_ROD, feet.x, feet.y + 1, feet.z, 14, 0.3, 0.6, 0.3, 0.02);
					Vec3 to = feet.add(step);
					player.teleportTo(to.x, to.y, to.z);
					level.sendParticles(ParticleTypes.END_ROD, to.x, to.y + 1, to.z, 14, 0.3, 0.6, 0.3, 0.02);
					level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8f, 1.5f);
					return true;
				}
			}
			player.sendOverlayMessage(Component.translatable("message.mcu.no_wall"));
			return false;
		}
	}

	private static final class Return extends PlayerAbility.Channeled {
		/** Let go of by then, it was no wish to go home. */
		private static final int TAP = 8;

		Return() {
			super(RETURN, null, AbilityCost.free(20), AbilityCost.FREE, 30, 31);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			if (elapsed <= TAP) ctx.caster().handle(ServerPlayer.class).filter(VisionStone::isInUse).ifPresent(VisionStone::wave);
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.is(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			SynthMind.recall(player);
			return false;
		}
	}

	/** Metal obeys Ultron: what lies around comes to him, whoever wears some is crushed in it. */
	private static final class Magnetism extends PlayerAbility {
		Magnetism() {
			super(MAGNETISM, null, AbilityCost.free(80));
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.of(player) == SyntheticBody.ULTRON;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, PULL, 40)) {
				Vec3 to = player.position().add(player.getLookAngle().scale(2.5)).subtract(e.position());
				e.hurtServer(level, player.damageSources().indirectMagic(player, player), 5f + 0.8f * (float) e.getAttributeValue(Attributes.ARMOR));
				Combat.knock(e, to, Math.min(2.2, to.length() * 0.22), 0.35);
			}
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(PULL))) {
				Vec3 to = player.getEyePosition().subtract(item.position());
				item.setDeltaMovement(to.scale(0.16).add(0, 0.12, 0));
				item.syncVelocity = true;
			}
			return true;
		}
	}

	private static final class Legion extends PlayerAbility {
		Legion() {
			super(LEGION, null, AbilityCost.free(1400));
		}

		@Override
		protected boolean canUse(Player player) {
			return SyntheticBody.of(player) == SyntheticBody.ULTRON;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (int i = 0; i < 3; i++) {
				double a = Math.toRadians(player.getYRot() + 120 + i * 60);
				Vec3 at = player.position().add(-Math.sin(a) * 2, 1.5, Math.cos(a) * 2);
				Synthezoid.create(level, Synthezoid.DRONE, at, player.getYRot(), player);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1, at.z, 20, 0.3, 0.6, 0.3, 0.1);
			}
			return true;
		}
	}
}
