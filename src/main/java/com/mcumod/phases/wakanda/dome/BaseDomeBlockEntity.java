package com.mcumod.phases.wakanda.dome;

import com.mcumod.core.energy.DomeGround;
import com.mcumod.core.energy.DomeGrounds;
import com.mcumod.core.energy.EnergyDome;
import com.mcumod.core.energy.EnergyDomes;
import com.mcumod.core.energy.EnergyReserve;
import com.mcumod.core.energy.GroundSurvey;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.wakanda.dome.BaseDomeRules.Friend;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * What a generator knows: whose it is, who else may use it, how wide its dome is, and the reactor in it. The dome itself is kept with the
 * level ({@link EnergyDomes}): it stands while this place is not loaded, and while its owner is away.
 */
public class BaseDomeBlockEntity extends BlockEntity {

	public static final Codec<Friend> FRIEND = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(Friend::id), Codec.STRING.fieldOf("name").forGetter(Friend::name)).apply(i, Friend::new));
	/** Nobody's. */
	private static final UUID NOBODY = new UUID(0, 0);
	private static final int ROUND = 40;
	/** The land is looked at each time it is switched on: a signal that flickers waits that long. */
	private static final int CALM = 20;

	private UUID owner = NOBODY;
	private String ownerName = "";
	private List<Friend> friends = List.of();
	private int radius = BaseDomeRules.USUAL;
	/** What was asked of it; there is a dome when there is a reactor as well. */
	private boolean on = true;
	private ItemStack reactor = ItemStack.EMPTY;
	/** What makes a full reactor hold half as much again. */
	private ItemStack amplifier = ItemStack.EMPTY;
	/** While there is no reactor: how much of its strength is left, and whether it had fallen. Below 0 when the dome itself knows. */
	private float left = BaseDomeRules.FIRST;
	private boolean fallen;
	/** When it was last switched, or its radius changed. */
	private long asked = -100;
	/** Whether those it belongs to let signals switch it: a stranger who walks in may always put a torch beside it. */
	private boolean redstone;
	/** Whether a signal reached it when it last listened; whether it has to listen again. */
	private boolean signal, listening = true;

	public BaseDomeBlockEntity(BlockPos pos, BlockState state) {
		super(BaseDomes.ENTITY, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ whose it is

	public UUID owner() {
		return owner;
	}

	void belongTo(Player player) {
		owner = player.getUUID();
		ownerName = player.getPlainTextName();
		changed();
		if (level instanceof ServerLevel here) BaseDomes.keep(here, worldPosition, owner);
	}

	/** Put there by a command, it is anybody's until somebody uses it. */
	private boolean isAnybodys() {
		return owner.equals(NOBODY);
	}

	public boolean mayUse(Player player) {
		return isAnybodys() || BaseDomeRules.mayUse(owner, friends, player.getUUID(), BaseDomes.isOperator(player));
	}

	private boolean mayManage(Player player) {
		return BaseDomeRules.mayManage(owner, player.getUUID(), BaseDomes.isOperator(player));
	}

	/** Tells whoever may not. @return whether they may */
	private boolean lets(ServerPlayer player) {
		if (isAnybodys()) belongTo(player);
		if (mayUse(player)) return true;
		player.sendOverlayMessage(Component.translatable("message.mcu.base_dome_theirs", ownerName));
		level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.4f, 1.6f);
		return false;
	}

	// ------------------------------------------------------------------------------------------------ the dome

	private ArcReactor source() {
		return reactor.getItem() instanceof ArcReactorItem item ? item.reactor() : null;
	}

	/**
	 * Makes the dome what it should be.
	 *
	 * @param look whether the land around is to be looked at again
	 * @return what is in the way, null if nothing is
	 */
	private Component settle(boolean look) {
		ServerLevel here = (ServerLevel) level;
		long now = here.getGameTime();
		EnergyDome dome = EnergyDomes.of(here, worldPosition);
		boolean stood = dome != null && dome.powered();
		ArcReactor source = source();
		Component refused = on && source != null ? BaseDomes.inTheWay(here, worldPosition, radius) : null;
		if (refused != null) on = false;
		if (source == null) {
			if (dome != null && left < 0) {
				left = dome.reserve().left(dome.rules(), now);
				fallen = !dome.reserve().holds(dome.rules(), now);
			}
			if (stood) raise(here, dome.radius(), dome.ground(), dome.rules(), dome.reserve(), false, now);
		} else {
			EnergyReserve.Rules rules = BaseDomeRules.reserve(source, !amplifier.isEmpty());
			EnergyReserve reserve = left >= 0 || dome == null ? new EnergyReserve(Math.max(left, 0) * rules.capacity(), now, fallen)
					: dome.rules().equals(rules) ? dome.reserve() : dome.rules().recharge() == rules.recharge() ? BaseDomeRules.amplified(dome.reserve(), dome.rules(), rules, now) : BaseDomeRules.moved(dome.reserve(), dome.rules(), rules, now);
			left = -1;
			fallen = false;
			DomeGround ground = DomeGrounds.of(here, worldPosition);
			if (on && (look || !stood || ground == null || ground.radius() != radius)) DomeGrounds.lay(here, worldPosition, ground = GroundSurvey.of(here, Vec3.atCenterOf(worldPosition), radius));
			raise(here, radius, ground == null ? worldPosition.getY() : ground.foot(), rules, reserve, on, dome != null && stood == on ? dome.since() : now);
		}
		if (stood != (on && source != null)) sound(stood ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE, 0.6f);
		if (!isAnybodys()) BaseDomes.keep(here, worldPosition, owner);
		changed();
		return refused;
	}

	private void raise(ServerLevel here, float wide, int foot, EnergyReserve.Rules rules, EnergyReserve reserve, boolean fed, long since) {
		EnergyDome dome = new EnergyDome(worldPosition, Vec3.atCenterOf(worldPosition), wide, wide, foot, EnergyDome.BLUE_VIOLET, rules, reserve, fed, since);
		if (!dome.equals(EnergyDomes.of(here, worldPosition))) EnergyDomes.raise(here, dome);
	}

	/** It may have come down under fire, or a city may have been found next to it. */
	void tick() {
		ServerLevel here = (ServerLevel) level;
		if (redstone && listening) hear(here);
		if ((here.getGameTime() + worldPosition.asLong()) % ROUND != 0) return;
		EnergyDome dome = EnergyDomes.of(here, worldPosition);
		boolean should = on && source() != null;
		if (should && (dome == null || !dome.powered() || BaseDomes.inTheWay(here, worldPosition, radius) != null) || !should && dome != null && dome.powered()) {
			if (settle(false) != null) BaseDomes.tell(here, owner, Component.translatable("message.mcu.base_dome_gave_way", worldPosition.getX(), worldPosition.getZ()));
		}
		show();
	}

	/** Something beside it has changed. */
	void listen() {
		listening = true;
	}

	/** A signal that comes switches it on, one that goes switches it off. As long as it stays the same, the screen has its say. */
	private void hear(ServerLevel here) {
		long now = here.getGameTime();
		if (now >= asked && now - asked < CALM) return;
		listening = false;
		boolean heard = here.hasNeighborSignal(worldPosition);
		if (heard == signal) return;
		signal = heard;
		setChanged();
		if (on == heard) return;
		asked = now;
		on = heard;
		Component refused = settle(heard);
		if (refused != null) BaseDomes.tell(here, owner, refused);
	}

	private void show() {
		EnergyDome dome = EnergyDomes.of(level, worldPosition);
		BlockState state = getBlockState().setValue(BaseDomeBlock.REACTOR, !reactor.isEmpty()).setValue(BaseDomeBlock.ON, dome != null && dome.up(level.getGameTime()));
		if (state != getBlockState()) level.setBlock(worldPosition, state, 3);
	}

	private void changed() {
		setChanged();
		if (level == null || level.isClientSide()) return;
		show();
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
	}

	private void sound(net.minecraft.sounds.SoundEvent sound, float pitch) {
		level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1.2f, pitch);
	}

	// ------------------------------------------------------------------------------------------------ what players do with it

	/** With a reactor in hand: it goes in, and the one that was there comes back. */
	void feed(ServerPlayer player, InteractionHand hand) {
		if (!lets(player)) return;
		ItemStack held = player.getItemInHand(hand);
		if (held.is(reactor.getItem())) {
			open(player);
			return;
		}
		ItemStack before = reactor;
		reactor = held.copyWithCount(1);
		held.consume(1, player);
		if (!before.isEmpty()) player.getInventory().placeItemBackInInventory(before, Prediction.SERVER_ONLY);
		sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.3f);
		Component refused = settle(false);
		player.sendOverlayMessage(refused != null ? refused : Component.translatable(on ? "message.mcu.base_dome_fed" : "message.mcu.base_dome_fed_off"));
	}

	/** With an amplifier in hand: it goes in, if there is none. */
	void amplify(ServerPlayer player, InteractionHand hand) {
		if (!lets(player)) return;
		if (!amplifier.isEmpty()) {
			open(player);
			return;
		}
		ItemStack held = player.getItemInHand(hand);
		change(held.copyWithCount(1));
		held.consume(1, player);
		sound(SoundEvents.AMETHYST_BLOCK_PLACE, 0.8f);
		player.sendOverlayMessage(Component.translatable("message.mcu.base_dome_amplified"));
	}

	/** What it held stays what it was. */
	private void change(ItemStack to) {
		amplifier = to;
		if (left > 0) left = to.isEmpty() ? Math.min(1, left * 1.5f) : left / 1.5f;
		settle(false);
	}

	void open(ServerPlayer player) {
		if (lets(player)) show(player, null);
	}

	private void show(ServerPlayer player, Component notice) {
		ServerPlayNetworking.send(player, new BaseDomePayloads.View(worldPosition, ownerName, mayManage(player), radius, on, redstone, reactor, amplifier, friends, java.util.Optional.ofNullable(notice)));
	}

	/** Whatever the screen says is only a wish: everything is looked at again here. */
	void asked(ServerPlayer player, BaseDomePayloads.Act act, int value, String name) {
		if (!lets(player)) return;
		Component notice = null;
		// The land is looked at for these: not at every tick, whoever asks.
		boolean land = act == BaseDomePayloads.Act.SWITCH || act == BaseDomePayloads.Act.RADIUS;
		long now = level.getGameTime();
		if (land && now >= asked && now - asked < 5) {
			show(player, null);
			return;
		}
		if (land) asked = now;
		switch (act) {
			case SWITCH -> {
				boolean wanted = value != 0;
				if (wanted == on) break;
				on = wanted;
				notice = settle(wanted);
				if (wanted && notice == null && reactor.isEmpty()) notice = Component.translatable("message.mcu.base_dome_no_reactor");
			}
			case RADIUS -> {
				int before = radius, asked = BaseDomeRules.radius(value);
				if (asked == before) break;
				if (on && !reactor.isEmpty()) notice = BaseDomes.inTheWay((ServerLevel) level, worldPosition, asked);
				if (notice != null) break;
				radius = asked;
				settle(true);
			}
			case EJECT -> {
				// 1: what makes it stronger, not what feeds it.
				ItemStack out = value == 1 ? amplifier : reactor;
				if (out.isEmpty()) break;
				if (value == 1) change(ItemStack.EMPTY);
				else {
					reactor = ItemStack.EMPTY;
					settle(false);
				}
				player.getInventory().placeItemBackInInventory(out, Prediction.SERVER_ONLY);
				sound(SoundEvents.IRON_TRAPDOOR_OPEN, 1.3f);
			}
			case REDSTONE -> {
				redstone = value != 0;
				// What is there already is no news: only what changes from now on.
				signal = level.hasNeighborSignal(worldPosition);
				listening = false;
				changed();
			}
			case INVITE -> {
				if (!mayManage(player)) break;
				ServerPlayer friend = player.level().getServer().getPlayerList().getPlayers().stream().filter(p -> p.getPlainTextName().equalsIgnoreCase(name.strip())).findFirst().orElse(null);
				if (friend == null) notice = Component.translatable("message.mcu.base_dome_unknown", name.strip());
				else {
					List<Friend> more = BaseDomeRules.with(owner, friends, new Friend(friend.getUUID(), friend.getPlainTextName()));
					if (more == friends) notice = Component.translatable(friends.size() >= BaseDomeRules.FRIENDS ? "message.mcu.base_dome_full" : "message.mcu.base_dome_known", friend.getPlainTextName());
					friends = more;
					changed();
				}
			}
			case DISMISS -> {
				if (!mayManage(player)) break;
				friends = friends.stream().filter(friend -> !friend.name().equals(name)).toList();
				changed();
			}
		}
		show(player, notice);
	}

	// ------------------------------------------------------------------------------------------------ taken away, saved

	/** Whatever takes it away, its reactor and its amplifier stay, and its dome does not. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (!(level instanceof ServerLevel here)) return;
		ItemStack out = reactor, more = amplifier;
		reactor = amplifier = ItemStack.EMPTY;
		if (!out.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), out);
		if (!more.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), more);
		BaseDomes.gone(here, pos);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(NOBODY);
		ownerName = input.getStringOr("owner_name", "");
		friends = input.read("friends", FRIEND.listOf()).orElse(List.of());
		radius = BaseDomeRules.radius(input.getIntOr("radius", BaseDomeRules.USUAL));
		on = input.getBooleanOr("on", true);
		redstone = input.getBooleanOr("redstone", false);
		signal = input.getBooleanOr("signal", false);
		reactor = input.read("reactor", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		amplifier = input.read("amplifier", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		left = Math.clamp(input.getFloatOr("left", BaseDomeRules.FIRST), -1, 1);
		fallen = input.getBooleanOr("fallen", false);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("owner", UUIDUtil.CODEC, owner);
		output.putString("owner_name", ownerName);
		output.store("friends", FRIEND.listOf(), friends);
		output.putInt("radius", radius);
		output.putBoolean("on", on);
		output.putBoolean("redstone", redstone);
		output.putBoolean("signal", signal);
		if (!reactor.isEmpty()) output.store("reactor", ItemStack.CODEC, reactor);
		if (!amplifier.isEmpty()) output.store("amplifier", ItemStack.CODEC, amplifier);
		output.putFloat("left", left);
		output.putBoolean("fallen", fallen);
	}

	/** Only for the game of each player to know whether they may dig it out. */
	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
