package com.mcumod.phases.story.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.contract.ContractRules;
import com.mcumod.phases.contract.Contracts;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.Sides;
import com.mcumod.phases.skull.FlawedSerum;
import com.mcumod.phases.story.Stories;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.Garrison;
import com.mcumod.phases.story.world.Hosts;
import com.mcumod.phases.story.world.Post;
import com.mcumod.phases.story.world.TransmitterBlockEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Johann Schmidt, master of the fortress. Every blow is announced: a volley one runs across, a charge one steps out of, marks on
 * the ground to leave, and past half of his strength the Tesseract itself, a beam one goes behind a pillar for. A shield stops
 * all but the marks. The more who fight him, the tougher he is; when nobody is left, he goes back to his throne, healed.
 */
public class RedSkull extends StoryBoss {

	/** Client only: the light of his weapon, thin while it is only a threat. */
	public static BiConsumer<RedSkull, Boolean> beam = (skull, burning) -> { };
	public static final double REACH = 20;
	private static final int BLUE = EnergyBolt.TESSERACT;

	/** Ticks to get up; and how long he stays without anybody to receive. */
	private static final int RISES = 24, LINES = 4;
	private static final double COMRADES = 56;
	/** From the origin of the fortress: on the low half of his throne, or where it was. */
	private static final Vec3 SEAT = new Vec3(0.5, Post.HALL_FLOOR + 2, -10.3);

	private final List<Vec3> marks = new ArrayList<>();
	/** On his throne, or getting up from it: there is no fight yet. */
	private boolean seated;
	private int waited;

