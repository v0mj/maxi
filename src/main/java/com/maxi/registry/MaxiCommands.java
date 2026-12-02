package com.maxi.registry;

import com.maxi.boss.RitualItem;
import com.maxi.boss.Rituals;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.paths.necro.Minions;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collection;
import java.util.List;

/**
 * /maxi … test helpers for operators, with tab completion everywhere. Every command that changes a player takes an
 * optional target ([spieler]: a name or a selector like @a, @p, @a[distance=..10]); without one it is you. /maxi cast
 * makes players cast any skill at targets you name, /maxi decay sets the decay on any creatures.
 */
public final class MaxiCommands {
	private static final List<String> PATHS = List.of("earth", "blood", "necro", "alchemy", "nature", "time", "light", "bone", "decay");
	private static final List<String> BOSSES = List.of("colossus", "countess", "king", "urgrund");
	private static final SuggestionProvider<CommandSourceStack> PATH_S = (c, b) -> SharedSuggestionProvider.suggest(PATHS, b);
	private static final SuggestionProvider<CommandSourceStack> BOSS_S = (c, b) -> SharedSuggestionProvider.suggest(BOSSES, b);
	private static final SuggestionProvider<CommandSourceStack> SKILL_S = (c, b) -> SharedSuggestionProvider.suggest(Skills.all().stream().map(SkillNode::id), b);
	private static final SuggestionProvider<CommandSourceStack> CAST_S = (c, b) -> SharedSuggestionProvider.suggest(Skills.all().stream().map(SkillNode::id).filter(id -> Skills.get(id) != null), b);

	private MaxiCommands() {}

	private static PathType path(CommandContext<CommandSourceStack> c) {
		return PathType.byId(StringArgumentType.getString(c, "path"));
	}

	/** What a command does to one player; returns the message (null: nothing done). */
	@FunctionalInterface
	private interface Each { String apply(CommandContext<CommandSourceStack> c, ServerPlayer p) throws CommandSyntaxException; }

	/** Runs fn on the named players (or on you), syncs them and reports. */
	private static int each(CommandContext<CommandSourceStack> c, boolean targeted, Each fn) throws CommandSyntaxException {
		Collection<ServerPlayer> ps = targeted ? EntityArgument.getPlayers(c, "players") : List.of(c.getSource().getPlayerOrException());
		String msg = null;
		int done = 0;
		for (ServerPlayer p : ps) {
			String m = fn.apply(c, p);
			if (m == null) continue;
			msg = m;
			done++;
			MagicState.get(p).dirty = true;
			MagicState.sync(p);
		}
		if (msg == null) return 0;
		String who = !targeted ? "" : done == 1 ? " (" + ps.iterator().next().getGameProfile().getName() + ")" : " (" + done + " Spieler)";
		String out = msg + who;
		c.getSource().sendSuccess(() -> Component.literal("[Maxi] " + out).withStyle(ChatFormatting.GRAY), true);
		return done;
	}

