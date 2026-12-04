package com.maxi.magic;

import com.maxi.Maxi;
import com.maxi.boss.BloodCountess;
import com.maxi.boss.BoneKing;
import com.maxi.boss.BossBase;
import com.maxi.boss.RitualItem;
import com.maxi.boss.Rituals;
import com.maxi.boss.StoneColossus;
import com.maxi.boss.Urgrund;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

/**
 * The Maxi advancement tab. Every advancement uses the impossible trigger (see datagen/MaxiDataGen) and is granted from code:
 * {@link #award} is the only door. Hooks that are not in the spot where the thing happens (boss kill, ritual start) live in {@link #init}.
 */
public final class MaxiAdvancements {
	private static final String CRITERION = "done";

	private MaxiAdvancements() {}

	/** Grants advancement maxi:id to the player (does nothing when it is already done or does not exist). */
	public static void award(ServerPlayer p, String id) {
		if (p == null || p.server == null) return;
		AdvancementHolder h = p.server.getAdvancements().get(Maxi.id(id));
		if (h == null) return;
		if (!p.getAdvancements().getOrStartProgress(h).isDone()) p.getAdvancements().award(h, CRITERION);
	}

	public static void init() {
		// a boss falls: everyone close (the killer first) gets its advancement
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (!(e instanceof BossBase b) || b.isMinion() || !(e.level() instanceof ServerLevel l)) return;
			String id = e instanceof StoneColossus ? "boss_colossus" : e instanceof BloodCountess ? "boss_countess" : e instanceof BoneKing ? "boss_king" : e instanceof Urgrund ? "boss_urgrund" : null;
			if (id == null) return;
			if (src.getEntity() instanceof ServerPlayer k) award(k, id);
			for (ServerPlayer p : l.players()) if (p.distanceToSqr(e) < 64 * 64) award(p, id);
		});
		// a ritual focus used on a circle that is built right: the ritual begins (RitualItem.useOn runs the same check next)
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel l && player instanceof ServerPlayer sp && player.getItemInHand(hand).getItem() instanceof RitualItem r
					&& Rituals.check(l, hit.getBlockPos(), r.kind, sp) == null) award(sp, "ritual");
			return InteractionResult.PASS;
		});
	}
}
