package com.mcumod.phases.phase2.entity;

import net.minecraft.util.Prediction;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Mark 43 in sentry mode: the empty suit guards the place and shoots monsters. Its owner steps in by using it.
 * The pieces are its equipment, and always drop if it is destroyed.
 */
public class SuitSentry extends PathfinderMob implements RangedAttackMob {

	private UUID owner;
	private boolean summoned;

	public SuitSentry(EntityType<? extends SuitSentry> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	/** The wearer steps out: every worn piece moves to the sentry. */
	public static void stepOut(ServerLevel level, Player wearer) {
		SuitSentry sentry = new SuitSentry(Phase2Entities.SUIT_SENTRY, level);
		sentry.owner = wearer.getUUID();
		sentry.snapTo(wearer.position(), wearer.getYRot(), 0f);
		sentry.setYHeadRot(wearer.getYRot());
		sentry.setYBodyRot(wearer.getYRot());
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			sentry.setItemSlot(slot, wearer.getItemBySlot(slot).copy());
			sentry.setGuaranteedDrop(slot);
			wearer.setItemSlot(slot, ItemStack.EMPTY);
		}
		level.addFreshEntity(sentry);
		// The wearer ends up just in front of the open suit.
		Vec3 front = wearer.position().add(Vec3.directionFromRotation(0f, wearer.getYRot()).scale(1.1));
		if (level.noCollision(wearer, wearer.getBoundingBox().move(front.subtract(wearer.position())))) wearer.teleportTo(front.x, front.y, front.z);
		level.playSound(null, sentry.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.8f, 1.4f);
	}

	public boolean belongsTo(Player player) {
		return player.getUUID().equals(owner);
	}

	/** Called by its owner: walks up to them, then resumes its guard. */
	public void summon() {
		summoned = true;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, 25, 16f));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false, (target, level) -> target instanceof Enemy));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!summoned || owner == null) return;
		Player player = level.getPlayerByUUID(owner);
		if (player == null || distanceTo(player) < 2.2 || tickCount % 1200 == 0) {
			summoned = false;
			getNavigation().stop();
		} else if (tickCount % 10 == 0) {
			getNavigation().moveTo(player, 1.4);
		}
	}

	@Override
	public void performRangedAttack(LivingEntity target, float power) {
		if (!(level() instanceof ServerLevel level)) return;
		Vec3 from = getEyePosition().subtract(0, 0.4, 0);
		Vec3 to = target.getBoundingBox().getCenter();
		double length = to.distanceTo(from);
		for (double d = 0.6; d < length; d += 0.4) {
			Vec3 p = from.lerp(to, d / length);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
		level.playSound(null, blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.NEUTRAL, 0.7f, 1.6f);
		target.hurtServer(level, damageSources().mobAttack(this), 5f);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!belongsTo(player)) return InteractionResult.PASS;
		if (level() instanceof ServerLevel level && !isRemoved()) {
			for (SuitPiece piece : SuitPiece.values()) {
				EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
				ItemStack mine = getItemBySlot(slot).copy();
				if (mine.isEmpty()) continue;
				ItemStack before = player.getItemBySlot(slot).copy();
				player.setItemSlot(slot, mine);
				setItemSlot(slot, ItemStack.EMPTY);
				if (!before.isEmpty() && !player.getInventory().add(before)) player.drop(before, true, Prediction.SERVER_ONLY);
			}
			player.teleportTo(getX(), getY(), getZ());
			level.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.8f, 1.4f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 20, 0.4, 0.8, 0.4, 0.05);
			discard();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("owner", UUIDUtil.CODEC, owner);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
	}
}
