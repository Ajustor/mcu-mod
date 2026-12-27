package com.mcumod.phases.dormammu;

import com.mcumod.McuMod;
import com.mcumod.phases.dormammu.dark.DarkBlocks;
import com.mcumod.phases.dormammu.dark.DarkDimension;
import com.mcumod.phases.dormammu.entity.DormammuEntities;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;

/** The fourth act beyond its story, on the side of the Sanctum: the breaches, Kaecilius, the Dark Dimension, and who lives there. */
public final class DormammuModule {

	/** On a level: the breach one sees. Sent to everybody there. Never saved, the breach puts it back. */
	public static final AttachmentType<BreachView> BREACH_VIEW = AttachmentRegistry.create(McuMod.id("breach_view"),
			b -> b.syncWith(BreachView.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On a level: the breach that is open there. Saved, server-only. */
	public static final AttachmentType<BreachState> BREACH = AttachmentRegistry.create(McuMod.id("breach"), b -> b.persistent(BreachState.CODEC));

	/** On a level: when the last one closed. Saved, server-only. */
	public static final AttachmentType<Long> LAST_BREACH = AttachmentRegistry.create(McuMod.id("last_breach"), b -> b.persistent(Codec.LONG));

	/** On the Dark Dimension: what one sees of him. Sent to everybody there. Never saved, the loop puts it back. */
	public static final AttachmentType<LoopView> LOOP_VIEW = AttachmentRegistry.create(McuMod.id("time_loop_view"),
			b -> b.syncWith(LoopView.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** On the Dark Dimension: the loop he is caught in. Saved, server-only. */
	public static final AttachmentType<LoopState> LOOP = AttachmentRegistry.create(McuMod.id("time_loop"), b -> b.persistent(LoopState.CODEC));

	/** On a player: where to take them back to. Saved, server-only. */
	public static final AttachmentType<DarkGuest> GUEST = AttachmentRegistry.create(McuMod.id("dark_guest"), b -> b.persistent(DarkGuest.CODEC).copyOnDeath());

	/** On a player: a shard of the Eye follows them, for as long as the loop needs it. Sent to everybody; never saved, never an object. */
	public static final AttachmentType<Boolean> SHARD = AttachmentRegistry.create(McuMod.id("eye_shard"),
			b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** On a player: the short loop of the book, while it goes on. Sent to everybody; never saved. */
	public static final AttachmentType<ShortLoop> SHORT_LOOP = AttachmentRegistry.create(McuMod.id("short_loop"),
			b -> b.syncWith(ShortLoop.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private DormammuModule() {
	}

	public static void register() {
		DarkBlocks.bootstrap();
		DormammuItems.bootstrap();
		DormammuEntities.bootstrap();
		DarkDimension.register();
		Breaches.register();
		TimeLoop.register();
		BookPowers.register();
	}
}
