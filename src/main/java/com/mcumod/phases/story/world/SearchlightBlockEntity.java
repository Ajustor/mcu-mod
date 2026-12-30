package com.mcumod.phases.story.world;

import com.mcumod.phases.loki.BorrowedFace;
import com.mcumod.phases.loki.Face;
import com.mcumod.phases.loki.Vanish;
import com.mcumod.phases.story.Stories;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Sweeps the yard of a base at night. Where it looks only depends on the time of the world, so that what one sees is what it sees, for
 * everybody and without a word between the games; during an alarm it stays on whoever was seen. It looks for nobody when nobody is near.
 */
public class SearchlightBlockEntity extends BlockEntity {

	/** Ticks to go there and back; how far it goes to each side, and from the front. */
	public static final int PERIOD = 640;
	private static final double SIDEWAYS = 13, DEEP = 6;
	private static final int EVERY = 4, CAUGHT = 4;
	private static final double AWAKE = 64, WIDE = 2.1;

	/** What the lamp does in the game of each player, set by the client. */
	public static Consumer<SearchlightBlockEntity> shine = lamp -> {
	};

	/** From here: the transmitter, the middle of what it sweeps, and the two ways it goes over it. */
	private BlockPos radio = BlockPos.ZERO, middle = new BlockPos(0, -10, 10), across = new BlockPos(1, 0, 0), out = new BlockPos(0, 0, 1);
	/** In the world, during an alarm. */
	private BlockPos follows;
	private int caught;
	/** Where the lamp shown points at: it takes a moment to turn. */
	public Vec3 shown;
	public long shownAt;

	public SearchlightBlockEntity(BlockPos pos, BlockState state) {
		super(HydraBlocks.SEARCHLIGHT_ENTITY, pos, state);
	}

	public void sweeps(BlockPos radio, BlockPos middle, BlockPos across, BlockPos out) {
		this.radio = radio;
		this.middle = middle;
		this.across = across;
		this.out = out;
		setChanged();
	}

	public Vec3 head() {
		return new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 1.15, worldPosition.getZ() + 0.5);
	}

	/** What it points at then. */
	public Vec3 aim(long time, float partial) {
		if (follows != null) return Vec3.atCenterOf(follows);
		double turn = ((time % PERIOD) + partial) / PERIOD * 2 * Math.PI, side = Math.sin(turn) * SIDEWAYS, far = Math.sin(turn * 2 - 1.25) * DEEP;
		return Vec3.atCenterOf(worldPosition.offset(middle)).add(across.getX() * side + out.getX() * far, 0, across.getZ() * side + out.getZ() * far);
	}

	/** Where its light ends: on what it points at, or on what is in between. */
	public static Vec3 end(Level level, Vec3 head, Vec3 aim) {
		Vec3 way = aim.subtract(head).normalize();
		return level.clip(new ClipContext(head.add(way.scale(0.9)), head.add(way.scale(aim.distanceTo(head) + 14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty())).getLocation();
	}

	public boolean isLit() {
		return getBlockState().getValue(SearchlightBlock.LIT);
	}

	void follow(BlockPos at) {
		if (java.util.Objects.equals(at, follows)) return;
		follows = at;
		setChanged();
		if (!(level instanceof ServerLevel here)) return;
		here.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		// At once: maybe nobody is near any more, and it would burn all day.
		light(here);
	}

	private boolean light(ServerLevel level) {
		boolean lit = level.isDarkOutside() || follows != null;
		if (lit != isLit()) level.setBlock(worldPosition, getBlockState().setValue(SearchlightBlock.LIT, lit), Block.UPDATE_CLIENTS);
		return lit;
	}

	void watch(ServerLevel level) {
		if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), EVERY) != 0) return;
		Vec3 head = head();
		List<ServerPlayer> near = level.players().stream().filter(player -> player.position().distanceTo(head) < AWAKE).toList();
		if (near.isEmpty()) return;
		boolean lit = light(level);
		BlockPos at = worldPosition.offset(radio);
		if (!lit || !level.isLoaded(at) || !(level.getBlockEntity(at) instanceof TransmitterBlockEntity base)) return;
		Vec3 end = end(level, head, aim(level.getGameTime(), 0));
		ServerPlayer found = near.stream().filter(player -> !player.isCreative() && Stories.takesPart(player) && looksFor(base.post(), player) && !player.isInvisible() && isIn(level, head, end, player)).findFirst().orElse(null);
		if (found == null) {
			caught = 0;
			return;
		}
		if (follows != null) {
			base.alarm().raise(level, found.blockPosition());
			return;
		}
		// A moment to jump back in the dark.
		if (++caught == 1) level.playSound(null, worldPosition, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 2f, 0.7f);
		if (caught < CAUGHT) return;
		caught = 0;
		base.alarm().raise(level, found.blockPosition());
	}

	/** Not one of their own, nor who looks like one, nor who has vanished. */
	private static boolean looksFor(Post post, ServerPlayer player) {
		return post.isHostileTo(player) && !Vanish.is(player) && !(BorrowedFace.of(player) instanceof Face face && face.side().equals(post.side().id()));
	}

	private static boolean isIn(ServerLevel level, Vec3 head, Vec3 end, ServerPlayer player) {
		Vec3 body = player.getBoundingBox().getCenter(), way = end.subtract(head);
		double along = Math.clamp(body.subtract(head).dot(way) / way.lengthSqr(), 0, 1);
		if (body.distanceTo(head.add(way.scale(along))) > 0.5 + WIDE * along) return false;
		return level.clip(new ClipContext(head.add(way.normalize().scale(0.9)), body, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		radio = input.read("radio", BlockPos.CODEC).orElse(radio);
		middle = input.read("middle", BlockPos.CODEC).orElse(middle);
		across = input.read("across", BlockPos.CODEC).orElse(across);
		out = input.read("out", BlockPos.CODEC).orElse(out);
		follows = input.read("follows", BlockPos.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("radio", BlockPos.CODEC, radio);
		output.store("middle", BlockPos.CODEC, middle);
		output.store("across", BlockPos.CODEC, across);
		output.store("out", BlockPos.CODEC, out);
		output.storeNullable("follows", BlockPos.CODEC, follows);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
