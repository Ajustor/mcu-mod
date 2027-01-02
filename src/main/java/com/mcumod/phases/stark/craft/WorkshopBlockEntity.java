package com.mcumod.phases.stark.craft;

import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.craft.CraftMethods.How;
import com.mcumod.phases.stark.craft.CraftPlan.Step;
import com.mcumod.phases.stark.craft.CraftPlan.Way;
import com.mcumod.phases.stark.jarvis.Device;
import com.mcumod.phases.stark.jarvis.DeviceKind;
import com.mcumod.phases.stark.jarvis.JarvisBases;
import com.mcumod.phases.stark.jarvis.JarvisSensorBlockEntity;
import com.mcumod.phases.stark.jarvis.JarvisServerBlockEntity;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One order at a time, a chain of crafts. Nothing is ever kept in here: what is half done is in the chests, or in a machine that is known
 * ({@link MachineLoad}). When something is not where it was to be, the chain is worked out again with what there is now.
 */
public class WorkshopBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	/** Why nothing goes on for the moment. */
	public enum Held {
		NOTHING, CURRENT,
		/** No room for what is made. */
		FULL,
		/** A furnace has nothing to burn. */
		FUEL
	}

	public enum End {
		DONE, LACKS,
		/** A machine gives nothing, or the chain never holds. */
		STUCK
	}

	/** What can be done of it. @param most how many could be made, if not all */
	public record Offer(CraftPlan<Item, How> plan, Map<Item, Long> lacks, int most, int seconds) {
		public boolean isPossible() {
			return lacks.isEmpty();
		}
	}

	@FunctionalInterface
	public interface Ended {
		/** @param lacks for {@link End#LACKS} */
		void ended(WorkshopBlockEntity shop, BlockPos base, End how, Item item, int made, Map<Item, Long> lacks);
	}

	public static final Event<Ended> ENDED = EventFactory.createArrayBacked(Ended.class, all -> (shop, base, how, item, made, lacks) -> {
		for (Ended one : all) one.ended(shop, base, how, item, made, lacks);
	});

	/** Most that is made for one order. */
	public static final int MOST = 9999;
	/** Ticks between two rounds of crafts, and rounds a long chain takes at most: it goes faster rather than longer. */
	private static final int PACE = 4, ROUNDS = 50;
	/** Times the chain is worked out again without anything made. */
	private static final int TRIES = 3;
	private static final List<Item> BURNS = List.of(Items.FURNACE, Items.BLAST_FURNACE, Items.SMOKER);

	private final MachineBuffer power = new MachineBuffer(StarkPower.WORKSHOP_CAPACITY, this::saved);

	/** Null while there is nothing to do. */
	private Item wanted;
	private int total, left;
	private UUID asker = UUIDUtil.uuidFromIntArray(new int[4]);
	private BlockPos base = BlockPos.ZERO;
	/** The server it was last seen plugged into, and whose that was: still theirs while nobody is near that server. Null for none. */
	private BlockPos home;
	private UUID keeper = asker;
	private final List<MachineLoad> loads = new ArrayList<>();

	/** Not saved: worked out again. */
	private List<Step<Item, How>> steps;
	private int at, done, tries;
	private Held held = Held.NOTHING;
	/** What is seen over it. */
	private Item shown = Items.AIR;

	public WorkshopBlockEntity(BlockPos pos, BlockState state) {
		super(StarkBlocks.WORKSHOP_ENTITY, pos, state);
	}

	@Override
	public MachineBuffer power() {
		return power;
	}

	public boolean isBusy() {
		return wanted != null;
	}

	public Item wanted() {
		return wanted;
	}

	public int total() {
		return total;
	}

	public int made() {
		return Math.clamp(total - left, 0, total);
	}

	public Held held() {
		return held;
	}

	public Item shown() {
		return shown;
	}

	// ------------------------------------------------------------------------------------------------ whose it is

	private void settle(ServerLevel here) {
		// Only the absence of its server frees it: a cable may just be out of reach, and nobody takes it over by plugging it into their own.
		if (home != null && CableNetworks.isThere(here, home) && !(here.getBlockEntity(home) instanceof JarvisServerBlockEntity)) {
			home = null;
			saved();
		}
		for (JarvisServerBlockEntity server : JarvisBases.servers(here)) {
			if (server.device(worldPosition) == null || home != null && !server.owner().equals(keeper)) continue;
			if (server.getBlockPos().equals(home) && server.owner().equals(keeper)) return;
			home = server.getBlockPos();
			keeper = server.owner();
			saved();
			return;
		}
	}

	/** Plugged into that base, and not somebody else's whose own server is away. */
	public boolean belongsTo(JarvisServerBlockEntity server) {
		settle((ServerLevel) level);
		return server.getBlockPos().equals(home);
	}

	/** As by voice: in a base, those it obeys; while its server is far away, only whose it is. */
	boolean obeys(ServerPlayer player) {
		ServerLevel here = player.level();
		settle(here);
		if (home == null) return true;
		if (CableNetworks.isThere(here, home) && here.getBlockEntity(home) instanceof JarvisServerBlockEntity server) return server.right(player).mayCommand();
		return keeper.equals(player.getUUID()) || BaseDomes.isOperator(player);
	}

	// ------------------------------------------------------------------------------------------------ what is around it

	/** The chests that touch it. */
	public CraftStock stock(ServerLevel here) {
		return CraftStock.of(stores(here, new HashSet<>()));
	}

	private List<Storage<ItemVariant>> stores(ServerLevel here, Set<BlockPos> seen) {
		List<Storage<ItemVariant>> all = new ArrayList<>();
		for (Direction side : Direction.values()) if (CraftStock.at(here, worldPosition.relative(side), side.getOpposite(), seen) instanceof Storage<ItemVariant> one) all.add(one);
		return all;
	}

	/** Everything a base keeps: what its workshops touch, and what its sensors are on. */
	public static CraftStock all(JarvisServerBlockEntity base) {
		ServerLevel here = (ServerLevel) base.getLevel();
		Set<BlockPos> seen = new HashSet<>();
		List<Storage<ItemVariant>> all = new ArrayList<>();
		for (Device device : base.devices()) {
			if (!device.here() || !CableNetworks.isThere(here, device.pos())) continue;
			BlockEntity there = here.getBlockEntity(device.pos());
			if (there instanceof WorkshopBlockEntity shop) {
				if (shop.belongsTo(base)) all.addAll(shop.stores(here, seen));
			} else if (there instanceof JarvisSensorBlockEntity sensor && CraftStock.at(here, sensor.source(), sensor.front(), seen) instanceof Storage<ItemVariant> one) all.add(one);
		}
		return CraftStock.of(all);
	}

	/** The machines that touch it, and those a sensor of the base is on. */
	private List<BlockPos> machines(ServerLevel here, BlockPos server) {
		Set<BlockPos> all = new LinkedHashSet<>();
		for (Direction side : Direction.values()) all.add(worldPosition.relative(side));
		if (CableNetworks.isThere(here, server) && here.getBlockEntity(server) instanceof JarvisServerBlockEntity jarvis) for (Device device : jarvis.devices()) {
			if (device.kind() == DeviceKind.SENSOR && device.here() && CableNetworks.isThere(here, device.pos()) && here.getBlockEntity(device.pos()) instanceof JarvisSensorBlockEntity sensor) all.add(sensor.source());
		}
		Set<Item> stations = CraftMethods.known(here).stations();
		return all.stream().filter(pos -> CableNetworks.isThere(here, pos) && stations.contains(station(here, pos))).toList();
	}

	private static Item station(ServerLevel here, BlockPos pos) {
		return here.getBlockState(pos).getBlock().asItem();
	}

	private static Item leaves(Item item) {
		return item.getCraftingRemainder() instanceof net.minecraft.world.item.ItemStackTemplate rest ? rest.create().getItem() : null;
	}

	// ------------------------------------------------------------------------------------------------ an order

	/** How that would be made right now; nothing is done yet. */
	public Offer offer(ServerLevel here, ServerPlayer player, BlockPos server, Item item, int count) {
		Map<Item, Long> counts = stock(here).count();
		List<BlockPos> machines = machines(here, server);
		Set<Item> stations = new HashSet<>();
		machines.forEach(pos -> stations.add(station(here, pos)));
		Map<Item, List<Way<Item, How>>> known = CraftMethods.known(here).ways();
		Map<Item, List<Way<Item, How>>> open = new java.util.HashMap<>();
		Function<Item, List<Way<Item, How>>> ways = one -> open.computeIfAbsent(one, key -> known.getOrDefault(key, List.of()).stream()
				.filter(way -> (way.how().isByHand() || stations.contains(way.how().station())) && CraftMethods.isOpen(here, player, way.how().holder())).toList());
		CraftPlan<Item, How> plan = CraftPlan.of(item, count, counts, ways, WorkshopBlockEntity::leaves);
		if (!plan.isPossible()) return new Offer(plan, plan.lacks(), count == 1 ? 0 : CraftPlan.most(item, count, counts, ways, WorkshopBlockEntity::leaves), 0);
		int cooked = plan.steps().stream().filter(step -> !step.way().how().isByHand() && BURNS.contains(step.way().how().station())).mapToInt(Step::times).sum(), byHand = plan.steps().stream().filter(step -> step.way().how().isByHand()).mapToInt(Step::times).sum();
		if (cooked > 0 && machines.stream().filter(pos -> BURNS.contains(station(here, pos))).noneMatch(pos -> MachineLoad.isHot(here, pos))) {
			long fuel = MachineLoad.fuel(counts) - MachineLoad.fuel(plan.taken()), lacks = Math.ceilDiv(cooked, MachineLoad.COOKS) - fuel;
			if (lacks > 0) return new Offer(plan, Map.of(Items.COAL, lacks), 0, 0);
		}
		int ticks = Math.min(ROUNDS, byHand) * PACE;
		for (Item station : stations) {
			int times = plan.steps().stream().filter(step -> station.equals(step.way().how().station())).mapToInt(Step::times).sum();
			ticks += 200 * Math.ceilDiv(times, (int) machines.stream().filter(pos -> station(here, pos) == station).count());
		}
		return new Offer(plan, Map.of(), count, Math.ceilDiv(ticks, 20));
	}

	/** Whether anything makes that, with what it can have around it. */
	public static boolean isKnown(ServerLevel here, Item item) {
		return CraftMethods.known(here).ways().containsKey(item);
	}

	/** @param offer what {@link #offer} just answered for it */
	public void begin(ServerPlayer player, BlockPos server, Item item, int count, Offer offer) {
		wanted = item;
		total = left = count;
		asker = player.getUUID();
		base = server;
		tries = 0;
		follow(offer.plan().steps());
		level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.4f, 1.8f);
		saved();
	}

	/** What is in the machines is still fetched. */
	public void stop() {
		wanted = null;
		steps = null;
		held = Held.NOTHING;
		saved();
	}

	private void follow(List<Step<Item, How>> all) {
		steps = all;
		at = done = 0;
	}

	private void end(End how, Map<Item, Long> lacks) {
		Item item = wanted;
		int made = made();
		stop();
		if (how == End.DONE) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.4f);
		ENDED.invoker().ended(this, base, how, item, made, lacks);
	}

	// ------------------------------------------------------------------------------------------------ at work

	void tick(ServerLevel here) {
		boolean turn = here.getGameTime() % PACE == 0;
		if (here.getGameTime() % 40 == 0) settle(here);
		if (turn && !loads.isEmpty()) fetch(here);
		if (wanted != null) {
			if (!StarkPower.workshopRuns(held != Held.CURRENT, power.amount)) held = Held.CURRENT;
			else {
				if (held == Held.CURRENT) held = Held.NOTHING;
				power.use(StarkPower.WORKSHOP_RATE);
				if (turn) work(here);
				if (here.getGameTime() % 40 == 0) here.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.9f);
			}
			saved();
		}
		show(here);
	}

	private void fetch(ServerLevel here) {
		CraftStock stock = stock(here);
		for (MachineLoad load : List.copyOf(loads)) {
			if (!CableNetworks.isThere(here, load.pos())) continue;
			MachineLoad now = load.fetch(here, stock, PACE);
			loads.remove(load);
			if (now.left() > 0) {
				if (now.since() <= MachineLoad.PATIENCE) loads.add(now);
				else {
					now.empty(here, stock);
					if (wanted != null) tries = TRIES + 1;
				}
			}
			if (now.left() < load.left()) {
				tries = 0;
				if (load.makes() == wanted) left -= load.left() - now.left();
			}
		}
		saved();
	}

	private void work(ServerLevel here) {
		if (tries > TRIES) {
			end(End.STUCK, Map.of());
			return;
		}
		held = Held.NOTHING;
		if (steps == null || at >= steps.size()) {
			if (!loads.isEmpty()) return;
			if (left <= 0) {
				end(End.DONE, Map.of());
				return;
			}
			// Saved and opened again, or something is missing that was there.
			tries++;
			Offer offer = offer(here, here.getServer().getPlayerList().getPlayer(asker), base, wanted, left);
			if (offer.isPossible()) follow(offer.plan().steps());
			else end(End.LACKS, offer.lacks());
			return;
		}
		Step<Item, How> step = steps.get(at);
		if (step.way().how().isByHand()) byHand(here, step);
		else byMachine(here, step);
	}

	private void again() {
		steps = null;
	}

	private void byHand(ServerLevel here, Step<Item, How> step) {
		int all = steps.stream().filter(one -> one.way().how().isByHand()).mapToInt(Step::times).sum();
		CraftStock stock = stock(here);
		for (int i = Math.ceilDiv(all, ROUNDS); i > 0 && done < step.times(); i--) {
			How how = step.way().how();
			List<ItemStack> laid = how.slots().stream().map(need -> need < 0 ? ItemStack.EMPTY : new ItemStack(step.given().get(need))).toList();
			List<ItemStack> made = how.method().make(here, how.holder(), laid);
			if (made.isEmpty() || made.getFirst().isEmpty()) {
				again();
				return;
			}
			try (Transaction transaction = Transaction.openOuter()) {
				for (int need = 0; need < step.given().size(); need++) {
					int count = step.way().needs().get(need).count();
					if (stock.take(ItemVariant.of(step.given().get(need)), count, transaction) == count) continue;
					again();
					return;
				}
				if (!stock.giveAll(made, transaction)) {
					held = Held.FULL;
					return;
				}
				transaction.commit();
			}
			done++;
			tries = 0;
			if (step.way().makes() == wanted) left -= made.getFirst().getCount();
		}
		here.playSound(null, worldPosition, SoundEvents.CRAFTER_CRAFT, SoundSource.BLOCKS, 0.35f, 1.3f);
		if (done >= step.times()) next();
	}

	private void next() {
		at++;
		done = 0;
	}

	private void byMachine(ServerLevel here, Step<Item, How> step) {
		CraftStock stock = stock(here);
		List<BlockPos> all = machines(here, base).stream().filter(pos -> station(here, pos) == step.way().how().station()).toList();
		for (MachineLoad load : loads) if (!MachineLoad.heat(here, load.pos(), stock, load.left())) held = Held.FUEL;
		if (done >= step.times()) {
			if (loads.isEmpty()) next();
			return;
		}
		if (all.isEmpty()) {
			if (loads.isEmpty()) again();
			return;
		}
		List<BlockPos> free = all.stream().filter(pos -> loads.stream().noneMatch(load -> load.pos().equals(pos)) && MachineLoad.isFree(here, pos)).toList();
		List<ItemStack> each = new ArrayList<>();
		for (int need = 0; need < step.given().size(); need++) each.add(new ItemStack(step.given().get(need), step.way().needs().get(need).count()));
		int share = free.isEmpty() ? 0 : Math.ceilDiv(step.times() - done, free.size());
		for (BlockPos pos : free) {
			if (done >= step.times()) break;
			MachineLoad load = MachineLoad.load(here, pos, stock, each, Math.min(share, step.times() - done), step.way().makes(), step.way().count());
			if (load == null) {
				if (loads.isEmpty()) again();
				return;
			}
			loads.add(load);
			done += load.left() / step.way().count();
			MachineLoad.heat(here, pos, stock, load.left());
		}
	}

	private void show(ServerLevel here) {
		Item now = wanted == null ? Items.AIR : steps != null && at < steps.size() ? steps.get(at).way().makes() : wanted;
		boolean working = wanted != null && held == Held.NOTHING;
		if (getBlockState().getValue(WorkshopBlock.WORKING) != working) here.setBlock(worldPosition, getBlockState().setValue(WorkshopBlock.WORKING, working), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		if (now == shown) return;
		shown = now;
		here.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	/** Enough of it to start. */
	boolean hasCurrent() {
		return StarkPower.workshopRuns(held != Held.CURRENT, power.amount);
	}

	// ------------------------------------------------------------------------------------------------ saved, and shown

	private void saved() {
		if (level != null) level.blockEntityChanged(worldPosition);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.putString("shown", BuiltInRegistries.ITEM.getKey(shown).toString());
		return tag;
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		power.write(out);
		out.store("loads", MachineLoad.CODEC.listOf(), List.copyOf(loads));
		if (home != null) {
			out.store("home", BlockPos.CODEC, home);
			out.store("keeper", UUIDUtil.CODEC, keeper);
		}
		if (wanted == null) return;
		out.store("wanted", BuiltInRegistries.ITEM.byNameCodec(), wanted);
		out.putInt("total", total);
		out.putInt("left", left);
		out.store("asker", UUIDUtil.CODEC, asker);
		out.store("base", BlockPos.CODEC, base);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		shown = in.read("shown", BuiltInRegistries.ITEM.byNameCodec()).orElse(Items.AIR);
		if (level != null && level.isClientSide()) return;
		power.read(in);
		loads.clear();
		loads.addAll(in.read("loads", MachineLoad.CODEC.listOf()).orElse(List.of()));
		home = in.read("home", BlockPos.CODEC).orElse(null);
		keeper = in.read("keeper", UUIDUtil.CODEC).orElse(keeper);
		wanted = in.read("wanted", BuiltInRegistries.ITEM.byNameCodec()).orElse(null);
		total = in.getIntOr("total", 0);
		left = in.getIntOr("left", 0);
		asker = in.read("asker", UUIDUtil.CODEC).orElse(asker);
		base = in.read("base", BlockPos.CODEC).orElse(BlockPos.ZERO);
		steps = null;
	}
}
