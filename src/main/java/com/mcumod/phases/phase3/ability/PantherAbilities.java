package com.mcumod.phases.phase3.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.McuMod;
import com.mcumod.phases.combo.GivenBack;
import com.mcumod.phases.combo.TeamCombos;
import com.mcumod.phases.phase1.ability.HeroStats;
import com.mcumod.phases.phase1.ability.SoldierAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Black Panther. The herb gives the body: speed, leaps, eyes for the night. The vibranium suit keeps the energy of
 * every blow it takes, and of every fall, until it is let out all at once.
 */
public final class PantherAbilities {

	public static final String PATH = "panther";
	/** Energy kept by the suit. Only while its chestplate is worn; slowly leaks away. */
	public static final ResourceType KINETIC = ResourceType.register(new ResourceType("kinetic_energy", 100f, -0.03f, false, false));

	public static final AbilityId CLAWS = AbilityId.mcu("panther_claws");
	public static final AbilityId BURST = AbilityId.mcu("kinetic_burst");
	public static final AbilityId POUNCE = AbilityId.mcu("panther_pounce");
	public static final AbilityId SIGHT = AbilityId.mcu("panther_sight");
	/** Passive: more of each blow is kept. */
	public static final String WEAVE = "vibranium_weave";

	/** Below this there is nothing worth letting out. */
	public static final float MIN_BURST = 20f;
	private static final float PER_DAMAGE = 3f;
	private static final int SIGHT_TICKS = 600;
	/** How long a pounce can still land on somebody. */
	private static final int POUNCE_TICKS = 20;

	/** @param up his own game has leapt, which is always upwards at first: only then may he be back on the ground */
	private record Leap(int since, boolean up) {
	}


	private static final Identifier BODY = McuMod.id("heart_shaped_herb");
	private static final Map<ServerPlayer, Leap> POUNCING = new WeakHashMap<>();

	private PantherAbilities() {
	}

