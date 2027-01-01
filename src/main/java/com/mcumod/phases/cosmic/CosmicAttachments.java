package com.mcumod.phases.cosmic;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

final class CosmicAttachments {

	/** Until when the star burns, in the time of the game. Everybody sees it; not saved. */
	static final AttachmentType<Long> BURNS = AttachmentRegistry.create(McuMod.id("cosmic_burns"), b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	private CosmicAttachments() {
	}

	static void bootstrap() {
	}
}
