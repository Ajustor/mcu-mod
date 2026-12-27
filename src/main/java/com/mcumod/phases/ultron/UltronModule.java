package com.mcumod.phases.ultron;

import com.mcumod.McuMod;
import com.mcumod.phases.ultron.block.UltronBlocks;
import com.mcumod.phases.ultron.entity.UltronEntities;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

/** The third act beyond its story: the drones, their master, and the town that leaves the ground. */
public final class UltronModule {

	/** On a level: the town that rises. Sent to everybody there. Never saved, the uprising puts it back. */
	public static final AttachmentType<Rising> RISING = AttachmentRegistry.create(McuMod.id("rising"),
			b -> b.syncWith(Rising.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On a level: the uprising that goes on there. Saved, server-only. */
	public static final AttachmentType<UprisingState> UPRISING = AttachmentRegistry.create(McuMod.id("uprising"), b -> b.persistent(UprisingState.CODEC));

	/** On a level: when the last one ended. Saved, server-only. */
	public static final AttachmentType<Long> LAST_UPRISING = AttachmentRegistry.create(McuMod.id("last_uprising"), b -> b.persistent(Codec.LONG));

	/** On a player: their suits mend themselves. Saved, server-only. */
	public static final AttachmentType<Boolean> SELF_REPAIR = AttachmentRegistry.create(McuMod.id("self_repair"), b -> b.persistent(Codec.BOOL).copyOnDeath());

	private UltronModule() {
	}

	public static void register() {
		UltronItems.bootstrap();
		UltronBlocks.bootstrap();
		UltronEntities.bootstrap();
		Uprisings.register();
		SelfRepair.register();
	}
}
