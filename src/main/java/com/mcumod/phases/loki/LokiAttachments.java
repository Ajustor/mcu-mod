package com.mcumod.phases.loki;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** What the others have to see. None of it is saved, nor outlives a death: whoever comes back is only themselves. */
public final class LokiAttachments {

	/** Unseen until that time of the game. The one thing that says so: being hidden from the eyes follows from it. */
	public static final AttachmentType<Long> VANISHED = AttachmentRegistry.create(McuMod.id("loki_vanished"), b -> b.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));
	public static final AttachmentType<Face> FACE = AttachmentRegistry.create(McuMod.id("loki_face"), b -> b.syncWith(Face.STREAM_CODEC, AttachmentSyncPredicate.all()));
	/** On a double: it is coming, or leaving. */
	public static final AttachmentType<Ripple> RIPPLE = AttachmentRegistry.create(McuMod.id("loki_ripple"), b -> b.syncWith(Ripple.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private LokiAttachments() {
	}

	static void bootstrap() {
	}
}
