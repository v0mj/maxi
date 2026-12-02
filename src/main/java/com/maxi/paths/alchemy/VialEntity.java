package com.maxi.paths.alchemy;

import com.maxi.registry.ModEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import com.maxi.magic.SpellDamage;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A thrown alchemist's vial: a glass flask tumbling through the air in an arc, its liquid in the colour of its element, that
 * bursts where it lands (client VialRenderer, model geo/alchemy_vial.geo.json). big = the Catalyst flask (larger, brass-bound).
 * The server decides everything it does on impact (Alchemy / AlchemySkills).
 *
 * <p>Synced: element (0 acid, 1 flame, 2 frost, 3 volatile) and big.
 */
public class VialEntity extends ThrowableProjectile implements GeoEntity {
	public static final int ACID = 0, FLAME = 1, FROST = 2, VOLATILE = 3;

	private static final EntityDataAccessor<Integer> ELEMENT = SynchedEntityData.defineId(VialEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> BIG = SynchedEntityData.defineId(VialEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("loop");
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public VialEntity(EntityType<? extends VialEntity> type, Level level) { super(type, level); }

	public VialEntity(Level level, LivingEntity owner) {
		super(ModEntities.VIAL, owner, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(ELEMENT, ACID);
		b.define(BIG, false);
	}

	public int element() { return entityData.get(ELEMENT); }
	public void setElement(int e) { entityData.set(ELEMENT, e); }
	public boolean big() { return entityData.get(BIG); }
	public void setBig(boolean b) { entityData.set(BIG, b); }

	@Override protected double getDefaultGravity() { return 0.05; }

	/** Flies on past its owner, allies, creative players and anything that is no creature. */
	@Override
	protected boolean canHitEntity(Entity e) {
		if (!super.canHitEntity(e)) return false;
		if (getOwner() instanceof LivingEntity o) return e != o && SpellDamage.canHit(o, e) && !SpellDamage.ally(o, e);
		return true;
	}

	/** Server: bursts where it lands (the splash or the Catalyst's blast, see Alchemy.impact) and is gone. */
	@Override
	protected void onHit(HitResult r) {
		super.onHit(r);
		if (level().isClientSide || isRemoved()) return;
		Vec3 at = r.getLocation();
		LivingEntity direct = null;
		if (r instanceof EntityHitResult er && er.getEntity() instanceof LivingEntity le) direct = le;
		else if (r instanceof BlockHitResult bh) at = at.add(Vec3.atLowerCornerOf(bh.getDirection().getNormal()).scale(0.25));
		Alchemy.impact(this, at, direct);
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		// never flies for ever
		if (!level().isClientSide && !isRemoved() && tickCount > 200) {
			Alchemy.impact(this, position(), null);
			discard();
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(SPIN)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
