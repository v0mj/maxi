package com.maxi.paths.fluid;

import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import com.maxi.paths.Familiars;
import com.maxi.paths.SpellProjectile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Keeps the water/lava orbs behind a player in step with their stored water and heat. */
public final class FluidOrbs {
	private static final Map<UUID, List<FluidOrbEntity>> WATER = new HashMap<>(), LAVA = new HashMap<>();
	private static final float[] SLOTS = {0f, 0.2f, 0.4f, 0.6f, 0.8f};

	private FluidOrbs() {}

	static List<FluidOrbEntity> list(int fluid, ServerPlayer p) {
		List<FluidOrbEntity> l = (fluid == FluidOrbEntity.LAVA ? LAVA : WATER).computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		l.removeIf(o -> o.isRemoved() || (o.mode() != FluidOrbEntity.IDLE && o.mode() != FluidOrbEntity.RISING));
		return l;
	}

	static float freeSlot(List<FluidOrbEntity> l) {
		for (float s : SLOTS) {
			boolean used = false;
			for (FluidOrbEntity o : l) if (Math.abs(o.slot() - s) < 0.01f) used = true;
			if (!used) return s;
		}
		return 0.5f;
	}

	public static void tick(ServerPlayer p, MagicData d) {
		if (p.tickCount % 10 != 0) return;
		sync(p, FluidOrbEntity.WATER, d.has(PathType.WATER) ? Math.min(5, (int) (d.water / Math.max(1, d.maxWater()) * 5 + 0.5f)) : 0);
	}

	private static void sync(ServerPlayer p, int fluid, int want) {
		List<FluidOrbEntity> l = list(fluid, p);
		if (p.isSpectator() || !p.isAlive()) want = 0;
		while (l.size() > want) l.remove(l.size() - 1).discard();
		while (l.size() < want) {
			float slot = freeSlot(l);
			Vec3 at = FluidOrbEntity.idlePos(p.position(), p.getYRot(), p.getBbHeight(), p.serverLevel().getGameTime(), slot);
			l.add(FluidOrbEntity.create(p.serverLevel(), p, fluid, at, FluidOrbEntity.IDLE, slot, 0.45f));
		}
	}

	/** An orb rises out of the pool at from and joins the fan behind the player. */
	public static void draw(ServerPlayer p, int fluid, Vec3 from) {
		Vec3 to = p.position().add(0, p.getBbHeight() * 0.45, 0);
		FluidFxEntity.spawn(p.serverLevel(), fluid, FluidFxEntity.STREAM, from, 14, 0.3f, 0, to.subtract(from), p.getId());
		List<FluidOrbEntity> l = list(fluid, p);
		if (l.size() >= 5) return;
		l.add(FluidOrbEntity.create(p.serverLevel(), p, fluid, from, FluidOrbEntity.RISING, freeSlot(l), 0.45f));
	}

	/** Sends an orb (or a fresh one at the shoulder) over the shoulder and out. */
	public static void fire(ServerPlayer p, int fluid, int charge, double speed, float damage, float burn) {
		List<FluidOrbEntity> l = list(fluid, p);
		float side = Familiars.nextSide(p);
		FluidOrbEntity o;
		if (!l.isEmpty()) o = l.remove(l.size() - 1);
		else {
			o = FluidOrbEntity.create(p.serverLevel(), p, fluid, SpellProjectile.shoulder(p, side).subtract(0, 0.6, 0), FluidOrbEntity.IDLE, 0.5f, 0.45f);
			charge += 2;
		}
		o.charge(charge, side, speed, damage, burn);
	}

	public static void clear() { WATER.clear(); LAVA.clear(); }
}
