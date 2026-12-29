package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.entity.HeavyMissile;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.phases.stark.ward.Lent;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Equipment of the Marks 42 to 44. Same rules as {@link SuitWeapons}: it comes with the suit. */
public final class Phase2SuitWeapons {

	public static final AbilityId SHOULDER_MUNITIONS = AbilityId.mcu("shoulder_munitions");
	public static final AbilityId BUNKER_BUSTER = AbilityId.mcu("bunker_buster");
	/** Everything happens on the screen of its user: see {@code InfraredScan}, client side. */
	public static final AbilityId INFRARED = AbilityId.mcu("infrared_scan");
	public static final AbilityId REMOTE = AbilityId.mcu("remote_suit");
	public static final AbilityId SPARE_MODULE = AbilityId.mcu("spare_module");
	public static final AbilityId SLEEPING_GAS = AbilityId.mcu("sleeping_gas");

	public static final double MUNITION_RANGE = 32, MUNITION_ANGLE = 60;
	public static final int MUNITION_TARGETS = 12;
	public static final double GAS_RADIUS = 5, GAS_AHEAD = 4;
	public static final double REMOTE_RANGE = 64;
	private static final int SLEEP = 120, SLEEP_PLAYERS = 60;
	private static final float REPAIR = 0.5f, HEAL = 6f;

	private Phase2SuitWeapons() {
	}

	static void register(AbilityRegistry registry) {
		HeroHealth.add("mark42", 16);
		HeroHealth.add("mark43", 20);
		HeroHealth.add("mark44", 40);
		SuitTraits.add("mark42", SuitTraits.flight(0.065f, 0.6f, true, 0));
		SuitTraits.add("mark43", SuitTraits.flight(0.065f, 0.6f, true, 0));
		SuitTraits.add("mark44", SuitTraits.flight(0.045f, 1f, true, 0));
		registry.register(new ShoulderMunitions());
		registry.register(new SuitWeapons.Shot(BUNKER_BUSTER, HeavyMissile.Kind.BUSTER, 1.1, SuitWeapons.arc(180f, 22f, 240)));
		registry.register(new Infrared());
		registry.register(new Remote());
		registry.register(new SpareModule());
		registry.register(new SleepingGas());
	}

	private abstract static class Worn extends PlayerAbility {
		Worn(AbilityId id, AbilityCost cost) {
			super(id, IronManAbilities.PATH, cost);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, id());
		}
	}

	/** Mark 43: up to twelve targets hit at the same instant. */
	private static final class ShoulderMunitions extends Worn {
		ShoulderMunitions() {
			super(SHOULDER_MUNITIONS, SuitWeapons.arc(130f, 18f, 100));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> targets = Combat.inCone(player, MUNITION_RANGE, MUNITION_ANGLE);
			for (LivingEntity e : targets.subList(0, Math.min(MUNITION_TARGETS, targets.size()))) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, 9f, 0.6f));
			}
			return true;
		}
	}

	private static final class Infrared extends Worn {
		Infrared() {
			super(INFRARED, SuitWeapons.arc(60f, 0f, 240));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return true;
		}
	}

	/**
	 * Mark 42: the empty suit walks off on its own, then goes where its owner looks, or shoots who they look at. The
	 * suit call brings it back, piece by piece.
	 */
	private static final class Remote extends PlayerAbility {
		Remote() {
			super(REMOTE, IronManAbilities.PATH, SuitWeapons.arc(20f, 0f, 10));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, IronManAbilities.PATH) && !Lent.wears(player)
					&& (Hulkbuster.wearsAll(player, Phase2Suits.MARK_42) || player.getAttachedOrElse(McuAttachments.REMOTE_SUIT, false));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (Hulkbuster.wearsAll(player, Phase2Suits.MARK_42)) {
				if (MirrorDimension.isMirror(level)) return false; // the suit would be left behind
				if (!SuitCall.canStepOut(player)) return false;
				if (ArcReactor.inChest(player) == null) { // it would leave with all that steers it
					player.sendOverlayMessage(Component.translatable("message.mcu.suit_reactor.remote").withStyle(ChatFormatting.RED));
					return false;
				}
				SuitSentry.stepOut(level, player);
				player.setAttached(McuAttachments.REMOTE_SUIT, true);
				return true;
			}
			SuitSentry suit = remote(player, level);
			if (suit == null) {
				player.setAttached(McuAttachments.REMOTE_SUIT, false);
				return false;
			}
			if (suit.isBusy()) return false;
			Vec3 end = Combat.lookEnd(player, REMOTE_RANGE);
			LivingEntity enemy = Combat.alongBeam(player, end, 0.6).stream().filter(e -> e != suit).findFirst().orElse(null);
			suit.order(enemy, end);
			return true;
		}
	}

	/** The Mark 42 this player is steering, if it is around. */
	static SuitSentry remote(ServerPlayer player, ServerLevel level) {
		return level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(REMOTE_RANGE * 1.5),
				s -> s.belongsTo(player) && s.isRemote()).stream().findFirst().orElse(null);
	}

	/** Hulkbuster: Veronica sends a new module for whatever part took the most damage. */
	private static final class SpareModule extends Worn {
		SpareModule() {
			super(SPARE_MODULE, SuitWeapons.arc(150f, 0f, 600));
		}

		@Override
		protected boolean canUse(Player player) {
			return super.canUse(player) && Hulkbuster.wearsAll(player, Phase2Suits.HULKBUSTER);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			ItemStack worst = ItemStack.EMPTY;
			for (SuitPiece piece : SuitPiece.values()) {
				ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
				if (worst.isEmpty() || wear(worn) > wear(worst)) worst = worn;
			}
			if (wear(worst) == 0 && player.getHealth() >= player.getMaxHealth()) return false;
			worst.setDamageValue(Math.max(0, worst.getDamageValue() - Math.round(worst.getMaxDamage() * REPAIR)));
			player.heal(HEAL);
			return true;
		}

		private static float wear(ItemStack stack) {
			return stack.getMaxDamage() == 0 ? 0 : stack.getDamageValue() / (float) stack.getMaxDamage();
		}
	}

	/** Hulkbuster: monsters drop where they stand; players are only slow and weak for a moment. */
	private static final class SleepingGas extends Worn {
		SleepingGas() {
			super(SLEEPING_GAS, SuitWeapons.arc(120f, 0f, 400));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inRadius(player, gasCentre(player), GAS_RADIUS)) {
				boolean human = e instanceof Player;
				int ticks = human ? SLEEP_PLAYERS : SLEEP;
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, human ? 2 : 9), player);
				e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, human ? 0 : 9), player);
				if (e instanceof Mob mob) {
					mob.setTarget(null);
					mob.getNavigation().stop();
				}
			}
			return true;
		}
	}

	public static Vec3 gasCentre(Player player) {
		return player.position().add(0, 1, 0).add(Vec3.directionFromRotation(0f, player.getYRot()).scale(GAS_AHEAD));
	}
}
