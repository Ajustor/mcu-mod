package com.mcumod.phases.symbiote;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** What is known of a symbiote: the bond is saved and stays after death, the rest is for the screens. */
public final class SymbioteAttachments {

	static final AttachmentType<SymbioteBond> BOND = AttachmentRegistry.create(McuMod.id("symbiote"), b -> b.persistent(SymbioteBond.CODEC).copyOnDeath());
	/** It is over its host now. */
	public static final AttachmentType<Boolean> COVERS = AttachmentRegistry.create(McuMod.id("symbiote_covers"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** How full it is, in percent: for its host only. Absent without one. */
	public static final AttachmentType<Integer> FOOD = AttachmentRegistry.create(McuMod.id("symbiote_food"), b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	private SymbioteAttachments() {
	}

	static void bootstrap() {
	}
}
