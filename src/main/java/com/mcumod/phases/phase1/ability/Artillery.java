package com.mcumod.phases.phase1.ability;

import com.mcumod.core.McuCore;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.abilities.ServerPlayerCaster;
import com.mcumod.core.attachment.ChannelState;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.combo.Fan;
import com.mcumod.phases.phase1.entity.MicroMissile;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase3.ability.Mark85Weapons;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the two ways of Iron Man: the weapons of the suit, and the heat that comes with them. */
public final class Artillery {

	/** The first skill of the way has its name. */
	public static final String GUNNER = "artillery";
	public static final AbilityId BARRAGE = AbilityId.mcu("barrage");
	public static final String COOLING = "fast_cooling", PIERCING = "piercing_unibeam";
	public static final AbilityId SALVO = AbilityId.mcu("full_salvo");
	/** Cast by no key: how the two others end. They name a gesture and an effect. */
	public static final AbilityId VOLLEY = AbilityId.mcu("barrage_volley"), VENT = AbilityId.mcu("full_salvo_vent");

	/** From that heat on, out of 100, a gunner hits harder, and cools down less fast. */
	private static final float HOT = 60, HOT_DAMAGE = 1.2f, HOT_COOLING = 0.65f, TRAINING = 0.08f;

	/** The barrage: how long one aims, how often one more is locked on, how many, and what leaves then. */
	public static final int AIMS = 60, LOCK_EVERY = 5, MOST = 6, MISSILES = 12;
	private static final double LOCK_RANGE = 40, LOCK_ANGLE = 30;

	/** Every weapon at once: ticks to get ready, then of fire; and how often each of them fires. */
	public static final int GATHERS = 20, FIRES = 120, SHOT_EVERY = 6, MISSILES_EVERY = 12, BURN_EVERY = 4;
	private static final double SALVO_RANGE = 32, SALVO_ANGLE = 50;
	/** Share left against a player: twelve missiles on a lone one leave half their hearts; a quarter for the salvo, like the missiles; half for a beam no wall keeps out. */
	private static final float BARRAGE_PLAYERS = 0.125f, SALVO_PLAYERS = 0.25f, PIERCED_PLAYERS = 0.5f;

