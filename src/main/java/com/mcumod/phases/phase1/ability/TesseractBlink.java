package com.mcumod.phases.phase1.ability;

import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Space Stone, barely tamed: step through space to where you look. Needs the Tesseract in hand. */
public final class TesseractBlink extends PlayerAbility {

	public static final AbilityId ID = AbilityId.mcu("tesseract_blink");
	private static final double RANGE = 32;

	public TesseractBlink() {
		super(ID, null, new AbilityCost(ResourceType.STAMINA, 35f, 0f, 60));
	}

	@Override
	protected boolean canUse(Player player) {
		return SoldierAbilities.handHolding(player, Phase1Blocks.TESSERACT_ITEM) != null;
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		Vec3 from = player.position();
		Vec3 end = Combat.lookEnd(player, RANGE);
		Vec3 back = player.getLookAngle().scale(-0.5);
		AABB box = player.getBoundingBox().move(from.scale(-1));
		// Walk back from the impact until the whole body fits.
		for (int i = 1; i < 16; i++) {
			Vec3 feet = end.add(back.scale(i));
			if (feet.distanceTo(player.getEyePosition()) < 1.5) return false;
			if (!level.noCollision(player, box.move(feet))) continue;
			trail(level, from);
			player.teleportTo(feet.x, feet.y, feet.z);
			player.resetFallDistance();
			trail(level, feet);
			return true;
		}
		return false;
	}

	private static void trail(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 60, 0.3, 0.6, 0.3, 0.15);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.7f);
	}
}
