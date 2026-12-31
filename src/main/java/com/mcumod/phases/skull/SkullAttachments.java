package com.mcumod.phases.skull;

import com.mcumod.McuMod;
import com.mcumod.phases.skull.SkullPathRules.Charge;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/** What is going on with a player of the flawed serum. Only the mask outlives a death or is saved. */
public final class SkullAttachments {

	/** A volley that is not over: bolts left, and when the next one goes. */
	record Salvo(int left, long next) {
	}

	/** Circles on the ground, and when they burst. */
	record Marks(List<Vec3> at, long when, float damage) {
	}

	/** An order being followed: until when, and the number of whoever it is about, -1 for nobody. */
	record Order(long until, int target) {
	}

	/** Where the ray goes, and how far. */
	public record Ray(Vec3 way, float length) {
		static final StreamCodec<ByteBuf, Ray> STREAM_CODEC = StreamCodec.composite(Vec3.STREAM_CODEC, Ray::way, ByteBufCodecs.FLOAT, Ray::length, Ray::new);
	}

	private static final StreamCodec<ByteBuf, Charge> CHARGE = StreamCodec.composite(ByteBufCodecs.VAR_INT, Charge::count, ByteBufCodecs.VAR_LONG, Charge::last, Charge::new);

	/** On whoever has the flawed serum, for everybody to know: whether their red face shows. Follows from the rest, see {@link RedFace}. */
	public static final AttachmentType<Boolean> FACE = AttachmentRegistry.create(McuMod.id("red_face"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));
	/** They would rather wear the face they had. */
	static final AttachmentType<Boolean> MASKED = AttachmentRegistry.create(McuMod.id("red_face_masked"), b -> b.persistent(Codec.BOOL).copyOnDeath());
	public static final AttachmentType<Ray> RAY = AttachmentRegistry.create(McuMod.id("skull_ray"), b -> b.syncWith(Ray.STREAM_CODEC, AttachmentSyncPredicate.all()));
	public static final AttachmentType<Charge> CHARGES = AttachmentRegistry.create(McuMod.id("skull_charges"), b -> b.syncWith(CHARGE, AttachmentSyncPredicate.targetOnly()));
	static final AttachmentType<Salvo> SALVO = AttachmentRegistry.create(McuMod.id("skull_salvo"));
	static final AttachmentType<Marks> MARKS = AttachmentRegistry.create(McuMod.id("skull_marks"));
	static final AttachmentType<Order> ORDER = AttachmentRegistry.create(McuMod.id("skull_order"));

	private SkullAttachments() {
	}

	static void bootstrap() {
	}
}
