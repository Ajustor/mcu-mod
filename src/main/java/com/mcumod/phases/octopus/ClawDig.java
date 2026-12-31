package com.mcumod.phases.octopus;

import com.mcumod.McuMod;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.mixin.octopus.DiggingAccessor;
import com.mcumod.phases.octopus.ArmTasks.Job;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * While its wearer digs a block, whatever claw is free digs with them. It is always the player who breaks it, in the game's own way: only how fast,
 * and what bare hands are good for, change. So whatever keeps a block from them keeps it from the claws.
 */
public final class ClawDig {

	/** How many claws would dig with them now. Their own game has to know: it says how far a block is gone. */
	private static final AttachmentType<Integer> CLAWS = AttachmentRegistry.create(McuMod.id("digging_claws"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** What each adds to a tool. */
	private static final float FASTER = 0.2f;
	/** Ticks between two blows of a claw, from one claw to the next, and after the last block for them to be done with it. */
	private static final int RHYTHM = 13, APART = 4, LINGERS = 8;
	/** Bare hands with claws: the one of these that suits the block. */
	private static final List<Item> IRON = List.of(Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE);
	/** Next to the block one digs, as long as it does not take much longer. */
	private static final float AS_HARD = 0.45f;
	private static final int[] ALL = {0, 2, 1, 3};

	/** The blocks around one that was dug are not dug around in turn. */
	private static boolean wide;

	private ClawDig() {
	}

	static void register() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (player instanceof ServerPlayer digger && !wide) dug(digger, pos, state);
		});
	}

	// ------------------------------------------------------------------------------------------------ what digging is worth, on both sides

	private static int claws(Player player) {
		return player.getAttachedOrElse(CLAWS, 0);
	}

	/** What they hold is of no use there: as good as nothing. */
	private static boolean isBare(ItemStack held, BlockState state) {
		return !held.has(DataComponents.TOOL) || held.getDestroySpeed(state) <= 1f && !held.isCorrectToolForDrops(state);
	}

	private static float iron(BlockState state) {
		float best = 1f;
		for (Item tool : IRON) best = Math.max(best, tool.getDefaultInstance().getDestroySpeed(state));
		return best;
	}

	/** @param speed what it is without them */
	public static float speed(Player player, BlockState state, float speed) {
		int claws = claws(player);
		if (claws <= 0) return speed;
		if (ArmsLift.isLifted(player) && !player.onGround()) speed *= 5; // the game takes them for somebody who falls
		return speed * (isBare(player.getInventory().getSelectedItem(), state) ? iron(state) : 1f + FASTER * claws);
	}

	/** Whether claws get something out of it when what they hold does not. */
	public static boolean harvests(Player player, BlockState state) {
		if (claws(player) <= 0 || !isBare(player.getInventory().getSelectedItem(), state)) return false;
		for (Item tool : IRON) if (tool.getDefaultInstance().isCorrectToolForDrops(state)) return true;
		return false;
	}

	// ------------------------------------------------------------------------------------------------ the claws

	/** Their own game hears how many there are. */
	static void tell(Rig rig, boolean ready) {
		ServerPlayer player = rig.player;
		int claws = ready && !player.isCreative() ? rig.tasks.available(Job.DIG, rig.now()) : 0;
		if (claws != claws(player)) player.setAttached(CLAWS, claws);
	}

	/** The arms are off. */
	static void forget(ServerPlayer player) {
		player.removeAttached(CLAWS);
	}

	static void tick(Rig rig, long now) {
		ServerPlayer player = rig.player;
		DiggingAccessor digging = (DiggingAccessor) player.gameMode;
		if (digging.mcu$digs() && !player.isCreative()) {
			if (now >= rig.digs) for (int i = 0; i < ALL.length; i++) rig.picks[ALL[i]] = now + (long) i * APART;
			rig.digs = now + LINGERS;
			while (rig.tasks.take(Job.DIG, now, rig.digs, ALL) != ArmTasks.NONE) ;
			Vec3 at = face(digging.mcu$at(), digging.mcu$side());
			for (int i = 0; i < ArmChain.ARMS; i++) {
				if (rig.tasks.job(i) != Job.DIG) continue;
				rig.tasks.extend(i, rig.digs);
				if (now < rig.picks[i]) continue;
				rig.picks[i] = now + RHYTHM;
				OctopusArms.strike(player, i, at.add(aside(player), aside(player), aside(player)));
			}
		}
	}

	private static double aside(ServerPlayer player) {
		return (player.getRandom().nextDouble() - 0.5) * 0.5;
	}

	private static Vec3 face(BlockPos pos, Direction side) {
		Vec3 middle = Vec3.atCenterOf(pos);
		return side == null ? middle : middle.add(side.getUnitVec3().scale(0.45));
	}

	/** One is gone, by their hand. */
	private static void dug(ServerPlayer player, BlockPos pos, BlockState state) {
		Rig rig = OctopusPowers.of(player);
		if (rig == null || !rig.active || claws(player) <= 0 || player.isCreative() || !OctopusPowers.pay(rig, ArmsCost.DIG)) return;
		if (HeroPowers.rank(player, Octopus.ENGINEER) == 0 || player.isShiftKeyDown()) return;
		float once = state.getDestroyProgress(player, rig.level, pos);
		if (once <= 0) return;
		Direction side = ((DiggingAccessor) player.gameMode).mcu$side();
		if (side == null) side = Direction.getApproximateNearest(player.getLookAngle());
		Direction.Axis across = side.getAxis();
		wide = true;
		try {
			for (BlockPos next : BlockPos.betweenClosed(pos.offset(across == Direction.Axis.X ? 0 : -1, across == Direction.Axis.Y ? 0 : -1, across == Direction.Axis.Z ? 0 : -1),
					pos.offset(across == Direction.Axis.X ? 0 : 1, across == Direction.Axis.Y ? 0 : 1, across == Direction.Axis.Z ? 0 : 1))) {
				if (!next.equals(pos) && isAlike(player, rig, next, once) && !beside(player, rig, next.immutable())) break;
			}
		} finally {
			wide = false;
		}
	}

	/** Theirs to break, not much harder than what they chose, and not something that holds or does something. */
	private static boolean isAlike(ServerPlayer player, Rig rig, BlockPos pos, float once) {
		BlockState state = rig.level.getBlockState(pos);
		if (state.isAir() || state.hasBlockEntity() || !rig.level.mayInteract(player, pos)) return false;
		return state.getDestroyProgress(player, rig.level, pos) >= once * AS_HARD;
	}

	/** Broken by the player themselves: with their tool, with their rights, and with its drops. False once there is no energy for more. */
	private static boolean beside(ServerPlayer player, Rig rig, BlockPos pos) {
		if (!OctopusPowers.pay(rig, ArmsCost.DIG)) return false;
		BlockState state = rig.level.getBlockState(pos);
		if (player.gameMode.destroyBlock(pos)) rig.level.levelEvent(player, net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, pos, net.minecraft.world.level.block.Block.getId(state));
		return true;
	}
}
