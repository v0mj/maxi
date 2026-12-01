package com.maxi.paths.shadow;

import com.maxi.Config;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.paths.earth.FlyingBlockEntity;
import com.maxi.paths.earth.TerrainHealer;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Event Horizon, one cast from charge to collapse, on one clock (its age), standing at the caster's feet and turning with
 * them. Clips from blockbench/event_horizon.bbmodel (animations/event_horizon.animation.json):
 * <pre>
 *   0 .. 1.5 s      eh_charge  (loop)  hands crossed behind the back, charging
 *   1.5 .. 2.4 s    eh_summon          max charge: a hand comes round, the black hole is born above the palm
 *   2.4 .. 4.0 s    eh_raise           it is pushed up above the head; the hand goes back behind the back
 *   4.0 s ..        eh_hold    (loop)  the villain stance; the hole grows over the hold and swallows blocks and foes
 *   release ..+1 s  eh_end             it whirls, everything is drawn in, flash, shockwave
 * </pre>
 * Let go before the charge is full and nothing happens. Released or out of umbra, the end plays from where it is.
 */
public class EventHorizonEntity extends Entity {
	public static final float CHARGE = 1.5f, SUMMON = 0.9f, RAISE = 1.6f, HOLD = CHARGE + SUMMON + RAISE, END_LEN = 1.0f;
	/** Where the hole floats in the hold, from the caster's feet (model px 0,42,-20 at the player scale 0.9375): up, ahead. */
	public static final double CORE_UP = 42 / 16.0 * 0.9375, CORE_AHEAD = 20 / 16.0 * 0.9375;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(EventHorizonEntity.class, EntityDataSerializers.INT);
	/** Age (ticks) at which it was let go, -1 while held. */
	private static final EntityDataAccessor<Integer> END = SynchedEntityData.defineId(EventHorizonEntity.class, EntityDataSerializers.INT);
	/** Let go before the charge was full: nothing was summoned. */
	private static final EntityDataAccessor<Boolean> FIZZLE = SynchedEntityData.defineId(EventHorizonEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> GROW_SECONDS = SynchedEntityData.defineId(EventHorizonEntity.class, EntityDataSerializers.FLOAT);

	/** Server: blocks shaking loose (pos, state, tick it is torn out). */
	private record Loose(BlockPos pos, int at) {}
	private final List<Loose> loose = new ArrayList<>();
	private float blockDebt;

	public EventHorizonEntity(EntityType<? extends EventHorizonEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static EventHorizonEntity spawn(ServerLevel l, ServerPlayer owner) {
		EventHorizonEntity e = new EventHorizonEntity(ModEntities.EVENT_HORIZON, l);
		e.setPos(owner.position());
		e.setYRot(owner.yBodyRot);
		e.yRotO = e.getYRot();
		e.entityData.set(OWNER, owner.getId());
		e.entityData.set(GROW_SECONDS, (float) Config.dmg("shadow_horizon_grow_seconds"));
		l.addFreshEntity(e);
		return e;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1).define(END, -1).define(FIZZLE, false).define(GROW_SECONDS, 8f);
	}

	public int ownerId() { return entityData.get(OWNER); }
	public int endTick() { return entityData.get(END); }
	public boolean ended() { return endTick() >= 0; }
	public boolean fizzled() { return entityData.get(FIZZLE); }

	/** How far it has grown (0..1) by time t (s): over the hold, frozen once let go. */
	public float growth(float t) {
		float until = ended() ? endTick() / 20f : t;
		return Mth.clamp((Math.min(t, until) - HOLD) / entityData.get(GROW_SECONDS), 0, 1);
	}

	/** The hole's centre in the hold, in the world. */
	public Vec3 corePos() {
		float yaw = getYRot() * Mth.DEG_TO_RAD;
		return position().add(-Mth.sin(yaw) * CORE_AHEAD, CORE_UP, Mth.cos(yaw) * CORE_AHEAD);
	}

	static float v(String k) { return (float) Config.dmg(k); }

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l)) return;
		int t = tickCount;
		Entity o = l.getEntity(ownerId());
		ServerPlayer p = o instanceof ServerPlayer sp && sp.isAlive() && sp.level() == l ? sp : null;
		if (ended()) {
			if (fizzled() || t > endTick() + END_LEN * 20 + 2) { discard(); return; }
			if (t == endTick() + 10) implode(l, p);
			return;
		}
		// let go (or the channel ran out): the end plays from here
		if (p == null || !MagicServer.channelling(p)) {
			entityData.set(END, t);
			if (t < CHARGE * 20) entityData.set(FIZZLE, true);
			else {
				sound(l, corePos(), SoundEvents.ENDERMAN_TELEPORT, 0.9f, 0.5f);
				sound(l, corePos(), SoundEvents.BEACON_DEACTIVATE, 1.1f, 0.6f);
			}
			return;
		}
		// it stays with its caster
		setPos(p.position());
		setYRot(p.yBodyRot);
		Vec3 core = corePos();
		if (t == 1) sound(l, p.position().add(0, 1, 0), SoundEvents.BEACON_ACTIVATE, 0.8f, 0.55f);
		if (t < CHARGE * 20 && t % 4 == 0)
			l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 0.1, p.getZ(), 3, 0.7, 0.05, 0.7, 0.01);
		if (t == Math.round(CHARGE * 20)) { // max charge: the distinctive toll, a ring at the feet
			sound(l, p.position().add(0, 1, 0), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.0f, 0.6f);
			sound(l, p.position().add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.7f);
			l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 0.2, p.getZ(), 24, 0.6, 0.1, 0.6, 0.15);
		}
		if (t == Math.round((CHARGE + SUMMON) * 20)) sound(l, core, SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.8f, 0.6f);
		if (t < HOLD * 20) return;
		float g = growth(t / 20f);
		if ((t - Math.round(HOLD * 20)) % 40 == 0) sound(l, core, SoundEvents.BEACON_AMBIENT, 1.4f, 0.45f + 0.15f * g);
		float radius = Mth.lerp(g, v("shadow_horizon_radius"), v("shadow_horizon_radius_grown"));
		pull(l, p, core, radius, g);
		if (v("shadow_horizon_blocks") > 0) eat(l, p, core, radius, g, t);
	}

	/** Foes are dragged towards the core and hurt close to it. */
	void pull(ServerLevel l, ServerPlayer p, Vec3 core, float radius, float g) {
		double reach = radius + 3;
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(core, core).inflate(reach), e -> e != p && SpellDamage.canHit(p, e))) {
			Vec3 to = core.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
			double d = to.length();
			if (d > reach || d < 0.01) continue;
			e.setDeltaMovement(e.getDeltaMovement().scale(0.8).add(to.normalize().scale(v("shadow_horizon_pull") * (1 + g) * (1.2 - d / reach))));
			e.hurtMarked = true;
			if (d < 1.5 + 2 * g && tickCount % 10 == 0)
				SpellDamage.hurt(e, this, p, PathType.SHADOW, v("shadow_horizon_tick_damage") * (1 + g) * MagicStateHelper.power(p));
		}
	}

	/** Natural blocks near the hole shake loose, are torn out (they come back later, TerrainHealer) and fly into it. */
	void eat(ServerLevel l, ServerPlayer p, Vec3 core, float radius, float g, int t) {
		blockDebt += v("shadow_horizon_blocks_per_second") * (0.35f + 0.65f * g) / 20f;
		for (int tries = 0; blockDebt >= 1 && tries < 12; tries++) {
			Vec3 r = new Vec3(random.nextGaussian(), random.nextGaussian() - 0.6, random.nextGaussian()).normalize().scale(radius * Math.cbrt(random.nextDouble()));
			BlockPos b = BlockPos.containing(core.add(r));
			if (Math.abs(b.getX() + 0.5 - p.getX()) < 1.3 && Math.abs(b.getZ() + 0.5 - p.getZ()) < 1.3 && b.getY() < p.getY() + 0.1) continue;
			BlockState s = l.getBlockState(b);
			if (s.isAir() || !TerrainHealer.bendable(s) || loose.stream().anyMatch(x -> x.pos.equals(b))) continue;
			loose.add(new Loose(b.immutable(), t + 8));
			blockDebt -= 1;
		}
		for (var it = loose.iterator(); it.hasNext(); ) {
			Loose x = it.next();
			BlockState s = l.getBlockState(x.pos);
			if (t % 2 == 0 && !s.isAir())
				l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), x.pos.getX() + 0.5, x.pos.getY() + 1.0, x.pos.getZ() + 0.5, 1, 0.3, 0.05, 0.3, 0.03);
			if (t < x.at) continue;
			it.remove();
			BlockState torn = TerrainHealer.get(l).rip(l, x.pos, (int) v("shadow_horizon_block_heal_ticks"));
			if (torn == null) continue;
			FlyingBlockEntity.swallowed(l, p, Vec3.atCenterOf(x.pos), torn, this, 10 + random.nextInt(8));
			l.playSound(null, x.pos, torn.getSoundType().getBreakSound(), SoundSource.PLAYERS, 0.35f, 0.6f);
		}
	}

	/** The collapse: everything near is struck and flung away. */
	void implode(ServerLevel l, ServerPlayer p) {
		Vec3 core = corePos();
		float g = growth(endTick() / 20f);
		sound(l, core, SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 1.4f);
		l.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 40, 0.3, 0.3, 0.3, 0.6);
		if (p == null) return;
		float r = 3 + 3 * g, dmg = Mth.lerp(g, v("shadow_horizon_burst"), v("shadow_horizon_burst_grown")) * MagicStateHelper.power(p);
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(core, core).inflate(r), e -> e != p && SpellDamage.canHit(p, e))) {
			if (e.position().distanceTo(core) > r + 1) continue;
			SpellDamage.hurt(e, this, p, PathType.SHADOW, dmg);
			SpellDamage.knock(e, core, 0.9, 0.4);
		}
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	/** The caster's Shadow power multiplier. */
	static final class MagicStateHelper {
		static float power(ServerPlayer p) { return com.maxi.magic.MagicState.get(p).power(PathType.SHADOW); }
	}

	@Override protected void readAdditionalSaveData(CompoundTag t) {}
	@Override protected void addAdditionalSaveData(CompoundTag t) {}
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
