package com.maxi.paths.necro;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Raised undead servants: ownership, AI, limits and the follow/attack/stay command. */
public final class Minions {
	private static final Map<UUID, List<Mob>> BY_OWNER = new HashMap<>();
	private static final Map<Mob, Vec3> STAY = new WeakHashMap<>();
	private static final ResourceLocation HP_BONUS = com.maxi.Maxi.id("minion_hp");
	private static final ResourceLocation BOSS_MALUS = com.maxi.Maxi.id("boss_minion");

	private Minions() {}

	public static UUID ownerOf(Entity e) {
		if (e instanceof Player) return e.getUUID();
		return MagicState.minionOwner(e);
	}

	public static boolean allied(Entity a, Entity b) {
		if (a == null || b == null) return false;
		UUID x = ownerOf(a), y = ownerOf(b);
		return x != null && x.equals(y);
	}

	public static boolean isMinion(Entity e) { return MagicState.minionOwner(e) != null; }

	public static List<Mob> of(UUID owner) {
		List<Mob> l = BY_OWNER.get(owner);
		if (l == null) return List.of();
		l.removeIf(m -> m.isRemoved() || !m.isAlive());
		return l;
	}

	/** Load units: how many slots the minions of this owner use (bosses count three). */
	public static int used(UUID owner) {
		int n = 0;
		for (Mob m : of(owner)) n += m instanceof BossBase ? 3 : 1;
		return n;
	}

