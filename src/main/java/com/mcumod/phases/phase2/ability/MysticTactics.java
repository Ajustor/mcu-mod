package com.mcumod.phases.phase2.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityRegistry;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.entity.MirrorImage;
import com.mcumod.phases.phase2.entity.ReturnPortal;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The two ways of the mystic arts: the gestures, or the shield. */
public final class MysticTactics {

	/** The first skill of each way has its name. The rest are passives of theirs. */
	public static final String MASTER = "kamar_taj_master", GUARDIAN = "sanctum_guardian";
	public static final AbilityId IMAGES = AbilityId.mcu("mirror_images");
	public static final AbilityId RETURN = AbilityId.mcu("return_portal");
	/** Combo result: never on a key. Has the name of the skill that teaches it. */
	public static final AbilityId BEHIND = AbilityId.mcu("strike_behind");
	public static final String GESTURES = "flowing_gestures", STEADY = "steady_runes", PRISON = "mirror_prison";

	private static final float WOVEN = 15f, ECHO = 0.35f;
	private static final double COVERS = 6;

	private MysticTactics() {
	}

	static void register(AbilityRegistry registry) {
		registry.register(new Images());
		registry.register(new Return());
		registry.register(new Behind());
		HeroPowers.temper(MysticAbilities.PATH, player -> HeroPowers.rank(player, GUARDIAN) > 0 ? 0.85 : 1);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> MirrorImage.dismiss(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MirrorImage.clear());
	}

	/** What the mandala costs, to hold and at each blow. */
	static float runes(Player player) {
		return (HeroPowers.rank(player, MASTER) > 0 ? 1.3f : 1f) * (1 - 0.08f * HeroPowers.rank(player, STEADY));
	}

	/** Ticks more between two gestures. */
	static int patience(Player player) {
		return 20 * HeroPowers.rank(player, GESTURES);
	}

	/** A combo has just been completed. */
	static void woven(ServerPlayer player) {
		if (HeroPowers.rank(player, MASTER) == 0) return;
		player.setAttached(McuAttachments.RESOURCES, player.getAttachedOrCreate(McuAttachments.RESOURCES).add(ResourceType.MYSTIC_MANA, WOVEN));
	}

	/** Somebody behind the runes of a friend: whether these stop the blow. */
	static boolean covered(LivingEntity victim, DamageSource source) {
		if (!(victim.level() instanceof ServerLevel level)) return false;
		for (ServerPlayer guard : level.players()) {
			if (guard == victim || guard == source.getEntity() || guard.distanceTo(victim) > COVERS || HeroPowers.rank(guard, GUARDIAN) == 0) continue;
			if (!Combat.isFriend(guard, victim) || victim.position().subtract(guard.position()).dot(guard.getLookAngle().multiply(1, 0, 1)) > 0) continue;
			if (MysticAbilities.blockedByRunes(guard, source)) return true;
		}
		return false;
	}

	/** The images do as their owner does. */
	static void echo(ServerPlayer player, ServerLevel level, LivingEntity target, float damage) {
		List<MirrorImage> images = MirrorImage.of(player);
		if (images.isEmpty()) return;
		Vec3 at = target == null ? Combat.lookEnd(player, MysticAbilities.BOLT_RANGE) : target.getBoundingBox().getCenter();
		for (MirrorImage image : images) {
			image.echo(level, at);
			if (target != null && target.isAlive()) Combat.burn(target, level, player.damageSources().indirectMagic(player, player), damage * ECHO * (target instanceof Player ? 0.5f : 1f));
		}
	}

	/** Three doubles that cast the same bolt, for ten seconds. */
	private static final class Images extends PlayerAbility {
		Images() {
			super(IMAGES, MysticAbilities.PATH, MysticAbilities.mana(60f, 500));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, IMAGES.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			MirrorImage.show(level, player);
			return true;
		}
	}

	private static final class Return extends PlayerAbility {
		Return() {
			super(RETURN, MysticAbilities.PATH, MysticAbilities.mana(50f, 320));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, RETURN.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			return ReturnPortal.open(level, player);
		}
	}

	/** Combo portal → bolt: the bolt comes out behind whoever is ahead. */
	private static final class Behind extends PlayerAbility {
		Behind() {
			super(BEHIND, MysticAbilities.PATH, MysticAbilities.mana(0f, 0));
		}

		@Override
		protected boolean canUse(Player player) {
			return HeroPowers.rank(player, BEHIND.path()) > 0;
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			LivingEntity target = Combat.inCone(player, MysticAbilities.BOLT_RANGE, 15).stream().findFirst().orElse(null);
			if (target == null) return false;
			Vec3 middle = target.getBoundingBox().getCenter();
			Vec3 away = middle.subtract(player.position()).multiply(1, 0, 1).normalize();
			Vec3 from = middle.add(away.scale(target.getBbWidth() / 2 + 1.4)), side = new Vec3(-away.z, 0, away.x);
			for (int i = 0; i < 28; i++) {
				double angle = Math.PI * 2 * i / 28;
				Vec3 p = from.add(side.scale(Math.cos(angle) * 0.8)).add(0, Math.sin(angle) * 0.8, 0);
				level.sendParticles(ParticleTypes.WAX_ON, p.x, p.y, p.z, 1, 0, 0, 0, 0);
				if (i % 4 == 0) level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0.01);
			}
			level.playSound(null, target.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1f, 0.7f);
			Combat.burn(target, level, player.damageSources().indirectMagic(player, player), HeroPowers.damage(player, MysticAbilities.PATH, 11f) * (target instanceof Player ? 0.5f : 1f));
			Combat.knock(target, away.scale(-1), 0.8, 0.2);
			MysticTactics.woven(player);
			return true;
		}
	}
}
