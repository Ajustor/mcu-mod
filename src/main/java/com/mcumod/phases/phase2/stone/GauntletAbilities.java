package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.multiverse.Universes;
import com.mcumod.phases.phase2.synth.SynthAbilities;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.AbilitySource;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.CastResult;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.network.StonePickPayload;
import com.mcumod.phases.phase2.astral.Astral;
import com.mcumod.phases.phase1.ability.TesseractBlink;
import com.mcumod.phases.phase2.ability.SpacePortal;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase2.synth.VisionStone;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The second power of each stone, that only the Infinity Gauntlet lets out, and what the six do together. */
public final class GauntletAbilities {

	public static final AbilityId MIND_STORM = AbilityId.mcu("mind_storm");
	public static final AbilityId REALITY_SHIFT = AbilityId.mcu("reality_shift");
	public static final AbilityId TIME_REWIND = AbilityId.mcu("time_rewind");
	public static final AbilityId SOUL_TEAR = AbilityId.mcu("soul_tear");
	public static final AbilityId NEXT_STONE = AbilityId.mcu("next_stone");
	public static final AbilityId SNAP = AbilityId.mcu("infinity_snap");

	/** A soul that lent its shape to fight: gone when it is freed. */
	public static final String TORN = "mcu.torn_soul";
	public static final double STORM_RADIUS = 18;
	/** Three seconds, fingers closed: there is still time to open them. */
	public static final int SNAP_CHARGE = 60;
	/** Ten minutes. */
	private static final int SNAP_REST = 12000;
	private static final int STORM_TICKS = 600, SOUL_TICKS = 600;

