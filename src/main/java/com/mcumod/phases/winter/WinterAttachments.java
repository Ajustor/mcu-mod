package com.mcumod.phases.winter;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** What is going on with somebody of the winter serum. Nothing of it is saved. */
public final class WinterAttachments {

	/** On whoever has it, for everybody to know: their left arm is of metal. */
	public static final AttachmentType<Boolean> ARM = AttachmentRegistry.create(McuMod.id("winter_arm"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** Until when that hand is open for what comes at it. */
	public static final AttachmentType<Long> OPEN = AttachmentRegistry.create(McuMod.id("winter_open"), b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	/** Until when they are lost in their own smoke. */
	static final AttachmentType<Long> SMOKE = AttachmentRegistry.create(McuMod.id("winter_smoke"), b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	private WinterAttachments() {
	}

	static void bootstrap() {
	}
}
