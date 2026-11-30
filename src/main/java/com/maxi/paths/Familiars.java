package com.maxi.paths;

import com.maxi.magic.MagicData;
import com.maxi.magic.PathType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The visible reserves: stored blood hangs behind a blood mage as small blood spears, stored souls
 * behind a necromancer as soul skulls (up to five each). Casting Blood Lance or Soul Bolt sends
 * one of them over the shoulder and out.
 */
public final class Familiars {
	private static final Map<UUID, List<SpellProjectile>> BLOOD = new HashMap<>(), SOULS = new HashMap<>();
	private static final Map<UUID, Integer> SIDE = new HashMap<>();

	private Familiars() {}

	static List<SpellProjectile> list(Map<UUID, List<SpellProjectile>> m, ServerPlayer p) {
		List<SpellProjectile> l = m.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		l.removeIf(e -> e.isRemoved() || e.mode() != SpellProjectile.IDLE);
		return l;
	}

	public static void tick(ServerPlayer p, MagicData d) {
		if (p.tickCount % 10 != 0) return;
		sync(p, BLOOD, SpellProjectile.BLOOD_LANCE, d.has(PathType.BLOOD) ? Math.min(5, (int) (d.blood / Math.max(1, d.maxBlood()) * 5 + 0.5f)) : 0);
		sync(p, SOULS, SpellProjectile.SOUL_BOLT, d.has(PathType.NECRO) ? Math.min(5, (int) Math.ceil(d.souls / (d.maxSouls() / 5f))) : 0);
	}

	private static void sync(ServerPlayer p, Map<UUID, List<SpellProjectile>> m, int kind, int want) {
		List<SpellProjectile> l = list(m, p);
		if (p.isSpectator() || !p.isAlive()) want = 0;
		while (l.size() > want) l.remove(l.size() - 1).discard();
		while (l.size() < want) {
			float slot = (l.size() + 0.5f) / 5f;
			Vec3 at = SpellProjectile.fanPos(p.position(), p.getYRot(), p.getBbHeight(), p.serverLevel().getGameTime(), slot);
			l.add(SpellProjectile.familiar(p.serverLevel(), p, kind, at, slot));
		}
	}

	public static float nextSide(ServerPlayer p) {
		return SIDE.merge(p.getUUID(), 1, Integer::sum) % 2 == 0 ? 1f : -1f;
	}

	/** Fires a familiar of this kind (or a fresh one formed at the shoulder) after a short charge. */
	public static void fire(ServerPlayer p, int kind, int charge, double speed, float damage, int pierce) {
		List<SpellProjectile> l = list(kind == SpellProjectile.BLOOD_LANCE ? BLOOD : SOULS, p);
		float side = nextSide(p);
		SpellProjectile s;
		if (!l.isEmpty()) s = l.remove(l.size() - 1);
		else {
			s = SpellProjectile.familiar(p.serverLevel(), p, kind, SpellProjectile.shoulder(p, side).subtract(0, 0.6, 0), 0.5f);
			charge += 2;
		}
		s.charge(charge, side, speed, damage, pierce);
	}

	public static void clear() { BLOOD.clear(); SOULS.clear(); SIDE.clear(); }
}
