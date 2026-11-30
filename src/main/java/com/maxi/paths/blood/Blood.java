package com.maxi.paths.blood;

import com.maxi.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Shared blood helpers (bleeding, colours) used by the vampire path, the Blood Countess and other bosses. */
public final class Blood {
	private Blood() {}

	public static final int BLOOD = 0xFF2236, DARK = 0x8A0010;

	/** Adds bleeding stacks (at most 3, 5 with the vampire's passive), keeping the longer duration. */
	public static void bleed(LivingEntity t, Entity owner, int stacks, int duration) {
		if (!ModEffects.canBleed(t) || !t.isAlive()) return;
		int max = owner instanceof net.minecraft.server.level.ServerPlayer sp && com.maxi.magic.MagicState.get(sp).unlocked.contains("blood_p_bleed") ? 5 : 3;
		MobEffectInstance cur = t.getEffect(ModEffects.BLEEDING);
		int amp = cur == null ? stacks - 1 : Math.min(max, cur.getAmplifier() + stacks);
		int dur = cur == null ? duration : Math.max(duration, cur.getDuration());
		t.addEffect(new MobEffectInstance(ModEffects.BLEEDING, dur, Math.min(max, amp), false, true, true));
	}
}
