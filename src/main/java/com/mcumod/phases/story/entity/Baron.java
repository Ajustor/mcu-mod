package com.mcumod.phases.story.entity;

import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.side.Vows;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.InsigniaItem;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Hosts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Strucker and Zemo. For those of HYDRA, somebody to talk to, always at the same spot; for the others an officer, only tougher, who falls back in smoke rather
 * than die. There is one for each base, and {@link Hosts} knows which: any other goes away by himself.
 */
public class Baron extends HydraAgent {

	/** Lines of his own when he has no work to give. */
	private static final int LINES = 4;
	private static final int FALLS_BACK = 16, CALM = 60, ASTRAY = 200;

	/** Until he is gone, once beaten. */
	private int leaving;
	private int calm = CALM, astray;

	public Baron(EntityType<? extends Baron> type, Level level) {
		super(type, level, Rank.OFFICER);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
	}

	public static AttributeSupplier.Builder attributes() {
		return Rank.OFFICER.attributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
	}

	/** They shoot and call like an officer, but do not walk about. */
	@Override
	protected void think() {
		super.think();
		goalSelector.removeAllGoals(goal -> goal instanceof WaterAvoidingRandomStrollGoal || goal instanceof RandomLookAroundGoal || goal instanceof MoveTowardsRestrictionGoal || goal instanceof LookAtPlayerGoal);
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f, 1f));
	}

	/** What missions and contracts call him. */
	public String who() {
		return BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
	}

	// ------------------------------------------------------------------------------------------------ a word with him

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || leaving > 0) return InteractionResult.PASS;
		boolean own = Sides.areComrades(this, player), guest = getType() == StoryEntities.STRUCKER && player.isHolding(StoryItems.HYDRA_INSIGNIA) && Sides.side(player) != Side.HYDRA;
		if (!own && !guest) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(visitor)) return InteractionResult.PASS;
		if (own) receive(visitor);
		else if (InsigniaItem.spares(this, visitor)) propose(visitor);
		return InteractionResult.SUCCESS;
	}

	private void receive(ServerPlayer visitor) {
		Contracts.met(visitor, who());
		if (getType() == StoryEntities.ZEMO && com.mcumod.phases.winter.WinterSerum.owed(visitor) && com.mcumod.phases.winter.WinterSerum.give(visitor)) Stories.hear(visitor, getDisplayName(), "story.mcu.zemo.serum");
		Stories.talk(visitor, who(), getDisplayName(), LINES);
	}

	/** Asked twice, and told what it costs. */
	private void propose(ServerPlayer visitor) {
		if (!Vows.mayChange(visitor)) return;
		if (!Vows.twice(visitor, "join")) {
			Stories.hear(visitor, getDisplayName(), "story.mcu.strucker.join");
			visitor.sendSystemMessage(Component.translatable("message.mcu.side.join.hydra"));
			return;
		}
		String no = Sides.join(visitor, Side.HYDRA);
		if (no != null) {
			visitor.sendOverlayMessage(Component.translatable(no));
			return;
		}
		visitor.sendOverlayMessage(Component.translatable("message.mcu.side.now.hydra"));
		Stories.hear(visitor, getDisplayName(), "story.mcu.strucker.welcome");
		receive(visitor);
	}

	// ------------------------------------------------------------------------------------------------ at his post

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (leaving > 0) {
			setTarget(null);
			getNavigation().stop();
			smoke(level, 5);
			if (--leaving == 0) discard();
			return;
		}
		if (tickCount % 20 == 0 && !Hosts.knows(level, this)) {
			smoke(level, 20);
			discard();
			return;
		}
		// His weapon stays in his coat until there is somebody to shoot.
		boolean armed = !getMainHandItem().isEmpty();
		calm = getTarget() == null ? calm + 1 : 0;
		if (calm == 0 && !armed) hold(StoryItems.HYDRA_PISTOL);
		else if (calm > CALM && armed) setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		if (calm > 20 && hasHome() && MindControl.masterOf(this) == null) stay(level);
	}

	/** An alarm is for his men: he waits for whoever it is where he is. */
	@Override
	public void comes(BlockPos where) {
	}

	/** Back to where one finds him, on foot if there is a way. */
	private void stay(ServerLevel level) {
		Vec3 spot = Vec3.atBottomCenterOf(getHomePosition());
		if (position().distanceTo(spot) > 1.3) {
			if (tickCount % 10 == 0) getNavigation().moveTo(spot.x, spot.y, spot.z, 1);
			if (++astray < ASTRAY) return;
			smoke(level, 20);
			teleportTo(spot.x, spot.y, spot.z);
			smoke(level, 20);
		}
		astray = 0;
		if (tickCount % 40 == 0 && level.getNearestPlayer(this, 12) == null) {
			float turn = Hosts.facing(this);
			setYRot(turn);
			setYHeadRot(turn);
		}
	}

	/** What he comes out of, and goes away in. */
	public void smoke(ServerLevel level, int count) {
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.9, getZ(), count / 3 + 1, 0.3, 0.6, 0.3, 0.005);
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), count, 0.35, 0.7, 0.35, 0.02);
	}

	// ------------------------------------------------------------------------------------------------ beaten

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return (leaving == 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, amount);
	}

	/** He never does. An order of the world itself takes him away at once, and he is replaced; whoever beats him has what an officer leaves, and a few days without him. */
	@Override
	public void die(DamageSource source) {
		if (!(level() instanceof ServerLevel level)) return;
		if (isRemoved() || leaving > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			smoke(level, 20);
			discard();
			return;
		}
		dropAllDeathLoot(level, source);
		Hosts.beaten(level, base());
		setHealth(1);
		leaving = FALLS_BACK;
		setTarget(null);
		goalSelector.removeAllGoals(goal -> true);
		targetSelector.removeAllGoals(goal -> true);
		getNavigation().stop();
		act(STAGGER);
		playSound(SoundEvents.FIRE_EXTINGUISH, 1f, 0.7f);
	}

	/** In a peaceful world he only talks. */
	@Override
	public boolean canAttack(LivingEntity target) {
		return leaving == 0 && level().getDifficulty() != Difficulty.PEACEFUL && super.canAttack(target);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	/** His base would have another, and he would not be there to know it. */
	@Override
	public boolean canUsePortal(boolean passenger) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("leaving", leaving);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		leaving = input.getIntOr("leaving", 0);
	}
}
