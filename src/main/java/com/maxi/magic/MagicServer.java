package com.maxi.magic;

import com.maxi.fx.Fx;
import com.maxi.net.Net;
import com.maxi.paths.necro.Minions;
import com.maxi.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Server-side rules for paths, the tree, the skill bar and casting. */
public final class MagicServer {
	private MagicServer() {}

	public static void tell(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
	}

	/** Why this player cannot take up the path (a lang key), or null if a grimoire of it would awaken it. */
	public static String pathBlocker(MagicData d, PathType path) {
		if (d.has(path)) return "msg.maxi.path.already";
		if (d.paths.size() >= 2) return "msg.maxi.path.max";
		if (d.mastered()) return "msg.maxi.path.mastered";
		return null;
	}

	/** Awaken a path from its grimoire (server side; the caller consumes the book). False if the rules forbid it. */
	public static boolean unlockPath(ServerPlayer p, PathType path) {
		MagicData d = MagicState.get(p);
		String why = pathBlocker(d, path);
		if (why != null) { tell(p, why); return false; }
		d.paths.add(path);
		d.points.put(path, 1);
		d.level.put(path, 0);
		d.xp.put(path, 0);
		String first = Skills.firstOf(path);
		d.unlocked.add(first);
		autoBar(d, first);
		if (path == PathType.EARTH) d.stamina = d.maxStamina();
		if (path == PathType.NATURE) d.sap = d.maxSap();
		if (path == PathType.TIME) d.chronos = d.maxChronos();
		if (path == PathType.LIGHT) d.light = d.maxLight();
		if (path == PathType.BONE) d.essence = d.maxEssence();
		if (path == PathType.FATE) d.powder = d.maxPowder();
		if (path == PathType.MIRROR) d.mercury = d.maxMercury();
		if (path == PathType.WIND) d.breath = d.maxBreath();
		if (path == PathType.ALCHEMY) d.reagents = d.maxReagents();
		d.dirty = true;
		ServerLevel level = p.serverLevel();
		Fx.pathAwaken(level, p, path);
		level.playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8f, 0.7f);
		level.playSound(null, p.blockPosition(), com.maxi.item.Grimoires.awakenSound(path), SoundSource.PLAYERS, 1f, 0.9f);
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(6, 40, 16));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable(path.nameKey()).withColor(path.color)));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("title.maxi.path.awakened").withStyle(ChatFormatting.GRAY)));
		p.sendSystemMessage(Component.translatable("msg.maxi.path.chosen", Component.translatable(path.nameKey()).withColor(path.color)));
		if (d.hybrid()) p.sendSystemMessage(Component.translatable("msg.maxi.path.hybrid").withStyle(ChatFormatting.DARK_RED));
		MaxiAdvancements.award(p, "root");
		MaxiAdvancements.award(p, "awakened");
		MaxiAdvancements.award(p, "path_" + path.id);
		if (d.hybrid()) MaxiAdvancements.award(p, "hybrid");
		MagicState.sync(p);
		return true;
	}

	private static void autoBar(MagicData d, String skill) {
		for (String s : d.bar) if (skill.equals(s)) return;
		for (int i = 0; i < 5; i++) if (d.bar[i] == null) { d.bar[i] = skill; return; }
	}

	public static void unlock(ServerPlayer p, String id) {
		MagicData d = MagicState.get(p);
		SkillNode n = Skills.node(id);
		if (n == null) return;
		String why = Skills.blocker(d, n);
		if (why != null) { tell(p, why); return; }
		d.points.put(n.path(), d.points(n.path()) - com.maxi.Config.points(n));
		d.unlocked.add(id);
		if (n.castable()) autoBar(d, id);
		d.dirty = true;
		if (n.kind() == SkillNode.Kind.MASTERY) {
			Fx.pathAwaken(p.serverLevel(), p, n.path());
			p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 0.8f);
			p.sendSystemMessage(Component.translatable("msg.maxi.mastered", Component.translatable(n.nameKey())).withColor(n.path().color));
			MaxiAdvancements.award(p, "mastery");
		} else {
			p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.2f);
		}
		MagicState.sync(p);
	}

	public static void setBar(ServerPlayer p, int slot, String skill) {
		if (slot < 0 || slot >= 5) return;
		MagicData d = MagicState.get(p);
		if (skill.isEmpty()) { d.bar[slot] = null; }
		else {
			if (!d.unlocked.contains(skill) || Skills.get(skill) == null) return;
			for (int i = 0; i < 5; i++) if (skill.equals(d.bar[i])) d.bar[i] = d.bar[slot];
			d.bar[slot] = skill;
		}
		d.dirty = true;
		MagicState.sync(p);
	}

	private static final class Channel { final Skill skill; int t; Channel(Skill s) { skill = s; } }
	private static final java.util.Map<java.util.UUID, Channel> CHANNELS = new java.util.HashMap<>();

	public static boolean channelling(ServerPlayer p) { return CHANNELS.containsKey(p.getUUID()); }

	/** Server stop: no channel outlives its world. */
	public static void clearState() { CHANNELS.clear(); }

	public static void startChannel(ServerPlayer p, int slot) {
		ChargeStance.stop(p);
		if (slot < 0 || slot >= 5 || p.isSpectator() || !p.isAlive() || channelling(p) || com.maxi.paths.bone.Ossuary.ripped(p) || com.maxi.paths.bone.SkeletonRipEntity.busy(p) || com.maxi.paths.time.TimeZones.stopped(p) || com.maxi.paths.wind.WindBreath.choked(p)) return;
		MagicData d = MagicState.get(p);
		Skill s = Skills.get(d.bar[slot]);
		if (s == null || !s.channelled() || !d.unlocked.contains(s.id()) || !d.has(s.path())) { cast(p, slot); return; }
		Long until = d.cooldowns.get(s.id());
		if (until != null && until > p.serverLevel().getGameTime()) return;
		if (!canAfford(p, d, s)) { tell(p, "msg.maxi.cost." + s.path().id); return; }
		pay(p, d, s);
		com.maxi.paths.mirror.MirrorCopies.noteCast(p, s.id());
		CHANNELS.put(p.getUUID(), new Channel(s));
		Net.pose(p, s.pose().ordinal(), 14, s.id());
		d.dirty = true;
	}

	public static void stopChannel(ServerPlayer p) {
		Channel c = CHANNELS.remove(p.getUUID());
		if (c == null) return;
		MagicData d = MagicState.get(p);
		int cd = com.maxi.Config.cooldown(c.skill);
		if (cd > 0) d.cooldowns.put(c.skill.id(), p.serverLevel().getGameTime() + cd);
		addXp(p, c.skill.path(), (int) Math.round((2 + c.t / 20) * com.maxi.Config.D.progression.castXpMultiplier));
		d.dirty = true;
	}

	/** Upkeep for channels: pays amount of the path's resource, false when you can't. */
	public static boolean upkeep(ServerPlayer p, MagicData d, PathType path, float amount) {
		if (p.getAbilities().instabuild || amount <= 0) return true;
		switch (path) {
			case EARTH -> { if (d.stamina < amount) return false; d.stamina -= amount; }
			case NECRO -> { if (d.souls < amount) return false; d.souls -= (int) Math.ceil(amount); }
			case ALCHEMY -> { if (d.reagents < amount) return false; d.reagents -= amount; }
			case NATURE -> { if (d.sap < amount) return false; d.sap -= amount; }
			case TIME -> { if (d.chronos < amount) return false; d.chronos -= amount; }
			case LIGHT -> { if (d.light < amount) return false; d.light -= amount; }
			case BONE -> { if (d.essence < amount) return false; d.essence -= amount; }
			case FATE -> { if (d.powder < amount) return false; d.powder -= amount; com.maxi.paths.fate.Fate.paid(p); }
			case MIRROR -> { if (d.mercury < amount) return false; d.mercury -= amount; }
			case WIND -> { if (d.breath < amount) return false; d.breath -= amount; }
			case BLOOD -> { if (d.blood + (p.getHealth() - 1f) * 5f < amount) return false; payBlood(p, d, amount); }
		}
		d.dirty = true;
		return true;
	}

	static void tickChannel(ServerPlayer p, MagicData d) {
		Channel c = CHANNELS.get(p.getUUID());
		if (c == null) return;
		if (!p.isAlive() || p.isSpectator()) { stopChannel(p); return; }
		boolean go;
		try { go = c.skill.channel().tick(p, d, d.power(c.skill.path()), c.t); } catch (Exception e) { com.maxi.Maxi.LOG.error("Channel failed", e); go = false; }
		c.t++;
		if (c.t % 10 == 0) Net.pose(p, c.skill.pose().ordinal(), 14, c.skill.id());
		if (!go || c.t >= c.skill.maxHold()) stopChannel(p);
	}

	public static void cast(ServerPlayer p, int slot) {
		ChargeStance.stop(p);
		if (slot < 0 || slot >= 5 || p.isSpectator() || !p.isAlive() || com.maxi.paths.bone.Ossuary.ripped(p) || com.maxi.paths.bone.SkeletonRipEntity.busy(p) || com.maxi.paths.time.TimeZones.stopped(p) || com.maxi.paths.wind.WindBreath.choked(p)) return; // held in stopped time / air pulled out by Atemraub: no casting
		MagicData d = MagicState.get(p);
		Skill s = Skills.get(d.bar[slot]);
		if (s == null || !d.unlocked.contains(s.id()) || !d.has(s.path())) return;
		if (s.channelled()) { startChannel(p, slot); return; }
		long now = p.serverLevel().getGameTime();
		// Mirror mastery (Task 5): while the body is liquid metal, Spiegelsprung costs nothing and has no cooldown
		// ... and the second press of a running Zeitschleife (Zuendung mastery) is its rewind: free as well (BombLoop.free)
		boolean free = com.maxi.paths.mirror.MirrorLiquid.free(p, s.id()) || com.maxi.paths.fate.BombLoop.free(p, s.id());
		Long until = d.cooldowns.get(s.id());
		if (!free && until != null && until > now) return;
		if (!free && !canAfford(p, d, s)) {
			tell(p, "msg.maxi.cost." + s.path().id);
			return;
		}
		if (!s.fn().cast(p, d, d.power(s.path()))) return;
		com.maxi.paths.mirror.MirrorCopies.noteCast(p, s.id());
		if (!free) pay(p, d, s);
		int cd = free ? 0 : com.maxi.paths.fate.FatePassives.cooldown(p, s.path(), com.maxi.Config.cooldown(s)); // Kurze Lunte
		if (cd > 0) d.cooldowns.put(s.id(), now + cd);
		float c0 = com.maxi.Config.cost(s);
		addXp(p, s.path(), (int) Math.round((s.path() == PathType.NECRO ? 2 + c0 / 2 : 2 + c0 / 10) * com.maxi.Config.D.progression.castXpMultiplier));
		if (s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		d.dirty = true;
	}

	static boolean canAfford(ServerPlayer p, MagicData d, Skill s) {
		if (p.getAbilities().instabuild) return true;
		return switch (s.path()) {
			case EARTH -> d.stamina >= com.maxi.Config.cost(s);
			case NECRO -> d.souls >= com.maxi.Config.cost(s);
			case ALCHEMY -> d.reagents >= com.maxi.Config.cost(s);
			case NATURE -> d.sap >= com.maxi.Config.cost(s);
			case TIME -> d.chronos >= com.maxi.Config.cost(s);
			case LIGHT -> d.light >= com.maxi.Config.cost(s);
			case BONE -> d.essence >= com.maxi.Config.cost(s);
			case FATE -> d.powder >= com.maxi.Config.cost(s);
			case MIRROR -> d.mercury >= com.maxi.Config.cost(s);
			case WIND -> d.breath >= com.maxi.Config.cost(s);
			case BLOOD -> d.blood + (p.getHealth() - 1f) * 5f >= com.maxi.Config.cost(s);
		};
	}

	static void pay(ServerPlayer p, MagicData d, Skill s) {
		if (p.getAbilities().instabuild) return;
		switch (s.path()) {
			case EARTH -> d.stamina -= com.maxi.Config.cost(s);
			case NECRO -> d.souls -= (int) com.maxi.Config.cost(s);
			case ALCHEMY -> d.reagents -= com.maxi.Config.cost(s);
			case NATURE -> d.sap -= com.maxi.Config.cost(s);
			case TIME -> d.chronos -= com.maxi.Config.cost(s);
			case LIGHT -> d.light -= com.maxi.Config.cost(s);
			case BONE -> d.essence -= com.maxi.Config.cost(s);
			case FATE -> { d.powder -= com.maxi.Config.cost(s); com.maxi.paths.fate.Fate.paid(p); }
			case MIRROR -> d.mercury -= com.maxi.Config.cost(s);
			case WIND -> d.breath -= com.maxi.Config.cost(s);
			case BLOOD -> payBlood(p, d, com.maxi.Config.cost(s));
		}
	}

	/** Blood from the reserve first, then from your own veins (5 blood = 1 HP). */
	public static void payBlood(ServerPlayer p, MagicData d, float cost) {
		if (d.blood >= cost) { d.blood -= cost; return; }
		float deficit = cost - d.blood;
		d.blood = 0;
		float hp = deficit / 5f;
		p.setHealth(Math.max(1f, p.getHealth() - hp));
		Fx.selfBleed(p.serverLevel(), p);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.8f, 0.6f);
	}

	public static void addXp(ServerPlayer p, PathType path, int amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(path)) return;
		// Elixir of Wisdom: x2 (amplifier 0) or x3 (amplifier 1) magic XP while it lasts
		var boost = p.getEffect(com.maxi.registry.ModEffects.MAGIC_BOOST);
		if (boost != null && amount > 0) amount *= boost.getAmplifier() + 2;
		int xp = d.xp(path) + amount, lvl = d.level(path);
		boolean up = false;
		while (xp >= MagicData.xpNeeded(lvl)) {
			xp -= MagicData.xpNeeded(lvl);
			lvl++;
			d.points.put(path, d.points(path) + 1);
			up = true;
		}
		d.xp.put(path, xp);
		d.level.put(path, lvl);
		d.dirty = true;
		if (up) {
			p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
			p.displayClientMessage(Component.translatable("msg.maxi.levelup", Component.translatable(path.nameKey()), lvl).withColor(path.color), true);
			if (lvl >= 10) MaxiAdvancements.award(p, "level_10");
			if (lvl >= Skills.MASTERY_LEVEL) MaxiAdvancements.award(p, "level_25");
		}
	}

	public static void minionCommand(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.NECRO)) return;
		d.minionMode = (d.minionMode + 1) % 3;
		if (d.minionMode == 2) Minions.setStayPoints(p);
		d.dirty = true;
		tell(p, "msg.maxi.minion.mode" + d.minionMode);
		p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 1f);
	}

	/** Every server tick for every player. */
	public static void tickPlayer(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (d.lostPath && p.tickCount > 40) {
			// the path this player walked was taken out of the mod: a blank grimoire to choose again
			d.lostPath = false;
			d.dirty = true;
			ItemStack book = new ItemStack(ModItems.GRIMOIRE);
			if (!p.getInventory().add(book)) p.drop(book, false);
			p.sendSystemMessage(Component.translatable("msg.maxi.path.removed").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		tickChannel(p, d);
		ChargeStance.tick(p, d);
		if (d.paths.isEmpty()) {
			if (d.dirty && p.tickCount % 2 == 0) MagicState.sync(p);
			return;
		}
		if (d.has(PathType.EARTH) && d.stamina < d.maxStamina()) {
			d.stamina = Math.min(d.maxStamina(), d.stamina + d.staminaRegen() * (float) com.maxi.Config.D.resources.regenMultiplier);
			if (p.tickCount % 5 == 0) d.dirty = true;
		}
		if (d.blood > d.maxBlood()) { d.blood = d.maxBlood(); d.dirty = true; }
		if (d.souls > d.maxSouls()) { d.souls = d.maxSouls(); d.dirty = true; }
		if (d.reagents > d.maxReagents()) { d.reagents = d.maxReagents(); d.dirty = true; }
		if (d.sap > d.maxSap()) { d.sap = d.maxSap(); d.dirty = true; }
		if (d.chronos > d.maxChronos()) { d.chronos = d.maxChronos(); d.dirty = true; }
		if (d.light > d.maxLight()) { d.light = d.maxLight(); d.dirty = true; }
		if (d.essence > d.maxEssence()) { d.essence = d.maxEssence(); d.dirty = true; }
		if (d.powder > d.maxPowder()) { d.powder = d.maxPowder(); d.dirty = true; }
		if (d.heat > d.maxHeat()) { d.heat = d.maxHeat(); d.dirty = true; }
		if (d.mercury > d.maxMercury()) { d.mercury = d.maxMercury(); d.dirty = true; }
		if (d.breath > d.maxBreath()) { d.breath = d.maxBreath(); d.dirty = true; }
		if (d.momentum > d.maxMomentum()) { d.momentum = d.maxMomentum(); d.dirty = true; }
		if (d.has(PathType.WIND)) com.maxi.paths.wind.Wind.tick(p, d); // breath regen and momentum every tick
		if (d.has(PathType.FATE)) com.maxi.paths.fate.Fate.tick(p, d); // powder regen and heat every tick
		if (p.tickCount % 20 == 0) {
			com.maxi.paths.alchemy.Alchemy.passive(p, d);
			com.maxi.paths.nature.Druid.passive(p, d); com.maxi.paths.nature.Druid.seedGlimmer(p);
			com.maxi.paths.time.TimeSkills.passive(p, d);
			com.maxi.paths.light.Paladin.passive(p, d);
			com.maxi.paths.blood.Vampire.passive(p, d);
			com.maxi.paths.bone.Ossuary.passive(p, d);
			com.maxi.paths.mirror.Mirror.passive(p, d);
			purgeWeapons(p);
		}
		if (d.dirty && p.tickCount % 2 == 0) MagicState.sync(p);
	}

	/** Path weapons only exist while you attack (drawn by the clients); old ones still lying in an inventory are removed. */
	static void purgeWeapons(ServerPlayer p) {
		var inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			var st = inv.getItem(i);
			if (st.is(com.maxi.registry.ModItems.LIGHT_HAMMER) || st.is(com.maxi.registry.ModItems.DRUID_STAFF) || st.is(com.maxi.registry.ModItems.BLOOD_SCYTHE))
				inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
		}
	}
}