	public RedSkull(EntityType<? extends RedSkull> type, Level level) {
		super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarColor.BLUE);
		// Elsewhere it is told: an empty hand is not, and one would see him sit with it.
		if (!level.isClientSide()) hold(StoryItems.SKULL_PISTOL);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, SkullRules.HEALTH).add(Attributes.ARMOR, 6).add(Attributes.MOVEMENT_SPEED, 0.29)
				.add(Attributes.ATTACK_DAMAGE, SkullRules.LUNGE).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
	}

	@Override
	public Side side() {
		return Side.HYDRA;
	}

	@Override
	protected String alerts() {
		return "red_skull";
	}

	@Override
	protected int light() {
		return BLUE;
	}

	@Override
	protected double healthFor(int players) {
		return SkullRules.health(players);
	}

	@Override
	protected int restNow() {
		return SkullRules.rest(second);
	}

	@Override
	protected boolean isLevelWith(double higher) {
		return Math.abs(higher) < 9;
	}

	// ------------------------------------------------------------------------------------------------ on his throne

	/** Where he sits in the fortress of that origin. */
	public static Vec3 seat(BlockPos origin) {
		return Vec3.atLowerCornerOf(origin).add(SEAT);
	}

	/** For those of HYDRA, who have nothing to fear from him. */
	public void sit() {
		seated = true;
		bar.setVisible(false);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		act(SIT);
	}

	/** In the light he always comes and goes with. */
	public void appear(ServerLevel level) {
		cloud(level, position(), 40);
	}

	private BlockPos origin() {
		return base() == null ? null : base().subtract(Post.HYDRA_FORTRESS.at);
	}

	@Override
	protected boolean waits(ServerLevel level) {
		if (!seated) return false;
		clock++;
		getNavigation().stop();
		setTarget(null);
		BlockPos origin = origin();
		Vec3 seat = origin == null ? position() : seat(origin);
		if (action() == RISE) {
			Vec3 stands = origin == null ? seat : Vec3.atBottomCenterOf(origin.offset(Post.THRONE));
			double way = Math.min(1, (double) clock / RISES);
			setPos(seat.lerp(stands, way * way * (3 - 2 * way)));
			if (clock < RISES) return true;
			seated = false;
			bar.setVisible(true);
			hold(StoryItems.SKULL_PISTOL);
			awaken();
			if (foe(level, origin)) TransmitterBlockEntity.announce(level, this, alerts());
			return true;
		}
		setPos(seat);
		setDeltaMovement(Vec3.ZERO);
		if (foe(level, origin)) {
			rises();
			return true;
		}
		Player near = level.getNearestPlayer(getX(), getY(), getZ(), 14, p -> p instanceof Player one && Stories.takesPart(one));
		if (near != null) getLookControl().setLookAt(near, 6, 20);
		if (level.players().stream().anyMatch(p -> Sides.areComrades(this, p) && p.distanceTo(this) < COMRADES)) waited = 0;
		else if (++waited > forgets()) {
			if (Hosts.isSeen(level.players(), position())) appear(level);
			discard();
		}
		return true;
	}

	/** Somebody in his hall who is not one of his. */
	private boolean foe(ServerLevel level, BlockPos origin) {
		return origin != null && level.players().stream().anyMatch(p -> Stories.takesPart(p) && !p.isCreative() && !Sides.areComrades(this, p) && Post.HYDRA_FORTRESS.isInHall(origin, p.position()));
	}

	private void rises() {
		clock = 0;
		act(RISE);
		playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1f, 0.7f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!seated || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		// It gets him up, and that is all: the fight begins as it does for everybody.
		if (action() == SIT && source.getEntity() != null) rises();
		return false;
	}

	@Override
	public void die(DamageSource source) {
		if (seated) act(NONE);
		super.die(source);
		if (level() instanceof ServerLevel level && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) Hosts.beaten(level, base());
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (action() != SIT || hand != InteractionHand.MAIN_HAND || !Sides.areComrades(this, player)) return super.mobInteract(player, hand);
		if (!(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		if (!Stories.takesPart(visitor)) return InteractionResult.PASS;
		Contracts.met(visitor, "red_skull");
		// Theirs as soon as they are trusted with everything, unless they had it off him before.
		if (ContractRules.isOpen(ContractRules.RANKS - 1, Sides.of(visitor).trust()) && FlawedSerum.give(visitor)) Stories.hear(visitor, getDisplayName(), "story.mcu.red_skull.serum");
		Stories.talk(visitor, "red_skull", getDisplayName(), LINES);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPushable() {
		return !isSitting() && super.isPushable();
	}

	/** Known on both sides. */
	private boolean isSitting() {
		return action() == SIT || action() == RISE;
	}

	/** Only his head turns while he sits. */
	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				if (isSitting()) yBodyRot = getYRot();
				else super.clientTick();
			}
		};
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("sits", seated);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		if (input.getBooleanOr("sits", false)) sit();
	}

	// ------------------------------------------------------------------------------------------------ one blow after another

	@Override
	protected void begin(int action) {
		marks.clear();
		super.begin(action);
	}

	@Override
	protected void end() {
		marks.clear();
		super.end();
	}

	// ------------------------------------------------------------------------------------------------ the fight

	@Override
	protected void fight(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		switch (action()) {
			case VOLLEY -> volley(level, target);
			case WIND_UP, LUNGE -> rush(level, target, SkullRules.LUNGE_SIGN, SkullRules.LUNGE);
			case BURST -> burst(level, here, target);
			case BEAM -> burn(level, target);
			default -> end();
		}
	}

	@Override
	protected void change(ServerLevel level) {
		if (getTarget() != null) Garrison.reinforce(level, this, getTarget(), 2);
	}

	@Override
	protected void strike(double away) {
		int next = SkullRules.choose(before, away, second, random.nextDouble());
		begin(next == LUNGE ? WIND_UP : next);
		playSound(sign(next), 1.2f, next == BEAM ? 0.7f : 1.1f);
	}

	private static SoundEvent sign(int attack) {
		return switch (attack) {
			case VOLLEY -> SoundEvents.CROSSBOW_LOADING_MIDDLE.value();
			case LUNGE -> SoundEvents.PLAYER_ATTACK_SWEEP;
			case BURST -> SoundEvents.RESPAWN_ANCHOR_CHARGE;
			default -> SoundEvents.WARDEN_SONIC_CHARGE;
		};
	}

	/** Three bolts, each at where one was a moment before. */
	private void volley(ServerLevel level, LivingEntity target) {
		int shot = clock - SkullRules.VOLLEY_SIGN;
		int bolts = second ? 5 : 3;
		if (shot < 0 || shot % 6 == 2) aim = target.getBoundingBox().getCenter();
		face(aim);
		if (shot < 0 || shot % 6 != 5) return;
		EnergyBolt.fire(level, this, muzzle(), aim, 1.35, SkullRules.VOLLEY, 0, BLUE);
		playSound(SoundEvents.SHULKER_SHOOT, 1f, 1.3f);
		swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		if (shot / 6 + 1 >= bolts) end();
	}

	/** Circles on the ground, under everybody: they burst a second and a half later, wherever everybody is by then. */
	private void burst(ServerLevel level, List<ServerPlayer> here, LivingEntity target) {
		if (clock == 1) {
			mark(target);
			here.stream().filter(p -> p != target).limit(4).forEach(this::mark);
		}
		if (second && clock == 12) mark(target);
		if (clock % 3 == 0) for (Vec3 mark : marks) {
			for (int i = 0; i < 20; i++) {
				double angle = Math.PI * i / 10;
				double x = mark.x + Math.cos(angle) * SkullRules.MARK, z = mark.z + Math.sin(angle) * SkullRules.MARK;
				// Forced: they are a warning, whatever the particle setting. The second one rises to the eyes, for whoever does not look down.
				level.sendParticles(new DustParticleOptions(BLUE, 1.3f), true, true, x, mark.y + 0.15, z, 1, 0, 0, 0, 0);
				level.sendParticles(new DustParticleOptions(BLUE, 0.9f), true, true, x, mark.y + 0.3 + 1.7 * clock / SkullRules.BURST_SIGN * random.nextDouble(), z, 1, 0, 0, 0, 0);
			}
		}
		if (clock == SkullRules.BURST_SIGN) {
			burst(level, second ? marks.subList(0, marks.size() - 1) : marks);
			if (!second) end();
		} else if (clock >= SkullRules.BURST_SIGN + 12) {
			burst(level, List.of(marks.getLast()));
			end();
		}
	}

	private void mark(LivingEntity under) {
		marks.add(under.position());
	}

	private void burst(ServerLevel level, List<Vec3> all) {
		Set<LivingEntity> hit = new HashSet<>();
		for (Vec3 mark : all) {
			level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.5, mark.z, 2, 0.5, 0.2, 0.5, 0);
			level.sendParticles(new DustParticleOptions(BLUE, 1.8f), mark.x, mark.y + 1, mark.z, 50, 0.9, 0.9, 0.9, 0);
			level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.8f, 1.5f);
			for (LivingEntity e : Combat.around(this, new net.minecraft.world.phys.AABB(mark, mark).inflate(SkullRules.MARK, 2.2, SkullRules.MARK))) {
				if (e.position().multiply(1, 0, 1).distanceTo(mark.multiply(1, 0, 1)) <= SkullRules.MARK) hit.add(e);
			}
		}
		// Once each, however many circles overlap.
		for (LivingEntity e : hit) if (e.hurtServer(level, damageSources().mobAttack(this), SkullRules.BURST)) Combat.knock(e, e.position().subtract(position()), 0.3, 0.45);
	}

	/** A ray that turns slower than one runs, and that walls stop. */
	private void burn(ServerLevel level, LivingEntity target) {
		Vec3 wanted = target.getBoundingBox().getCenter();
		if (clock == 1) aim = wanted;
		boolean burning = clock > SkullRules.BEAM_SIGN;
		if (!burning) {
			if (clock < SkullRules.BEAM_SIGN - 6) aim = wanted;
		} else {
			Vec3 gap = wanted.subtract(aim);
			aim = gap.length() < 0.19 ? wanted : aim.add(gap.normalize().scale(0.19));
		}
		Vec3 to = aim.subtract(getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		face(aim);
		setYRot(yaw);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		setXRot(pitch);
		if (burning && clock % SkullRules.BEAM_EVERY == 0) {
			Vec3 end = Combat.lookEnd(this, REACH);
			for (LivingEntity e : Combat.alongBeam(this, end, 0.25)) Combat.burn(e, level, damageSources().mobAttack(this), SkullRules.BEAM);
			playSound(SoundEvents.BEACON_AMBIENT, 1.4f, 1.9f);
		}
		if (clock >= SkullRules.BEAM_SIGN + SkullRules.BEAM_LASTS) end();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && action() == BEAM && isAlive()) beam.accept(this, actionTime() > SkullRules.BEAM_SIGN);
	}
}
