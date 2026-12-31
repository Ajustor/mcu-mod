package com.mcumod.phases.story.entity;

import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.item.EnergyWeaponItem;
import com.mcumod.phases.story.item.InsigniaItem;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Someone under orders: HYDRA on one side, S.H.I.E.L.D. on the other. What they are doing is seen by everybody. */
public abstract class Trooper extends PathfinderMob {

	/** What the body shows. The numbers only travel, they are not saved. */
	public static final int NONE = 0, AIM = 1, CHARGE = 2, RADIO = 3, VOLLEY = 4, WIND_UP = 5, LUNGE = 6, BURST = 7, BEAM = 8, AWAKEN = 9,
			DAZED = 10, THROW = 11, SPLIT = 12, SWAY = 13, STAGGER = 14, SIT = 15, RISE = 16, KNEEL = 17;

	/** How many faces the agents of S.H.I.E.L.D. have between them. */
	public static final int FACES = 4;

	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(Trooper.class, EntityDataSerializers.INT);
	/** Since when, by one's own age: on both sides. */
	private int since;
	/** What they did before that, and for how long: where a gesture begins. */
	private int shown, last, lasted;
	/** The machine of the base they belong to. */
	private BlockPos base;

	protected Trooper(EntityType<? extends Trooper> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setCanPickUpLoot(false);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, NONE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (!ACTION.equals(data)) return;
		if (action() != shown) {
			last = shown;
			lasted = tickCount - since;
			shown = action();
		}
		since = tickCount;
	}

	/** What they did before what they do now. */
	public int lastAction() {
		return last;
	}

	/** How long they had been at that. */
	public int lastActionTime() {
		return lasted;
	}

	/** Which of these faces: the same for everybody and after a reload, with nothing to save nor to send. */
	public static int face(UUID id) {
		return (int) id.getLeastSignificantBits() & FACES - 1;
	}

	/** The same person from now on: another id, that face. Before anybody has seen them. */
	void looksLike(Trooper other) {
		UUID id = getUUID();
		setUUID(new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() & -FACES | face(other.getUUID())));
	}

	public int action() {
		return entityData.get(ACTION);
	}

	/** How long they have been at it. */
	public int actionTime() {
		return tickCount - since;
	}

	public void act(int action) {
		if (action() == action) return;
		entityData.set(ACTION, action);
		since = tickCount;
	}

	/** Which way they fight. */
	public abstract boolean isHydra();

	/** Whose players are their comrades. Not the same as the way they fight: most of those who fight like HYDRA are nobody's. */
	public Side side() {
		return Side.FREE;
	}

	/** Those who are neither one nor the other say so. */
	protected boolean isStranger() {
		return false;
	}

	/** Comrades, unless one of the two follows somebody else's will; and the players of their side, with what belongs to them. */
	@Override
	protected boolean considersEntityAsAlly(Entity other) {
		if (super.considersEntityAsAlly(other) || Sides.spares(this, other)) return true;
		return other instanceof Trooper trooper && trooper.isHydra() == isHydra() && !trooper.isStranger() && MindControl.masterOf(this) == null && MindControl.masterOf(trooper) == null;
	}

	@Override
	public boolean canAttack(LivingEntity target) {
		return super.canAttack(target) && !isAlliedTo(target) && !InsigniaItem.spares(this, target);
	}

	/** Belongs to that base, and does not stray far from that place. */
	public void station(BlockPos base, BlockPos post, int radius) {
		this.base = base;
		setHomeTo(post, Math.max(1, radius));
	}

	public BlockPos base() {
		return base;
	}

	protected void hold(Item item) {
		setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
		setDropChance(EquipmentSlot.MAINHAND, 0f); // the loot table says what is left of it
	}

	/** Where the shot leaves the barrel. */
	public Vec3 muzzle() {
		// Those of other worlds always hold theirs in the right arm.
		EnergyWeaponItem gun = getMainHandItem().getItem() instanceof EnergyWeaponItem held ? held : null;
		boolean left = getMainArm() == HumanoidArm.LEFT && (gun != null || getMainHandItem().is(Phase2Items.LOKI_SCEPTER));
		double yaw = Math.toRadians(yHeadRot), away = gun != null && gun.grip() == EnergyWeaponItem.Grip.RIFLE ? 0.1 : 0.25, side = left ? -away : away;
		double down = gun != null && gun.grip() == EnergyWeaponItem.Grip.LANCE ? 0.5 : 0.25;
		return getEyePosition().add(getViewVector(1f).scale(0.9)).add(-Math.cos(yaw) * side, -down, -Math.sin(yaw) * side);
	}

	/** Lets go what {@link ShootGoal} aimed. */
	protected void shoot(LivingEntity target, Vec3 at) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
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
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.storeNullable("base", BlockPos.CODEC, base);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		base = input.read("base", BlockPos.CODEC).orElse(null);
	}
}