	private GauntletAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new MindStorm());
		registry.register(new RealityShift());
		StonePanels.register(registry);
		LatterPanels.register(registry);
		registry.register(new TimeRewind());
		registry.register(new SoulTear());
		registry.register(new NextStone());
		registry.register(new FingerSnap());
		Snap.register();
		// A soul has nothing to leave behind.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof Mob soul) || !soul.entityTags().contains(TORN)) return true;
			free(soul);
			return false;
		});
	}

	static void free(Mob soul) {
		if (soul.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SOUL, soul.getX(), soul.getY() + 1, soul.getZ(), 20, 0.3, 0.6, 0.3, 0.04);
		soul.discard();
	}

	/** What each key does with the gauntlet on, or null. */
	public static AbilityId of(Player player, ActionSlot slot) {
		InfinityStone stone = InfinityGauntletItem.selected(player);
		// An empty gauntlet has its wheel too, as soon as there is a stone to set from there.
		if (stone == null) return slot == ActionSlot.UTILITY && !InfinityGauntletItem.worn(player).isEmpty() && InfinityStone.carriesBare(player) ? NEXT_STONE : null;
		return switch (slot) {
			case PRIMARY -> switch (stone) {
				case SPACE -> TesseractBlink.ID;
				case MIND -> StonePanels.MIND_RAY;
				case REALITY -> LatterPanels.SHARDS;
				case POWER -> StoneAbilities.POWER_BLAST;
				case TIME -> LatterPanels.SLOW;
				case SOUL -> SOUL_TEAR;
			};
			case SECONDARY -> switch (stone) {
				case SPACE -> SpacePortal.ID;
				case MIND -> MIND_STORM;
				case REALITY -> REALITY_SHIFT;
				case POWER -> StonePanels.LANCE;
				case TIME -> TIME_REWIND;
				case SOUL -> StoneAbilities.SOUL_SIGHT;
			};
			case UTILITY -> VisionStone.isInUse(player) && Infinite.uses(player) ? VisionStone.WHEEL : NEXT_STONE; // he may go back to his body
			case SLOT_5 -> switch (stone) {
				case SPACE -> StonePanels.PULL;
				case MIND -> StonePanels.LEGION;
				case POWER -> StonePanels.IMPACT;
				case REALITY -> LatterPanels.WALL;
				case TIME -> StoneAbilities.TIME_FREEZE;
				case SOUL -> LatterPanels.BOND;
			};
			case ULTIMATE -> Infinite.uses(player) ? SynthAbilities.RETURN : ultimate(stone); // held, the way home; a tap, that of the stone
			case SLOT_6 -> (Infinite.uses(player) ? stone == InfinityStone.SPACE : InfinityGauntletItem.wears(player, InfinityStone.SPACE)) ? SpacePortal.PLACES : null;
			default -> null;
		};
	}

	/** What the last of its four keys does. */
	public static AbilityId ultimate(InfinityStone stone) {
		return switch (stone) {
			case SPACE -> StonePanels.EXILE;
			case MIND -> StonePanels.WAVE;
			case POWER -> StonePanels.GIANT;
			case REALITY -> LatterPanels.DOUBLES;
			case TIME -> LatterPanels.UNDO;
			case SOUL -> LatterPanels.HARVEST;
		};
	}

	public static void update(ServerPlayer player) {
		TimeTrail.remember(player);
	}

	private abstract static class Second extends PlayerAbility {
		private final InfinityStone stone;
		private final float strain;

		Second(AbilityId id, InfinityStone stone, float strain, int cooldown) {
			super(id, null, AbilityCost.free(cooldown));
			this.stone = stone;
			this.strain = strain;
		}

		@Override
		protected boolean canUse(Player player) {
			return StoneBearer.bears(player, stone);
		}

		@Override
		protected final boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!unleash(player, level)) return false;
			StoneAbilities.strain(player, strain);
			return true;
		}

		/** False: nothing happened, nothing is paid. */
		abstract boolean unleash(ServerPlayer player, ServerLevel level);
	}

	/** Every monster around bows. */
	private static final class MindStorm extends Second {
		MindStorm() {
			super(MIND_STORM, InfinityStone.MIND, 44f, 300);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			int swayed = 0;
			for (LivingEntity e : Combat.inRadius(player, player.position(), STORM_RADIUS)) {
				if (!(e instanceof Mob mob) || !(e instanceof Enemy) || !MindControl.canSway(e)) continue;
				MindControl.sway(mob, player, STORM_TICKS);
				level.sendParticles(ParticleTypes.ENCHANT, mob.getX(), mob.getEyeY() + 0.4, mob.getZ(), 25, 0.3, 0.3, 0.3, 0.6);
				swayed++;
			}
			if (swayed > 0) player.sendOverlayMessage(Component.translatable("message.mcu.mind_storm", swayed));
			return swayed > 0;
		}
	}

	/** Monsters one looks at were never monsters, and arrows are bubbles. */
	private static final class RealityShift extends Second {
		private static final List<EntityType<? extends Mob>> HARMLESS = List.of(EntityTypes.CHICKEN, EntityTypes.RABBIT, EntityTypes.PIG, EntityTypes.SHEEP, EntityTypes.FROG);

		RealityShift() {
			super(REALITY_SHIFT, InfinityStone.REALITY, 40f, 160);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			int changed = 0;
			for (LivingEntity e : Combat.inCone(player, 20, 24)) {
				if (changed >= 5 || !(e instanceof Mob mob) || !(e instanceof Enemy) || e.is(MindControl.STRONG_MINDS)) continue;
				Mob harmless = HARMLESS.get(player.getRandom().nextInt(HARMLESS.size())).create(level, EntitySpawnReason.CONVERSION);
				if (harmless == null) continue;
				harmless.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0f);
				if (mob.hasCustomName()) harmless.setCustomName(mob.getCustomName());
				mob.ejectPassengers();
				mob.stopRiding();
				mob.discard();
				level.addFreshEntity(harmless);
				level.sendParticles(ParticleTypes.CRIMSON_SPORE, mob.getX(), mob.getY() + 0.8, mob.getZ(), 60, 0.4, 0.6, 0.4, 0.02);
				level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 0.8, mob.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
				changed++;
			}
			for (Projectile shot : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(16), p -> p.getOwner() != player && !thrownByHand(p))) {
				level.sendParticles(ParticleTypes.BUBBLE_POP, shot.getX(), shot.getY(), shot.getZ(), 12, 0.2, 0.2, 0.2, 0.02);
				shot.discard();
				changed++;
			}
			return changed > 0;
		}
	}

	private static final class TimeRewind extends Second {
		TimeRewind() {
			super(TIME_REWIND, InfinityStone.TIME, 45f, 400);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			if (TimeTrail.rewind(player)) return true;
			player.sendOverlayMessage(Component.translatable("message.mcu.no_past"));
			return false;
		}
	}

	/** Its soul comes out: what is left suffers, one heals, and the soul fights at one's side for half a minute. */
	private static final class SoulTear extends Second {
		SoulTear() {
			super(SOUL_TEAR, InfinityStone.SOUL, 36f, 160);
		}

		@Override
		boolean unleash(ServerPlayer player, ServerLevel level) {
			LivingEntity target = StoneAbilities.aimed(player, StoneAbilities.SWAY_RANGE);
			if (target == null || target.entityTags().contains(TORN)) return false;
			if (target instanceof Mob mob && MindControl.canSway(target)) tear(player, level, mob);
			target.hurtServer(level, player.damageSources().indirectMagic(player, player), 12f);
			player.heal(8f);
			level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1, target.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
			level.playSound(null, target.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2f, 0.6f);
			return true;
		}

		private static void tear(ServerPlayer player, ServerLevel level, Mob from) {
			if (!(from.getType().create(level, EntitySpawnReason.CONVERSION) instanceof Mob soul)) return;
			Vec3 at = from.position().add(player.position().subtract(from.position()).normalize().scale(1.2));
			if (!level.noCollision(from, from.getBoundingBox().move(at.subtract(from.position())))) at = from.position();
			soul.snapTo(at.x, at.y, at.z, player.getYRot(), 0f);
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				ItemStack held = from.getItemBySlot(slot);
				if (held.isEmpty()) continue;
				soul.setItemSlot(slot, held.copy());
				soul.setDropChance(slot, 0f);
			}
			soul.skipDropExperience();
			soul.addTag(TORN);
			soul.addEffect(new MobEffectInstance(MobEffects.GLOWING, SOUL_TICKS, 0, false, false));
			soul.addEffect(new MobEffectInstance(MobEffects.STRENGTH, SOUL_TICKS, 0, false, false));
			soul.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, SOUL_TICKS, 0, false, false));
			level.addFreshEntity(soul);
			MindControl.sway(soul, player, SOUL_TICKS);
		}
	}

	private static void use(ServerPlayer player, ItemStack worn, GauntletStones stones) {
		if (Infinite.uses(player)) Infinite.keep(player, stones);
		else InfinityGauntletItem.put(worn, stones);
		player.sendOverlayMessage(InfinityStone.values()[stones.selected()].title());
	}

	/** What was chosen on the wheel: one of the stones, which is set first if they only carry it, or what the six do together. The server trusts nothing but the wish. */
	public static CastResult pick(ServerPlayer player, int wish) {
		ItemStack worn = InfinityGauntletItem.worn(player);
		boolean vision = VisionStone.turns(player);
		if (worn.isEmpty() && !vision || !player.isAlive() || player.isSpectator() || Astral.is(player)) return CastResult.PREREQUISITE_FAILED;
		ServerPlayerCaster caster = new ServerPlayerCaster(player);
		boolean snapping = player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(SNAP.toString());
		if (wish == StonePickPayload.OPEN_FINGERS) {
			if (snapping) McuCore.PIPELINE.channels().end(caster);
			return CastResult.SUCCESS;
		}
		if (McuCore.INPUT_ROUTER.isTaken(caster)) return CastResult.PREREQUISITE_FAILED;
		if (wish == StonePickPayload.BODY && Infinite.uses(player) && Infinite.calm(player)) return CastResult.SUCCESS;
		if (vision && wish != StonePickPayload.SNAP) return VisionStone.pick(player, wish) ? CastResult.SUCCESS : CastResult.PREREQUISITE_FAILED;
		if (vision && Infinite.stones(player).isComplete()) VisionStone.pick(player, Infinite.stones(player).selected()); // from his body too
		GauntletStones set = InfinityGauntletItem.stones(worn);
		if (wish == StonePickPayload.SNAP && set.isComplete() && !set.isCompleteFrom(Universes.of(player.level()))) {
			player.sendSystemMessage(Component.translatable("message.mcu.snap_universe"));
			return CastResult.PREREQUISITE_FAILED;
		}
		if (wish == StonePickPayload.SNAP) return McuCore.PIPELINE.cast(SNAP, new AbilityContext(caster, ActionSlot.SLOT_8, AbilitySource.RELIC, 1));
		GauntletStones stones = InfinityGauntletItem.stones(worn);
		if (wish >= 0 && wish < GauntletStones.STONES && !stones.has(wish)) {
			ItemStack carried = NanoGauntlet.carried(player, InfinityStone.values()[wish]);
			if (carried.isEmpty()) return CastResult.PREREQUISITE_FAILED;
			int universe = StoneOrigin.of(carried);
			carried.shrink(1);
			use(player, worn, stones.with(wish, universe));
			player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.7f);
			return CastResult.SUCCESS;
		}
		if (stones.select(wish) != stones) {
			use(player, worn, stones.select(wish));
			caster.emitCastEvent(NEXT_STONE, ActionSlot.UTILITY);
		}
		return CastResult.SUCCESS;
	}

	/** To the one in use before: a tap of the key that opens the wheel. */
	private static final class NextStone extends PlayerAbility {
		NextStone() {
			super(NEXT_STONE, null, AbilityCost.free(3));
		}

		@Override
		protected boolean canUse(Player player) {
			return InfinityGauntletItem.selected(player) != null;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ItemStack worn = InfinityGauntletItem.worn(player);
			use(player, worn, InfinityGauntletItem.stones(worn).back());
			return true;
		}
	}

	/** A hammer, a shield, a trident: somebody wants it back. */
	private static boolean thrownByHand(Projectile shot) {
		return shot instanceof com.mcumod.core.entity.ReturningWeapon
				|| shot instanceof net.minecraft.world.entity.projectile.arrow.ThrownTrident && shot.getOwner() instanceof Player;
	}

	/** All six, fingers pressed for three seconds, by themselves: see {@link #pick}. */
	private static final class FingerSnap extends PlayerAbility.Channeled {
		FingerSnap() {
			super(SNAP, null, AbilityCost.free(20), AbilityCost.FREE, SNAP_CHARGE, SNAP_CHARGE + 1);
		}

		@Override
		public boolean untilReleased() {
			return false;
		}

		@Override
		protected boolean canUse(Player player) {
			ItemStack worn = InfinityGauntletItem.worn(player);
			return !worn.isEmpty() && InfinityGauntletItem.stones(worn).isCompleteFrom(Universes.of(player.level()));
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (!canUse(player)) return false;
			Snap.of(player);
			// Only now: fingers opened too early cost nothing.
			ctx.caster().setCooldowns(ctx.caster().cooldowns().start(SNAP.toString(), level.getGameTime(), SNAP_REST));
			return false;
		}
	}
}
