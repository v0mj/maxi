package com.maxi.magic;

import com.maxi.Maxi;
import com.maxi.paths.necro.Minions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** All spell damage goes through here: friendly-fire rules, PvP-always, kill credit for path XP. */
public final class SpellDamage {
	public static final ResourceKey<DamageType> SPELL = ResourceKey.create(Registries.DAMAGE_TYPE, Maxi.id("spell"));

	public record Credit(UUID player, PathType path, long time) {}

	private static final Map<LivingEntity, Credit> CREDIT = new WeakHashMap<>();

	private SpellDamage() {}

	/** Whether a spell from owner may hit target at all. */
	public static boolean canHit(Entity owner, Entity target) {
		if (!(target instanceof LivingEntity) || !target.isAlive() || target == owner) return false;
		if (owner == null) return true;
		UUID o = owner.getUUID();
		if (o.equals(MagicState.minionOwner(target))) return false;
		UUID ownerOfOwner = MagicState.minionOwner(owner);
		if (ownerOfOwner != null && (ownerOfOwner.equals(target.getUUID()) || ownerOfOwner.equals(MagicState.minionOwner(target)))) return false;
		if (target instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
		if (target instanceof Player && owner instanceof Player && !com.maxi.Config.D.general.magicHitsPlayers) return false;
		return true;
	}

	public static boolean hurt(LivingEntity target, Entity direct, Entity owner, PathType path, float amount) {
		if (!canHit(owner, target)) return false;
		var holder = target.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SPELL);
		// Players are hit without an attacker so a server's PvP switch never blocks magic ("immer").
		Entity cause = target instanceof Player ? null : owner;
		DamageSource src = new DamageSource(holder, direct == null ? owner : direct, cause);
		amount *= (float) com.maxi.Config.damage(path);
		target.invulnerableTime = 0;
		// mirror: a parrying walker catches the spell and keeps it as a copy
		if (target instanceof ServerPlayer mp && com.maxi.paths.mirror.MirrorParry.spell(mp, direct, owner)) return false;
		boolean hit = target.hurt(src, amount);
		if (hit && target instanceof ServerPlayer mp && owner instanceof ServerPlayer att) com.maxi.paths.mirror.MirrorCopies.noteSpellHit(mp, att);
		if (hit && owner instanceof ServerPlayer sp && path != null) CREDIT.put(target, new Credit(sp.getUUID(), path, target.level().getGameTime()));
		if (hit && owner instanceof LivingEntity lo) target.setLastHurtByMob(lo);
		return hit;
	}

	public static void knock(LivingEntity target, Vec3 from, double strength, double up) {
		Vec3 d = target.position().subtract(from).multiply(1, 0, 1);
		if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 0);
		else d = d.normalize();
		double res = 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
		target.push(d.x * strength * res, up * res, d.z * strength * res);
		target.hurtMarked = true;
	}

	public static Credit credit(LivingEntity e) {
		Credit c = CREDIT.get(e);
		return c != null && e.level().getGameTime() - c.time() < 200 ? c : null;
	}

	public static boolean ally(Entity a, Entity b) {
		return Minions.allied(a, b);
	}
}
