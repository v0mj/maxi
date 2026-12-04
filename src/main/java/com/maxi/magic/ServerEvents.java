package com.maxi.magic;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.paths.earth.EarthOrbit;
import com.maxi.paths.earth.EarthSkills;
import com.maxi.paths.earth.TerrainHealer;
import com.maxi.paths.necro.CorpseEntity;
import com.maxi.paths.necro.Minions;
import com.maxi.paths.necro.NecroSkills;
import com.maxi.registry.ModEffects;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ServerEvents {
	private ServerEvents() {}

	public static void init() {
		com.maxi.paths.time.TimeControl.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			Scheduler.tick(server);
			com.maxi.paths.time.TimeControl.tick(server);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				MagicServer.tickPlayer(p);
				tickStates(p);
				com.maxi.paths.Familiars.tick(p, MagicState.get(p));
			}
			Minions.tick(server);
			com.maxi.paths.fate.Fate.tick(server);
			com.maxi.paths.fate.Distortion.tick(server);
			// mirror: the parry window's scan and the copies' upkeep
			com.maxi.paths.mirror.MirrorParry.tick(server);
			com.maxi.paths.mirror.MirrorCopies.tick(server);
			com.maxi.paths.alchemy.Alchemy.tick(server);
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
			com.maxi.paths.fate.Fate.forget(h.player);
			com.maxi.paths.nature.Druid.forget(h.player);
			if (MagicServer.channelling(h.player)) MagicServer.stopChannel(h.player);
			ChargeStance.forget(h.player);
			com.maxi.paths.time.TimeControl.forgetPast(h.player);
			com.maxi.paths.earth.EarthOrbit.forget(h.player);
			com.maxi.paths.mirror.MirrorParry.forget(h.player);
			com.maxi.paths.mirror.MirrorCopies.forget(h.player);
		});
		ServerTickEvents.END_WORLD_TICK.register(level -> TerrainHealer.get(level).tick(level));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (ServerLevel l : server.getAllLevels()) TerrainHealer.get(l).healAll(l);
			Scheduler.clear();
			EarthOrbit.clear();
			Minions.clear();
			com.maxi.paths.time.TimeControl.clear();
			com.maxi.paths.Familiars.clear();
			// state keyed by game time or entity id: a new world starts with other times and ids
			com.maxi.paths.nature.Druid.clearState();
			com.maxi.paths.light.Paladin.clearState();
			com.maxi.paths.blood.Vampire.clearState();
			com.maxi.paths.bone.Ossuary.clearState();
			com.maxi.paths.bone.BoneOvergrowthEntity.clearState();
			com.maxi.paths.bone.SkeletonRipEntity.clearState();
			com.maxi.paths.fate.Fate.clearState();
			com.maxi.paths.fate.Distortion.clearState();
			com.maxi.paths.mirror.MirrorParry.clearState();
			com.maxi.paths.mirror.MirrorCopies.clearState();
			com.maxi.paths.alchemy.Alchemy.clearState();
			com.maxi.paths.alchemy.AlchemySkills.clearState();
			com.maxi.paths.earth.EarthSkills.clearState();
			ChargeStance.clearState();
			MagicServer.clearState();
		});
		ServerPlayConnectionEvents.JOIN.register((h, s, server) -> {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(h.getPlayer(), new com.maxi.net.Net.ConfigS2C(com.maxi.Config.json()));
			MagicState.sync(h.getPlayer());
			ChargeStance.forget(h.getPlayer());
			com.maxi.paths.mirror.MirrorCopies.sync(h.getPlayer());
			com.maxi.item.HandbookItem.giveOnce(h.getPlayer());
		});
		ServerLifecycleEvents.SERVER_STARTING.register(server -> com.maxi.Config.load());
		ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> { MagicState.get(newP).dirty = true; com.maxi.paths.time.TimeControl.forgetPast(newP); });
		// Rewind keeps no dimension: a new world means a new past
		net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> com.maxi.paths.time.TimeControl.forgetPast(p));
		ServerPlayerEvents.COPY_FROM.register((oldP, newP, alive) -> MagicState.get(newP).dirty = true);

		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof Mob m && Minions.isMinion(m)) Minions.install(m);
		});

		// No drops and no duplication from temporary Earth walls.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (level instanceof ServerLevel sl && TerrainHealer.get(sl).isTemp(pos)) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
				return false;
			}
			return true;
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ServerEvents::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			if (e instanceof ServerPlayer hit && taken > 0) ChargeStance.interrupt(hit);
			if (taken > 0) com.maxi.paths.time.TimeControl.recordDamage(e, taken);
			if (src.getEntity() instanceof ServerPlayer p && src.getDirectEntity() == p && !src.is(SpellDamage.SPELL) && taken > 0)
				com.maxi.paths.blood.Vampire.onMeleeHit(p, e, taken);
			if (src.getEntity() instanceof LivingEntity a && src.getDirectEntity() == a && !src.is(SpellDamage.SPELL) && taken > 0)
				com.maxi.paths.bone.BoneOvergrowthEntity.onMelee(a, e);
			// the Alchemist: an acid elixir marks whoever you strike; a frost elixir marks whoever strikes you
			if (src.getEntity() instanceof ServerPlayer p && src.getDirectEntity() == p && !src.is(SpellDamage.SPELL) && taken > 0)
				com.maxi.paths.alchemy.Alchemy.onMelee(p, e);
			if (taken > 0) com.maxi.paths.alchemy.Alchemy.onHurt(e, src);
			if (taken > 0) com.maxi.paths.fate.Fate.onHurt(e, src, taken);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> !(e instanceof ServerPlayer p && (com.maxi.paths.nature.Druid.tryRebirth(p) || NecroSkills.tryLichVeil(p))));
		ServerLivingEntityEvents.AFTER_DEATH.register(ServerEvents::afterDeath);
	}

	private static void tickStates(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (d.paths.isEmpty()) return;
		long now = p.serverLevel().getGameTime();
		if (d.leapUntil > now) {
			if (d.leapUntil - now < 132 && p.onGround()) { d.leapUntil = 0; EarthSkills.land(p, d); }
		}
		if (d.has(PathType.EARTH)) {
			int c = EarthOrbit.count(p);
			if (c != d.orbitCount) { d.orbitCount = c; d.dirty = true; }
		}
		if (d.stoneSkinUntil > now) interceptProjectiles(p);
		if (d.stoneSkinUntil > now && p.tickCount % 6 == 0)
			Fx.send(p.serverLevel(), Fx.opt(ModParticles.GLOW, 0xE0B060, 0.2f, 10, 0), p.position().add(0, 1, 0), 2, 0.4, 0);
	}

	/** Stone Skin: an orbiting block flies into any projectile about to hit you and both shatter. */
	private static void interceptProjectiles(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		for (net.minecraft.world.entity.projectile.Projectile pr : l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, p.getBoundingBox().inflate(3.2))) {
			if (pr.getOwner() == p || Minions.allied(pr.getOwner(), p)) continue;
			if (pr instanceof com.maxi.paths.earth.FlyingBlockEntity fb && fb.orbiting()) continue;
			if (pr instanceof com.maxi.paths.SpellProjectile sp && sp.mode() != com.maxi.paths.SpellProjectile.FLY) continue;
			if (pr instanceof net.minecraft.world.entity.projectile.AbstractArrow ar && ar.onGround()) continue;
			Vec3 v = pr.getDeltaMovement();
			if (v.lengthSqr() < 0.01 || c.subtract(pr.position()).dot(v) <= 0) continue; // not coming at us
			com.maxi.paths.earth.FlyingBlockEntity b = com.maxi.paths.earth.EarthOrbit.take(p, pr.position().subtract(p.getEyePosition()).normalize());
			if (b == null) return;
			Vec3 at = pr.position();
			b.shatter(l, at);
			pr.discard();
			l.playSound(null, BlockPos.containing(at), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.7f);
		}
	}

	private static boolean allowDamage(LivingEntity e, DamageSource src, float amount) {
		// minions never hurt their owner or each other, and the owner never hurts them by accident
		if (src.getEntity() != null && src.getEntity() != e && Minions.allied(src.getEntity(), e)) return false;
		// a player curled up in a rebirth cocoon cannot be hurt (only /kill and the void get through)
		if (com.maxi.paths.nature.Druid.cocooned(e) && !src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		// time: a creature held in stopped time stores the blow instead (it lands when time runs again)
		if (com.maxi.paths.time.TimeControl.absorb(e, src, amount)) return false;
		// your own vials and their splashes never hurt you
		if (com.maxi.paths.alchemy.Alchemy.ownSplash(e, src)) return false;
		if (e instanceof ServerPlayer p) {
			// mirror: a parry window throws blows and shots back before anything else sees them
			if (com.maxi.paths.mirror.MirrorParry.allow(p, src, amount)) return false;
			MagicData d = MagicState.get(p);
			long now = p.serverLevel().getGameTime();
			if (d.mistUntil > now) return false;
			// Fate: a misfortune arrow of your own never hurts you; Luck of the Hunted turns some projectiles aside
			if (com.maxi.paths.fate.Fate.luck(p, src)) return false;
			if (src.getEntity() != null && src.getEntity() != p && com.maxi.paths.time.TimeSkills.dodge(p, d)) return false;
			if (d.leapUntil > now && src.is(DamageTypeTags.IS_FALL)) return false;
			if (d.stoneSkinUntil > now && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !src.is(DamageTypeTags.IS_FALL)
					&& EarthOrbit.consumeOne(p)) {
				Fx.debris(p.serverLevel(), p.position().add(0, 1, 0), Blocks.STONE.defaultBlockState(), 12, 0.4);
				return false;
			}
		}
		return true;
	}

	private static void afterDeath(LivingEntity dead, DamageSource src) {
		if (!(dead.level() instanceof ServerLevel l)) return;
		com.maxi.paths.fate.Fate.onDeath(dead);
		boolean boss = dead instanceof BossBase bb && !bb.isMinion();
		// path XP for spell kills
		SpellDamage.Credit c = SpellDamage.credit(dead);
		ServerPlayer killer = c != null ? l.getServer().getPlayerList().getPlayer(c.player()) : src.getEntity() instanceof ServerPlayer sp ? sp : null;
		if (c != null && killer != null) MagicServer.addXp(killer, c.path(), boss ? com.maxi.Config.D.progression.bossKillXp : (int) Math.round((6 + Math.min(25, dead.getMaxHealth() / 5)) * com.maxi.Config.D.progression.killXpMultiplier));

		// bone: every kill feeds the marrow
		if (killer != null) com.maxi.paths.bone.Ossuary.onKill(killer, dead);
		// the Philosopher's Stone: alchemy kills leave gold
		if (killer != null) com.maxi.paths.alchemy.Alchemy.onKill(dead, killer);

		// blood: killing a bleeding creature floods you with its blood
		if (killer != null && dead.hasEffect(ModEffects.BLEEDING)) {
			MagicData d = MagicState.get(killer);
			if (d.has(PathType.BLOOD)) {
				d.blood = Math.min(d.maxBlood(), d.blood + 12 + dead.getMaxHealth() / 3);
				d.dirty = true;
				com.maxi.net.Net.beam(l, dead.position().add(0, dead.getBbHeight() * 0.5, 0), killer.position().add(0, 1.1, 0), 0xFF2236, 1);
			}
		}

		// curse spreads to the nearest creatures
		if (dead.hasEffect(ModEffects.CURSE)) {
			LivingEntity owner = killer;
			l.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(6), x -> x != dead && x.isAlive() && !(x instanceof Player) && SpellDamage.canHit(owner, x))
					.stream().limit(2).forEach(x -> {
						NecroSkills.applyCurse(x, 160);
						com.maxi.net.Net.beam(l, dead.position().add(0, 0.8, 0), x.position().add(0, x.getBbHeight() * 0.5, 0), 0x3A6A3A, 3);
					});
		}

		if (Minions.isMinion(dead)) return;

		// necromancy: souls for every death near a necromancer, corpses to raise
		boolean necroNear = false, masterNear = false;
		for (ServerPlayer p : l.players()) {
			if (p.distanceTo(dead) > 32) continue;
			MagicData d = MagicState.get(p);
			if (!d.has(PathType.NECRO)) continue;
			necroNear = true;
			if (d.unlocked.contains("necro_bossraise")) masterNear = true;
			if (p.distanceTo(dead) <= 20) {
				int n = boss ? 15 : 1 + (d.unlocked.contains("necro_p_harvest") ? 1 : 0);
				NecroSkills.gainSouls(p, d, n);
				com.maxi.net.Net.beam(l, dead.position().add(0, dead.getBbHeight() * 0.5, 0), p.position().add(0, 1.2, 0), 0x5CFFB4, 3);
			}
		}
		if (necroNear && Minions.canRaise(dead) && (!(dead instanceof BossBase) || masterNear)) {
			CorpseEntity.of(l, dead, dead instanceof BossBase);
			Fx.souls(l, dead.position(), 6, 0.4);
		}
	}
}
