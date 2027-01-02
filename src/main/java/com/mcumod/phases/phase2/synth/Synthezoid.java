package com.mcumod.phases.phase2.synth;

import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import java.util.Comparator;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A body that was built. Vision lives by the Mind Stone: he follows whoever woke him, or guards a place, and goes through what
 * is in his way. The body of Ultron is empty: it waits for a mind. His drones only last a minute.
 */
public class Synthezoid extends PathfinderMob implements OwnableEntity {

	public static final int DRONE = 3;
	/** Seen as light by everyone around: which body fires, and where to. Set by the client. */
	public static BiConsumer<Synthezoid, Vec3> beam = (synth, end) -> { };

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> PHASING = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.BOOLEAN);
	/** Whom he fires at, by entity id. */
	private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.INT);
	/** The stone was taken off his forehead, or never was there. */
	private static final EntityDataAccessor<Boolean> STONELESS = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.BOOLEAN);
	/** Which of his colours, see {@link SynthBodies}. */
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.INT);
	/** In the body of the Hexarch or of Vision, one bit each; for Vision, {@link #STONELESS} says whether that of the Mind is. */
	private static final EntityDataAccessor<Integer> STONES = SynchedEntityData.defineId(Synthezoid.class, EntityDataSerializers.INT);
	private static final byte FIRE = 70;
	private static final double SIGHT = 20, FAR = 40;

	private EntityReference<LivingEntity> owner;
	private boolean guarding;
	private Vec3 post = Vec3.ZERO;
	/** A drone falls to pieces at this age. */
	private int life = Integer.MAX_VALUE;
	private int reload, stuck;

	public Synthezoid(EntityType<? extends Synthezoid> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.ARMOR, 14).add(Attributes.ATTACK_DAMAGE, 8)
				.add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
	}

	/** Stands up at that place, for that player. */
	public static Synthezoid create(ServerLevel level, int kind, Vec3 at, float yaw, Player owner) {
		Synthezoid synth = new Synthezoid(Phase2Entities.SYNTHEZOID, level);
		synth.entityData.set(KIND, kind);
		synth.owner = owner == null ? null : EntityReference.of(owner);
		if (kind == DRONE) {
			synth.getAttribute(Attributes.MAX_HEALTH).setBaseValue(24);
			synth.getAttribute(Attributes.ARMOR).setBaseValue(6);
			synth.life = 1200;
		}
		synth.setHealth(synth.getMaxHealth());
		synth.snapTo(at.x, at.y, at.z, yaw, 0f);
		synth.setYHeadRot(yaw);
		synth.setYBodyRot(yaw);
		synth.post = at;
		level.addFreshEntity(synth);
		return synth;
	}

	public boolean isStoneless() {
		return entityData.get(STONELESS);
	}

	Synthezoid stoneless(boolean without) {
		entityData.set(STONELESS, without);
		setNoGravity(!isEmpty());
		return this;
	}

	/** All there are in this body, on its forehead and in its chest: see {@link GauntletStones#pack}. */
	public int stones() {
		int mind = 1 << InfinityStone.MIND.ordinal(), all = entityData.get(STONES);
		return kind() == SyntheticBody.INFINITE ? all : kind() != SyntheticBody.VISION ? 0 : isStoneless() ? all & ~mind : all | mind;
	}

	Synthezoid stones(int packed) {
		entityData.set(STONES, GauntletStones.of(packed).pack());
		return this;
	}

	public int look() {
		return entityData.get(LOOK);
	}

	Synthezoid look(int colours) {
		entityData.set(LOOK, colours);
		return this;
	}

	/** For that long only, then it falls to pieces. */
	public Synthezoid lasting(int ticks) {
		life = tickCount + ticks;
		return this;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	/** Nobody inside: Ultron's body without a mind, or Vision's without the stone that gives him one. */
	public boolean isEmpty() {
		return kind() == SyntheticBody.ULTRON || kind() == SyntheticBody.INFINITE || kind() == SyntheticBody.VISION && isStoneless();
	}

	/** Going through a wall: seen through, and nothing touches him. */
	public boolean isPhasing() {
		return entityData.get(PHASING);
	}

	public void guard() {
		guarding = true;
		post = position();
	}

	public boolean isGuarding() {
		return guarding;
	}

	@Override
	public EntityReference<LivingEntity> getOwnerReference() {
		return owner;
	}

	public boolean belongsTo(Player player) {
		return owner != null && owner.getUUID().equals(player.getUUID());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(KIND, SyntheticBody.VISION);
		builder.define(PHASING, false);
		builder.define(AIM, -1);
		builder.define(STONELESS, false);
		builder.define(LOOK, SynthBodies.CLASSIC);
		builder.define(STONES, 0);
	}

	@Override
	protected Component getTypeName() {
		return getAttached(McuAttachments.DISGUISE) instanceof ResolvableProfile face ? Component.literal(face.partialProfile().name()) : Component.translatable("entity.mcu.synthezoid." + kind());
	}

	// ------------------------------------------------------------------------------------------------ what he does

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (kind() != DRONE && owner != null && tickCount % 20 == 1 && isAlive()) SynthBodies.saw(level, this, owner.getUUID());
		if (tickCount > life) {
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
			discard();
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (isEmpty()) {
			// A thing: it falls like one.
			setNoGravity(false);
			return;
		}
		if (tickCount % 20 == 0) heal(kind() == DRONE ? 0 : 1);
		Player master = getOwner() instanceof Player player && player.isAlive() ? player : null;
		if (tickCount % 8 == 0) setTarget(enemy(level, master));
		LivingEntity enemy = getTarget();
		if (reload > 0) reload--;
		if (enemy != null && enemy.isAlive() && reload == 0 && hasLineOfSight(enemy) && distanceTo(enemy) < SIGHT) fire(level, enemy);

		Vec3 goal;
		if (guarding || master == null) goal = post;
		else if (distanceTo(master) > FAR) {
			teleportTo(master.getX(), master.getY() + 1, master.getZ());
			return;
		} else {
			// At one's side, a little behind; the drones spread out.
			double side = kind() == DRONE ? Math.toRadians(getId() * 137 % 360) : Math.toRadians(master.getYRot() + 125);
			goal = master.position().add(-Math.sin(side) * 2.2, kind() == DRONE ? 2.2 : master.onGround() ? 0 : 0.4, Math.cos(side) * 2.2);
		}
		if (enemy != null) {
			getLookControl().setLookAt(enemy, 40, 40);
			// Close enough to be seen, high enough to be left alone.
			if (!guarding && distanceTo(enemy) > 10) goal = enemy.position().add(0, 3, 0);
		} else if (master != null && distanceTo(master) < 12) {
			getLookControl().setLookAt(master, 20, 20);
		}
		fly(level, goal);
	}

	private void fly(ServerLevel level, Vec3 goal) {
		Vec3 to = goal.subtract(position());
		double away = to.length();
		boolean arrived = away < 0.7;
		Vec3 wanted = arrived ? Vec3.ZERO : to.normalize().scale(Math.min(0.75, 0.08 + away * 0.09));
		setDeltaMovement(getDeltaMovement().lerp(wanted, 0.3));
		if (!arrived && to.horizontalDistanceSqr() > 1) {
			setYRot(Mth.rotLerp(0.25f, getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z))));
		}
		// What stops him for a moment does not stop him for long.
		stuck = !arrived && (horizontalCollision || verticalCollision && Math.abs(to.y) > 0.6) ? stuck + 1 : 0;
		boolean inside = !level.noCollision(this, getBoundingBox().deflate(0.05));
		boolean phasing = inside || stuck > 4 && kind() == SyntheticBody.VISION || stuck > 40;
		if (phasing != isPhasing()) entityData.set(PHASING, phasing);
	}

	@Override
	public void travel(Vec3 input) {
		if (isEmpty()) {
			super.travel(Vec3.ZERO);
			return;
		}
		noPhysics = isPhasing();
		if (level() instanceof ServerLevel) move(MoverType.SELF, getDeltaMovement());
		fallDistance = 0;
	}

	private LivingEntity enemy(ServerLevel level, Player master) {
		LivingEntity wanted = master == null ? null : master.getLastHurtByMob() != null ? master.getLastHurtByMob() : master.getLastHurtMob();
		if (wanted != null && wanted.isAlive() && wanted.level() == level && distanceTo(wanted) < SIGHT + 8 && mayHurt(wanted, master)) return wanted;
		return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SIGHT, 10, SIGHT), e -> e instanceof Enemy && mayHurt(e, master) && hasLineOfSight(e))
				.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
	}

	private boolean mayHurt(LivingEntity target, Player master) {
		return target != this && target.isAlive() && Combat.canHit(master == null ? this : master, target);
	}

	private void fire(ServerLevel level, LivingEntity target) {
		reload = kind() == DRONE ? 30 : 24;
		entityData.set(AIM, target.getId());
		level.broadcastEntityEvent(this, FIRE);
		level.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.5f, kind() == DRONE ? 1.8f : 1.4f);
		target.hurtServer(level, damageSources().mobAttack(this), kind() == DRONE ? 4f : 9f);
	}

	@Override
	public void handleEntityEvent(byte event) {
		if (event != FIRE) {
			super.handleEntityEvent(event);
			return;
		}
		if (level().getEntity(entityData.get(AIM)) instanceof LivingEntity target) beam.accept(this, target.getBoundingBox().getCenter());
	}

	// ------------------------------------------------------------------------------------------------ what one does with him

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || kind() == DRONE || !belongsTo(player)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		ItemStack held = player.getItemInHand(hand);
		if (held.is(Phase2Items.NEURAL_LINK)) {
			NeuralLink.enter(server, held, this);
		} else if (kind() == SyntheticBody.VISION && held.is(Phase1Items.MJOLNIR) && getMainHandItem().isEmpty()) {
			setItemSlot(EquipmentSlot.MAINHAND, held.copyAndClear());
			setGuaranteedDrop(EquipmentSlot.MAINHAND);
			server.sendOverlayMessage(Component.translatable("message.mcu.vision_lifts"));
		} else if (kind() == SyntheticBody.VISION && isStoneless() && held.is(Phase2Items.MIND_STONE)) {
			int universe = StoneOrigin.of(held);
			held.shrink(1);
			stoneless(false);
			stones(GauntletStones.of(entityData.get(STONES)).with(InfinityStone.MIND.ordinal(), universe).pack());
			guard();
			level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1.4f, 0.7f);
		} else if (!held.isEmpty()) {
			return InteractionResult.PASS;
		} else if (!getMainHandItem().isEmpty()) {
			player.setItemInHand(hand, getMainHandItem().copyAndClear());
			setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		} else if (player.isShiftKeyDown()) {
			switchOff((ServerLevel) level(), server);
		} else if (!isEmpty()) {
			guarding = !guarding;
			post = position();
			server.sendOverlayMessage(Component.translatable(guarding ? "message.mcu.synth_guards" : "message.mcu.synth_follows", getDisplayName()));
		} else {
			server.sendOverlayMessage(Component.translatable("message.mcu.synth_empty"));
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	/** The stone comes out of his forehead: only a body is left, that can be woken again. */
	private void switchOff(ServerLevel level, ServerPlayer player) {
		level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 1f, 1.2f);
		for (InfinityStone stone : InfinityStone.values()) if ((stones() & 1 << stone.ordinal()) != 0) spawnAtLocation(level, stone.bare(GauntletStones.of(stones()).universe(stone.ordinal())), 1f);
		spawnAtLocation(level, new ItemStack(bodyOf(kind())), 0.3f);
		discard();
	}

	static net.minecraft.world.item.Item bodyOf(int kind) {
		return kind == SyntheticBody.ULTRON ? Phase2Items.ULTRON_BODY : Phase2Items.VIBRANIUM_BODY;
	}

	/** What is left of a body torn apart: never the loss of a stone, nor a second one. @param stones those that were in it, see {@link GauntletStones#pack} */
	static void wreck(ServerLevel level, int kind, int stones, Vec3 at) {
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 1, at.z, 3, 0.3, 0.5, 0.3, 0);
		for (InfinityStone stone : InfinityStone.values()) if ((stones & 1 << stone.ordinal()) != 0) drop(level, at, stone.bare(GauntletStones.of(stones).universe(stone.ordinal())));
		drop(level, at, kind == SyntheticBody.ULTRON ? new ItemStack(Phase1Items.TITANIUM_INGOT, 6) : new ItemStack(Phase1Items.VIBRANIUM_INGOT, 4));
	}

	private static void drop(ServerLevel level, Vec3 at, ItemStack stack) {
		net.minecraft.world.level.block.Block.popResource(level, BlockPos.containing(at.add(0, 0.5, 0)), stack);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (kind() != DRONE) wreck(level, kind(), stones(), position());
	}

	/** Through a portal, or home from another world: he comes along, unless he was told to stay. */
	public static void followOwner(ServerPlayer player, ServerLevel from) {
		for (Synthezoid synth : java.util.List.copyOf(from.getEntities(Phase2Entities.SYNTHEZOID, s -> s.belongsTo(player) && !s.guarding && !s.isEmpty() && s.kind() != DRONE))) {
			synth.teleportTo(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), java.util.Set.of(), player.getYRot(), 0f, false);
		}
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(level, source);
		return isPhasing() || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FREEZING)
				|| source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)
				|| super.isInvulnerableTo(level, source);
	}

	/** Destroyed, folded up or entered: no longer a body one can go to. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && kind() != DRONE && level() instanceof ServerLevel level) SynthBodies.gone(level, getUUID());
		super.remove(reason);
	}

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("kind", kind());
		output.putBoolean("guarding", guarding);
		output.putBoolean("stoneless", isStoneless());
		output.putInt("look", look());
		output.putInt("stones", entityData.get(STONES));
		output.store("post", Vec3.CODEC, post);
		if (life != Integer.MAX_VALUE) output.putInt("life", life - tickCount);
		EntityReference.store(owner, output, "owner");
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(KIND, input.getIntOr("kind", SyntheticBody.VISION));
		guarding = input.getBooleanOr("guarding", false);
		stoneless(input.getBooleanOr("stoneless", false));
		look(input.getIntOr("look", SynthBodies.CLASSIC));
		stones(input.getIntOr("stones", 0));
		post = input.read("post", Vec3.CODEC).orElse(position());
		life = input.getIntOr("life", Integer.MAX_VALUE);
		owner = EntityReference.read(input, "owner");
	}
}
