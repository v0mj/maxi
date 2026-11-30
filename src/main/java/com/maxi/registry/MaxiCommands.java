package com.maxi.registry;

import com.maxi.boss.RitualItem;
import com.maxi.boss.Rituals;
import com.maxi.magic.*;
import com.maxi.paths.necro.Minions;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** /maxi … test helpers for operators, with tab completion everywhere. */
public final class MaxiCommands {
	private static final List<String> PATHS = List.of("earth", "blood", "necro", "water", "nature", "time", "light", "bone");
	private static final List<String> BOSSES = List.of("colossus", "countess", "king", "urgrund");
	private static final SuggestionProvider<CommandSourceStack> PATH_S = (c, b) -> SharedSuggestionProvider.suggest(PATHS, b);
	private static final SuggestionProvider<CommandSourceStack> BOSS_S = (c, b) -> SharedSuggestionProvider.suggest(BOSSES, b);
	private static final SuggestionProvider<CommandSourceStack> SKILL_S = (c, b) -> SharedSuggestionProvider.suggest(Skills.all().stream().map(SkillNode::id), b);

	private MaxiCommands() {}

	private static PathType path(CommandContext<CommandSourceStack> c) {
		return PathType.byId(StringArgumentType.getString(c, "path"));
	}

	private static int ok(CommandContext<CommandSourceStack> c, ServerPlayer p, String msg) {
		MagicState.get(p).dirty = true;
		MagicState.sync(p);
		c.getSource().sendSuccess(() -> Component.literal("[Maxi] " + msg).withStyle(ChatFormatting.GRAY), false);
		return 1;
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((d, reg, env) -> d.register(Commands.literal("maxi").requires(s -> s.hasPermission(2))
				.executes(c -> {
					c.getSource().sendSuccess(() -> Component.literal(String.join("\n",
							"/maxi path <earth|blood|necro> – Pfad direkt geben",
							"/maxi xp <pfad> <menge> – Pfad-XP",
							"/maxi points <pfad> <anzahl> – Skillpunkte",
							"/maxi unlock <skill> – einen Skill freischalten",
							"/maxi unlockall <pfad> – ganzen Pfad freischalten",
							"/maxi fill – Ressourcen voll, Abklingzeiten weg",
							"/maxi heart – Zweites Herz einpflanzen",
							"/maxi boss <colossus|countess|king|urgrund> [ritual]",
							"/maxi reset – alles vergessen",
							"/maxi reload – config/maxi.json neu laden")).withStyle(ChatFormatting.GRAY), false);
					return 1;
				})
				.then(Commands.literal("path").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					PathType path = path(c);
					MagicData m = MagicState.get(p);
					if (path == null || m.has(path) || m.paths.size() >= 2) return 0;
					m.paths.add(path);
					m.points.put(path, m.points(path) + 1);
					m.unlocked.add(Skills.firstOf(path));
					for (int i = 0; i < 5; i++) if (m.bar[i] == null) { m.bar[i] = Skills.firstOf(path); break; }
					return ok(c, p, "Pfad " + path.id + " gegeben");
				})))
				.then(Commands.literal("xp").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S)
						.then(Commands.argument("amount", IntegerArgumentType.integer(1)).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("100", "1000", "6000"), b)).executes(c -> {
							ServerPlayer p = c.getSource().getPlayerOrException();
							PathType path = path(c);
							if (path == null) return 0;
							MagicServer.addXp(p, path, IntegerArgumentType.getInteger(c, "amount"));
							return ok(c, p, "XP gegeben");
						}))))
				.then(Commands.literal("points").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S)
						.then(Commands.argument("amount", IntegerArgumentType.integer(0)).suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("5", "20", "50"), b)).executes(c -> {
							ServerPlayer p = c.getSource().getPlayerOrException();
							PathType path = path(c);
							if (path == null) return 0;
							MagicState.get(p).points.put(path, IntegerArgumentType.getInteger(c, "amount"));
							return ok(c, p, "Punkte gesetzt");
						}))))
				.then(Commands.literal("unlock").then(Commands.argument("skill", StringArgumentType.word()).suggests(SKILL_S).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					SkillNode n = Skills.node(StringArgumentType.getString(c, "skill"));
					if (n == null) return 0;
					MagicState.get(p).unlocked.add(n.id());
					return ok(c, p, n.id() + " freigeschaltet");
				})))
				.then(Commands.literal("unlockall").then(Commands.argument("path", StringArgumentType.word()).suggests(PATH_S).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					PathType path = path(c);
					if (path == null) return 0;
					MagicData m = MagicState.get(p);
					for (SkillNode n : Skills.of(path)) {
						if (n.kind() == SkillNode.Kind.MASTERY && m.hybrid()) continue;
						m.unlocked.add(n.id());
					}
					m.level.put(path, Math.max(m.level(path), Skills.MASTERY_LEVEL));
					return ok(c, p, "Pfad " + path.id + " komplett freigeschaltet");
				})))
				.then(Commands.literal("reload").executes(c -> {
					com.maxi.Config.load();
					for (ServerPlayer pl : c.getSource().getServer().getPlayerList().getPlayers()) {
						net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(pl, new com.maxi.net.Net.ConfigS2C(com.maxi.Config.json()));
						MagicState.sync(pl);
					}
					c.getSource().sendSuccess(() -> Component.literal("[Maxi] config/maxi.json neu geladen").withStyle(ChatFormatting.GREEN), true);
					return 1;
				}))
				.then(Commands.literal("fill").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					MagicData m = MagicState.get(p);
					m.stamina = m.maxStamina();
					m.blood = m.maxBlood();
					m.souls = m.maxSouls();
					m.cooldowns.clear();
					return ok(c, p, "Aufgefüllt");
				}))
				.then(Commands.literal("heart").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					MagicState.get(p).secondHeart = true;
					return ok(c, p, "Zweites Herz eingepflanzt");
				}))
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
				.then(Commands.literal("reset").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					Minions.releaseAll(p);
					MagicState.get(p).resetPaths();
					MagicState.get(p).secondHeart = false;
					return ok(c, p, "Zurückgesetzt");
				}))
				.then(Commands.literal("boss").then(Commands.argument("kind", StringArgumentType.word()).suggests(BOSS_S)
						.executes(c -> boss(c, false))
						.then(Commands.argument("ritual", BoolArgumentType.bool()).executes(c -> boss(c, BoolArgumentType.getBool(c, "ritual"))))))));
	}

	private static int boss(CommandContext<CommandSourceStack> c, boolean ritual) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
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
