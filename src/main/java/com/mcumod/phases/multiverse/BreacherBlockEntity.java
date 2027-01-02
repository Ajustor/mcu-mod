package com.mcumod.phases.multiverse;

import com.mcumod.phases.phase2.ability.PortalPlaces;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.power.MachineBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A lot of current to open the way, a little to keep it so. Whatever was open closes with the game. */
public class BreacherBlockEntity extends BlockEntity implements MachineBuffer.Owner {

	private final MachineBuffer power = new MachineBuffer(BreacherRules.CAPACITY, this::setChanged);
	private int aim = -1;
	/** Ticks since it began to spin, -1 at rest. */
	private int spins = -1;
	private boolean open;

	public BreacherBlockEntity(BlockPos pos, BlockState state) {
		super(MultiverseModule.BREACHER_ENTITY, pos, state);
	}

	@Override
	public MachineBuffer power() {
		return power;
	}

	public boolean isOpen() {
		return open;
	}

	/** Where it leads, 0 for our universe. */
	public int aim() {
		return BreacherRules.aim(Universes.of(level), aim);
	}

	/** One way for each machine. */
	private UUID owner() {
		return UUID.nameUUIDFromBytes(("breacher " + level.dimension().identifier() + worldPosition.asLong()).getBytes(StandardCharsets.UTF_8));
	}

	void touched(ServerPlayer player) {
		if (!Universes.is(level, Level.OVERWORLD)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.breacher_elsewhere"));
			return;
		}
		if (player.isShiftKeyDown() && !open && spins < 0) {
			aim = BreacherRules.next(Universes.of(level), aim());
			setChanged();
			player.sendOverlayMessage(Component.translatable("message.mcu.breacher_aim", aim() + 1, charge()));
			level.playSound(null, worldPosition, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.7f, 1.1f);
		} else if (open || spins >= 0) {
			close();
		} else if (!BreacherRules.canOpen(power.amount)) {
			player.sendOverlayMessage(Component.translatable("message.mcu.breacher_charges", charge(), StarkPower.percent(BreacherRules.OPENING, BreacherRules.CAPACITY)));
		} else if (!isClear()) {
			player.sendOverlayMessage(Component.translatable("message.mcu.breacher_room"));
		} else {
			spins = 0;
			Universes.ask(level.getServer(), aim());
			player.sendOverlayMessage(Component.translatable("message.mcu.breacher_spins", aim() + 1));
			level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 0.5f);
			show(true);
		}
	}

	private int charge() {
		return StarkPower.percent(power.amount, BreacherRules.CAPACITY);
	}

	private Direction facing() {
		return getBlockState().getValue(BreacherBlock.FACING);
	}

	/** Two steps in front of it, three wide and three high. */
	private BlockPos front() {
		return worldPosition.relative(facing(), 2);
	}

	private boolean isClear() {
		Direction side = facing().getClockWise();
		return BlockPos.betweenClosedStream(front().relative(side, -1), front().relative(side, 1).above(2)).allMatch(pos -> level.getBlockState(pos).getCollisionShape(level, pos).isEmpty());
	}

	void tick() {
		if (spins >= 0) spin((ServerLevel) level);
		else if (open) hold((ServerLevel) level);
	}

	private void spin(ServerLevel here) {
		spins++;
		ServerLevel there = here.getServer().getLevel(Universes.in(Level.OVERWORLD, aim()));
		if (there != null && spins % 20 == 1) PortalPlaces.prepare(there, worldPosition);
		if (spins % 4 == 0) here.sendParticles(ParticleTypes.REVERSE_PORTAL, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
		if (spins < BreacherRules.SPINS) return;
		if (there == null || !PortalPlaces.isLoaded(there, front())) {
			if (spins > BreacherRules.GIVES_UP) fail("message.mcu.breacher_unreachable");
			return;
		}
		BlockPos ground = there.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, front());
		Optional<BlockPos> landing = PortalPlaces.landing(there, ground, facing().toYRot());
		if (landing.isEmpty()) fail("message.mcu.breacher_unreachable");
		else if (!isClear()) fail("message.mcu.breacher_room");
		else if (!BreacherRules.canOpen(power.amount)) fail("message.mcu.breacher_weak");
		else {
			power.use(BreacherRules.OPENING);
			spins = -1;
			open = true;
			SlingPortal.open(owner(), here, front(), facing().toYRot(), there, landing.get(), facing().toYRot());
			SlingPortal.hold(owner());
			here.playSound(null, front(), SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.7f, 1.4f);
			setChanged();
		}
	}

	private void hold(ServerLevel here) {
		if (!SlingPortal.isOpen(owner())) {
			close();
			return;
		}
		if (!power.use(BreacherRules.UPKEEP)) {
			fail("message.mcu.breacher_weak");
			return;
		}
		setChanged();
		if (here.getGameTime() % 60 == 0) here.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.8f, 0.6f);
	}

	private void fail(String why) {
		for (ServerPlayer player : ((ServerLevel) level).players()) {
			if (player.blockPosition().closerThan(worldPosition, 24)) player.sendOverlayMessage(Component.translatable(why));
		}
		close();
	}

	private void close() {
		boolean was = open || spins >= 0;
		spins = -1;
		open = false;
		SlingPortal.close(owner());
		if (was) level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2f, 0.6f);
		show(false);
		setChanged();
	}

	private void show(boolean running) {
		BlockState state = getBlockState();
		if (state.getValue(BreacherBlock.RUNNING) != running && level.getBlockState(worldPosition).is(state.getBlock())) level.setBlock(worldPosition, state.setValue(BreacherBlock.RUNNING, running), 3);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof ServerLevel) SlingPortal.close(owner());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		power.read(input);
		aim = input.getIntOr("aim", -1);
		open = input.getBooleanOr("open", false); // its way is gone: it will see to it
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		power.write(output);
		output.putInt("aim", aim);
		output.putBoolean("open", open || spins >= 0);
	}
}
