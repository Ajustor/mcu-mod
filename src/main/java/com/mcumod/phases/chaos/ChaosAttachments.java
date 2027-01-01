package com.mcumod.phases.chaos;

import com.mcumod.McuMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** What the games of the players have to know. None of it is saved. */
public final class ChaosAttachments {

	/** They glide. */
	public static final AttachmentType<Boolean> GLIDES = AttachmentRegistry.create(McuMod.id("chaos_glides"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** The sceptre in their hand answers the machines around: it may be held on to. */
	public static final AttachmentType<Boolean> CALLED = AttachmentRegistry.create(McuMod.id("chaos_called"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));
	/** On a creature: afraid until that time of the game. */
	static final AttachmentType<Long> AFRAID = AttachmentRegistry.create(McuMod.id("chaos_afraid"));

	/** On a creature: it takes those of its own kind for what it fears, until that time of the game. */
	static final AttachmentType<Long> TURNED = AttachmentRegistry.create(McuMod.id("chaos_turned"));

	private ChaosAttachments() {
	}

	static void bootstrap() {
	}
}