	/** A command node that works on you, or with an optional [spieler] on the players named. */
	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T players(T node, Each fn) {
		return node.executes(c -> each(c, false, fn)).then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, true, fn)));
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(Commands.literal("maxi").requires(s -> s.hasPermission(2))
				.executes(c -> {
					c.getSource().sendSuccess(() -> Component.literal(String.join("\n",
							"[spieler] = optional: Name oder Selektor (@a, @p, @a[distance=..10]); ohne = du",
							"/maxi path <pfad> [spieler] – Pfad geben",
							"/maxi xp <pfad> <menge> [spieler] – Pfad-XP",
							"/maxi points <pfad> <anzahl> [spieler] – Skillpunkte",
							"/maxi unlock <skill> [spieler] – einen Skill freischalten",
							"/maxi unlockall <pfad> [spieler] – ganzen Pfad freischalten",
							"/maxi fill [spieler] – Ressourcen voll, Abklingzeiten weg",
							"/maxi heart [spieler] – Zweites Herz einpflanzen",
							"/maxi reset [spieler] – alles vergessen",
							"/maxi cast <skill> <ziele> [wirker] [sekunden] – Wirker zaubert auf jedes Ziel (kostenlos; gehaltene Skills so lange)",
							"/maxi decay <ziele> <0..100> – Verfall auf Kreaturen setzen (0 = weg)",
							"/maxi boss <colossus|countess|king|urgrund> [ritual]",
							"/maxi perf start [label] | stop | status – Profiler: Bericht in run/perf/ (docs/perf.md)",
							"/maxi reload – config/maxi.json neu laden")).withStyle(ChatFormatting.GRAY), false);
					return 1;
				})
				.then(Commands.literal("path").then(players(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S), (c, p) -> {
					PathType path = path(c);
					MagicData m = MagicState.get(p);
					if (path == null || m.has(path) || m.paths.size() >= 2) return null;
					m.paths.add(path);
					m.points.put(path, m.points(path) + 1);
					m.unlocked.add(Skills.firstOf(path));
					for (int i = 0; i < 5; i++) if (m.bar[i] == null) { m.bar[i] = Skills.firstOf(path); break; }
					return "Pfad " + path.id + " gegeben";
				})))
				.then(Commands.literal("xp").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S)
						.then(players(Commands.argument("amount", IntegerArgumentType.integer(1)).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("100", "1000", "6000"), b)), (c, p) -> {
							PathType path = path(c);
							if (path == null) return null;
							MagicServer.addXp(p, path, IntegerArgumentType.getInteger(c, "amount"));
							return "XP gegeben";
						}))))
				.then(Commands.literal("points").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S)
						.then(players(Commands.argument("amount", IntegerArgumentType.integer(0)).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("5", "20", "50"), b)), (c, p) -> {
							PathType path = path(c);
							if (path == null) return null;
							MagicState.get(p).points.put(path, IntegerArgumentType.getInteger(c, "amount"));
							return "Punkte gesetzt";
						}))))
				.then(Commands.literal("unlock").then(players(Commands.argument("skill", StringArgumentType.word()).suggests(SKILL_S), (c, p) -> {
					SkillNode n = Skills.node(StringArgumentType.getString(c, "skill"));
					if (n == null) return null;
					MagicState.get(p).unlocked.add(n.id());
					return n.id() + " freigeschaltet";
				})))
				.then(Commands.literal("unlockall").then(players(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S), (c, p) -> {
					PathType path = path(c);
					if (path == null) return null;
					MagicData m = MagicState.get(p);
					for (SkillNode n : Skills.of(path)) {
						if (n.kind() == SkillNode.Kind.MASTERY && m.hybrid()) continue;
						m.unlocked.add(n.id());
					}
					m.level.put(path, Math.max(m.level(path), Skills.MASTERY_LEVEL));
					return "Pfad " + path.id + " komplett freigeschaltet";
				})))
				.then(Commands.literal("reload").executes(c -> {
					com.maxi.Config.load();
					for (ServerPlayer pl : c.getSource().getServer().getPlayerList().getPlayers()) {
						net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(pl, new Net.ConfigS2C(com.maxi.Config.json()));
						MagicState.sync(pl);
					}
					c.getSource().sendSuccess(() -> Component.literal("[Maxi] config/maxi.json neu geladen").withStyle(ChatFormatting.GREEN), true);
					return 1;
				}))
				.then(players(Commands.literal("fill"), (c, p) -> { fill(MagicState.get(p)); return "Aufgefüllt"; }))
				.then(players(Commands.literal("heart"), (c, p) -> { MagicState.get(p).secondHeart = true; return "Zweites Herz eingepflanzt"; }))
				// /maxi perf start [label] | stop | status: dev profiler (docs/perf.md), reports in run/perf/
				.then(Commands.literal("perf")
						.then(Commands.literal("start").executes(c -> perf(c, com.maxi.perf.Perf.start(c.getSource().getServer(), null)))
								.then(Commands.argument("label", StringArgumentType.word()).executes(c -> perf(c, com.maxi.perf.Perf.start(c.getSource().getServer(), StringArgumentType.getString(c, "label"))))))
						.then(Commands.literal("stop").executes(c -> perf(c, com.maxi.perf.Perf.stop(c.getSource().getServer()))))
						.then(Commands.literal("status").executes(c -> perf(c, com.maxi.perf.Perf.running() ? "Perf-Messung läuft." : "Keine Perf-Messung aktiv."))))
				.then(Commands.literal("demo").then(Commands.literal("light").executes(c -> {
					com.maxi.paths.light.LightDemo.run(c.getSource().getPlayerOrException());
					return 1;
				})).then(Commands.literal("m1").executes(c -> {
					com.maxi.paths.light.LightDemo.m1(c.getSource().getPlayerOrException());
					return 1;
				})).then(Commands.literal("show").then(Commands.argument("what", StringArgumentType.word()).executes(c -> {
					com.maxi.paths.light.LightDemo.show(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"));
					return 1;
				}))))
				.then(players(Commands.literal("reset"), (c, p) -> {
					Minions.releaseAll(p);
					MagicState.get(p).resetPaths();
					MagicState.get(p).secondHeart = false;
					return "Zurückgesetzt";
				}))
				// /maxi cast <skill> <ziele> [wirker] [sekunden]
				.then(Commands.literal("cast").then(Commands.argument("skill", StringArgumentType.word()).suggests(CAST_S)
						.then(Commands.argument("targets", EntityArgument.entities())
								.executes(c -> cast(c, false, 3))
								.then(Commands.argument("casters", EntityArgument.players())
										.executes(c -> cast(c, true, 3))
										.then(Commands.argument("seconds", FloatArgumentType.floatArg(0.1f, 30f))
												.executes(c -> cast(c, true, FloatArgumentType.getFloat(c, "seconds"))))))))
				// /maxi decay <ziele> <0..100>
				.then(Commands.literal("decay").then(Commands.argument("targets", EntityArgument.entities())
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0, 100)).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("0", "20", "45", "70", "95"), b)).executes(c -> {
							float v = FloatArgumentType.getFloat(c, "amount");
							ServerPlayer src = c.getSource().getPlayer();
							int n = 0;
							for (Entity e : EntityArgument.getEntities(c, "targets")) if (e instanceof LivingEntity le) { com.maxi.paths.decay.Decay.set(le, v, src); n++; }
							int done = n;
							c.getSource().sendSuccess(() -> Component.literal("[Maxi] Verfall " + (int) v + " auf " + done + " Kreatur(en)").withStyle(ChatFormatting.GRAY), true);
							return n;
						}))))
				.then(Commands.literal("boss").then(Commands.argument("kind", StringArgumentType.word()).suggests(BOSS_S)
						.executes(c -> boss(c, false))
						.then(Commands.argument("ritual", BoolArgumentType.bool()).executes(c -> boss(c, BoolArgumentType.getBool(c, "ritual"))))))));
	}

	private static int perf(CommandContext<CommandSourceStack> c, String msg) {
		c.getSource().sendSuccess(() -> Component.literal("[Maxi] " + msg).withStyle(ChatFormatting.GRAY), true);
		return 1;
	}

	/** Every resource full, every cooldown gone. */
	private static void fill(MagicData m) {
		m.stamina = m.maxStamina();
		m.blood = m.maxBlood();
		m.souls = m.maxSouls();
		m.reagents = m.maxReagents();
		m.sap = m.maxSap();
		m.chronos = m.maxChronos();
		m.light = m.maxLight();
		m.essence = m.maxEssence();
		m.entropy = m.maxEntropy();
		m.cooldowns.clear();
	}

	/**
	 * Each caster turns to each target in turn and casts the skill at it, free (resources filled, cooldown cleared, the
	 * skill unlocked for the cast). A held skill is held for seconds, then let go. Casts follow each other a little apart.
	 */
	private static int cast(CommandContext<CommandSourceStack> c, boolean casters, float seconds) throws CommandSyntaxException {
		String id = StringArgumentType.getString(c, "skill");
		Skill s = Skills.get(id);
		if (s == null) { c.getSource().sendFailure(Component.literal("[Maxi] Kein zauberbarer Skill: " + id)); return 0; }
		Collection<? extends Entity> targets = EntityArgument.getEntities(c, "targets");
		Collection<ServerPlayer> who = casters ? EntityArgument.getPlayers(c, "casters") : List.of(c.getSource().getPlayerOrException());
		int hold = Math.max(2, Math.round(seconds * 20));
		int step = s.channelled() ? hold + 6 : 8, delay = 0, n = 0;
		for (ServerPlayer p : who) for (Entity t : targets) {
			if (t == p) continue;
			n++;
			Scheduler.after(delay, () -> castAt(p, s, t, hold));
			delay += step;
		}
		int done = n;
		c.getSource().sendSuccess(() -> Component.literal("[Maxi] " + id + ": " + done + " Zauber").withStyle(ChatFormatting.GRAY), true);
		return n;
	}

	private static void castAt(ServerPlayer p, Skill s, Entity t, int hold) {
		if (!p.isAlive() || !t.isAlive() || t.level() != p.level()) return;
		p.lookAt(EntityAnchorArgument.Anchor.EYES, t instanceof LivingEntity le ? le.getEyePosition() : t.position());
		MagicData d = MagicState.get(p);
		fill(d);
		boolean had = d.unlocked.contains(s.id());
		d.unlocked.add(s.id());
		if (s.channelled()) {
			// held through a free bar slot, the way a player holds it, then let go
			String old = d.bar[4];
			d.bar[4] = s.id();
			MagicServer.startChannel(p, 4);
			d.bar[4] = old;
			Scheduler.after(hold, () -> MagicServer.stopChannel(p));
		} else if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		if (!had) d.unlocked.remove(s.id());
		d.dirty = true;
	}

	private static int boss(CommandContext<CommandSourceStack> c, boolean ritual) throws CommandSyntaxException {
		ServerPlayer p = c.getSource().getPlayerOrException();
		RitualItem.Kind k = switch (StringArgumentType.getString(c, "kind")) {
			case "colossus" -> RitualItem.Kind.EARTH;
			case "countess" -> RitualItem.Kind.BLOOD;
			case "king" -> RitualItem.Kind.NECRO;
			case "urgrund" -> RitualItem.Kind.URGRUND;
			default -> null;
		};
		if (k == null) return 0;
		Rituals.spawn(p.serverLevel(), k, p.blockPosition().relative(p.getDirection(), 8).above(k == RitualItem.Kind.BLOOD || k == RitualItem.Kind.URGRUND ? 3 : 0), ritual);
		return 1;
	}
}
