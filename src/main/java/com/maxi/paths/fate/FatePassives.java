package com.maxi.paths.fate;

import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Zuendung passives that are not a plain number elsewhere (Schwarzpulver: MagicData.maxPowder, Glut: Fate.addHeat,
 * Sprengmeister: MagicData.power, Zweite Ladung: BombMarks.mainLimit, Unsichtbare Blasen: FateSkills.bubbles):
 * <ul>
 *   <li>Kurze Lunte (fate_p_short): every Zuendung cooldown x fate_short_multiplier ({@link #cooldown}, MagicServer.cast) and the
 *   short chain gap (BombMarks.chain).</li>
 *   <li>Explosionsfest (fate_p_proof): explosions hurt x fate_proof_multiplier: vanilla ones (creeper, TNT, beds...) and anyone
 *   else's bombs ({@link #damageFactor}, LivingEntityMixin).</li>
 *   <li>Splittermantel (fate_p_shrapnel): every blast leaves a small shrapnel cloud (BombBlast.listen).</li>
 * </ul>
 * Also Sprengsprung's bookkeeping: no fall damage for fate_jump_nofall_ticks, one jump in the air until you land.
 */
public final class FatePassives {
	private FatePassives() {}

	private static final Map<UUID, Long> NO_FALL = new HashMap<>();
	private static final Set<UUID> AIR_USED = new HashSet<>();

	static void init() {
		BombBlast.listen((owner, l, r) -> {
			if (MagicState.get(owner).unlocked.contains("fate_p_shrapnel"))
				Shrapnel.cloud(owner, l, r.at(), Fate.v("fate_shrapnel_radius"), Fate.ti("fate_shrapnel_ticks"), false);
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> {
			if (!(e instanceof ServerPlayer p) || !src.is(DamageTypeTags.IS_FALL)) return true;
			Long until = NO_FALL.get(p.getUUID());
			return until == null || p.serverLevel().getGameTime() > until;
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			if (AIR_USED.isEmpty()) return;
			AIR_USED.removeIf(id -> {
				ServerPlayer p = s.getPlayerList().getPlayer(id);
				return p == null || p.onGround() || p.isInWater() || p.onClimbable();
			});
		});
	}

	static void forget(UUID id) { NO_FALL.remove(id); AIR_USED.remove(id); }

	static void clear() { NO_FALL.clear(); AIR_USED.clear(); }

	/** Sprengsprung may go: from the ground always, in the air once until you land. */
	static boolean canJump(ServerPlayer p) { return p.onGround() || !AIR_USED.contains(p.getUUID()); }

	static void jumped(ServerPlayer p) {
		NO_FALL.put(p.getUUID(), p.serverLevel().getGameTime() + Fate.ti("fate_jump_nofall_ticks"));
		if (!p.onGround()) AIR_USED.add(p.getUUID()); // from the ground the one jump in the air is still to come
	}

	/** Kurze Lunte: a Zuendung skill's cooldown in ticks. */
	public static int cooldown(ServerPlayer p, PathType path, int cd) {
		if (path != PathType.FATE || cd <= 0) return cd;
		MagicData d = MagicState.get(p);
		return d.unlocked.contains("fate_p_short") ? Math.max(1, (int) Math.round(cd * Fate.v("fate_short_multiplier"))) : cd;
	}

	/** Explosionsfest: the share of an explosion's damage a walker with it takes (1 for everything else). */
	public static float damageFactor(LivingEntity self, DamageSource src) {
		if (!(self instanceof ServerPlayer p)) return 1f;
		boolean blast = src.is(DamageTypeTags.IS_EXPLOSION) || BombBlast.blasting() != null && BombBlast.blasting() != p;
		if (!blast) return 1f;
		MagicData d = MagicState.get(p);
		return d.has(PathType.FATE) && d.unlocked.contains("fate_p_proof") ? (float) Fate.v("fate_proof_multiplier") : 1f;
	}
}
