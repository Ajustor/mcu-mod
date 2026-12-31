package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.item.ThrowableWeapon;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.skull.TesseractArms;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Captain America: the shield anyone may throw, and the feats of a body changed by the serum. */
public final class SoldierAbilities {

	public static final String PATH = "soldier";

	public static final AbilityId SHIELD_THROW = AbilityId.mcu("shield_throw_basic");
	public static final AbilityId CHARGE = AbilityId.mcu("soldier_charge");
	public static final AbilityId SLAM = AbilityId.mcu("shield_slam");
	/** Passive: extra targets per throw. */
	public static final String RICOCHET = "shield_ricochet";

	private SoldierAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new ShieldThrow());
		registry.register(new Charge());
		registry.register(new Slam());
		SoldierTactics.register(registry);
	}

	/** Main hand first, then off hand; {@code null} when the item is in neither. */
	public static InteractionHand handHolding(Player player, Item item) {
		if (player.getMainHandItem().is(item)) return InteractionHand.MAIN_HAND;
		if (player.getOffhandItem().is(item)) return InteractionHand.OFF_HAND;
		return null;
	}

	static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** Sneak + left click ({@link ThrowableWeapon}): flies straight, hits, ricochets if learned, then comes back. */
	private static final class ShieldThrow extends PlayerAbility {
		ShieldThrow() {
			super(SHIELD_THROW, PATH, stamina(25f, 20));
		}

		@Override
		protected boolean canUse(Player player) {
			InteractionHand hand = ThrowableWeapon.hand(player);
			return hand != null && player.getItemInHand(hand).is(Phase1Items.VIBRANIUM_SHIELD) && !player.isBlocking();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			InteractionHand hand = ThrowableWeapon.hand(player);
			ItemStack shield = player.getItemInHand(hand);
			if (player.getCooldowns().isOnCooldown(shield)) return false;
			ThrownShield thrown = new ThrownShield(level, player, shield.copy());
			SoldierTactics.arm(thrown, player, 0);
			thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, 1.6f, 0.3f);
			player.setItemInHand(hand, ItemStack.EMPTY);
			level.addFreshEntity(thrown);
			return true;
		}
	}

	/** Hold to run through enemies, until out of breath. */
	private static final class Charge extends PlayerAbility.Channeled {
		Charge() {
			super(CHARGE, PATH, stamina(15f, 60), stamina(1f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed();
		}

		/** A trail of the Tesseract behind whoever has the flawed serum. */
		@Override
		protected int form(Player player) {
			return HeroPowers.has(player, Serum.FLAWED) ? 1 : 0;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			Vec3 look = player.getLookAngle();
			Vec3 dir = new Vec3(look.x, 0, look.z).normalize();
			player.setDeltaMovement(dir.x * 0.95, player.getDeltaMovement().y, dir.z * 0.95);
			player.syncVelocity = true; // also tells the player himself, who owns his own movement
			boolean flawed = HeroPowers.has(player, Serum.FLAWED);
			boolean winter = HeroPowers.has(player, Serum.WINTER);
			boolean shield = handHolding(player, Phase1Items.VIBRANIUM_SHIELD) != null;
			for (LivingEntity e : Combat.around(player, player.getBoundingBox().inflate(0.8).move(dir))) {
				if (e.hurtTime > 0) continue;
				if (flawed) {
					TesseractArms.surge(player, level, e);
					Combat.knock(e, dir, 1.0, 0.35);
					continue;
				}
				if (winter) {
					com.mcumod.phases.winter.MetalArm.slash(player, level, e);
					Combat.knock(e, dir, 0.8, 0.3);
					continue;
				}
				e.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, shield ? 7f : 4f));
				Combat.knock(e, dir, 1.0, 0.35);
				level.playSound(null, e.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8f, 0.8f);
			}
			return true;
		}
	}

	/** Shield driven into the ground: shockwave all around. */
	private static final class Slam extends PlayerAbility {
		Slam() {
			super(SLAM, PATH, stamina(40f, 140));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, Serum.ERSKINE) && handHolding(player, Phase1Items.VIBRANIUM_SHIELD) != null;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Combat.shockwave(player, player.damageSources().playerAttack(player), player.position(), 5.5,
					HeroPowers.damage(player, PATH, 9f), 1.1, e -> { });
			level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.2, player.getZ(), 6, 1.6, 0.1, 1.6, 0);
			SoldierTactics.relaunch(player, level);
			return true;
		}
	}
}
