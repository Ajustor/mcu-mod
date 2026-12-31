package com.mcumod.phases.phase1.ability;

import com.mcumod.phases.combo.GivenBack;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.stark.ward.Lent;
import net.minecraft.world.item.ItemStack;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.abilities.PlayerCaster;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.combo.Fan;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.entity.MicroMissile;
import com.mcumod.phases.stark.ward.Legion;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Weapons and thrusters of the Iron Man suits. All need the arc reactor and a worn suit that carries them. */
public final class IronManAbilities {

	public static final String PATH = HeroProfile.IRON_MAN;

	public static final AbilityId REPULSOR = AbilityId.mcu("repulsor_shot");
	/** Taking off or landing because the assistant was told to: on no key and in no tree, since one flies by jumping twice ({@link HoverFlight}). */
	public static final AbilityId HOVER = AbilityId.mcu("hover_assist");
	public static final AbilityId FLAMETHROWER = AbilityId.mcu("flamethrower");
	public static final AbilityId ROCKET_JUMP = AbilityId.mcu("rocket_jump");
	public static final AbilityId MISSILES = AbilityId.mcu("micro_missiles");
	public static final AbilityId UNIBEAM = AbilityId.mcu("unibeam");

	public static final double REPULSOR_RANGE = 24.0;
	public static final double FLAME_RANGE = 7.0;
	public static final double UNIBEAM_RANGE = 32.0;

	private IronManAbilities() {
	}

	/** Reactor installed and the boots of a suit that flies, whatever the rest: a suit in parts flies by them alone. */
	public static boolean canHover(Player player) {
		return isPowered(player) && player.getItemBySlot(ArmorGantryBlockEntity.slotOf(SuitPiece.BOOTS)).getItem() instanceof MarkSuitPieceItem boots
				&& boots.piece() == SuitPiece.BOOTS && boots.suit().flies();
	}

	/** By their own reactor, or by the suit they were lent. */
	private static boolean isPowered(Player player) {
		return HeroPowers.has(player, PATH) || Lent.wears(player);
	}

