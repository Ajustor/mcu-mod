package com.mcumod.compat.create;

import com.mcumod.McuMod;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.JarvisDeviceBlock;
import com.mcumod.phases.stark.jarvis.JarvisRelayBlockEntity;
import com.mcumod.phases.stark.jarvis.RelayOutput;
import com.mcumod.phases.stark.jarvis.RelayOutputs;
import com.mcumod.phases.stark.power.CableNetworks;
import com.zurrtum.create.AllItems;
import com.zurrtum.create.Create;
import com.zurrtum.create.catnip.data.Couple;
import com.zurrtum.create.content.redstone.link.IRedstoneLinkable;
import com.zurrtum.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A relay that also transmits on the frequency of a redstone link. It is set as a link is: the item in the hand goes to the half that is
 * clicked and stays in the hand, an empty hand clears that half. Without any item it transmits nothing, as all links nobody has set would hear it.
 */
final class RelayLink implements RelayOutput {

	/** What it is saved under. */
	static final Identifier ID = McuMod.id("redstone_link");

	/** Where a relay transmits, and on what: never changes once it is on the network of Create, which finds it by its frequency. */
	private record Spot(ServerLevel level, BlockPos relay, Couple<Frequency> frequency) {
	}

	/** What a player is clicking right now. */
	private record Click(UUID player, BlockPos relay, Vec3 at) {
	}

	private static Click click;

	private final Transmitter<Spot, Link> transmitter = new Transmitter<>(new Air());
	private Frequency first = Frequency.EMPTY, last = Frequency.EMPTY;

	static void register() {
		RelayOutputs.register(ID, RelayLink::new);
		// The game of the player has to know that nothing is put down against the relay, and the relay does not say where it was clicked.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			BlockPos at = hit.getBlockPos();
			if (!level.getBlockState(at).is(StarkBlocks.JARVIS_RELAY) || !sets(player, player.getItemInHand(hand))) return InteractionResult.PASS;
			if (level.isClientSide()) return InteractionResult.SUCCESS;
			if (player instanceof ServerPlayer who) click = new Click(who.getUUID(), at.immutable(), hit.getLocation());
			return InteractionResult.PASS;
		});
	}

	/** As for a link: crouching with something in a hand puts it down, and the tools of Create keep their own use. */
	private static boolean sets(Player player, ItemStack held) {
		if (player.isSpectator() || !player.mayBuild() || held.is(AllItems.WRENCH) || held.is(AllItems.LINKED_CONTROLLER)) return false;
		return !player.isSecondaryUseActive() || player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
	}

	// ------------------------------------------------------------------------------------------------ on the air

	private Spot spot(ServerLevel level, BlockPos relay) {
		return first == Frequency.EMPTY && last == Frequency.EMPTY ? null : new Spot(level, relay.immutable(), Couple.create(first, last));
	}

	@Override
	public void emit(ServerLevel level, BlockPos relay, int strength) {
		transmitter.emit(spot(level, relay), strength);
	}

	@Override
	public void gone(ServerLevel level, BlockPos relay) {
		transmitter.leave();
	}

	/** The network of Create. */
	private final class Air implements Transmitter.Network<Spot, Link> {

		@Override
		public Link join(Spot spot, int strength) {
			Link link = new Link(spot, strength);
			Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(spot.level, link);
			return link;
		}

		/** Added again, which changes nothing if it is there: Create drops those whose land it once found asleep. */
		@Override
		public void change(Spot spot, Link link, int strength) {
			link.strength = strength;
			Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(spot.level, link);
		}

		@Override
		public void leave(Spot spot, Link link) {
			Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(spot.level, link);
		}
	}

	private final class Link implements IRedstoneLinkable {

		private final Spot spot;
		private int strength;

		private Link(Spot spot, int strength) {
			this.spot = spot;
			this.strength = strength;
		}

		@Override
		public int getTransmittedStrength() {
			return strength;
		}

		@Override
		public void setReceivedStrength(int received) {
		}

		@Override
		public boolean isListening() {
			return false;
		}

		/** Asked by any other link, whenever it changes: loads nothing. */
		@Override
		public boolean isAlive() {
			return CableNetworks.isThere(spot.level, spot.relay) && spot.level.getBlockEntity(spot.relay) instanceof JarvisRelayBlockEntity relay && !relay.isRemoved()
					&& relay.output(ID) == RelayLink.this;
		}

		@Override
		public Couple<Frequency> getNetworkKey() {
			return spot.frequency;
		}

		@Override
		public BlockPos getLocation() {
			return spot.relay;
		}
	}

	// ------------------------------------------------------------------------------------------------ by hand

	@Override
	public boolean click(ServerPlayer player, BlockPos relay, ItemStack held) {
		Click now = click;
		click = null;
		if (now == null || !now.player.equals(player.getUUID()) || !now.relay.equals(relay) || !sets(player, held)) return false;
		if (!player.isSecondaryUseActive()) set(player.level(), relay, isUpper(player.level().getBlockState(relay), now.at.subtract(Vec3.atCenterOf(relay))), held);
		player.sendOverlayMessage(words());
		return true;
	}

	/** Which half of it that is, from its middle. On the floor and on the ceiling, its model lies with its top to the south and to the north. */
	private static boolean isUpper(BlockState state, Vec3 at) {
		return switch (state.getValue(JarvisDeviceBlock.FACING)) {
			case Direction.UP -> at.z >= 0;
			case Direction.DOWN -> at.z <= 0;
			default -> at.y >= 0;
		};
	}

	/** Off the frequency it had at once; the relay has it transmit on the new one. */
	private void set(ServerLevel level, BlockPos relay, boolean upper, ItemStack held) {
		if (ItemStack.isSameItemSameComponents(held, (upper ? first : last).getStack())) return;
		transmitter.leave();
		Frequency to = Frequency.of(held.copyWithCount(1));
		if (upper) first = to;
		else last = to;
		level.playSound(null, relay, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.25f, 0.1f);
	}

	private Component words() {
		return first == Frequency.EMPTY && last == Frequency.EMPTY ? Component.translatable("message.mcu.relay_link.none") : Component.translatable("message.mcu.relay_link.set", name(first), name(last));
	}

	private static Component name(Frequency half) {
		return half == Frequency.EMPTY ? Component.translatable("message.mcu.relay_link.empty") : half.getStack().getHoverName();
	}

	// ------------------------------------------------------------------------------------------------ saved

	@Override
	public void load(ValueInput in) {
		first = read(in, "first");
		last = read(in, "last");
		if (transmitter.spot() instanceof Spot now) emit(now.level, now.relay, transmitter.strength()); // changed by a command
	}

	private static Frequency read(ValueInput in, String half) {
		return in.read(half, ItemStack.CODEC).map(Frequency::of).orElse(Frequency.EMPTY);
	}

	@Override
	public void save(ValueOutput out) {
		if (first != Frequency.EMPTY) out.store("first", ItemStack.CODEC, first.getStack());
		if (last != Frequency.EMPTY) out.store("last", ItemStack.CODEC, last.getStack());
	}
}
