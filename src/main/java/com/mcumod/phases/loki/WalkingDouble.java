package com.mcumod.phases.loki;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.hela.HelaModule;
import com.mcumod.phases.octopus.OctopusArms;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Sides;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Oneself, walking ahead: the same face, the same clothes, the same name, and nothing inside. Whoever hunts its owner goes for it.
 * The first blow undoes it. The client only sees a mannequin of that player. Never saved, leaves nothing.
 */
public final class WalkingDouble extends Mannequin implements OwnableEntity {

	private static final Map<UUID, List<WalkingDouble>> OUT = new HashMap<>();
	/** Same pace as somebody who walks. */
	private static final float PACE = 0.1f;
	private static final int DROP = 3;

	private final UUID owner;
	private final Vec3 from;
	private final int lasts;
	private boolean stopped;
	private int leaving;

	private WalkingDouble(ServerLevel level, ServerPlayer owner, int lasts) {
		super(level);
		this.owner = owner.getUUID();
		this.from = owner.position();
		this.lasts = lasts;
		CompoundTag plain = new CompoundTag();
		plain.putBoolean("hide_description", true);
		readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), plain));
		setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(owner.getGameProfile()));
		setCustomName(owner.getDisplayName());
		setCustomNameVisible(true);
		setMainArm(owner.getMainArm());
		byte shown = 0;
		for (PlayerModelPart part : PlayerModelPart.values()) if (owner.isModelPartShown(part)) shown |= (byte) part.getMask();
		getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, shown);
		for (EquipmentSlot slot : EquipmentSlot.values()) setItemSlot(slot, owner.getItemBySlot(slot).copy());
		// What is worn elsewhere than in the slots of the game, or shows on the body.
		wear(owner, McuAttachments.HORNED);
		wear(owner, McuAttachments.CLOAKED);
		wear(owner, McuAttachments.MASKED);
		wear(owner, McuAttachments.SPECTACLED);
		wear(owner, McuAttachments.ARC_REACTOR);
		wear(owner, McuAttachments.HERO_PROFILE);
		wear(owner, McuAttachments.SYNTHETIC);
		wear(owner, HelaModule.ANTLERED);
		wear(owner, com.mcumod.phases.rival.Trophies.WORN);
		wear(owner, com.mcumod.phases.skull.SkullAttachments.FACE);
		if (OctopusArms.wears(owner)) setAttached(OctopusArms.STATE, OctopusArms.atRest(owner)); // not what theirs are doing
	}

	private <T> void wear(ServerPlayer owner, AttachmentType<T> what) {
		T worn = owner.getAttached(what);
		if (worn != null) setAttached(what, worn);
	}

	/** One more, the oldest leaves when there are too many. */
	static WalkingDouble send(ServerLevel level, ServerPlayer owner, int lasts, int most) {
		WalkingDouble one = new WalkingDouble(level, owner, lasts);
		one.snapTo(owner.position(), owner.getYRot(), owner.getXRot());
		one.setYHeadRot(owner.getYRot());
		one.setYBodyRot(owner.getYRot());
		one.setAttached(LokiAttachments.RIPPLE, new Ripple(level.getGameTime(), false));
		if (!level.addFreshEntity(one)) return null;
		List<WalkingDouble> all = OUT.computeIfAbsent(owner.getUUID(), id -> new ArrayList<>());
		all.removeIf(e -> e.isRemoved() || e.leaving > 0);
		while (all.size() >= most) all.removeFirst().leave();
		all.add(one);
		LokiFx.show(level, LokiFx.Kind.COMES, one.position(), one.getBbHeight());
		return one;
	}

	/** That many at once, each its own way. False: none could leave. */
	public static boolean scatter(ServerLevel level, ServerPlayer owner, int lasts, int many) {
		boolean any = false;
		for (int i = 0; i < many; i++) {
			WalkingDouble one = send(level, owner, lasts, many);
			if (one == null) continue;
			float yaw = owner.getYRot() + (i - (many - 1) / 2f) * 60;
			one.setYRot(yaw);
			one.setYHeadRot(yaw);
			one.setYBodyRot(yaw);
			any = true;
		}
		return any;
	}

	/** Those one can still be taken for, wherever they are in the same world. */
	public static List<WalkingDouble> of(Player owner) {
		return OUT.getOrDefault(owner.getUUID(), List.of()).stream().filter(e -> !e.isRemoved() && e.leaving == 0 && e.level() == owner.level()).toList();
	}

	static void dismiss(UUID owner) {
		List<WalkingDouble> all = OUT.remove(owner);
		if (all != null) all.forEach(WalkingDouble::discard);
	}

	static void clear() {
		OUT.clear();
	}

	private ServerPlayer master(ServerLevel level) {
		return level.getEntity(owner) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() ? player : null;
	}

	/** Stands there from now on, looking where its owner did: they have just changed places. */
	void stand(Vec3 at, float yaw, float pitch) {
		stopped = true;
		zza = 0;
		setDeltaMovement(Vec3.ZERO);
		snapTo(at, yaw, pitch);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel level && !isRemoved()) {
			ServerPlayer player = master(level);
			if (leaving > 0) {
				if (++leaving > LokiPathRules.RIPPLE) discard();
			} else if (player == null) {
				leave();
			} else if (tickCount > lasts) {
				leave();
			} else {
				walk(level);
				if (tickCount % 5 == 1) lure(level, player);
			}
			if (isRemoved()) return;
		}
		super.tick();
	}

	private void walk(ServerLevel level) {
		if (!stopped && (position().subtract(from).horizontalDistance() > LokiPathRules.WALKS || isInWater() || isInLava())) stopped = true;
		if (!stopped && onGround()) {
			Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
			AABB next = getBoundingBox().move(ahead.scale(0.45));
			if (!level.noCollision(this, next)) {
				if (level.noCollision(this, next.move(0, 1.05, 0)) && level.noCollision(this, getBoundingBox().move(0, 1.05, 0))) setJumping(true);
				else stopped = true;
			} else {
				setJumping(false);
				// Not over an edge, nor into what burns: nobody would believe it.
				if (isEdge(level, BlockPos.containing(position().add(ahead.scale(0.9)).add(0, 0.2, 0)))) stopped = true;
			}
		}
		if (stopped) setJumping(false);
		setSpeed(PACE);
		zza = stopped || getAttachedOrElse(McuAttachments.WEBBED, 0L) > level.getGameTime() ? 0 : 1; // a web holds them like anybody
		setXRot(getXRot() * 0.8f);
	}

	private static boolean isEdge(ServerLevel level, BlockPos at) {
		for (int i = 0; i <= DROP; i++) {
			BlockPos below = at.below(i);
			if (level.getFluidState(below).is(net.minecraft.tags.FluidTags.LAVA)) return true;
			if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return false;
		}
		return true;
	}

	/** Strong minds see through it, and nobody of the owner's side is fooled. */
	private void lure(ServerLevel level, ServerPlayer player) {
		for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(LokiPathRules.LURES), m -> m.isAlive() && !m.is(MindControl.STRONG_MINDS))) {
			boolean hunts = mob.getTarget() == player, idle = mob.getTarget() == null && mob instanceof Enemy;
			long since = mob.getLastHurtByMob() == player ? mob.tickCount - mob.getLastHurtByMobTimestamp() : LokiPathRules.KNOWS_BETTER;
			if (!LokiPathRules.isDrawn(hunts, idle, mob.distanceTo(this), since) || !mob.canAttack(this) || mob.isAlliedTo(this) || !mob.hasLineOfSight(this)) continue;
			mob.setTarget(this);
		}
	}

	/** Wavers for a moment, then is no more. */
	void leave() {
		if (isRemoved() || leaving > 0 || !(level() instanceof ServerLevel level)) return;
		leaving = 1;
		stopped = true;
		zza = 0;
		setAttached(LokiAttachments.RIPPLE, new Ripple(level.getGameTime(), true));
		for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(32), m -> m.getTarget() == this)) mob.setTarget(null);
		LokiFx.show(level, LokiFx.Kind.LEAVES, position(), getBbHeight());
		level.playSound(null, blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6f, 1.6f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			discard();
			return false;
		}
		// Neither a fall nor its own side undoes it.
		if (leaving > 0 || source.is(DamageTypeTags.IS_FALL) || source.getEntity() != null && isAlliedTo(source.getEntity())) return false;
		ServerPlayer player = master(level);
		if (player != null) Trickery.struck(level, player, this);
		leave();
		return false;
	}

	/** Its owner, their friends, and whatever fights for one of these. */
	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (super.considersEntityAsAlly(other)) return true;
		if (!(level() instanceof ServerLevel level) || !(level.getEntity(owner) instanceof ServerPlayer player)) return false;
		if (other instanceof Player one) return one == player || player.isAlliedTo(one) || !player.canHarmPlayer(one); // a rival may see through it
		if (Combat.isFriend(player, other) || Sides.areComrades(other, player)) return true;
		UUID master = other instanceof LivingEntity living ? MindControl.masterOf(living) : null;
		Entity behind = master != null ? level.getEntity(master) : other instanceof OwnableEntity pet ? pet.getOwner() : null;
		return behind == player || behind != null && behind != other && Combat.isFriend(player, behind);
	}

	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return EntityReference.of(owner);
	}

	@Override
	public boolean isPickable() {
		return leaving == 0 && super.isPickable();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return leaving == 0 && super.canBeSeenAsEnemy();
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

	/** So that nothing it seems to wear is ever left on the ground. */
	@Override
	protected void dropEquipment(ServerLevel level) {
	}

	@Override
	public void setPose(Pose pose) {
		super.setPose(pose == Pose.DYING ? Pose.STANDING : pose);
	}
}