	public static void register(AbilityRegistry registry) {
		registry.register(new Claws());
		registry.register(new Burst());
		registry.register(new Pounce());
		registry.register(new Sight());
		PantherTactics.register(registry);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			if (!(victim instanceof ServerPlayer player) || !source.is(DamageTypeTags.IS_FALL) || !wears(player, SuitPiece.BOOTS)) return true;
			store(player, amount);
			return false;
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (victim instanceof ServerPlayer player && !blocked && isBlow(source)) store(player, base);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) if (player.onGround() && player.hasAttached(McuAttachments.LEAPT)) player.removeAttached(McuAttachments.LEAPT);
			for (ServerPlayer player : List.copyOf(POUNCING.keySet())) land(player, false);
		});
	}

	public static boolean wears(Player player, SuitPiece piece) {
		return player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)).getItem() instanceof MarkSuitPieceItem worn
				&& worn.suit() == Phase3Suits.BLACK_PANTHER;
	}

	/** The suit answers only to a Black Panther. */
	public static boolean suited(Player player) {
		return HeroPowers.has(player, PATH) && wears(player, SuitPiece.CHEST);
	}

	/** Neither fire, nor hunger, nor magic. */
	static boolean isBlow(DamageSource source) {
		return !source.is(DamageTypeTags.BYPASSES_ARMOR) && !source.is(DamageTypeTags.IS_FIRE);
	}

	private static float kinetic(Player player) {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES).get(KINETIC);
	}

	static void store(ServerPlayer player, float damage) {
		store(player, damage, KINETIC.max());
	}

	/** @param most energy it may take of that blow @return how much it offered to keep, whether or not there was room left for it */
	public static float store(ServerPlayer player, float damage, float most) {
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (!suited(player) || !pool.isEnabled(KINETIC) || damage <= 0f) return 0f;
		float before = pool.get(KINETIC);
		float kept = Math.min(most, damage * PER_DAMAGE * (1f + 0.2f * HeroPowers.rank(player, WEAVE) + VibraniumWeave.worn(player)) * PantherTactics.kept(player));
		player.setAttached(McuAttachments.RESOURCES, pool.add(KINETIC, kept));
		glow(player);
		if (before < KINETIC.max() && kinetic(player) >= KINETIC.max()) player.sendOverlayMessage(Component.translatable("message.mcu.kinetic_full"));
		return kept;
	}

	/** There is enough in the suit to be worth letting out. */
	public static boolean canBurst(Player player) {
		return suited(player) && kinetic(player) >= MIN_BURST;
	}

	/** Batched every period. */
	public static void update(ServerPlayer player) {
		boolean panther = HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed();
		// A super soldier is already that fast and that strong.
		boolean body = panther && !HeroPowers.has(player, SoldierAbilities.PATH);
		HeroStats.set(player, Attributes.MOVEMENT_SPEED, BODY, body, 0.2, Operation.ADD_MULTIPLIED_BASE);
		HeroStats.set(player, Attributes.ATTACK_DAMAGE, BODY, body, 2, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.JUMP_STRENGTH, BODY, body, 0.12, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SAFE_FALL_DISTANCE, BODY, panther, 6, Operation.ADD_VALUE);
		HeroStats.set(player, Attributes.SNEAKING_SPEED, BODY, panther, 0.3, Operation.ADD_VALUE);
		PantherTactics.update(player, panther);

		boolean suited = suited(player);
		ResourcePool pool = player.getAttachedOrCreate(McuAttachments.RESOURCES);
		if (pool.isEnabled(KINETIC) != suited) {
			// Taken off, the suit lets everything go.
			player.setAttached(McuAttachments.RESOURCES, pool.with(KINETIC, 0f).setEnabled(KINETIC, suited));
		}
		glow(player);
	}

	private static void glow(ServerPlayer player) {
		int glow = suited(player) ? Math.round(kinetic(player) / KINETIC.max() * 10) : 0;
		if (player.getAttachedOrElse(McuAttachments.KINETIC_GLOW, 0) != glow) player.setAttached(McuAttachments.KINETIC_GLOW, glow);
	}

	/** One step of a player, as his own game tells it: he may have gone past his prey by the end of the tick. */
	public static void steps(ServerPlayer player) {
		Leap pounce = POUNCING.get(player);
		if (pounce == null) return;
		if (!pounce.up && player.getKnownMovement().y > 0) POUNCING.put(player, new Leap(player.tickCount, true));
		land(player, true);
	}

	/** @param told by his own game, just now. On a slow line it leaps late, and until then he still stands there. */
	private static void land(ServerPlayer player, boolean told) {
		Leap pounce = POUNCING.get(player);
		int age = player.tickCount - pounce.since;
		if (!player.isAlive() || age > POUNCE_TICKS || age < 0) {
			POUNCING.remove(player);
			return;
		}
		List<LivingEntity> touched = Combat.around(player, player.getBoundingBox().expandTowards(player.getKnownMovement().scale(-1)).inflate(0.7));
		if (touched.isEmpty()) {
			if (told && pounce.up && player.onGround()) POUNCING.remove(player);
			return;
		}
		POUNCING.remove(player);
		LivingEntity prey = touched.getFirst();
		TeamCombos.later(player, POUNCE, () -> prey.hurtServer(player.level(), player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, wears(player, SuitPiece.CHEST) ? 9f : 6f)));
		if (!prey.isAlive()) PantherTactics.killed(player, POUNCE_COST);
		Combat.knock(prey, player.getLookAngle(), 0.9, 0.3);
		player.setDeltaMovement(player.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, 0.35, 0));
		player.syncVelocity = true;
	}

	private static final AbilityCost POUNCE_COST = stamina(15f, 20);

	private static AbilityCost stamina(float amount, int cooldown) {
		return new AbilityCost(ResourceType.STAMINA, amount, 0f, cooldown);
	}

	/** Vibranium claws of the gloves: three marks on whoever is in front. */
	private static final class Claws extends PlayerAbility {
		Claws() {
			super(CLAWS, PATH, stamina(8f, 12));
		}

		@Override
		protected boolean canUse(Player player) {
			return suited(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			for (LivingEntity e : Combat.inCone(player, 4.5, 50).stream().limit(3).toList()) {
				e.hurtServer(level, player.damageSources().playerAttack(player), HeroPowers.damage(player, PATH, 7f));
				Combat.knock(e, player.getLookAngle(), 0.25, 0.1);
				PantherTactics.wound(player, e);
			}
			return true;
		}
	}

	/** Everything the suit kept, let out around it. */
	private static final class Burst extends PlayerAbility {
		Burst() {
			super(BURST, PATH, new AbilityCost(KINETIC, 0f, 0f, 30));
		}

		@Override
		protected boolean canUse(Player player) {
			return canBurst(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			float ratio = kinetic(player) / KINETIC.max();
			Combat.shockwave(player, player.damageSources().playerAttack(player), player.position(), 3.5 + 3 * ratio,
					HeroPowers.damage(player, PATH, 3f + 7f * ratio), 0.6 + ratio, e -> { }, e -> GivenBack.gave(player, e));
			PantherTactics.shelter(player, level, 3.5 + 3 * ratio);
			player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).with(KINETIC, 0f));
			return true;
		}
	}

	/** Leaps where one looks, off the ground or off a wall, and lands on the prey. */
	private static final class Pounce extends PlayerAbility {
		Pounce() {
			super(POUNCE, PATH, POUNCE_COST);
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed() && !player.getAbilities().flying
					&& (grounded(player) || PantherTactics.leapsInTheAir(player));
		}

		/** On the ground, or against a wall. */
		private static boolean grounded(Player player) {
			return player.onGround() || !player.level().noCollision(player, player.getBoundingBox().inflate(0.35, 0, 0.35));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (!grounded(player)) player.setAttached(McuAttachments.LEAPT, true);
			Vec3 look = player.getLookAngle();
			player.setDeltaMovement(look.x * 1.35, Math.max(0.42, 0.45 + look.y * 0.8), look.z * 1.35);
			player.syncVelocity = true; // also tells the player himself, who owns his own movement
			FallGuard.protect(player, 60);
			POUNCING.put(player, new Leap(player.tickCount, false));
			return true;
		}
	}

	/** Sees in the dark, and prey through the leaves (outlined on the caster's own screen). */
	private static final class Sight extends PlayerAbility {
		Sight() {
			super(SIGHT, PATH, stamina(20f, 400));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.has(player, PATH) && !HeroPowers.profile(player).transformed();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT_TICKS, 0, false, false, true));
			return true;
		}
	}
}
