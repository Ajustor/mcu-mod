package com.mcumod.phases.invasion;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/** The invasion of New York: the machine, the hole in the sky, those who come out of it. */
public final class InvasionModule {

	/** On a level: the hole in its sky. Sent to everybody there, near or not. Never saved, the invasion puts it back. */
	public static final AttachmentType<SkyHole> SKY_HOLE = AttachmentRegistry.create(McuMod.id("sky_hole"),
			b -> b.syncWith(SkyHole.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On a level: the invasion that goes on there. Saved, server-only. */
	public static final AttachmentType<InvasionState> INVASION = AttachmentRegistry.create(McuMod.id("invasion"), b -> b.persistent(InvasionState.CODEC));

	/** On a level: when the last one ended. Saved, server-only. */
	public static final AttachmentType<Long> LAST_INVASION = AttachmentRegistry.create(McuMod.id("last_invasion"), b -> b.persistent(Codec.LONG));

	private InvasionModule() {
	}

	public static void register() {
		InvasionItems.bootstrap();
		InvasionBlocks.bootstrap();
		InvasionEntities.bootstrap();
		Invasions.register();
	}
}
