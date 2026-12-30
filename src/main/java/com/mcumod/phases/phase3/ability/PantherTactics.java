package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.wakanda.entity.Wakandan;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The two ways of the Black Panther: the king who protects, or the hunter. */
public final class PantherTactics {

	/** The first skill of each way has its name. The rest are passives of theirs. */
	public static final String KING = "protector_king", HUNTER = "panther_hunter";
	public static final AbilityId ROYAL_GUARD = AbilityId.mcu("royal_guard");
	public static final AbilityId HUNT = AbilityId.mcu("panther_hunt");
	public static final String KEEPING = "royal_weave", SHELTER = "sheltering_burst", DEEP = "deep_claws", SECOND = "second_leap";

	/** How near a friend has to be struck for the suit to feel it. */
	public static final double NEAR = 12;
	public static final int GUARD_TICKS = 500;
	/** Below the distance from which the game stops telling a player about most creatures: the prey never goes out before the hunt ends. */
	public static final double TRAIL = 64;
	public static final int HUNT_TICKS = 900;
	private static final double AIM = 40;
	private static final float SLOWER = -0.05f, KEPT_PER_RANK = 0.1f, KEPT_BY_HUNTER = 0.7f, PREY = 1.15f;
	private static final int BLEEDS_PER_RANK = 40, DRIP = 20, SHELTERED = 100;
	private static final Identifier ID = McuMod.id("protector_king");

	private record Hunt(LivingEntity prey, long until) {
	}

	private record Wound(ServerPlayer by, long since, long until) {
	}

	private static final Map<ServerPlayer, Hunt> HUNTS = new WeakHashMap<>();
	private static final Map<LivingEntity, Wound> WOUNDS = new WeakHashMap<>();
	private static boolean bleeding;

