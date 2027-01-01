package com.mcumod.phases.phase3.knowhere;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.crew.CrewRules.Member;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.realm.RealmKeeper;
import com.mojang.serialization.Codec;
import java.util.List;
import java.util.stream.Stream;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Those who live at Knowhere: who keeps a stall there, and who only passes by. */
public class KnowhereFolk extends AbstractVillager {

	/** What one does there. Whoever sells has a stall, which they never leave; their goods are in {@code trade_set/knowhere}. */
	public enum Role implements StringRepresentable {
		MECHANIC("mechanic", FolkLook.MECHANIC, "mechanic_sells", "mechanic_buys"),
		GUNSMITH("gunsmith", FolkLook.GUNSMITH, "gunsmith_sells", "gunsmith_buys"),
		VICTUALLER("victualler", FolkLook.VICTUALLER, "victualler_sells", "victualler_buys"),
		/** Never the same things two days in a row. */
		ANTIQUARY("antiquary", FolkLook.ANTIQUARY, "antiquary_rarities", "antiquary_buys"),
		BARKEEP("barkeep", FolkLook.BARKEEP, "barkeep_sells", "barkeep_buys"),
		DRIFTER("drifter", null),
		/** Who look for a captain, at their tables: see {@link Crews}. The same four for everybody. */
		PILOT("pilot", FolkLook.CREW_PILOT), SHIP_MECHANIC("ship_mechanic", FolkLook.CREW_MECHANIC), BRUISER("bruiser", FolkLook.CREW_BRUISER), HEALER("healer", FolkLook.CREW_HEALER);

		public static final Codec<Role> CODEC = StringRepresentable.fromEnum(Role::values);
		private final String name;
		private final FolkLook look;
		private final List<ResourceKey<TradeSet>> goods;

		Role(String name, FolkLook look, String... goods) {
			this.name = name;
			this.look = look;
			this.goods = Stream.of(goods).map(one -> ResourceKey.create(Registries.TRADE_SET, McuMod.id("knowhere/" + one))).toList();
		}

		/** Never away from where they are. */
		public boolean stays() {
			return this != DRIFTER;
		}

		/** Whom one can take along, or null. */
		public Member member() {
			return ordinal() > DRIFTER.ordinal() ? Member.values()[ordinal() - DRIFTER.ordinal() - 1] : null;
		}

		public boolean sells() {
			return !goods.isEmpty();
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	/** @param radius how far they stray from it */
	public record Post(Role role, BlockPos pos, int radius, float yaw) implements RealmKeeper.Seat {
		@Override
		public KnowhereFolk settle(ServerLevel level) {
			KnowhereFolk one = new KnowhereFolk(KnowhereEntities.FOLK, level);
			one.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
			one.setYBodyRot(yaw);
			one.setYHeadRot(yaw);
			one.become(role);
			one.entityData.set(LOOK, Math.floorMod(pos.getX() * 7 + pos.getZ() * 3, FolkLook.DRIFTERS));
			one.setHomeTo(pos, Math.max(1, radius));
			one.setPersistenceRequired();
			return one;
		}

		@Override
		public boolean isOf(Mob one, boolean exactly) {
			return one instanceof KnowhereFolk folk && folk.role() == role && (!exactly || folk.getHomePosition().equals(pos));
		}
	}

	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(KnowhereFolk.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(KnowhereFolk.class, EntityDataSerializers.INT);
	/** New goods every day of the game. */
	private static final int DAY = 24000;
	private static final double TAVERN = 16;
	/** How many things passers-by have to say. */
	public static final int LINES = 10;

	private long stocked = -1;

	public KnowhereFolk(EntityType<? extends KnowhereFolk> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 16).add(Attributes.STEP_HEIGHT, 1);
	}

	private void become(Role role) {
		entityData.set(ROLE, role.ordinal());
		if (level().isClientSide()) return;
		goalSelector.removeAllGoals(goal -> true);
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, role.stays() ? 10f : 6f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
		if (role.sells()) {
			goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
			goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
		}
		if (role.stays()) return;
		goalSelector.addGoal(1, new PanicGoal(this, 0.9));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.55));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.45));
	}

	public Role role() {
		return Role.values()[entityData.get(ROLE)];
	}

	/** On the side of a player: who sits there for everybody but them. */
	public static java.util.function.Predicate<Member> gone = one -> false;

	public boolean isGone() {
		return level().isClientSide() && role().member() != null && gone.test(role().member());
	}

	@Override
	public boolean isPickable() {
		return !isGone() && super.isPickable();
	}

	public FolkLook look() {
		FolkLook own = role().look;
		return own != null ? own : FolkLook.drifter(entityData.get(LOOK));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ROLE, Role.DRIFTER.ordinal());
		builder.define(LOOK, 0);
	}

	@Override
	protected Component getTypeName() {
		return Component.translatable("entity.mcu.knowhere_folk." + role().name);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer visitor) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		if (role().member() != null) {
			getLookControl().setLookAt(visitor);
			Crews.talk(visitor, role().member());
		} else if (!role().sells()) {
			getLookControl().setLookAt(visitor);
			visitor.sendOverlayMessage(Component.translatable("message.mcu.knowhere.drifter." + getRandom().nextInt(LINES)));
		} else if (!isTrading()) {
			stock(level);
			setTradingPlayer(visitor);
			openTradingScreen(visitor, getDisplayName(), 1);
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Whoever keeps the bar has a tape too, for as long as there is a guest. */
	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (role() != Role.BARKEEP || tickCount % 20 != 0) return;
		boolean guest = level.getNearestPlayer(this, TAVERN) != null;
		if (guest) Mixtape.start(this, 0.5f);
		else Mixtape.stop(this);
	}

	/** What they have today. */
	private void stock(ServerLevel level) {
		long day = level.getGameTime() / DAY;
		if (day == stocked) return;
		stocked = day;
		getOffers().clear();
		updateTrades(level);
	}

	@Override
	protected void updateTrades(ServerLevel level) {
		if (stocked < 0) stocked = level.getGameTime() / DAY;
		for (ResourceKey<TradeSet> goods : role().goods) addOffersFromTradeSet(level, getOffers(), goods);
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
		if (role().stays() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, source, amount);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !role().stays() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPushable() {
		return !role().stays() && super.isPushable();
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
		return good ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.CHAIN_PLACE;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return SoundEvents.CHAIN_PLACE;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("role", Role.CODEC, role());
		output.putInt("look", entityData.get(LOOK));
		output.putLong("stocked", stocked);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		become(input.read("role", Role.CODEC).orElse(Role.DRIFTER));
		super.readAdditionalSaveData(input);
		entityData.set(LOOK, Math.floorMod(input.getIntOr("look", 0), FolkLook.DRIFTERS));
		stocked = input.getLongOr("stocked", -1);
	}
}
