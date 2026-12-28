package com.mcumod.phases.phase2.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * What a master of the mystic arts shows of themselves beside them: it goes where they go and does as they do. The client only
 * sees a mannequin of that player. The first blow goes through, and it is gone. Never saved, leaves nothing.
 */
public final class MirrorImage extends Mannequin implements OwnableEntity {

	private static final int LIFE = 200, AMBER = 0xFFB12E;
	/** To the right of its owner, then ahead of them. */
	private static final double[][] PLACES = {{-2, -0.4}, {2, -0.4}, {0, -2.2}};
	private static final Map<UUID, List<MirrorImage>> SHOWN = new HashMap<>();

	private final UUID owner;
	private final double[] place;

	private MirrorImage(ServerLevel level, ServerPlayer owner, double[] place) {
		super(level);
		this.owner = owner.getUUID();
		this.place = place;
		CompoundTag still = new CompoundTag();
		still.putBoolean("immovable", true);
		still.putBoolean("hide_description", true);
		readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), still));
		setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(owner.getGameProfile()));
		setMainArm(owner.getMainArm());
		for (EquipmentSlot slot : EquipmentSlot.values()) setItemSlot(slot, owner.getItemBySlot(slot).copy());
		noPhysics = true;
		setNoGravity(true);
	}

	/** Three of them. Those one had go. */
	public static void show(ServerLevel level, ServerPlayer owner) {
		dismiss(owner.getUUID());
		List<MirrorImage> images = new ArrayList<>();
		for (double[] place : PLACES) {
			MirrorImage one = new MirrorImage(level, owner, place);
			one.snapTo(one.spot(owner), owner.getYRot(), owner.getXRot());
			if (!level.noCollision(one)) one.snapTo(owner.position(), owner.getYRot(), owner.getXRot());
			one.setYHeadRot(owner.getYHeadRot());
			one.setYBodyRot(owner.getYRot());
			if (level.addFreshEntity(one)) images.add(one);
			one.shimmer(level);
		}
		SHOWN.put(owner.getUUID(), images);
	}

	public static List<MirrorImage> of(ServerPlayer owner) {
		return SHOWN.getOrDefault(owner.getUUID(), List.of()).stream().filter(e -> !e.isRemoved() && e.level() == owner.level()).toList();
	}

	public static void dismiss(UUID owner) {
		List<MirrorImage> images = SHOWN.remove(owner);
		if (images != null) images.forEach(MirrorImage::vanish);
	}

	public static void clear() {
		SHOWN.clear();
	}

	private Vec3 spot(ServerPlayer player) {
		Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
		return player.position().add(new Vec3(-ahead.z, 0, ahead.x).scale(place[0])).add(ahead.scale(place[1]));
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved() || !(level() instanceof ServerLevel level)) return;
		if (tickCount > LIFE || !(level.getEntity(owner) instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) {
			vanish();
			return;
		}
		Vec3 to = spot(player);
		// Where there is no room it stays behind, unless its owner is far away.
		if (level.noCollision(this, getBoundingBox().move(to.subtract(position()))) || distanceTo(player) > 8) setPos(position().lerp(to, 0.5));
		setYRot(player.getYRot());
		setXRot(player.getXRot());
		setYHeadRot(player.getYHeadRot());
		setYBodyRot(player.yBodyRot);
		setPose(player.getPose());
	}

	/** Casts what its owner has just cast. */
	public void echo(ServerLevel level, Vec3 at) {
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		Vec3 from = getEyePosition().subtract(0, 0.35, 0);
		int steps = (int) Math.max(1, from.distanceTo(at) * 2);
		for (int i = 1; i <= steps; i++) {
			Vec3 p = from.lerp(at, i / (double) steps);
			level.sendParticles(new DustParticleOptions(AMBER, 0.9f), p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
		}
	}

	private void shimmer(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(AMBER, 1.3f), getX(), getY() + 1, getZ(), 24, 0.3, 0.7, 0.3, 0);
	}

	private void vanish() {
		if (isRemoved() || !(level() instanceof ServerLevel level)) return;
		shimmer(level);
		level.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.5f, 1.5f);
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		vanish();
		return false;
	}

	/** Theirs: no power of their owner stops at them. */
	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return EntityReference.of(owner);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity other) {
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