	private PantherTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new RoyalGuard());
		registry.register(new Prey());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (!blocked && taken > 0 && PantherAbilities.isBlow(source)) share(victim, source, base);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(HUNTS.keySet())) follow(player);
			WOUNDS.entrySet().removeIf(wound -> bleed(wound.getKey(), wound.getValue()));
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> Wakandan.dismissed(from, player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Wakandan.dismissed(handler.player.level(), handler.player));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			HUNTS.clear();
			WOUNDS.clear();
		});
	}

	/** Batched. */
	static void update(ServerPlayer player, boolean panther) {
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, ID, panther && HeroPowers.rank(player, KING) > 0, SLOWER, Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** How much of a blow the suit keeps, for the way its owner has chosen. */
	static float kept(Player player) {
		return kept(HeroPowers.rank(player, KEEPING), HeroPowers.rank(player, HUNTER) > 0);
	}

	static float kept(int keeping, boolean hunter) {
		return (1 + KEPT_PER_RANK * keeping) * (hunter ? KEPT_BY_HUNTER : 1);
	}

	// ------------------------------------------------------------------------------------------------ the king

	/** The suit of a king also keeps the blows his friends take, but not those he gives them. */
	private static void share(LivingEntity victim, DamageSource source, float damage) {
		if (!(victim.level() instanceof ServerLevel level)) return;
		for (ServerPlayer king : level.players()) {
			if (king == source.getEntity() || king.distanceTo(victim) > NEAR || HeroPowers.rank(king, KING) == 0 || !Combat.isFriend(king, victim)) continue;
			PantherAbilities.store(king, damage);
		}
	}

	/** Friends the burst goes through are safe behind it for a moment. */
	static void shelter(ServerPlayer king, ServerLevel level, double radius) {
		if (HeroPowers.rank(king, SHELTER) == 0) return;
		for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, king.getBoundingBox().inflate(radius), e -> e.isAlive() && Combat.isFriend(king, e))) {
			if (friend.distanceTo(king) > radius) continue;
			friend.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, SHELTERED, 1), king);
			level.sendParticles(new DustParticleOptions(0xD9BFFF, 1.2f), friend.getX(), friend.getY() + 1, friend.getZ(), 24, 0.35, 0.6, 0.35, 0);
			level.playSound(null, friend.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 0.7f);
		}
	}

	/** Two Dora Milaje, at his sides. */
	private static final class RoyalGuard extends PlayerAbility {
		RoyalGuard() {
			super(ROYAL_GUARD, PantherAbilities.PATH, new AbilityCost(ResourceType.STAMINA, 40f, 0f, 1200));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, ROYAL_GUARD.path()) > 0 && !HeroPowers.profile(player).transformed();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Wakandan.called(level, player, GUARD_TICKS);
			return true;
		}
	}

	// ------------------------------------------------------------------------------------------------ the hunter

	/** What a hunter's blow is worth against the prey. */
	public static float hunted(LivingEntity victim, DamageSource source, float damage) {
		return source.getEntity() instanceof ServerPlayer player && victim == prey(player) ? damage * PREY : damage;
	}

	/** Null without any. */
	public static LivingEntity prey(ServerPlayer player) {
		Hunt hunt = HUNTS.get(player);
		return hunt == null ? null : hunt.prey();
	}

	private static void follow(ServerPlayer player) {
		Hunt hunt = HUNTS.get(player);
		LivingEntity prey = hunt.prey();
		boolean hunts = player.isAlive() && !player.isRemoved() && HeroPowers.rank(player, HUNT.path()) > 0 && !HeroPowers.profile(player).transformed();
		boolean there = !prey.isRemoved() && prey.level() == player.level() && prey.distanceTo(player) <= TRAIL && Combat.canHit(player, prey);
		if (hunts && there && player.level().getGameTime() < hunt.until()) return;
		HUNTS.remove(player);
		player.removeAttached(McuAttachments.PREY);
		// Dead, it was not lost.
		if (hunts && prey.isAlive()) player.sendOverlayMessage(Component.translatable("message.mcu.prey_lost"));
	}

	/** The mark of the claws goes on bleeding. */
	static void wound(ServerPlayer player, LivingEntity victim) {
		int rank = HeroPowers.rank(player, DEEP);
		if (rank == 0 || !victim.isAlive()) return;
		long now = victim.level().getGameTime();
		Wound before = WOUNDS.get(victim);
		WOUNDS.put(victim, new Wound(player, before == null ? now : before.since(), now + (long) BLEEDS_PER_RANK * rank));
	}

	/** One tick of a wound; true once it is over. */
	private static boolean bleed(LivingEntity victim, Wound wound) {
		if (!victim.isAlive() || victim.isRemoved() || wound.by().isRemoved() || !(victim.level() instanceof ServerLevel level) || wound.by().level() != level) return true;
		long now = level.getGameTime();
		if (now > wound.since() && (now - wound.since()) % DRIP == 0) {
			// It neither pushes nor shields from the next blow.
			Vec3 speed = victim.getDeltaMovement();
			boolean told = victim.syncVelocity;
			bleeding = true;
			try {
				Combat.burn(victim, level, victim.damageSources().indirectMagic(wound.by(), wound.by()), victim instanceof Player ? 0.5f : 1f);
			} finally {
				bleeding = false;
			}
			victim.damageCooldownTime = 0;
			victim.setDeltaMovement(speed);
			victim.syncVelocity = told;
			level.sendParticles(new DustParticleOptions(0x8E0F1C, 1f), victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 8, victim.getBbWidth() * 0.25, 0.2, victim.getBbWidth() * 0.25, 0);
		}
		return now >= wound.until();
	}

	/** While an old wound bleeds: it is owed to its hunter, but it is no blow of theirs. */
	public static boolean isBleeding() {
		return bleeding;
	}

	/** Off the ground and off any wall, a hunter leaps once more. */
	static boolean leapsInTheAir(Player player) {
		return HeroPowers.rank(player, SECOND) > 0 && !player.getAttachedOrElse(McuAttachments.LEAPT, false);
	}

	/** A leap that killed costs nothing, and the next one is ready. */
	static void killed(ServerPlayer player, AbilityCost paid) {
		if (HeroPowers.rank(player, HUNTER) == 0) return;
		player.setAttached(McuAttachments.COOLDOWNS, player.getAttachedOrCreate(McuAttachments.COOLDOWNS).cancel(PantherAbilities.POUNCE.toString()));
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).add(paid.resource(), paid.amount()));
		player.removeAttached(McuAttachments.LEAPT);
		player.level().sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1, player.getZ(), 14, 0.4, 0.5, 0.4, 0.2);
		player.level().playSound(null, player.blockPosition(), SoundEvents.OCELOT_AMBIENT, SoundSource.PLAYERS, 0.9f, 0.8f);
	}

	/** Whom one aims at, for the server and for the marks drawn on them. */
	public static LivingEntity aimed(Player player) {
		List<LivingEntity> seen = Combat.alongBeam(player, Combat.lookEnd(player, AIM), 0.5);
		return seen.isEmpty() ? null : seen.getFirst();
	}

	/** One prey at a time: only the hunter sees it wherever it goes, and it knows it when it is a player. */
	private static final class Prey extends PlayerAbility {
		Prey() {
			super(HUNT, PantherAbilities.PATH, new AbilityCost(ResourceType.STAMINA, 20f, 0f, 200));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, HUNT.path()) > 0 && !HeroPowers.profile(player).transformed();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity prey = aimed(player);
			if (prey == null) return false;
			HUNTS.put(player, new Hunt(prey, level.getGameTime() + HUNT_TICKS));
			player.setAttached(McuAttachments.PREY, prey.getId());
			if (prey instanceof ServerPlayer hunted) {
				hunted.sendOverlayMessage(Component.translatable("message.mcu.hunted"));
				hunted.level().playSound(null, hunted.blockPosition(), SoundEvents.OCELOT_AMBIENT, SoundSource.PLAYERS, 0.8f, 0.5f);
			}
			return true;
		}
	}
}
