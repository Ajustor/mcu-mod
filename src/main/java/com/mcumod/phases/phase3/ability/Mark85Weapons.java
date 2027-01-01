package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.EnergyShield;
import com.mcumod.core.energy.EnergyShields;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.ability.HeroHealth;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.ability.SuitTraits;
import com.mcumod.phases.phase1.ability.SuitWeapons;
import com.mcumod.phases.phase3.item.Phase3Suits;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * What the Mark 85 fights with: energy, where the Mark 50 ({@link NanoSuit}) builds solid tools. A shield and a blade of light on the
 * forearms, bolts from the palms, and four segments on the back that gather lightning, that of the sky and that of Thor included.
 */
public final class Mark85Weapons {

	/** Bolts from both palms; a big one for whoever held the key. */
	public static final AbilityId BOLTS = AbilityId.mcu("energy_bolts");
	/** Not cast by a key of its own: how {@link #BOLTS} ends once charged. Names the gesture. */
	public static final AbilityId BURST = AbilityId.mcu("energy_burst");
	public static final AbilityId BLADE = AbilityId.mcu("energy_blade");
	public static final AbilityId SHIELD = AbilityId.mcu("forearm_shield");
	public static final AbilityId COLLECTOR = AbilityId.mcu("lightning_collector");

	public static final int COLOUR = 0x5FE6FF;
	public static final EnergyShield.Kind PANE = EnergyShield.Kind.front(72, 1.35f, COLOUR, new EnergyReserve.Rules(70, 0.6f, 40, 0.5f));

	/** Ticks before the charged bolt is ready, and the longest one keeps it in hand. */
	public static final int CHARGED = 24, HELD = 90;
	public static final double BLADE_RANGE = 4.5, BLADE_ANGLE = 60;
	/** Ticks the blade stays lit after a blow. */
	public static final int LIT = 100;
	/** What it takes. With less than that left, it goes out. */
	private static final float BLOW = 70;
	/** How much of the armour the blade goes through. */
	public static final float THROUGH = 0.45f;
	/** The collector: ticks to gather, then those of the beam. */
	public static final int GATHERS = 32, FIRES = 14;
	private static final int BURN_EVERY = 4;
	public static final double BEAM_RANGE = 40, STRUCK_RANGE = 56, BEAM_WIDTH = 1.3, STRUCK_WIDTH = 2.2;
	private static final float BEAM = 9, BEAM_PLAYERS = 0.2f, STRUCK = 24, STRUCK_PLAYERS = 0.1f; // four burns each: no player falls to one beam
	private static final EnergyShot.Charge BOLT = new EnergyShot.Charge(2.6, 5, 0, COLOUR), BIG = new EnergyShot.Charge(2.2, 17, 3, COLOUR);

	/** Until when, in ticks of their own, those just struck are kept from the fire of it. */
	private static final Map<ServerPlayer, Integer> EARTHED = new WeakHashMap<>();
	private static final int EARTHS = 40;

	private Mark85Weapons() {
	}

	static void register(AbilityRegistry registry) {
		HeroHealth.add("mark85", 14);
		SuitTraits.add("mark85", SuitTraits.flight(0.092f, 0.45f, true, 0.12));
		registry.register(new Bolts());
		registry.register(new Blade());
		registry.register(new Shield());
		registry.register(new Collector());
		// The sky sets one ablaze just before it strikes.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !source.is(DamageTypeTags.IS_LIGHTNING) || !absorbs(victim));
	}

	/** Worn, with those parts of it. */
	private static boolean has(Player player, SuitPart... parts) {
		return HeroPowers.has(player, IronManAbilities.PATH) && NanoSuit.has(player, Phase3Suits.MARK_85, parts);
	}

	public static boolean isBladeLit(Player player) {
		return player.getAttachedOrElse(McuAttachments.ENERGY_BLADE, 0L) > player.level().getGameTime() && has(player, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);
	}

	/** Struck by lightning, and that has not been fired back yet. */
	public static boolean isOvercharged(Player player) {
		return player.getAttachedOrElse(McuAttachments.OVERCHARGED, false);
	}

	/** Its torso is there, be it on its way back: what shows on the back. */
	public static boolean hasFins(Player player) {
		return NanoSuit.suit(player) == Phase3Suits.MARK_85 && NanoSuit.worn(player).contains(SuitPart.TORSO);
	}

