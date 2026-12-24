package com.mcumod.phases.phase1.entity;

import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.ability.HammerCall;
import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Mjolnir or Stormbreaker left somewhere: it drops like the heavy thing it is and stands there, head down, until
 * somebody it obeys takes it. Replaces the floating item however it came to fall ({@code ItemEntityMixin}).
 */
public class RestingMjolnir extends Entity {

	private static final EntityDataAccessor<ItemStack> STACK = SynchedEntityData.defineId(RestingMjolnir.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDimensions AXE = EntityDimensions.fixed(0.8f, 1.5f);
	private static final byte TUGGED = 60;
	/** Ticks it trembles when the unworthy pull. */
	public static final int TREMBLE = 8;

	private int tremble;
	private boolean landed;

	public RestingMjolnir(EntityType<? extends RestingMjolnir> type, Level level) {
		super(type, level);
	}

	/** Takes the place of the item. */
	public static void replace(ServerLevel level, ItemEntity item) {
		RestingMjolnir hammer = new RestingMjolnir(Phase1Entities.RESTING_MJOLNIR, level);
		hammer.entityData.set(STACK, item.getItem().copy());
		hammer.snapTo(item.getX(), item.getY(), item.getZ(), level.getRandom().nextFloat() * 360f, 0f);
		hammer.setDeltaMovement(item.getDeltaMovement());
		item.discard();
		level.addFreshEntity(hammer);
		HammerCall.rests(hammer, level);
	}

	public ItemStack getItem() {
		return entityData.get(STACK);
	}

	public int tremble() {
		return tremble;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(STACK, new ItemStack(Phase1Items.MJOLNIR));
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return getItem().is(Phase1Items.MJOLNIR) ? super.getDimensions(pose) : AXE;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (STACK.equals(key)) refreshDimensions();
	}

	@Override
	protected Component getTypeName() {
		return getItem().getItemName();
	}

	@Override
	public void tick() {
		super.tick();
		if (tremble > 0) tremble--;
		if (level().isClientSide()) {
			if (getRandom().nextInt(30) == 0) {
				level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.05, 0);
			}
			return;
		}
		if (tickCount % 20 == 1) HammerCall.rests(this, (ServerLevel) level());
		if (getY() < level().getMinY() - 60) return; // lost in the void, where its owner can still call it
		double fall = getDeltaMovement().y;
		setDeltaMovement(getDeltaMovement().add(0, -0.08, 0));
		move(MoverType.SELF, getDeltaMovement());
		setDeltaMovement(onGround() ? Vec3.ZERO : getDeltaMovement().multiply(0.95, 0.98, 0.95));
		if (onGround() && !landed && fall < -0.15) land((ServerLevel) level());
		landed = onGround();
	}

	private void land(ServerLevel level) {
		playSound(SoundEvents.MACE_SMASH_GROUND, 0.8f, 0.8f);
		BlockState ground = level.getBlockState(getOnPos());
		if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 24, 0.3, 0.05, 0.3, 0.1);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (!(player instanceof ServerPlayer server) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		if (isRemoved()) return InteractionResult.PASS;
		if (getItem().getItem() instanceof ThorWeaponItem weapon && !weapon.obeys(player)) {
			server.sendOverlayMessage(Component.translatable(weapon.refusal()));
			level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 0.6f);
			level.broadcastEntityEvent(this, TUGGED);
			return InteractionResult.SUCCESS_SERVER;
		}
		ItemStack hammer = getItem().copy();
		HammerCall.claim(hammer, player);
		discard();
		if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, hammer);
		else player.getInventory().placeItemBackInInventory(hammer, Prediction.SERVER_ONLY);
		HeroPowers.grantPath(server, ThorAbilities.PATH);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 30, 0.3, 0.5, 0.3, 0.2);
		level.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.5f, 1.4f);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == TUGGED) tremble = TREMBLE;
		else super.handleEntityEvent(id);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	protected void onBelowWorld() {
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);
		if (reason.shouldDestroy() && level() instanceof ServerLevel level) HammerCall.gone(getUUID(), level.getServer());
	}

	/** Blows go through: nothing moves it, nothing breaks it. */
	@Override
	public boolean skipAttackInteraction(Entity attacker) {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public ItemStack getPickResult() {
		return getItem().copy();
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		entityData.set(STACK, input.read("item", ItemStack.CODEC).orElseGet(() -> new ItemStack(Phase1Items.MJOLNIR)));
		landed = true;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("item", ItemStack.CODEC, getItem());
	}
}
