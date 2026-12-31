package com.mcumod.phases.story.entity;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.story.item.StoryItems;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody HYDRA keeps in a cell. Whoever unties him is thanked, once, whatever the number of players; then he walks out by the way he knows,
 * and nobody sees him again.
 */
public class Prisoner extends Trooper {

	private static final double SEEN = 40, WALK = 0.95;
	/** Longer than it takes to walk out: after that he is considered gone, whatever stopped him. */
	private static final int LEAVES = 3600;

	private boolean free;
	/** The way out, from his cell to the woods. */
	private List<BlockPos> way = List.of();
	private int next, walked;

	public Prisoner(EntityType<? extends Prisoner> type, Level level) {
		super(type, level);
		getNavigation().setCanOpenDoors(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 64);
	}

	public void captive(List<BlockPos> way) {
		this.way = List.copyOf(way);
		setHomeTo(blockPosition(), 1);
		act(DAZED);
	}

	public boolean isFree() {
		return free;
	}

	public List<BlockPos> way() {
		return way;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new Leave());
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6f));
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (free) {
			if (++walked > LEAVES || next >= way.size() && !isSeen(level)) vanish(level);
			return;
		}
		// He looks up when somebody comes in.
		if (tickCount % 10 == 0) act(level.getNearestPlayer(this, 4) != null ? NONE : DAZED);
	}

	private boolean isSeen(ServerLevel level) {
		return level.players().stream().anyMatch(player -> player.distanceTo(this) < SEEN && player.hasLineOfSight(this));
	}

	private void vanish(ServerLevel level) {
		if (isSeen(level)) level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.01);
		discard();
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer by) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		if (free) {
			by.sendOverlayMessage(Component.translatable("message.mcu.prisoner.leaving"));
			return InteractionResult.SUCCESS;
		}
		// Whatever they did since, they are of those who put him there.
		if (Sides.side(by) == Side.HYDRA) {
			by.sendOverlayMessage(Component.translatable("message.mcu.prisoner.distrusts"));
			return InteractionResult.SUCCESS;
		}
		free = true;
		act(NONE);
		clearHome();
		playSound(SoundEvents.LEAD_BREAK, 1f, 0.9f);
		unlock(level, this);
		for (ServerPlayer one : level.players()) if (one.distanceTo(this) < 14) one.sendSystemMessage(Component.translatable("chat.type.text", getDisplayName(), Component.translatable("message.mcu.prisoner.thanks", by.getDisplayName())));
		// What he had hidden from them.
		spawnAtLocation(level, new ItemStack(StoryItems.TESSERACT_CELL, 2));
		spawnAtLocation(level, new ItemStack(Items.EMERALD, 3));
		return InteractionResult.SUCCESS;
	}

	/** Spoken to through the bars: whoever was held there has long known how to open it. */
	public static void unlock(ServerLevel level, Trooper one) {
		for (BlockPos pos : BlockPos.betweenClosed(one.blockPosition().offset(-3, 0, -3), one.blockPosition().offset(3, 0, 3))) {
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof DoorBlock door && !door.isOpen(state)) door.setOpen(one, level, state, pos.immutable(), true);
		}
	}

	/** On foot, by the stairs and the door like everybody else. */
	private final class Leave extends Goal {
		private int stuck;

		Leave() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return free && next < way.size();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			BlockPos to = way.get(next);
			if (position().multiply(1, 0, 1).distanceTo(Vec3.atBottomCenterOf(to).multiply(1, 0, 1)) < 1.3 && Math.abs(getY() - to.getY()) < 4) {
				next++;
				stuck = 0;
				return;
			}
			if (++stuck % 10 == 1) getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, WALK);
			// Somebody built there: he tries the one after that.
			if (stuck > 400) {
				next++;
				stuck = 0;
			}
		}
	}

	/** Neither those he leaves nor those who free him can put an end to it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return free && super.isPushable();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("free", free);
		output.store("way", BlockPos.CODEC.listOf(), way);
		output.putInt("next", next);
		output.putInt("since", walked);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		free = input.getBooleanOr("free", false);
		way = input.read("way", BlockPos.CODEC.listOf()).orElse(List.of());
		next = input.getIntOr("next", 0);
		walked = input.getIntOr("since", 0);
		if (!free) act(DAZED);
	}
}