	/** Reactor installed and a worn piece of a suit offering this ability. */
	public static boolean suitOffers(Player player, AbilityId ability) {
		if (!isPowered(player)) return false;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack worn = player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece));
			for (ActionSlot slot : ActionSlot.values()) {
				if (SuitParts.grant(worn, slot).filter(ability::equals).isPresent()) return true;
			}
		}
		return false;
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Repulsor());
		registry.register(new Hover());
		registry.register(new Flamethrower());
		registry.register(new RocketJump());
		registry.register(new Missiles());
		registry.register(new Unibeam());
		// Boots that work take the fall, as they always did; the energy to take off again is another matter.
		FallGuard.always(player -> HoverFlight.isAble(player, PlayerCaster.resources(player)));
		SuitWeapons.register(registry);
		Artillery.register(registry);
		Legion.register(registry);
	}

	private static AbilityCost arc(float energy, float heat, int cooldown) {
		return new AbilityCost(ResourceType.ARC_ENERGY, energy, heat, cooldown);
	}

	/** Hitscan palm shot. Fires even without a target. */
	private static final class Repulsor extends PlayerAbility {
		Repulsor() {
			super(REPULSOR, PATH, arc(60f, 12f, 12));
		}

		@Override
		protected boolean canUse(Player player) {
			return suitOffers(player, REPULSOR);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> hit = Fan.takes(player, REPULSOR) || GivenBack.takes(player, HeroPowers.damage(player, PATH, 6f) * ctx.tier()) ? List.of() : Combat.alongBeam(player, Combat.lookEnd(player, REPULSOR_RANGE), 0.3);
			if (!hit.isEmpty()) {
				LivingEntity target = hit.getFirst();
				target.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 6f) * ctx.tier());
				target.push(player.getLookAngle().scale(0.6));
			}
			recoil(player, 0.12);
			return true;
		}
	}

	/** Same toggle as double-tapping jump, with a small kick when taking off. Flight itself drains the suit. */
	private static final class Hover extends PlayerAbility {
		Hover() {
			super(HOVER, PATH, arc(0f, 0f, 10));
		}

		@Override
		protected boolean canUse(Player player) {
			return canHover(player) && player.getAbilities().mayfly;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			boolean takeOff = !player.getAbilities().flying;
			if (takeOff && player.onGround()) {
				launch(player, new Vec3(0, 0.5, 0));
				// Now, not with the next tick: their game must be off the ground before it hears of the flight, or it takes it for a landing.
				level.getChunkSource().sendToTrackingPlayersAndSelf(player, new ClientboundSetEntityMotionPacket(player));
				player.syncVelocity = false;
			}
			player.getAbilities().flying = takeOff;
			player.onUpdateAbilities();
			return true;
		}
	}

	/** Mark I: a held jet of burning fuel. */
	private static final class Flamethrower extends PlayerAbility.Channeled {
		Flamethrower() {
			super(FLAMETHROWER, PATH, arc(20f, 0f, 20), arc(4f, 0.9f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return suitOffers(player, FLAMETHROWER) && !player.isInWater();
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % 5 != 1) return true;
			for (LivingEntity e : Combat.inCone(player, FLAME_RANGE, 22)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 2f));
				e.igniteForSeconds(4f);
			}
			return true;
		}
	}

	/** Mark I escape rockets: one big, badly controlled jump. */
	private static final class RocketJump extends PlayerAbility {
		RocketJump() {
			super(ROCKET_JUMP, PATH, arc(90f, 25f, 60));
		}

		@Override
		protected boolean canUse(Player player) {
			return suitOffers(player, ROCKET_JUMP);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 look = player.getLookAngle();
			launch(player, new Vec3(look.x * 1.1, 1.15, look.z * 1.1));
			FallGuard.protect(player, 100);
			return true;
		}
	}

	/** Mark VI and later: one homing missile per enemy in view, up to six. */
	private static final class Missiles extends PlayerAbility {
		private static final int MAX = 6;

		Missiles() {
			super(MISSILES, PATH, arc(140f, 22f, 80));
		}

		@Override
		protected boolean canUse(Player player) {
			return suitOffers(player, MISSILES);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			List<LivingEntity> targets = Combat.inCone(player, 32, 35);
			float damage = HeroPowers.damage(player, PATH, 5f);
			Vec3 look = player.getLookAngle();
			Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
			for (int i = 0; i < MAX; i++) {
				LivingEntity target = targets.isEmpty() ? null : targets.get(i % targets.size());
				MicroMissile missile = new MicroMissile(level, player, target, damage);
				double side = i % 2 == 0 ? 0.45 : -0.45;
				missile.setPos(player.getEyePosition().add(right.scale(side)).add(0, 0.05, 0));
				missile.setDeltaMovement(look.scale(0.7).add(right.scale(side * (0.3 + 0.2 * (i / 2)))).add(0, 0.25, 0));
				level.addFreshEntity(missile);
			}
			return true;
		}
	}

	/** Chest beam: 1.25 s of charge, then a beam piercing everything for as long as it is held. */
	private static final class Unibeam extends PlayerAbility.Channeled {
		Unibeam() {
			super(UNIBEAM, PATH, arc(60f, 5f, 200), arc(7f, 0.9f, 0), 25);
		}

		@Override
		protected boolean canUse(Player player) {
			return suitOffers(player, UNIBEAM);
		}

		/** 1: through walls. */
		@Override
		protected int form(Player player) {
			return HeroPowers.rank(player, Artillery.PIERCING) > 0 ? 1 : 0;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % 4 != 1 || Fan.takes(player, UNIBEAM)) return true;
			for (LivingEntity e : Combat.alongBeam(player, Artillery.beamEnd(player), 0.5)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), Artillery.beamDamage(player, e, 4f));
				Combat.knock(e, player.getLookAngle(), 0.15, 0.02);
			}
			return true;
		}
	}

	/** Hands are what keeps the older suits still in the air: firing from them pushes the wearer back. */
	public static void recoil(ServerPlayer player, double push) {
		if (player.getAbilities().flying && !SuitTraits.of(player, SuitPiece.CHEST).steady()) launch(player, player.getLookAngle().scale(-push));
	}

	/** Adds a velocity and pushes it to the client, which owns player movement. */
	public static void launch(ServerPlayer player, Vec3 velocity) {
		player.setDeltaMovement(player.getDeltaMovement().add(velocity));
		player.syncVelocity = true; // also tells the player himself, who owns his own movement
	}
}
