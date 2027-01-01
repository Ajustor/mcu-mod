package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.ability.HeroStats;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** What the five keys do while a symbiote is out. No path and no gauge of a hero: it pays with what it has in its belly. */
public final class SymbiotePowers {

	public static final AbilityId CLAWS = AbilityId.mcu("symbiote_claws"), LASH = AbilityId.mcu("symbiote_lash"), SHIELD = AbilityId.mcu("symbiote_shield"),
			SPIKES = AbilityId.mcu("symbiote_spikes"), DEVOUR = AbilityId.mcu("symbiote_devour");
	private static final Identifier HEAVY = McuMod.id("symbiote_shield");

	private SymbiotePowers() {
	}

	static void register() {
		McuCore.ABILITIES.register(new Claws());
		McuCore.ABILITIES.register(new Tendrils());
		McuCore.ABILITIES.register(new Shield());
		McuCore.ABILITIES.register(new Spikes());
		McuCore.ABILITIES.register(new Devour());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(victim instanceof ServerPlayer host) || !stops(host, source));
	}

	/** Known of anybody, on both sides. */
	public static boolean shields(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(SHIELD.toString());
	}

	/** Whether the shield is between them and that blow. */
	static boolean guards(ServerPlayer host, DamageSource source) {
		Vec3 from = source.getSourcePosition();
		if (from == null || !shields(host) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Vec3 look = Vec3.directionFromRotation(0, host.getYRot()), to = from.subtract(host.position());
		return SymbioteRules.isInFront(look.x, look.z, to.x, to.z);
	}

	/** No shot goes through it, and none of what it carries: fire does not reach what it does not touch. */
	static boolean stops(ServerPlayer host, DamageSource source) {
		return source.getDirectEntity() instanceof Projectile && guards(host, source);
	}

	/** One walks slowly behind it, and never longer than it is there. */
	static void weigh(ServerPlayer player) {
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, HEAVY, shields(player), SymbioteRules.SHIELD_SLOW, Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** Also asked by the game of the player: only of what it knows too. */
	private static boolean can(Player player, float cost) {
		return Symbiote.isOut(player) && !player.isSpectator() && SymbioteRules.mayUse(Symbiote.food(player), cost);
	}

	private static void strike(ServerPlayer player, ServerLevel level, LivingEntity one, float damage) {
		Combat.burn(one, level, player.damageSources().playerAttack(player), SymbioteRules.against(damage, one instanceof Player));
	}

	private abstract static class Power extends PlayerAbility {
		private final float food;

		Power(AbilityId id, int rest, float food) {
			super(id, null, AbilityCost.free(rest));
			this.food = food;
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, food);
		}

		@Override
		protected final boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!act(player, level)) return false;
			Symbiote.spend(player, food);
			return true;
		}

		abstract boolean act(ServerPlayer player, ServerLevel level);
	}

	private static final class Claws extends Power {
		Claws() {
			super(CLAWS, SymbioteRules.CLAWS_REST, 0);
		}

		@Override
		boolean act(ServerPlayer player, ServerLevel level) {
			int which = Symbiote.strikes(player);
			boolean blade = which == 2;
			SymbioteFx.show(level, blade ? SymbioteFx.Kind.BLADE : SymbioteFx.Kind.CLAW, player, null, player.position(), player.position(), blade ? 10 : 6 + which); // 6 the right hand, 7 the left
			player.swing(which == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.9f, blade ? 0.6f : 0.9f);
			for (LivingEntity one : blade ? Combat.inCone(player, SymbioteRules.BLADE_REACH, SymbioteRules.BLADE_WIDE) : Combat.inCone(player, SymbioteRules.CLAW_REACH, SymbioteRules.CLAW_WIDE)) {
				strike(player, level, one, blade ? SymbioteRules.BLADE : SymbioteRules.CLAW);
				Combat.knock(one, one.position().subtract(player.position()), blade ? 0.6 : 0.2, 0.1);
			}
			return true;
		}
	}

	private static final class Tendrils extends Power {
		Tendrils() {
			super(LASH, SymbioteRules.LASH_REST, SymbioteRules.LASH_COST);
		}

		@Override
		boolean act(ServerPlayer player, ServerLevel level) {
			return Lash.start(player, level);
		}
	}

	private static final class Spikes extends Power {
		Spikes() {
			super(SPIKES, SymbioteRules.SPIKES_REST, SymbioteRules.SPIKES_COST);
		}

		@Override
		boolean act(ServerPlayer player, ServerLevel level) {
			Vec3 middle = player.getBoundingBox().getCenter();
			SymbioteFx.show(level, SymbioteFx.Kind.SPIKES, player, null, middle, middle.add(SymbioteRules.SPIKES_REACH, 0, 0), 14);
			level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.2f, 0.5f);
			for (LivingEntity one : Combat.inRadius(player, middle, SymbioteRules.SPIKES_REACH)) {
				if (Lash.isTheirSuit(player, one)) continue;
				strike(player, level, one, SymbioteRules.SPIKE);
				Combat.knock(one, one.position().subtract(player.position()), 1, 0.3);
			}
			return true;
		}
	}

	private static final class Devour extends Power {
		Devour() {
			super(DEVOUR, SymbioteRules.DEVOUR_REST, 0);
		}

		/** Nobody's pet, nobody with a name, nobody who sells things. */
		private static boolean isFood(ServerPlayer player, LivingEntity one) {
			return !Lash.spares(player, one) && !(one instanceof AbstractVillager) && (one instanceof Player || !one.hasCustomName()) && !(one instanceof OwnableEntity pet && pet.getOwnerReference() != null);
		}

		@Override
		boolean act(ServerPlayer player, ServerLevel level) {
			LivingEntity one = Combat.inCone(player, SymbioteRules.DEVOUR_REACH, 40).stream().filter(e -> isFood(player, e)).findFirst().orElse(null);
			if (one == null) return false;
			boolean spared = one instanceof Player || Lash.isGreat(one), whole = SymbioteRules.devours(one.getHealth(), one.getMaxHealth(), spared);
			if (!whole && !spared) {
				player.sendOverlayMessage(Component.translatable("message.mcu.symbiote.strong"));
				return false;
			}
			SymbioteFx.show(level, SymbioteFx.Kind.DEVOUR, player, one, player.getEyePosition(), one.getBoundingBox().getCenter(), 14);
			level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1.2f, 0.5f);
			// What it eats feeds it as whatever its host kills does.
			strike(player, level, one, whole ? one.getMaxHealth() * 20 + 200 : SymbioteRules.DEVOUR_HURTS);
			if (whole && !one.isAlive()) player.heal(SymbioteRules.DEVOUR_HEALS);
			return true;
		}
	}

	private static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(SHIELD, null, AbilityCost.free(SymbioteRules.SHIELD_REST), AbilityCost.FREE, 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return can(player, SymbioteRules.SHIELD_COST);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick == 1) level.playSound(null, player.blockPosition(), SoundEvents.SLIME_BLOCK_PLACE, SoundSource.PLAYERS, 1, 0.5f);
			Symbiote.spend(player, SymbioteRules.SHIELD_COST / 20);
			return true;
		}
	}
}
