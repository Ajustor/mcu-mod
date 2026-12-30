package com.mcumod.phases.phase2.world;

import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.dormammu.entity.Zealot;
import com.mcumod.phases.phase2.stone.MindControl;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * Who may live in the Mirror Dimension: whom people bring, call, breed or build there, and Kaecilius with his own. Nobody is born there by
 * themselves, and nobody is made by what is only a reflection.
 */
final class MirrorLife {

	private MirrorLife() {
	}

	/** Asked for whoever is about to be there. Whoever may not is gone at once, and leaves nothing behind. */
	static boolean allows(Entity entity, ServerLevel level, EntitySpawnReason reason, boolean fromDisk) {
		if (!(entity instanceof Mob mob)) return true;
		boolean based = mob instanceof Trooper one && one.base() != null;
		if (fromDisk ? stays(mob instanceof Enemy, based, isSomebodys(mob)) : arrives(reason, mob instanceof Trooper, based,
				mob instanceof Warden || Reflections.hatches(level, mob.blockPosition()))) return true;
		mob.discard(); // whoever rides it, or carries it, would keep it otherwise
		return false;
	}

	/**
	 * @param reason what the game calls the way it comes, null for whom this mod makes by hand
	 * @param ours one of this mod
	 * @param based sent by the machine of a base
	 * @param reflected made by a block nobody placed there
	 */
	static boolean arrives(EntitySpawnReason reason, boolean ours, boolean based, boolean reflected) {
		if (reason == null) return !based;
		return switch (reason) {
			case DIMENSION_TRAVEL -> true;
			case NATURAL, CHUNK_GENERATION, PATROL, STRUCTURE, REINFORCEMENT -> false;
			case EVENT -> ours && !based;
			case BREEDING, TRIGGERED -> !based && !reflected;
			default -> !based;
		};
	}

	/** Those the mirror kept from the time it made them itself: hostile, or of a base, and nobody's. */
	static boolean stays(boolean hostile, boolean based, boolean somebodys) {
		return somebodys || !hostile && !based;
	}

	/** Those who ride together stay or go together. In a boat or a cart, somebody put them there. */
	private static boolean isSomebodys(Mob mob) {
		Entity root = mob.getRootVehicle();
		return !(root instanceof Mob) || root.getSelfAndPassengers().anyMatch(MirrorLife::isKept);
	}

	/** Their owner and their leash are only found again later: what is written about them has to do. */
	private static boolean isKept(Entity one) {
		return one.hasAttached(McuAttachments.MIRROR_GUEST) || one.hasCustomName() || Zealot.isOne(one)
				|| one instanceof OwnableEntity owned && owned.getOwnerReference() != null
				|| one instanceof Leashable held && held.getLeashData() != null
				|| one instanceof Mob mob && MindControl.masterOf(mob) != null;
	}
}