	public static void make(Mob m, ServerPlayer owner, boolean boss) {
		m.setAttached(MagicState.MINION_OWNER, owner.getUUID());
		m.setPersistenceRequired();
		MagicData d = MagicState.get(owner);
		AttributeInstance hp = m.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) {
			if (d.unlocked.contains("necro_p_minionhp")) hp.addOrReplacePermanentModifier(new AttributeModifier(HP_BONUS, 0.6, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			if (boss) hp.addOrReplacePermanentModifier(new AttributeModifier(BOSS_MALUS, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			m.setHealth(m.getMaxHealth());
		}
		install(m);
	}

	/** Mobs whose AI runs on the "brain" system ignore goals, so they can't be commanded. */
	private static final java.util.Set<EntityType<?>> BRAIN_MOBS = java.util.Set.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.HOGLIN,
			EntityType.ZOGLIN, EntityType.WARDEN, EntityType.BREEZE, EntityType.VILLAGER, EntityType.ALLAY, EntityType.AXOLOTL, EntityType.GOAT,
			EntityType.FROG, EntityType.CAMEL, EntityType.SNIFFER, EntityType.ARMADILLO);

	/**
	 * Turns a mob into a servant but keeps its own fighting AI: creepers still swell and explode,
	 * ghasts and blazes still shoot, skeletons still use bows. Only target selection is replaced,
	 * plus a follow/stay goal. Called on raise and whenever a minion loads.
	 */
	public static void install(Mob m) {
		UUID owner = MagicState.minionOwner(m);
		if (owner == null) return;
		List<Mob> l = BY_OWNER.computeIfAbsent(owner, k -> new ArrayList<>());
		if (!l.contains(m)) l.add(m);
		m.targetSelector.removeAllGoals(g -> true);
		m.goalSelector.removeAllGoals(g -> g instanceof FollowGoal);
		m.setTarget(null);
		m.goalSelector.addGoal(2, new FollowGoal(m));
		m.targetSelector.addGoal(1, new GuardGoal(m));
	}

	public static boolean canRaise(LivingEntity e) {
		if (!(e instanceof Mob) || isMinion(e) || BRAIN_MOBS.contains(e.getType())) return false;
		if (e instanceof BossBase) return true;
		return e instanceof Enemy || e instanceof RangedAttackMob || e.getAttribute(Attributes.ATTACK_DAMAGE) != null;
	}

	public static void setStayPoints(ServerPlayer p) {
		for (Mob m : of(p.getUUID())) STAY.put(m, m.position());
	}

	public static void releaseAll(ServerPlayer p) {
		for (Mob m : new ArrayList<>(of(p.getUUID()))) {
			Fx.souls((ServerLevel) m.level(), m.position(), 12, 0.6);
			m.discard();
		}
		BY_OWNER.remove(p.getUUID());
	}

	public static void tick(MinecraftServer server) {
		if (server.getTickCount() % 10 != 0) return;
		for (Map.Entry<UUID, List<Mob>> e : BY_OWNER.entrySet()) {
			ServerPlayer owner = server.getPlayerList().getPlayer(e.getKey());
			List<Mob> list = of(e.getKey());
			if (owner != null) {
				MagicData d = MagicState.get(owner);
				if (!d.has(PathType.NECRO)) { for (Mob m : new ArrayList<>(list)) m.discard(); continue; }
				int used = used(e.getKey());
				if (d.minionCount != used) { d.minionCount = used; d.dirty = true; }
			}
			for (Mob m : list) {
				if (m.getTarget() != null && (allied(m, m.getTarget()) || !m.getTarget().isAlive())) m.setTarget(null);
				if (m.level() instanceof ServerLevel l && m.tickCount % 20 < 10)
					Fx.souls(l, m.position().add(0, m.getBbHeight() * 0.3, 0), 1, m.getBbWidth() * 0.5);
				if (m.isOnFire() && m.getRemainingFireTicks() > 0 && m.level().isDay()) m.clearFire();
			}
		}
	}

	public static void clear() { BY_OWNER.clear(); STAY.clear(); }

	static ServerPlayer owner(Mob m) {
		UUID o = MagicState.minionOwner(m);
		return o == null || m.getServer() == null ? null : m.getServer().getPlayerList().getPlayer(o);
	}

	/** Keeps close to the owner (or the stay point); teleports when left far behind. */
	static class FollowGoal extends Goal {
		final Mob m;
		FollowGoal(Mob m) { this.m = m; setFlags(EnumSet.of(Flag.MOVE)); }

		@Override
		public boolean canUse() {
			if (m.getTarget() != null) return false;
			ServerPlayer o = owner(m);
			if (o == null || o.level() != m.level()) return false;
			int mode = MagicState.get(o).minionMode;
			if (mode == 2) { Vec3 s = STAY.get(m); return s != null && m.position().distanceTo(s) > 2; }
			return m.distanceTo(o) > 5;
		}

		@Override
		public boolean canContinueToUse() { return canUse() && !m.getNavigation().isDone(); }

		@Override
		public void tick() {
			ServerPlayer o = owner(m);
			if (o == null) return;
			if (MagicState.get(o).minionMode == 2) {
				Vec3 s = STAY.get(m);
				if (s != null) m.getNavigation().moveTo(s.x, s.y, s.z, 1.1);
				return;
			}
			if (m.distanceTo(o) > 26) {
				BlockPos b = o.blockPosition().offset(m.getRandom().nextInt(5) - 2, 0, m.getRandom().nextInt(5) - 2);
				m.teleportTo(b.getX() + 0.5, o.getY(), b.getZ() + 0.5);
				m.getNavigation().stop();
			} else if (m.tickCount % 10 == 0) {
				if (m instanceof net.minecraft.world.entity.FlyingMob || m.isNoGravity()) m.getMoveControl().setWantedPosition(o.getX(), o.getY() + 3, o.getZ(), 1.0);
				else m.getNavigation().moveTo(o, 1.2);
			}
		}
	}

	/** Picks targets: whoever hurts the owner, whatever the owner attacks, and (attack mode) nearby monsters. */
	static class GuardGoal extends Goal {
		final Mob m;
		GuardGoal(Mob m) { this.m = m; setFlags(EnumSet.of(Flag.TARGET)); }

		@Override
		public boolean canUse() { return m.tickCount % 5 == 0; }

		@Override
		public boolean canContinueToUse() { return false; }

		@Override
		public void start() {
			LivingEntity t = m.getTarget();
			if (t != null && (!t.isAlive() || allied(m, t))) m.setTarget(null);
			if (m.getTarget() != null) return;
			ServerPlayer o = owner(m);
			if (o == null) return;
			LivingEntity pick = null;
			if (o.getLastHurtByMob() != null && o.tickCount - o.getLastHurtByMobTimestamp() < 200) pick = o.getLastHurtByMob();
			if (pick == null && o.getLastHurtMob() != null && o.tickCount - o.getLastHurtMobTimestamp() < 200) pick = o.getLastHurtMob();
			if (pick == null && MagicState.get(o).minionMode == 1) {
				pick = m.level().getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(16), x -> x instanceof Enemy && x.isAlive() && !allied(m, x))
						.stream().min(Comparator.comparingDouble(m::distanceToSqr)).orElse(null);
			}
			if (pick != null && pick.isAlive() && !allied(m, pick) && pick.distanceTo(m) < 32) m.setTarget(pick);
		}
	}
}
