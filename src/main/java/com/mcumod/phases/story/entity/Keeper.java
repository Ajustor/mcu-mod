package com.mcumod.phases.story.entity;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The old man of the church of Tønsberg. By day he looks after it, at night he keeps to his room; he rings the bell when one gives way to
 * the other, and tells whoever asks where to look, a little more each time.
 */
public class Keeper extends Trooper {

	public static final int LINES = 5;
	private static final int STROKES = 3, BETWEEN = 45, YARD = 13, ROOM = 1;

	private BlockPos bell = BlockPos.ZERO, rope = BlockPos.ZERO, bed = BlockPos.ZERO;
	/** What he last rang for. */
	private boolean day = true;
	private int strokes;
	/** How much each of them has been told. */
	private final Map<UUID, Integer> told = new HashMap<>();

	public Keeper(EntityType<? extends Keeper> type, Level level) {
		super(type, level);
		hold(Items.LANTERN);
		getNavigation().setCanOpenDoors(true);
		// From behind the church, the way to his room goes all around it: he would stop against the wall, and stay there all night.
		getNavigation().setRequiredPathLength(120);
		getNavigation().setMaxVisitedNodesMultiplier(5);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 40);
	}

	/** @param rope where he stands to ring that bell */
	public void lives(BlockPos bell, BlockPos rope, BlockPos bed) {
		this.bell = bell;
		this.rope = rope;
		this.bed = bed;
		setHomeTo(rope, YARD);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		goalSelector.addGoal(2, new Ring());
		goalSelector.addGoal(3, new Back());
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6f, 0.05f));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (tickCount % 20 != 0 || level.isBrightOutside() == day || level.isBrightOutside() == level.isDarkOutside()) return;
		day = !day;
		strokes = STROKES;
		setHomeTo(day ? rope : bed, day ? YARD : ROOM);
	}

	/** To the rope, then three times. */
	private final class Ring extends Goal {
		private int left, wait;

		Ring() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return strokes > 0;
		}

		@Override
		public void start() {
			left = 400;
			wait = 0;
		}

		@Override
		public void stop() {
			act(NONE);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (!(level() instanceof ServerLevel level)) return;
			boolean there = blockPosition().closerThan(rope, 2.3);
			if (!there && left-- > 0) {
				if (left % 20 == 0) getNavigation().moveTo(rope.getX() + 0.5, rope.getY(), rope.getZ() + 0.5, 0.9);
				return;
			}
			getNavigation().stop();
			// No bell any more, or no way to it.
			if (!there || !(level.isLoaded(bell) && level.getBlockState(bell).getBlock() instanceof BellBlock ringing)) {
				strokes = 0;
				return;
			}
			act(SWAY);
			getLookControl().setLookAt(bell.getX() + 0.5, bell.getY(), bell.getZ() + 0.5);
			if (wait-- > 0) return;
			ringing.attemptToRing(level, bell, null);
			wait = BETWEEN;
			strokes--;
		}
	}

	/** To where he belongs at that hour. */
	private final class Back extends Goal {
		Back() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return !isWithinHome() && random.nextInt(20) == 0 && getNavigation().moveTo(getHomePosition().getX() + 0.5, getHomePosition().getY(), getHomePosition().getZ() + 0.5, 0.8);
		}

		@Override
		public boolean canContinueToUse() {
			return !getNavigation().isDone();
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (player instanceof ServerPlayer visitor) {
			int line = told.merge(visitor.getUUID(), 1, Integer::sum) - 1;
			// In the chat, where one finds it again.
			visitor.sendSystemMessage(Component.translatable("chat.type.text", getDisplayName(), Component.translatable("message.mcu.keeper." + line % LINES)));
			getNavigation().stop();
			getLookControl().setLookAt(visitor);
		}
		return InteractionResult.SUCCESS;
	}

	/** Nobody else knows what he knows. */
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
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("bell", BlockPos.CODEC, bell);
		output.store("rope", BlockPos.CODEC, rope);
		output.store("bed", BlockPos.CODEC, bed);
		output.putBoolean("day", day);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		bell = input.read("bell", BlockPos.CODEC).orElse(blockPosition());
		rope = input.read("rope", BlockPos.CODEC).orElse(blockPosition());
		bed = input.read("bed", BlockPos.CODEC).orElse(blockPosition());
		day = input.getBooleanOr("day", true);
	}
}
