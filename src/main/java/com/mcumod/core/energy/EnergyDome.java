package com.mcumod.core.energy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A dome over a place, as saved with its level and sent to everyone.
 *
 * @param source  what feeds it; there is one dome for one source
 * @param centre  of the sphere it is a part of
 * @param core    how far from the middle, on the ground, things are hidden; 0 when it hides nothing, {@code radius} when it hides all it covers
 * @param colour  of its light
 * @param powered whether its source feeds it
 * @param since   when that last changed
 */
public record EnergyDome(BlockPos source, Vec3 centre, float radius, float core, int ground, int colour, EnergyReserve.Rules rules, EnergyReserve reserve, boolean powered, long since) {

	public static final int BLUE_VIOLET = 0x7E6BFF;
	/** One that never changed. */
	private static final long LONG_AGO = -10000;

	private record Shape(Vec3 centre, float radius, float core, int ground, int colour) {
		static final Codec<Shape> CODEC = RecordCodecBuilder.create(i -> i.group(
				Vec3.CODEC.fieldOf("centre").forGetter(Shape::centre),
				Codec.FLOAT.fieldOf("radius").forGetter(Shape::radius),
				Codec.FLOAT.fieldOf("core").forGetter(Shape::core),
				Codec.INT.fieldOf("ground").forGetter(Shape::ground),
				Codec.INT.fieldOf("colour").forGetter(Shape::colour)).apply(i, Shape::new));
		static final StreamCodec<ByteBuf, Shape> STREAM_CODEC = StreamCodec.composite(Vec3.STREAM_CODEC, Shape::centre, ByteBufCodecs.FLOAT, Shape::radius,
				ByteBufCodecs.FLOAT, Shape::core, ByteBufCodecs.VAR_INT, Shape::ground, ByteBufCodecs.INT, Shape::colour, Shape::new);
	}

	private EnergyDome(BlockPos source, Shape shape, EnergyReserve.Rules rules, EnergyReserve reserve, boolean powered, long since) {
		this(source, shape.centre, shape.radius, shape.core, shape.ground, shape.colour, rules, reserve, powered, since);
	}

	private Shape shape() {
		return new Shape(centre, radius, core, ground, colour);
	}

	public static final Codec<EnergyDome> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("source").forGetter(EnergyDome::source),
			Shape.CODEC.fieldOf("shape").forGetter(EnergyDome::shape),
			EnergyReserve.Rules.CODEC.fieldOf("rules").forGetter(EnergyDome::rules),
			EnergyReserve.CODEC.fieldOf("reserve").forGetter(EnergyDome::reserve),
			Codec.BOOL.fieldOf("powered").forGetter(EnergyDome::powered),
			Codec.LONG.fieldOf("since").forGetter(EnergyDome::since)).apply(i, EnergyDome::new));
	public static final StreamCodec<ByteBuf, List<EnergyDome>> LIST_STREAM = StreamCodec.composite(BlockPos.STREAM_CODEC, EnergyDome::source,
			Shape.STREAM_CODEC, EnergyDome::shape, EnergyReserve.Rules.STREAM_CODEC, EnergyDome::rules, EnergyReserve.STREAM_CODEC, EnergyDome::reserve,
			ByteBufCodecs.BOOL, EnergyDome::powered, ByteBufCodecs.VAR_LONG, EnergyDome::since, EnergyDome::new).apply(ByteBufCodecs.list());

	/**
	 * @param ground height of the ground in the middle: it is seen above it
	 * @param sunk   how far under that ground the middle of the sphere is: the more, the flatter the dome
	 */
	public static EnergyDome over(BlockPos source, Vec3 middle, int ground, float sunk, float radius, float core, int colour, EnergyReserve.Rules rules) {
		return new EnergyDome(source, new Vec3(middle.x, ground - sunk, middle.z), radius, core, ground, colour, rules, EnergyReserve.full(rules, 0), true, LONG_AGO);
	}

	public EnergySphere sphere() {
		return new EnergySphere(centre, radius);
	}

	/** Whether it stops anything. */
	public boolean up(long now) {
		return powered && reserve.holds(rules, now);
	}

	/** Ticks since it last went or came back. */
	public double turned(double now) {
		long broke = reserve.turned(rules, (long) now);
		return now - Math.max(since, broke < 0 ? Long.MIN_VALUE : broke);
	}

	/** Whether it hides all it covers, and shows what is behind ({@link DomeGround}); otherwise only a place in its middle. */
	public boolean whole() {
		return core >= radius;
	}

	/** Whether what is under it cannot be seen from outside. */
	public boolean veils(double now) {
		return core > 0 && EnergyFade.veils(up((long) now), turned(now));
	}

	public EnergyDome struck(long now, float amount) {
		EnergyReserve left = powered ? reserve.struck(rules, now, amount) : reserve;
		return left == reserve ? this : new EnergyDome(source, centre, radius, core, ground, colour, rules, left, powered, since);
	}

	/** Fed again, it starts whole. */
	public EnergyDome power(long now, boolean on) {
		return on == powered ? this : new EnergyDome(source, centre, radius, core, ground, colour, rules, on ? EnergyReserve.full(rules, now) : reserve, on, now);
	}
}
