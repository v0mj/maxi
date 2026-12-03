package com.maxi.paths.earth;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Server-side bookkeeping of which blocks orbit which player. */
public final class EarthOrbit {
	private static final Map<UUID, List<FlyingBlockEntity>> ORBITS = new HashMap<>();
	private static final Map<UUID, Integer> COUNTER = new HashMap<>();

	private EarthOrbit() {}

	/** Logout: the slot counter goes with the player (its blocks shatter on their own without an owner). */
	public static void forget(Entity owner) { COUNTER.remove(owner.getUUID()); }

	public static void add(Entity owner, FlyingBlockEntity b) {
		ORBITS.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>()).add(b);
	}

	public static float nextSlot(Entity owner) {
		int n = COUNTER.merge(owner.getUUID(), 1, Integer::sum);
		return (float) ((n * 0.6180339887) % 1.0);
	}

	public static List<FlyingBlockEntity> of(Entity owner) {
		List<FlyingBlockEntity> l = ORBITS.get(owner.getUUID());
		if (l == null) return List.of();
		l.removeIf(b -> b.isRemoved() || !b.orbiting());
		return l;
	}

	public static int count(Entity owner) { return of(owner).size(); }

	public static void forget(FlyingBlockEntity b) {
		for (List<FlyingBlockEntity> l : ORBITS.values()) l.remove(b);
	}

	/** The orbiting block closest to where the owner aims. */
	public static FlyingBlockEntity take(Entity owner, Vec3 dir) {
		List<FlyingBlockEntity> l = of(owner);
		FlyingBlockEntity best = null;
		double bestDot = -2;
		Vec3 c = owner.getEyePosition();
		for (FlyingBlockEntity b : l) {
			if (b.mode() == FlyingBlockEntity.RISING) continue;
			double dot = b.position().subtract(c).normalize().dot(dir);
			if (dot > bestDot) { bestDot = dot; best = b; }
		}
		if (best == null && !l.isEmpty()) best = l.get(0);
		if (best != null) l.remove(best);
		return best;
	}

	/** Uses one block as armour (Stone Skin): shatters it. */
	public static boolean consumeOne(Entity owner) {
		List<FlyingBlockEntity> l = of(owner);
		if (l.isEmpty()) return false;
		FlyingBlockEntity b = l.remove(0);
		if (b.level() instanceof net.minecraft.server.level.ServerLevel sl) b.shatter(sl, b.position());
		return true;
	}

	public static void clear() { ORBITS.clear(); COUNTER.clear(); }
}
