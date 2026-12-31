package com.mcumod.phases.phase3.entity;

import com.mcumod.McuMod;
import com.mcumod.phases.hela.HeimdallsWatch;
import com.mcumod.phases.hela.entity.DeadOne;
import com.mcumod.phases.phase3.bifrost.Bifrost;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Someone of Asgard. All look human, live long and know how to fight; what they do depends on their {@link Role}. */
public class Asgardian extends AbstractVillager {

	public enum Role implements StringRepresentable {
		CITIZEN("citizen", null, 40, 5),
		GUARD("guard", Items.GOLDEN_SPEAR, 80, 9),
		/** Sees all, opens the way to whoever asks. Nothing hurts him. */
		HEIMDALL("heimdall", Items.GOLDEN_SWORD, 200, 0),
		/** Sells Uru. */
		SMITH("smith", Items.MACE, 80, 0),
		/** The last dwarf of Nidavellir, and a giant. He calls Heimdall for whoever wants to leave. */
		EITRI("eitri", null, 200, 0),
		/** The hooded one who keeps the Soul Stone on Vormir, and guides others to what he cannot have. */
		KEEPER("keeper", null, 200, 0),
		/** A guard on watch in the dark world, where the others landed long ago: he calls Heimdall for whoever wants to leave. */
		SENTINEL("sentinel", Items.GOLDEN_SPEAR, 200, 0);

		public static final Codec<Role> CODEC = StringRepresentable.fromEnum(Role::values);
		private final String name;
		private final Item held;
		private final double health, damage;

		Role(String name, Item held, double health, double damage) {
			this.name = name;
			this.held = held;
			this.health = health;
			this.damage = damage;
		}

		/** Whom nothing hurts nor moves, and who opens the way to other worlds. */
		public boolean gatekeeper() {
			return this == HEIMDALL || this == EITRI || this == KEEPER || this == SENTINEL;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	/** Faces and clothes of the citizens. */
	public static final int LOOKS = 4;
	private static final int LINES = 4;
	private static final long RESTOCK = 12000;
	private static final ResourceKey<TradeSet> TRADES = ResourceKey.create(Registries.TRADE_SET, McuMod.id("asgard_smith"));
	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Asgardian.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Asgardian.class, EntityDataSerializers.INT);

	private long restocked;

	public Asgardian(EntityType<? extends Asgardian> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.5)
				.add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1);
	}

	/** Gives them their place in life. */
	public void settle(Role role, BlockPos home, int radius) {
		become(role);
		entityData.set(LOOK, Math.floorMod(home.getX() * 31 + home.getZ(), LOOKS));
		setHomeTo(home, Math.max(1, radius));
		setPersistenceRequired();
		setHealth(getMaxHealth());
	}

	private void become(Role role) {
		entityData.set(ROLE, role.ordinal());
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(role.health);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(role.damage);
		getAttribute(Attributes.SCALE).setBaseValue(role == Role.EITRI ? 1.75 : 1);
		if (role.held != null) {
			setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(role.held));
			setDropChance(EquipmentSlot.MAINHAND, 0f);
		}
		if (level().isClientSide()) return;
		goalSelector.removeAllGoals(goal -> true);
		targetSelector.removeAllGoals(goal -> true);
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, role.gatekeeper() ? 12f : 6f));
		if (role.gatekeeper()) return;
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.6));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		if (role == Role.SMITH) {
			goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
			goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
			return;
		}
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 0.8, true));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, Asgardian.class).setAlertOthers());
		if (role == Role.CITIZEN) goalSelector.addGoal(1, new AvoidEntityGoal<>(this, LivingEntity.class, 14, 0.9, 1.1, DeadOne::isOne));
		if (role == Role.GUARD) targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, true, (e, level) -> e instanceof Enemy));
	}

	public Role role() {
		return Role.values()[entityData.get(ROLE)];
	}

	public int look() {
		return entityData.get(LOOK);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ROLE, 0);
		builder.define(LOOK, 0);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.mcu.asgardian." + role().name);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer visitor) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		switch (role()) {
			case KEEPER -> {
				visitor.sendSystemMessage(Component.translatable("message.mcu.keeper_price"));
				Bifrost.ask(visitor, role());
			}
			case SENTINEL -> {
				visitor.sendSystemMessage(Component.translatable("message.mcu.sentinel_warns"));
				Bifrost.ask(visitor, role());
			}
			case HEIMDALL -> {
				if (!HeimdallsWatch.speaks(visitor, this)) Bifrost.ask(visitor, role());
			}
			case EITRI -> Bifrost.ask(visitor, role());
			case SMITH -> {
				if (isTrading()) break;
				if (level.getGameTime() - restocked > RESTOCK) {
					getOffers().forEach(MerchantOffer::resetUses);
					restocked = level.getGameTime();
				}
				setTradingPlayer(visitor);
				openTradingScreen(visitor, getDisplayName(), 1);
			}
			default -> {
				if (getTarget() == visitor) break;
				getLookControl().setLookAt(visitor);
				visitor.sendOverlayMessage(Component.translatable("message.mcu.asgardian." + role().name + "." + getRandom().nextInt(LINES)));
			}
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void updateTrades(ServerLevel level) {
		if (role() == Role.SMITH) addOffersFromTradeSet(level, getOffers(), TRADES);
	}

	@Override
	protected void rewardTradeXp(MerchantOffer offer) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (role().gatekeeper() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !role().gatekeeper() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPushable() {
		return !role().gatekeeper() && super.isPushable();
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
		return null;
	}

	/** Not the grunts of villagers. */
	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PLAYER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PLAYER_DEATH;
	}

	@Override
	protected SoundEvent getTradeUpdatedSound(boolean good) {
		return SoundEvents.ANVIL_LAND;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.ANVIL_USE;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("role", Role.CODEC, role());
		output.putInt("look", look());
		output.putLong("restocked", restocked);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		become(input.read("role", Role.CODEC).orElse(Role.CITIZEN));
		super.readAdditionalSaveData(input);
		entityData.set(LOOK, Math.floorMod(input.getIntOr("look", 0), LOOKS));
		restocked = input.getLongOr("restocked", 0);
	}
}
