package com.mcumod.phases.phase2.synth;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import java.util.Comparator;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What sends a mind into a synthetic body. The first journey tunes it to whoever made it: from then on it is theirs alone, and may be worn. */
public final class NeuralLink {

	/** Whose mind it knows. */
	public static final DataComponentType<UUID> TUNED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, McuMod.id("neural_link_owner"),
			DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC).build());
	/** Worn: into the body one looks at. */
	public static final AbilityId TRANSFER = AbilityId.mcu("mind_transfer");
	private static final double REACH = 6;

	private NeuralLink() {
	}

	public static boolean isTunedTo(ItemStack link, Player player) {
		return player.getUUID().equals(link.get(TUNED));
	}

	/** Known by both sides. */
	public static boolean isWorn(Player player) {
		return !Gear.find(player, stack -> stack.is(Phase2Items.NEURAL_LINK) && isTunedTo(stack, player)).isEmpty();
	}

	/** With the link in their hand. */
	static void enter(ServerPlayer player, ItemStack link, Synthezoid synth) {
		if (knowsSomebodyElse(player, link) || !SynthMind.enter(player, synth)) return;
		tune(player, link);
	}

	/** The same into the one who lies in a cradle. */
	static void enter(ServerPlayer player, ItemStack link, ServerLevel level, BlockPos foot) {
		if (knowsSomebodyElse(player, link) || !CradleBlock.inhabit(level, foot, player)) return;
		tune(player, link);
	}

	private static boolean knowsSomebodyElse(ServerPlayer player, ItemStack link) {
		if (!link.has(TUNED) || isTunedTo(link, player)) return false;
		player.sendOverlayMessage(Component.translatable("message.mcu.link_not_yours"));
		return true;
	}

	private static void tune(ServerPlayer player, ItemStack link) {
		if (link.has(TUNED)) return;
		link.set(TUNED, player.getUUID());
		player.sendSystemMessage(Component.translatable("message.mcu.link_tuned"));
	}

	/** The nearest of their own bodies on the way there. What aims a blow passes over them: one does not strike one's own. */
	private static Synthezoid lookedAt(ServerPlayer player, ServerLevel level, Vec3 end) {
		Vec3 eye = player.getEyePosition();
		return level.getEntitiesOfClass(Synthezoid.class, new AABB(eye, end).inflate(1), synth -> {
			AABB box = synth.getBoundingBox().inflate(0.3);
			return synth.isAlive() && synth.kind() != Synthezoid.DRONE && synth.belongsTo(player) && (box.contains(eye) || box.clip(eye, end).isPresent());
		}).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	static final class Transfer extends PlayerAbility {
		Transfer() {
			super(TRANSFER, null, AbilityCost.free(20));
		}

		@Override
		protected boolean canUse(Player player) {
			return isWorn(player) || SyntheticBody.is(player);
		}

		@Override
		protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
			Vec3 end = Combat.lookEnd(player, REACH);
			Synthezoid body = lookedAt(player, level, end);
			if (body != null) return SynthMind.enter(player, body);
			// A little further: the end lies on the face of the block.
			BlockPos at = BlockPos.containing(end.add(player.getLookAngle().scale(0.05))), foot = CradleBlock.ready(level, at);
			if (foot != null) {
				// No click came before this one: whoever guards that land is asked all the same.
				BlockHitResult hit = new BlockHitResult(end, player.getDirection().getOpposite(), at, false);
				if (UseBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS) return CradleBlock.inhabit(level, foot, player);
				player.sendOverlayMessage(Component.translatable("message.mcu.cradle_guarded"));
				return false;
			}
			// The link reaches them from anywhere, awake or empty; so does whoever is in one of them.
			if (SyntheticBody.is(player) || !SynthBodies.known(player).isEmpty()) {
				SynthBodies.open(player);
				return true;
			}
			player.sendOverlayMessage(Component.translatable("message.mcu.link_nobody"));
			return false;
		}
	}
}
