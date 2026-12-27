package com.mcumod.core.energy;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Energy shields carried by somebody: player, guard or suit. See the package for how to use them. */
public final class EnergyShields {

	/** Synced to everyone, who must see it. Never saved. */
	public static final AttachmentType<EnergyShield> SHIELD = AttachmentRegistry.create(McuMod.id("energy_shield"),
			b -> b.syncWith(EnergyShield.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private EnergyShields() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !stops(victim, source, amount));
	}

	/** Raises it, with what is left of it if it is the same as before. */
	public static void raise(LivingEntity carrier, EnergyShield.Kind kind) {
		EnergyShield had = carrier.getAttached(SHIELD);
		boolean same = had != null && had.kind().equals(kind);
		if (same && had.raised()) return;
		long now = carrier.level().getGameTime();
		carrier.setAttached(SHIELD, new EnergyShield(kind, same ? had.reserve() : EnergyReserve.full(kind.rules(), now), true, now));
		carrier.level().playSound(null, carrier.getX(), carrier.getY(), carrier.getZ(), SoundEvents.BEACON_ACTIVATE, carrier.getSoundSource(), 0.35f, 1.9f);
	}

	public static void lower(LivingEntity carrier) {
		EnergyShield had = carrier.getAttached(SHIELD);
		if (had == null || !had.raised()) return;
		carrier.setAttached(SHIELD, new EnergyShield(had.kind(), had.reserve(), false, carrier.level().getGameTime()));
		carrier.level().playSound(null, carrier.getX(), carrier.getY(), carrier.getZ(), SoundEvents.BEACON_DEACTIVATE, carrier.getSoundSource(), 0.3f, 1.9f);
	}

	/** Whether one is up and stops blows. */
	public static boolean up(LivingEntity carrier) {
		EnergyShield shield = carrier.getAttached(SHIELD);
		return shield != null && shield.up(carrier.level().getGameTime());
	}

	/** What is left of it, 0 to 1; 1 for somebody who never raised one. */
	public static float left(LivingEntity carrier) {
		EnergyShield shield = carrier.getAttached(SHIELD);
		return shield == null ? 1 : shield.reserve().left(shield.kind().rules(), carrier.level().getGameTime());
	}

	/** The blow stops there: the shield pays for it. The one that empties it is stopped too. */
	private static boolean stops(LivingEntity victim, DamageSource source, float amount) {
		EnergyShield shield = victim.getAttached(SHIELD);
		if (shield == null || amount <= 0 || !(victim.level() instanceof ServerLevel level)) return false;
		long now = level.getGameTime();
		Vec3 from = source.getSourcePosition();
		if (!shield.up(now) || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Vec3 middle = victim.getBoundingBox().getCenter(), to = from.subtract(middle);
		if (!shield.kind().covers(Vec3.directionFromRotation(0, turned(victim, 1)), to)) return false;
		EnergyReserve left = shield.reserve().struck(shield.kind().rules(), now, amount);
		victim.setAttached(SHIELD, new EnergyShield(shield.kind(), left, true, shield.since()));
		Vec3 at = middle.add((to.lengthSqr() < 1.0e-6 ? victim.getLookAngle() : to.normalize()).scale(shield.kind().isAround() ? shield.kind().size() : 0.9));
		ripple(level, victim, at, Math.clamp(amount / 8, 0.4f, 1.5f));
		level.playSound(null, at.x, at.y, at.z, left.broken() ? SoundEvents.GLASS_BREAK : SoundEvents.AMETHYST_BLOCK_RESONATE, victim.getSoundSource(), 0.9f, left.broken() ? 0.7f : 1.4f);
		return true;
	}

	private static void ripple(ServerLevel level, LivingEntity carrier, Vec3 at, float strength) {
		EnergyRipplePayload payload = new EnergyRipplePayload(carrier.getId(), at, strength);
		for (ServerPlayer player : PlayerLookup.around(level, at, 64)) ServerPlayNetworking.send(player, payload);
	}

	/** Where a pane faces: a player holds it where they look, for their body only follows; anybody else before their body. */
	public static float turned(LivingEntity carrier, float partial) {
		return carrier instanceof Player ? Mth.rotLerp(partial, carrier.yHeadRotO, carrier.yHeadRot) : Mth.rotLerp(partial, carrier.yBodyRotO, carrier.yBodyRot);
	}
}
