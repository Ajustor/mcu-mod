package com.mcumod.phases.chaos;

import com.mcumod.McuMod;
import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlock;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * How one becomes what Wanda is: HYDRA held its prisoners against the sceptre of Loki, and two of them lived. In one of its laboratories, with the
 * Mind Stone in the sceptre, whoever holds on to it until the end has the power; whoever lets go has only been hurt.
 */
public final class Awakening {

	private Awakening() {
	}

	/** Known by both sides: the server says where the sceptre answers. */
	public static boolean mayBegin(Player player, ItemStack sceptre) {
		return sceptre.is(Phase2Items.LOKI_SCEPTER) && player.getAttachedOrElse(ChaosAttachments.CALLED, false);
	}

	/** Every second. */
	static void look(ServerPlayer player) {
		boolean was = player.getAttachedOrElse(ChaosAttachments.CALLED, false);
		boolean is = player.isHolding(Phase2Items.LOKI_SCEPTER) && !player.isSpectator() && !HeroPowers.has(player, ChaosPath.PATH) && !HeroPowers.refuses(player, ChaosPath.PATH) && isInLaboratory(player);
		if (is == was) return;
		if (is) player.setAttached(ChaosAttachments.CALLED, true);
		else player.removeAttached(ChaosAttachments.CALLED);
		if (is) player.sendSystemMessage(Component.translatable("message.mcu.chaos.called"));
	}

	/** Near the machine of one, whether it still works or not: nobody can take it away. */
	private static boolean isInLaboratory(ServerPlayer player) {
		ServerLevel level = player.level();
		int cx = player.chunkPosition().x(), cz = player.chunkPosition().z();
		for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
			LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
			if (chunk == null) continue;
			for (var one : chunk.getBlockEntities().entrySet()) {
				BlockPos at = one.getKey();
				if (one.getValue() instanceof TransmitterBlockEntity && chunk.getBlockState(at).hasProperty(TransmitterBlock.POST) && chunk.getBlockState(at).getValue(TransmitterBlock.POST) == Post.HYDRA_LABORATORY
						&& Math.abs(at.getY() - player.getY()) < 8 && Vec3.atCenterOf(at).distanceTo(player.position()) < ChaosRules.CALLS) return true;
			}
		}
		return false;
	}

	/** @param held ticks they have held on to it. @return whether it goes on */
	public static boolean tick(ServerPlayer player, int held) {
		if (!player.getAttachedOrElse(ChaosAttachments.CALLED, false)) return false;
		ServerLevel level = player.level();
		if (held % ChaosFx.AGAIN == 1) ChaosFx.show(level, ChaosFx.Kind.POURS, player, held / (double) ChaosRules.AWAKENS);
		if (held % 30 == 1) level.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.2f, 0.6f + held / (float) ChaosRules.AWAKENS);
		if (ChaosRules.hurts(held)) {
			player.damageCooldownTime = 0;
			if (!player.isCreative()) player.hurtServer(level, player.damageSources().magic(), ChaosRules.PAIN);
			if (!player.isAlive()) return false;
		}
		if (held < ChaosRules.AWAKENS) return true;
		awaken(player, level);
		return false;
	}

	private static void awaken(ServerPlayer player, ServerLevel level) {
		player.removeAttached(ChaosAttachments.CALLED);
		ChaosFx.show(level, ChaosFx.Kind.AWAKENS, player, ChaosRules.ESCAPES);
		level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.7f);
		Combat.shockwave(player, player.damageSources().indirectMagic(player, player), player.position(), ChaosRules.ESCAPES, 8f, 1.4, e -> { });
		HeroPowers.grantPath(player, ChaosPath.PATH);
		player.sendSystemMessage(Component.translatable("message.mcu.chaos.awake"));
		var advancement = level.getServer().getAdvancements().get(McuMod.id("scarlet_witch"));
		if (advancement != null) player.getAdvancements().award(advancement, "done");
	}
}