	private Artillery() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Barrage());
		registry.register(new Salvo());
		HeroPowers.temper(IronManAbilities.PATH, player -> HeroPowers.rank(player, GUNNER) > 0 ? temper(heat(player)) : 1);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> {
			if (isFiring(player)) McuCore.PIPELINE.channels().end(new ServerPlayerCaster(player));
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (isFiring(handler.player)) overheat(handler.player);
		});
		// Death forgets how long things rest, but not this one.
		ServerPlayerEvents.AFTER_RESPAWN.register((before, now, alive) -> {
			long time = now.level().getGameTime(), left = before.getAttachedOrCreate(McuAttachments.COOLDOWNS).remaining(SALVO.toString(), time);
			if (left > 0) now.setAttached(McuAttachments.COOLDOWNS, now.getAttachedOrCreate(McuAttachments.COOLDOWNS).start(SALVO.toString(), time, (int) left));
		});
	}

	// ------------------------------------------------------------------------------------------------ heat

	/** What that heat makes of the damage of a gunner. */
	static float temper(float heat) {
		return heat >= HOT ? HOT_DAMAGE : 1;
	}

	/** The heat left after so many ticks. @param training ranks of {@link #COOLING} */
	static float cooled(float heat, int ticks, boolean gunner, int training) {
		float each = -ResourceType.OVERHEAT.regenPerTick() * (1 + TRAINING * training);
		for (int i = 0; i < ticks; i++) heat -= gunner && heat >= HOT ? each * HOT_COOLING : each;
		return Math.max(0, heat);
	}

	private static float heat(Player player) {
		return player.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.OVERHEAT);
	}

	/** The same pool with the heat this player has after so many ticks. @param before those ticks */
	public static ResourcePool cool(Player player, ResourcePool before, ResourcePool after, int ticks) {
		boolean gunner = HeroPowers.rank(player, GUNNER) > 0;
		float heat = before.get(ResourceType.OVERHEAT);
		return !gunner || heat <= 0 ? after : after.with(ResourceType.OVERHEAT, cooled(heat, ticks, true, HeroPowers.rank(player, COOLING)));
	}

	private static void overheat(ServerPlayer player) {
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).with(ResourceType.OVERHEAT, ResourceType.OVERHEAT.max()));
	}

	// ------------------------------------------------------------------------------------------------ the unibeam

	/** Whether the unibeam this player holds goes through walls. The same answer for everybody who sees it. */
	public static boolean pierces(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).form() > 0;
	}

	/** Where the unibeam of this player ends. */
	public static Vec3 beamEnd(Player player) {
		Vec3 shield = Fan.end(player);
		if (shield != null) return shield;
		return pierces(player) ? Combat.lookThrough(player, IronManAbilities.UNIBEAM_RANGE) : Combat.lookEnd(player, IronManAbilities.UNIBEAM_RANGE);
	}

	static float beamDamage(ServerPlayer player, LivingEntity target, float base) {
		return SuitWeapons.damage(player, target, base, pierces(player) ? PIERCED_PLAYERS : 1f);
	}

	// ------------------------------------------------------------------------------------------------ targets

	/** Those the weapons are locked on, as anybody sees them. */
	public static List<LivingEntity> lockedOn(Player player) {
		List<LivingEntity> targets = new ArrayList<>();
		for (int id : player.getAttachedOrElse(McuAttachments.LOCKED_ON, List.of())) {
			if (player.level().getEntity(id) instanceof LivingEntity target && target.isAlive()) targets.add(target);
		}
		return targets;
	}

	private static void lock(ServerPlayer player, List<LivingEntity> targets) {
		List<Integer> ids = targets.stream().map(Entity::getId).toList();
		if (!ids.equals(player.getAttachedOrElse(McuAttachments.LOCKED_ON, List.of()))) player.setAttached(McuAttachments.LOCKED_ON, ids);
	}

	/** From one shoulder or the other, each a little more to the side than the one before it. @param side -1 left, 1 right */
	private static MicroMissile missile(ServerPlayer player, ServerLevel level, LivingEntity target, int side, int row) {
		Vec3 look = player.getLookAngle(), right = Vec3.directionFromRotation(0f, player.getYRot() + 90f);
		MicroMissile missile = new MicroMissile(level, player, target, HeroPowers.damage(player, IronManAbilities.PATH, 5f));
		missile.setPos(player.getEyePosition().add(right.scale(side * (0.42 + 0.05 * row))).add(0, 0.1 + 0.05 * row, 0));
		missile.setDeltaMovement(look.scale(0.6).add(right.scale(side * (0.08 + 0.09 * row))).add(0, 0.18 + 0.05 * (row % 3), 0));
		level.addFreshEntity(missile);
		return missile;
	}

	/** Hold: locks on one more every few ticks. Let go, or at the end: twelve missiles, shared between them. */
	private static final class Barrage extends PlayerAbility.Channeled {
		Barrage() {
			super(BARRAGE, IronManAbilities.PATH, SuitWeapons.arc(200f, 40f, 300), SuitWeapons.arc(0f, 0f, 0), 0, AIMS);
		}

		/** The older suits and the suitcase have no room for missiles: only a complete one, that has the chest beam too. */
		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, BARRAGE.path()) > 0 && IronManAbilities.suitOffers(player, IronManAbilities.UNIBEAM);
		}

		private static boolean isFed(Player player) {
			return player.getAttachedOrCreate(McuAttachments.RESOURCES).get(ResourceType.ARC_ENERGY) > 0;
		}

		private static List<LivingEntity> targets(ServerPlayer player) {
			return lockedOn(player).stream().filter(e -> Combat.canHit(player, e) && e.distanceTo(player) < LOCK_RANGE * 1.25).toList();
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			lock(player, List.of());
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (!isFed(player)) return false;
			List<LivingEntity> targets = new ArrayList<>(targets(player));
			if (tick % LOCK_EVERY == 1 && targets.size() < MOST) {
				Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
				Combat.inCone(player, LOCK_RANGE, LOCK_ANGLE).stream().filter(e -> !targets.contains(e))
						.max(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).ifPresent(targets::add);
			}
			lock(player, targets);
			return true;
		}

		@Override
		public boolean wasted(AbilityContext ctx, int elapsed) {
			return ctx.caster().handle(ServerPlayer.class).filter(p -> p.isAlive() && isFed(p) && targets(p).isEmpty()).isPresent();
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (player == null) return;
			List<LivingEntity> targets = targets(player);
			lock(player, List.of());
			if (targets.isEmpty() || !player.isAlive() || player.isRemoved() || !isFed(player) || !canUse(player)) return;
			for (int i = 0; i < MISSILES; i++) missile(player, player.level(), targets.get(i % targets.size()), i % 2 == 0 ? 1 : -1, i / 2).locked(BARRAGE_PLAYERS);
			IronManAbilities.recoil(player, 0.3);
			ctx.caster().emitCastEvent(VOLLEY, ctx.slot());
		}
	}

	// ------------------------------------------------------------------------------------------------ every weapon at once

	public static boolean isFiring(Player player) {
		return player.getAttachedOrElse(McuAttachments.CHANNEL, ChannelState.NONE).ability().equals(SALVO.toString());
	}

	/** Those of the Mark 85 fire bolts, but they are what its palms have. */
	public static boolean hasRepulsors(Player player) {
		return IronManAbilities.suitOffers(player, IronManAbilities.REPULSOR) || IronManAbilities.suitOffers(player, Mark85Weapons.BOLTS);
	}

	/** The palm of the shot that leaves on that tick: 1 for the right one, -1 for the left one. One after the other, if the suit has both. */
	public static int palm(Player player, int tick) {
		int side = tick / SHOT_EVERY % 2 == 0 ? 1 : -1;
		return SuitParts.of(player.getItemBySlot(EquipmentSlot.CHEST)).contains(side > 0 ? SuitPart.RIGHT_GLOVE : SuitPart.LEFT_GLOVE) ? side : -side;
	}

	/** Whom the shot of that tick is for, or null: they take turns. */
	public static LivingEntity aimed(List<LivingEntity> targets, int tick) {
		return targets.isEmpty() ? null : targets.get(tick / SHOT_EVERY % targets.size());
	}

	/** Where the chest beam goes meanwhile: through the nearest enemy and whatever is behind, or straight ahead. */
	public static Vec3 salvoEnd(Player player, List<LivingEntity> targets) {
		if (targets.isEmpty()) return Combat.lookThrough(player, SALVO_RANGE);
		Vec3 eye = player.getEyePosition(), way = targets.getFirst().getBoundingBox().getCenter().subtract(eye).normalize();
		Level level = player.level();
		return EnergyDomes.clip(level, eye, eye.add(way.scale(SALVO_RANGE)));
	}

	/** One press, and all the suit has of repulsors, micro-missiles and unibeam fires by itself. It costs no heat, but ends with all of it. */
	private static final class Salvo extends PlayerAbility.Channeled {
		Salvo() {
			super(SALVO, IronManAbilities.PATH, SuitWeapons.arc(300f, 0f, 2400), SuitWeapons.arc(0f, 0f, 0), GATHERS, GATHERS + FIRES);
		}

		@Override
		public boolean untilReleased() {
			return false;
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, SALVO.path()) > 0
					&& (hasRepulsors(player) || IronManAbilities.suitOffers(player, IronManAbilities.MISSILES) || IronManAbilities.suitOffers(player, IronManAbilities.UNIBEAM));
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			if (heat(player) >= ResourceType.OVERHEAT.max()) {
				player.sendOverlayMessage(Component.translatable("message.mcu.cast.overheated").withStyle(ChatFormatting.RED));
				return false;
			}
			lock(player, List.of());
			return true;
		}

		@Override
		protected boolean sustain(ServerPlayer player, ServerLevel level, AbilityContext ctx, int tick) {
			if (tick % LOCK_EVERY == 1) lock(player, Combat.inCone(player, SALVO_RANGE, SALVO_ANGLE).stream().limit(MOST).toList());
			List<LivingEntity> targets = lockedOn(player);
			if (tick % SHOT_EVERY == 1 && hasRepulsors(player)) {
				LivingEntity target = aimed(targets, tick);
				if (target != null) {
					hit(player, level, target, 6f);
					target.push(target.position().subtract(player.position()).normalize().scale(0.3));
				}
			}
			if (tick % MISSILES_EVERY == MISSILES_EVERY / 2 && IronManAbilities.suitOffers(player, IronManAbilities.MISSILES)) {
				int turn = tick / MISSILES_EVERY * 2;
				for (int i = 0; i < 2; i++) missile(player, level, targets.isEmpty() ? null : targets.get((turn + i) % targets.size()), i == 0 ? 1 : -1, turn / 2 % 3 * 2);
			}
			if (tick % BURN_EVERY == 1 && IronManAbilities.suitOffers(player, IronManAbilities.UNIBEAM)) {
				for (LivingEntity e : Combat.alongBeam(player, salvoEnd(player, targets), 0.5)) hit(player, level, e, 4f);
			}
			return true;
		}

		private static void hit(ServerPlayer player, ServerLevel level, LivingEntity target, float base) {
			Combat.burn(target, level, player.damageSources().playerAttack(player), SuitWeapons.damage(player, target, base, SALVO_PLAYERS));
		}

		@Override
		public void channelEnd(AbilityContext ctx, int elapsed) {
			ServerPlayer player = ctx.caster().handle(ServerPlayer.class).orElse(null);
			if (player == null) return;
			lock(player, List.of());
			overheat(player);
			if (player.isAlive()) ctx.caster().emitCastEvent(VENT, ctx.slot());
		}
	}
}
