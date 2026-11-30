package com.maxi.boss;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Shared boss plumbing: boss bar, ritual empowerment, attack animation sync, loot. */
public abstract class BossBase extends Monster {
	private static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(BossBase.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ANIM_START = SynchedEntityData.defineId(BossBase.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> MINION = SynchedEntityData.defineId(BossBase.class, EntityDataSerializers.BOOLEAN);
	private static final ResourceLocation RITUAL_HP = Maxi.id("ritual_hp");
	private static final ResourceLocation RITUAL_DMG = Maxi.id("ritual_dmg");

	protected final ServerBossEvent bar;
	protected boolean ritual;

	protected BossBase(EntityType<? extends Monster> type, Level level, BossEvent.BossBarColor color) {
		super(type, level);
		bar = new ServerBossEvent(getDisplayName(), color, BossEvent.BossBarOverlay.NOTCHED_10);
		bar.setDarkenScreen(true);
		xpReward = 250;
		setPersistenceRequired();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ANIM, 0);
		b.define(ANIM_START, 0);
		b.define(MINION, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public boolean isMinion() { return entityData.get(MINION); }

	public void setMinion() {
		entityData.set(MINION, true);
		bar.removeAllPlayers();
		bar.setVisible(false);
	}

	public boolean isRitual() { return ritual; }

	public void empowerRitual() {
		ritual = true;
		mod(Attributes.MAX_HEALTH, RITUAL_HP, 0.5);
		mod(Attributes.ATTACK_DAMAGE, RITUAL_DMG, 0.3);
		setHealth(getMaxHealth());
		setCustomName(Component.translatable("entity.maxi.ritual_prefix", getType().getDescription()));
		bar.setName(getDisplayName());
	}

	private void mod(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, ResourceLocation id, double v) {
		AttributeInstance i = getAttribute(a);
		if (i != null) i.addOrReplacePermanentModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	/** Damage multiplier for spell attacks (ritual bosses hit harder). */
	protected float power() { return ritual ? 1.3f : 1f; }

	public int anim() { return entityData.get(ANIM); }
	public int animAge() { return tickCount - entityData.get(ANIM_START); }

	protected void play(int anim) {
		entityData.set(ANIM, anim);
		entityData.set(ANIM_START, tickCount);
	}

	protected boolean phase2() { return getHealth() < getMaxHealth() * 0.5f; }

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		bar.setProgress(getHealth() / getMaxHealth());
		LivingEntity t = getTarget();
		if (t != null && t.isAlive() && level() instanceof ServerLevel l) bossTick(l, t);
	}

	protected abstract void bossTick(ServerLevel l, LivingEntity target);

	@Override
	public void startSeenByPlayer(ServerPlayer p) {
		super.startSeenByPlayer(p);
		if (!isMinion()) bar.addPlayer(p);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer p) {
		super.stopSeenByPlayer(p);
		bar.removePlayer(p);
	}

	@Override
	public void setCustomName(Component name) {
		super.setCustomName(name);
		if (bar != null) bar.setName(getDisplayName());
	}

	protected abstract List<ItemStack> loot(ServerLevel l, boolean ritual);

	@Override
	protected void dropCustomDeathLoot(ServerLevel l, DamageSource src, boolean recentlyHit) {
		super.dropCustomDeathLoot(l, src, recentlyHit);
		if (isMinion()) return;
		for (ItemStack s : loot(l, ritual)) spawnAtLocation(s);
		Fx.burst(l, position().add(0, getBbHeight() / 2, 0), 0xFFFFFF, 60, 0.8, 0.6f);
	}

	protected static ItemStack pick(ServerLevel l, List<Item> items) {
		return new ItemStack(items.get(l.random.nextInt(items.size())));
	}

	protected ItemStack randomScroll(ServerLevel l) {
		return pick(l, ModItems.SCROLLS);
	}

	@Override
	public boolean removeWhenFarAway(double d) { return false; }

	@Override
	public boolean canChangeDimensions(Level from, Level to) { return false; }

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putBoolean("Ritual", ritual);
		t.putBoolean("MaxiMinion", isMinion());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		ritual = t.getBoolean("Ritual");
		if (t.getBoolean("MaxiMinion")) setMinion();
		if (hasCustomName()) bar.setName(getDisplayName());
	}

	protected Vec3 center() { return position().add(0, getBbHeight() * 0.5, 0); }
}