	/** Has its four segments on the back, and may use them. */
	public static boolean collects(Player player) {
		return has(player, SuitPart.TORSO);
	}

	/** Batched every period: nothing stays lit without the suit, nor without energy. */
	public static void update(ServerPlayer player) {
		if (player.getAttachedOrElse(McuAttachments.ENERGY_BLADE, 0L) != 0L) {
			boolean fed = player.getAttachedOrCreate(McuAttachments.RESOURCES).canAfford(ResourceType.ARC_ENERGY, BLOW / ArcReactor.worth(player));
			if (!fed || !player.isAlive() || !isBladeLit(player)) player.setAttached(McuAttachments.ENERGY_BLADE, 0L);
		}
		Integer until = EARTHED.get(player);
		if (until != null) {
			if (player.tickCount > until || player.tickCount < until - EARTHS) EARTHED.remove(player);
			else quench(player);
		}
		if (isOvercharged(player) && (!player.isAlive() || !collects(player))) player.setAttached(McuAttachments.OVERCHARGED, false);
		EnergyShield shield = player.getAttached(EnergyShields.SHIELD);
		if (shield != null && shield.raised() && shield.kind().equals(PANE) && !isHeld(player, SHIELD)) EnergyShields.lower(player);
	}

	private static boolean isHeld(Player player, AbilityId ability) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(ability.toString());
	}

	// ------------------------------------------------------------------------------------------------ lightning

	/** Lightning, whoever sent it: true when the suit takes it all in, and keeps it for the next beam. */
	public static boolean absorbs(LivingEntity target) {
		if (!(target instanceof ServerPlayer player) || !player.isAlive() || !collects(player)) return false;
		boolean already = isOvercharged(player);
		player.setAttached(McuAttachments.OVERCHARGED, true);
		player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, EARTHS, 0, true, false, false));
		EARTHED.put(player, player.tickCount + EARTHS);
		quench(player);
		ServerLevel level = player.level();
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.1, player.getZ(), 60, 0.4, 0.7, 0.4, 0.4);
		level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.7f);
		if (!already) player.sendOverlayMessage(Component.translatable("message.mcu.overcharged"));
		return true;
	}

	/** All of it went into the suit, none into the ground: the flames it lit against its wearer die at once. */
	private static void quench(ServerPlayer player) {
		player.clearFire();
		for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-1, -1, -1), player.blockPosition().offset(1, 2, 1))) {
			if (player.level().getBlockState(pos).is(Blocks.FIRE)) player.level().removeBlock(pos, false);
		}
	}

	/** Lightning fell there: those who can take it in do, friends of whoever called it included. */
	public static void struck(ServerLevel level, Vec3 at, double radius) {
		for (ServerPlayer player : level.players()) {
			if (player.getBoundingBox().getCenter().distanceTo(at) <= radius + player.getBbWidth()) absorbs(player);
		}
	}

	/** The first one along that line, a friend too, or null: nobody is hurt, so everybody may be aimed at. */
	public static ServerPlayer conductor(ServerPlayer from, Vec3 end) {
		Vec3 eye = from.getEyePosition();
		ServerPlayer nearest = null;
		for (ServerPlayer player : from.level().players()) {
			if (player == from || !player.isAlive() || player.isSpectator() || !collects(player) || player.getBoundingBox().inflate(0.6).clip(eye, end).isEmpty()) continue;
			if (nearest == null || player.distanceToSqr(from) < nearest.distanceToSqr(from)) nearest = player;
		}
		return nearest;
	}

	// ------------------------------------------------------------------------------------------------ weapons

	/**
	 * What to deal so that armour stops only {@code 1 - share} of what it would.
	 *
	 * @param armour points of the target; toughness is left out, so it still helps a little
	 */
	public static float through(float damage, float armour, float share) {
		float stops = Math.clamp(armour, 0, 20) / 25f;
		return damage * (1 - (1 - share) * stops) / (1 - stops);
	}

	/** Where the bolts leave from: -1 for the left palm, 1 for the right one. */
	public static Vec3 palm(Player player, int side) {
		Vec3 look = player.getLookAngle(), right = Vec3.directionFromRotation(0f, player.getYRot() + 90f);
		return player.getEyePosition().add(look.scale(0.7)).add(right.scale(0.36 * side)).add(0, -0.3, 0);
	}

	private static void fire(ServerPlayer player, ServerLevel level, EnergyShot.Charge charge, Vec3 from, Vec3 at, float players) {
		EnergyShot.fire(level, player, from, at, new EnergyShot.Charge(charge.speed(), HeroPowers.damage(player, IronManAbilities.PATH, charge.damage()), charge.blast(), charge.colour()))
				.volley(players);
	}

	/** A bolt from each gauntlet at once. Held on, the next one gathers between the hands and leaves when the key is let go. */
	private static final class Bolts extends PlayerAbility.Channeled {
		Bolts() {
			super(BOLTS, IronManAbilities.PATH, SuitWeapons.arc(110f, 7f, 9), SuitWeapons.arc(4f, 0.3f, 0), 0, HELD);
		}

		@Override
		protected boolean canUse(Player player) {
			return IronManAbilities.suitOffers(player, BOLTS) && (has(player, SuitPart.RIGHT_GLOVE) || has(player, SuitPart.LEFT_GLOVE));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 at = Combat.lookEnd(player, 60);
			for (int side = -1; side <= 1; side += 2) {
				if (has(player, side < 0 ? SuitPart.LEFT_GLOVE : SuitPart.RIGHT_GLOVE)) fire(player, level, BOLT, palm(player, side), at, 0.5f);
			}
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (player == null || elapsed < CHARGED || !player.isAlive() || player.isRemoved() || !canUse(player)) return;
			fire(player, player.level(), BIG, player.getEyePosition().add(player.getLookAngle().scale(0.9)).add(0, -0.25, 0), Combat.lookEnd(player, 60), 0.4f);
			IronManAbilities.recoil(player, 0.3);
			ctx.caster().emitCastEvent(BURST, ctx.slot());
		}
	}

	/** One sweep; the blade comes out with the first, and goes out by itself. */
	private static final class Blade extends PlayerAbility {
		Blade() {
			super(BLADE, IronManAbilities.PATH, SuitWeapons.arc(BLOW, 2f, 8));
		}

		@Override
		protected boolean canUse(Player player) {
			return has(player, SuitPart.RIGHT_ARM, SuitPart.RIGHT_GLOVE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			player.setAttached(McuAttachments.ENERGY_BLADE, level.getGameTime() + LIT);
			for (LivingEntity e : Combat.inCone(player, BLADE_RANGE, BLADE_ANGLE)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), through(SuitWeapons.damage(player, e, 12.5f, 0.5f), e.getArmorValue(), THROUGH));
				Combat.knock(e, player.getLookAngle(), 0.3, 0.08);
			}
			return true;
		}
	}

	/** Held up in front of the left forearm. What it takes comes back by itself; keeping it there costs energy. */
	private static final class Shield extends PlayerAbility.Channeled {
		Shield() {
			super(SHIELD, IronManAbilities.PATH, SuitWeapons.arc(40f, 0f, 12), SuitWeapons.arc(8f, 0f, 0), 0);
		}

		@Override
		protected boolean canUse(Player player) {
			return has(player, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			EnergyShields.raise(player, PANE);
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			return canUse(player);
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ctx.caster().handle(ServerPlayer.class).ifPresent(EnergyShields::lower);
		}
	}

	/** The four segments open, the air crackles, and it all leaves at once from the palms and the chest. Let go too early, nothing does. */
	private static final class Collector extends PlayerAbility.Channeled {
		Collector() {
			super(COLLECTOR, IronManAbilities.PATH, SuitWeapons.arc(350f, 15f, 260), SuitWeapons.arc(10f, 0.5f, 0), GATHERS, GATHERS + FIRES);
		}

		@Override
		protected boolean canUse(Player player) {
			return collects(player);
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % BURN_EVERY != 1) return true;
			boolean struck = isOvercharged(player);
			for (LivingEntity e : Combat.alongBeam(player, Combat.lookEnd(player, struck ? STRUCK_RANGE : BEAM_RANGE), struck ? STRUCK_WIDTH : BEAM_WIDTH)) {
				Combat.burn(e, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, e, struck ? STRUCK : BEAM, struck ? STRUCK_PLAYERS : BEAM_PLAYERS));
				Combat.knock(e, player.getLookAngle(), struck ? 0.7 : 0.3, 0.06);
			}
			if (tick == 1) IronManAbilities.recoil(player, struck ? 0.7 : 0.4);
			return true;
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			if (elapsed > GATHERS) ctx.caster().handle(ServerPlayer.class).ifPresent(player -> player.setAttached(McuAttachments.OVERCHARGED, false));
		}
	}
}
