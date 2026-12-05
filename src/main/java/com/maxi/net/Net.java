package com.maxi.net;

import com.maxi.Maxi;
import com.maxi.magic.MagicServer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class Net {
	private Net() {}

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> ptype(String id) {
		return new CustomPacketPayload.Type<>(Maxi.id(id));
	}

	// ---- client -> server
	public record UnlockC2S(String node) implements CustomPacketPayload {
		public static final Type<UnlockC2S> TYPE = ptype("unlock");
		public static final StreamCodec<FriendlyByteBuf, UnlockC2S> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, UnlockC2S::node, UnlockC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record SetBarC2S(int slot, String skill) implements CustomPacketPayload {
		public static final Type<SetBarC2S> TYPE = ptype("set_bar");
		public static final StreamCodec<FriendlyByteBuf, SetBarC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SetBarC2S::slot, ByteBufCodecs.STRING_UTF8, SetBarC2S::skill, SetBarC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record CastC2S(int slot) implements CustomPacketPayload {
		public static final Type<CastC2S> TYPE = ptype("cast");
		public static final StreamCodec<FriendlyByteBuf, CastC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CastC2S::slot, CastC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record ChannelC2S(int slot, boolean start) implements CustomPacketPayload {
		public static final Type<ChannelC2S> TYPE = ptype("channel");
		public static final StreamCodec<FriendlyByteBuf, ChannelC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ChannelC2S::slot, ByteBufCodecs.BOOL, ChannelC2S::start, ChannelC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record ChargeC2S(boolean on) implements CustomPacketPayload {
		public static final Type<ChargeC2S> TYPE = ptype("charge");
		public static final StreamCodec<FriendlyByteBuf, ChargeC2S> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, ChargeC2S::on, ChargeC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** The player swung a path weapon (attack key): light hammer = combo blow, druid staff = seed shot. */
	/** An empty-handed attack with a path weapon: path = PathType ordinal (light hammer, druid staff, blood scythe). */
	public record WeaponSwingC2S(int path) implements CustomPacketPayload {
		public static final Type<WeaponSwingC2S> TYPE = ptype("weapon_swing");
		public static final StreamCodec<FriendlyByteBuf, WeaponSwingC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WeaponSwingC2S::path, WeaponSwingC2S::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** The attack key let go: a charged bone throw flies. */
	public record ThrowReleaseC2S(int unused) implements CustomPacketPayload {
		public static final Type<ThrowReleaseC2S> TYPE = ptype("throw_release");
		public static final StreamCodec<FriendlyByteBuf, ThrowReleaseC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ThrowReleaseC2S::unused, ThrowReleaseC2S::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** Your skeleton was ripped out: helpless for ticks (red screen edges, "Skeleton removed"). */
	public record RippedS2C(int ticks) implements CustomPacketPayload {
		public static final Type<RippedS2C> TYPE = ptype("ripped");
		public static final StreamCodec<FriendlyByteBuf, RippedS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, RippedS2C::ticks, RippedS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** The jump key pressed in the air: a wind walker asks for a Luftsprung (the server decides). */
	public record AirJumpC2S(int unused) implements CustomPacketPayload {
		public static final Type<AirJumpC2S> TYPE = ptype("air_jump");
		public static final StreamCodec<FriendlyByteBuf, AirJumpC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AirJumpC2S::unused, AirJumpC2S::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record MinionCmdC2S(int unused) implements CustomPacketPayload {
		public static final Type<MinionCmdC2S> TYPE = ptype("minion_cmd");
		public static final StreamCodec<FriendlyByteBuf, MinionCmdC2S> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MinionCmdC2S::unused, MinionCmdC2S::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	// ---- server -> client
	public record SyncS2C(CompoundTag data) implements CustomPacketPayload {
		public static final Type<SyncS2C> TYPE = ptype("sync");
		public static final StreamCodec<FriendlyByteBuf, SyncS2C> CODEC = StreamCodec.composite(ByteBufCodecs.COMPOUND_TAG, SyncS2C::data, SyncS2C::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record ConfigS2C(String json) implements CustomPacketPayload {
		public static final Type<ConfigS2C> TYPE = ptype("config");
		public static final StreamCodec<FriendlyByteBuf, ConfigS2C> CODEC = StreamCodec.of((buf, c) -> buf.writeUtf(c.json, 1 << 20), buf -> new ConfigS2C(buf.readUtf(1 << 20)));
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public record ChargeFxS2C(int entity, int mask) implements CustomPacketPayload {
		public static final Type<ChargeFxS2C> TYPE = ptype("charge_fx");
		public static final StreamCodec<FriendlyByteBuf, ChargeFxS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ChargeFxS2C::entity, ByteBufCodecs.VAR_INT, ChargeFxS2C::mask, ChargeFxS2C::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}


	/** anim: skill id; the client plays that player animation if one exists, else the generic pose. */
	public record PoseS2C(int entity, int pose, int ticks, String anim) implements CustomPacketPayload {
		public static final Type<PoseS2C> TYPE = ptype("pose");
		public static final StreamCodec<FriendlyByteBuf, PoseS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PoseS2C::entity, ByteBufCodecs.VAR_INT, PoseS2C::pose, ByteBufCodecs.VAR_INT, PoseS2C::ticks, ByteBufCodecs.STRING_UTF8, PoseS2C::anim, PoseS2C::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** A short camera cutscene circling a point (the rebirth cocoon) for the given ticks. */
	public record CutsceneS2C(double x, double y, double z, int ticks) implements CustomPacketPayload {
		public static final Type<CutsceneS2C> TYPE = ptype("cutscene");
		public static final StreamCodec<FriendlyByteBuf, CutsceneS2C> CODEC = StreamCodec.of(
				(buf, c) -> { buf.writeDouble(c.x); buf.writeDouble(c.y); buf.writeDouble(c.z); buf.writeVarInt(c.ticks); },
				buf -> new CutsceneS2C(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A scripted camera scene for client/fate/CalamityCutscene. Since the bomb path it is only data: the Mirror mastery builds one on the
	 * client (plan "mirror_liquid") and the server never sends it, so it is not registered. id is the plan; model unused (-1); victim the
	 * entity the camera films; ents entity ids of main pieces (-1 none); pts[0..2] the victim's feet at the start, then key points as
	 * xyz triples; times the plan's own ticks; ticks the length of the scene (the camera then glides back on its own).
	 */
	public record CalamityCutsceneS2C(String id, int model, int victim, int[] ents, double[] pts, int[] times, int ticks) implements CustomPacketPayload {
		public static final Type<CalamityCutsceneS2C> TYPE = ptype("calamity_cutscene");
		public static final StreamCodec<FriendlyByteBuf, CalamityCutsceneS2C> CODEC = StreamCodec.of((buf, c) -> {
			buf.writeUtf(c.id, 40);
			buf.writeVarInt(c.model + 1);
			buf.writeVarInt(c.victim);
			buf.writeVarInt(c.ents.length);
			for (int e : c.ents) buf.writeVarInt(e + 1);
			buf.writeVarInt(c.pts.length);
			for (double d : c.pts) buf.writeDouble(d);
			buf.writeVarInt(c.times.length);
			for (int t : c.times) buf.writeVarInt(t);
			buf.writeVarInt(c.ticks);
		}, buf -> {
			String id = buf.readUtf(40);
			int model = buf.readVarInt() - 1, victim = buf.readVarInt();
			int[] ents = new int[Math.min(buf.readVarInt(), 16)];
			for (int i = 0; i < ents.length; i++) ents[i] = buf.readVarInt() - 1;
			double[] pts = new double[Math.min(buf.readVarInt(), 48)];
			for (int i = 0; i < pts.length; i++) pts[i] = buf.readDouble();
			int[] times = new int[Math.min(buf.readVarInt(), 16)];
			for (int i = 0; i < times.length; i++) times[i] = buf.readVarInt();
			return new CalamityCutsceneS2C(id, model, victim, ents, pts, times, buf.readVarInt());
		});
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Mirror path, to the walker only (paths/mirror/MirrorParry, MirrorCopies; client MirrorParryClient). op 0: the stored copies,
	 * kinds[i] (a mob kind, or "spell:" plus a skill id) with ticks[i] left before it runs away. op 1: a successful parry, arg bit 0 =
	 * perfect, bits 1..2 = what was caught (0 projectile, 1 blow, 2 beam or area); ticks[0] = length of the client slow motion.
	 */
	public record MirrorS2C(int op, int arg, String[] kinds, int[] ticks) implements CustomPacketPayload {
		public static final Type<MirrorS2C> TYPE = ptype("mirror");
		public static final StreamCodec<FriendlyByteBuf, MirrorS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.op);
			buf.writeVarInt(m.arg);
			buf.writeVarInt(m.kinds.length);
			for (int i = 0; i < m.kinds.length; i++) { buf.writeUtf(m.kinds[i], 40); buf.writeVarInt(m.ticks[i]); }
		}, buf -> {
			int op = buf.readVarInt(), arg = buf.readVarInt(), n = Math.min(buf.readVarInt(), 4);
			String[] k = new String[n];
			int[] t = new int[n];
			for (int i = 0; i < n; i++) { k[i] = buf.readUtf(40); t[i] = buf.readVarInt(); }
			return new MirrorS2C(op, arg, k, t);
		});
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	// ---- Mirror path: the chrome body (paths/mirror/MirrorLiquid, client MirrorBodyClient) [Task 5]
	/**
	 * How far a Mirror walker's own skin has turned to chrome (tier 0..4 by path level) and what the body does: mode bit 1 = the liquid-metal
	 * body of the mastery (forming and standing), bit 4 = play the activation cutscene (only the walker gets that one). Sent to the
	 * walker, to everyone who sees them and to a viewer who just began to.
	 */
	public record MirrorBodyS2C(int entity, int tier, int mode) implements CustomPacketPayload {
		public static final Type<MirrorBodyS2C> TYPE = ptype("mirror_body");
		public static final StreamCodec<FriendlyByteBuf, MirrorBodyS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MirrorBodyS2C::entity,
				ByteBufCodecs.VAR_INT, MirrorBodyS2C::tier, ByteBufCodecs.VAR_INT, MirrorBodyS2C::mode, MirrorBodyS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A hit punched a hole in a liquid-metal body: where it landed (world offset from the body's feet), how big, and the way the blow went
	 * (unit vector). The client turns it into a hole that opens, splashes and flows shut again (MirrorBodyClient).
	 */
	public record MirrorHoleS2C(int entity, float rx, float ry, float rz, float radius, float dx, float dy, float dz) implements CustomPacketPayload {
		public static final Type<MirrorHoleS2C> TYPE = ptype("mirror_hole");
		public static final StreamCodec<FriendlyByteBuf, MirrorHoleS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.entity);
			buf.writeFloat(m.rx); buf.writeFloat(m.ry); buf.writeFloat(m.rz); buf.writeFloat(m.radius);
			buf.writeFloat(m.dx); buf.writeFloat(m.dy); buf.writeFloat(m.dz);
		}, buf -> new MirrorHoleS2C(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A Mirror skill turns one arm of the walker to liquid chrome for ticks (paths/mirror/MirrorArm, client MirrorBodyClient.armChrome): the
	 * metal runs from the hand up to the shoulder, holds, and runs back in the last ticks. A new message for an arm that is still chrome
	 * moves its end (longer or shorter) without starting again.
	 */
	public record MirrorArmS2C(int entity, boolean left, int ticks) implements CustomPacketPayload {
		public static final Type<MirrorArmS2C> TYPE = ptype("mirror_arm");
		public static final StreamCodec<FriendlyByteBuf, MirrorArmS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MirrorArmS2C::entity,
				ByteBufCodecs.BOOL, MirrorArmS2C::left, ByteBufCodecs.VAR_INT, MirrorArmS2C::ticks, MirrorArmS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Entities drawn in chrome (client MirrorChromeClient, mixin MirrorChromeEntityMixin). ticks 0: what a Mirror copy fired (arrows,
	 * fireballs, fangs, ...), drawn until the entity is gone; ticks above 0: a statue (Quecksilberblüte), drawn for exactly that long, also
	 * when the entity is out of sight for a moment; ticks below 0: not chrome any more.
	 */
	public record MirrorChromeS2C(int[] ids, int ticks) implements CustomPacketPayload {
		public static final Type<MirrorChromeS2C> TYPE = ptype("mirror_chrome");
		public static final StreamCodec<FriendlyByteBuf, MirrorChromeS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.ids.length);
			for (int id : m.ids) buf.writeVarInt(id);
			buf.writeVarInt(m.ticks + 1);
		}, buf -> {
			int n = Math.min(buf.readVarInt(), 64);
			int[] ids = new int[n];
			for (int i = 0; i < n; i++) ids[i] = buf.readVarInt();
			return new MirrorChromeS2C(ids, buf.readVarInt() - 1);
		});
		/** A shot: chrome until it is gone. */
		public MirrorChromeS2C(int[] ids) { this(ids, 0); }
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Quecksilberblüte starts (paths/mirror/MirrorBloom, client MirrorBloomClient): where (the floor under the walker), when (game time of
	 * the cast) and the seed the forest of chrome spikes grows from (MirrorBloomSpikes.generate), up to the radius.
	 */
	public record MirrorBloomS2C(int caster, double x, double y, double z, float yaw, long seed, long startTime, float radius) implements CustomPacketPayload {
		public static final Type<MirrorBloomS2C> TYPE = ptype("mirror_bloom");
		public static final StreamCodec<FriendlyByteBuf, MirrorBloomS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.caster);
			buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z);
			buf.writeFloat(m.yaw); buf.writeLong(m.seed); buf.writeLong(m.startTime); buf.writeFloat(m.radius);
		}, buf -> new MirrorBloomS2C(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readLong(), buf.readLong(), buf.readFloat()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** Skeleton rip: the ragdoll's joints (offsets from origin, Ragdoll order), every tick while it moves. */
	public record RipS2C(int entity, double x, double y, double z, boolean asleep, float[] joints) implements CustomPacketPayload {
		public static final Type<RipS2C> TYPE = ptype("rip");
		public static final StreamCodec<FriendlyByteBuf, RipS2C> CODEC = StreamCodec.of((buf, r) -> {
			buf.writeVarInt(r.entity); buf.writeDouble(r.x); buf.writeDouble(r.y); buf.writeDouble(r.z); buf.writeBoolean(r.asleep);
			buf.writeVarInt(r.joints.length);
			for (float f : r.joints) buf.writeFloat(f);
		}, buf -> {
			int id = buf.readVarInt();
			double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
			boolean asleep = buf.readBoolean();
			int n = Math.min(buf.readVarInt(), 96);
			float[] j = new float[n];
			for (int i = 0; i < n; i++) j[i] = buf.readFloat();
			return new RipS2C(id, x, y, z, asleep, j);
		});
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** A blood scythe blow by this entity connected: clients freeze the swing briefly (hitstop). */
	public record ScytheHitS2C(int entity) implements CustomPacketPayload {
		public static final Type<ScytheHitS2C> TYPE = ptype("scythe_hit");
		public static final StreamCodec<FriendlyByteBuf, ScytheHitS2C> CODEC = StreamCodec.of(
				(buf, c) -> buf.writeVarInt(c.entity), buf -> new ScytheHitS2C(buf.readVarInt()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public static void cutscene(ServerPlayer p, Vec3 at, int ticks) {
		ServerPlayNetworking.send(p, new CutsceneS2C(at.x, at.y, at.z, ticks));
	}

	public record ShakeS2C(float strength, int ticks) implements CustomPacketPayload {
		public static final Type<ShakeS2C> TYPE = ptype("shake");
		public static final StreamCodec<FriendlyByteBuf, ShakeS2C> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, ShakeS2C::strength, ByteBufCodecs.VAR_INT, ShakeS2C::ticks, ShakeS2C::new);
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A heavy bone impact at a world point: clients bend the screen outward in a ring (client ShockwaveClient, Veil post
	 * pipeline maxi:bone_shockwave). strength 0..1, radius = how far (blocks) it can still be felt.
	 */
	public record ShockwaveS2C(double x, double y, double z, float strength, float radius) implements CustomPacketPayload {
		public static final Type<ShockwaveS2C> TYPE = ptype("shockwave");
		public static final StreamCodec<FriendlyByteBuf, ShockwaveS2C> CODEC = StreamCodec.of(
				(buf, s) -> { buf.writeDouble(s.x); buf.writeDouble(s.y); buf.writeDouble(s.z); buf.writeFloat(s.strength); buf.writeFloat(s.radius); },
				buf -> new ShockwaveS2C(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * A time zone (paths/time/TimeZones) starting, being extended or ending (remove): a sphere (radius > 0, centre x y z; follow = the entity
	 * the centre follows, or -1) or one entity (single). rate 0 = stopped, 0..1 = slow. end = game time it ends; caster = the entity that is
	 * exempt (-1 none). Sent to players within 96 blocks; the client keeps a copy (client TimeZonesClient).
	 */
	public record TimeZonesS2C(int id, boolean remove, double x, double y, double z, float radius, float rate, long end, int caster, int follow, int single) implements CustomPacketPayload {
		public static final Type<TimeZonesS2C> TYPE = ptype("time_zones");
		public static final StreamCodec<FriendlyByteBuf, TimeZonesS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.id); buf.writeBoolean(m.remove);
			buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z);
			buf.writeFloat(m.radius); buf.writeFloat(m.rate); buf.writeLong(m.end);
			buf.writeInt(m.caster); buf.writeInt(m.follow); buf.writeInt(m.single);
		}, buf -> new TimeZonesS2C(buf.readVarInt(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
				buf.readFloat(), buf.readFloat(), buf.readLong(), buf.readInt(), buf.readInt(), buf.readInt()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Zuendung (Fate path): a bomb went off (paths/fate/BombBlast). kind = BombBlast.Kind ordinal (SMALL, NORMAL, BIG, SILENT); radius in
	 * blocks. Sent to every player within 64 blocks; client BombFxClient draws flash, fire, smoke and the shake.
	 */
	public record BombFxS2C(int kind, double x, double y, double z, float radius) implements CustomPacketPayload {
		public static final Type<BombFxS2C> TYPE = ptype("bomb_fx");
		public static final StreamCodec<FriendlyByteBuf, BombFxS2C> CODEC = StreamCodec.of(
				(buf, m) -> { buf.writeVarInt(m.kind); buf.writeDouble(m.x); buf.writeDouble(m.y); buf.writeDouble(m.z); buf.writeFloat(m.radius); },
				buf -> new BombFxS2C(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/**
	 * Zuendung: the owner's own bomb marks (paths/fate/BombMarks), sent to the owner only. Per mark: entity id (-1: a block mark),
	 * block position as a long, contact flag. Client BombMarksClient draws a sigil and fuse sparks on each.
	 */
	public record BombMarksS2C(int[] ents, long[] blocks, boolean[] contact) implements CustomPacketPayload {
		public static final Type<BombMarksS2C> TYPE = ptype("bomb_marks");
		public static final StreamCodec<FriendlyByteBuf, BombMarksS2C> CODEC = StreamCodec.of((buf, m) -> {
			buf.writeVarInt(m.ents.length);
			for (int i = 0; i < m.ents.length; i++) { buf.writeVarInt(m.ents[i]); buf.writeLong(m.blocks[i]); buf.writeBoolean(m.contact[i]); }
		}, buf -> {
			int n = Math.min(buf.readVarInt(), 256);
			int[] e = new int[n]; long[] b = new long[n]; boolean[] c = new boolean[n];
			for (int i = 0; i < n; i++) { e[i] = buf.readVarInt(); b[i] = buf.readLong(); c[i] = buf.readBoolean(); }
			return new BombMarksS2C(e, b, c);
		});
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** A beam of particles between two points, drawn by the client (blood streams, soul links, etc). */
	public record BeamS2C(double x1, double y1, double z1, double x2, double y2, double z2, int color, int kind) implements CustomPacketPayload {
		public static final Type<BeamS2C> TYPE = ptype("beam");
		public static final StreamCodec<FriendlyByteBuf, BeamS2C> CODEC = StreamCodec.of((buf, b) -> {
			buf.writeDouble(b.x1); buf.writeDouble(b.y1); buf.writeDouble(b.z1);
			buf.writeDouble(b.x2); buf.writeDouble(b.y2); buf.writeDouble(b.z2);
			buf.writeInt(b.color); buf.writeVarInt(b.kind);
		}, buf -> new BeamS2C(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readInt(), buf.readVarInt()));
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	@SuppressWarnings("unchecked")
	private static <T extends CustomPacketPayload> StreamCodec<RegistryFriendlyByteBuf, T> rf(StreamCodec<FriendlyByteBuf, T> c) {
		return (StreamCodec<RegistryFriendlyByteBuf, T>) (StreamCodec<?, ?>) c;
	}

	public static void init() {
		PayloadTypeRegistry.playC2S().register(UnlockC2S.TYPE, rf(UnlockC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(SetBarC2S.TYPE, rf(SetBarC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(CastC2S.TYPE, rf(CastC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(MinionCmdC2S.TYPE, rf(MinionCmdC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(WeaponSwingC2S.TYPE, rf(WeaponSwingC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(ChannelC2S.TYPE, rf(ChannelC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(ChargeC2S.TYPE, rf(ChargeC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(ThrowReleaseC2S.TYPE, rf(ThrowReleaseC2S.CODEC));
		PayloadTypeRegistry.playC2S().register(AirJumpC2S.TYPE, rf(AirJumpC2S.CODEC));
		PayloadTypeRegistry.playS2C().register(RippedS2C.TYPE, rf(RippedS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(SyncS2C.TYPE, rf(SyncS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(ConfigS2C.TYPE, rf(ConfigS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(ChargeFxS2C.TYPE, rf(ChargeFxS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(PoseS2C.TYPE, rf(PoseS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(ShakeS2C.TYPE, rf(ShakeS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(CutsceneS2C.TYPE, rf(CutsceneS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(ScytheHitS2C.TYPE, rf(ScytheHitS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(BeamS2C.TYPE, rf(BeamS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(ShockwaveS2C.TYPE, rf(ShockwaveS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(RipS2C.TYPE, rf(RipS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(MirrorS2C.TYPE, rf(MirrorS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(MirrorBodyS2C.TYPE, rf(MirrorBodyS2C.CODEC)); // Task 5
		PayloadTypeRegistry.playS2C().register(MirrorHoleS2C.TYPE, rf(MirrorHoleS2C.CODEC)); // Task 5
		PayloadTypeRegistry.playS2C().register(MirrorArmS2C.TYPE, rf(MirrorArmS2C.CODEC)); // chrome attacks
		PayloadTypeRegistry.playS2C().register(MirrorChromeS2C.TYPE, rf(MirrorChromeS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(MirrorBloomS2C.TYPE, rf(MirrorBloomS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(TimeZonesS2C.TYPE, rf(TimeZonesS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(BombFxS2C.TYPE, rf(BombFxS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(BombMarksS2C.TYPE, rf(BombMarksS2C.CODEC)); // Zuendung marks, owner only

		ServerPlayNetworking.registerGlobalReceiver(UnlockC2S.TYPE, (p, ctx) -> MagicServer.unlock(ctx.player(), p.node()));
		ServerPlayNetworking.registerGlobalReceiver(SetBarC2S.TYPE, (p, ctx) -> MagicServer.setBar(ctx.player(), p.slot(), p.skill()));
		ServerPlayNetworking.registerGlobalReceiver(CastC2S.TYPE, (p, ctx) -> MagicServer.cast(ctx.player(), p.slot()));
		ServerPlayNetworking.registerGlobalReceiver(ChannelC2S.TYPE, (p, ctx) -> { if (p.start()) MagicServer.startChannel(ctx.player(), p.slot()); else MagicServer.stopChannel(ctx.player()); });
		ServerPlayNetworking.registerGlobalReceiver(ChargeC2S.TYPE, (p, ctx) -> { if (p.on()) com.maxi.magic.ChargeStance.start(ctx.player()); else com.maxi.magic.ChargeStance.stop(ctx.player()); });
		ServerPlayNetworking.registerGlobalReceiver(ThrowReleaseC2S.TYPE, (p, ctx) -> com.maxi.paths.bone.Ossuary.release(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(MinionCmdC2S.TYPE, (p, ctx) -> MagicServer.minionCommand(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(AirJumpC2S.TYPE, (p, ctx) -> com.maxi.paths.wind.WindAirJump.jump(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(WeaponSwingC2S.TYPE, (p, ctx) -> {
			var pl = ctx.player();
			com.maxi.magic.PathType[] all = com.maxi.magic.PathType.values();
			if (p.path() < 0 || p.path() >= all.length || !pl.getMainHandItem().isEmpty() || com.maxi.paths.bone.Ossuary.ripped(pl) || com.maxi.paths.wind.WindBreath.choked(pl)) return;
			switch (all[p.path()]) {
				case LIGHT -> com.maxi.paths.light.Paladin.swing(pl);
				case NATURE -> com.maxi.paths.nature.Druid.shoot(pl);
				case BLOOD -> com.maxi.paths.blood.Vampire.swing(pl);
				case BONE -> com.maxi.paths.bone.Ossuary.startCharge(pl);
				case WIND -> com.maxi.paths.wind.WindSkills.palm(pl); // Luftstoss: the bare-hand combo
				default -> {}
			}
		});
	}

	// ---- helpers
	public static void pose(Entity e, int pose, int ticks) { pose(e, pose, ticks, ""); }

	public static void pose(Entity e, int pose, int ticks, String anim) {
		PoseS2C msg = new PoseS2C(e.getId(), pose, ticks, anim);
		for (ServerPlayer p : PlayerLookup.tracking(e)) ServerPlayNetworking.send(p, msg);
		if (e instanceof ServerPlayer sp) ServerPlayNetworking.send(sp, msg);
	}

	/** Tell everyone who can see p (and p) that p's scythe blow connected. */
	public static void scytheHit(ServerPlayer p) {
		ScytheHitS2C msg = new ScytheHitS2C(p.getId());
		for (ServerPlayer o : PlayerLookup.tracking(p)) ServerPlayNetworking.send(o, msg);
		ServerPlayNetworking.send(p, msg);
	}

	/** Tell everyone who can see p (and p) that p started/stopped charging. */
	public static void chargeFx(ServerPlayer p, int mask) {
		ChargeFxS2C msg = new ChargeFxS2C(p.getId(), mask);
		for (ServerPlayer o : PlayerLookup.tracking(p)) ServerPlayNetworking.send(o, msg);
		ServerPlayNetworking.send(p, msg);
	}

	public static void shake(ServerLevel level, Vec3 at, double radius, float strength, int ticks) {
		for (ServerPlayer p : level.players()) {
			double d = p.position().distanceTo(at);
			if (d < radius) ServerPlayNetworking.send(p, new ShakeS2C(strength * (float) (1 - d / radius), ticks));
		}
	}

	/** A screen-bending ring at a heavy bone impact, for every player within radius blocks (the client fades it by distance). */
	public static void shockwave(ServerLevel level, Vec3 at, double radius, float strength) {
		ShockwaveS2C msg = new ShockwaveS2C(at.x, at.y, at.z, strength, (float) radius);
		for (ServerPlayer p : level.players()) if (p.position().distanceTo(at) < radius) ServerPlayNetworking.send(p, msg);
	}

	/** A bomb's look and sound for every player within 64 blocks (client BombFxClient). */
	public static void bombFx(ServerLevel level, Vec3 at, int kind, float radius) {
		BombFxS2C msg = new BombFxS2C(kind, at.x, at.y, at.z, radius);
		for (ServerPlayer p : PlayerLookup.around(level, at, 64)) ServerPlayNetworking.send(p, msg);
	}

	public static void beam(ServerLevel level, Vec3 a, Vec3 b, int color, int kind) {
		BeamS2C msg = new BeamS2C(a.x, a.y, a.z, b.x, b.y, b.z, color, kind);
		for (ServerPlayer p : PlayerLookup.around(level, a, 64)) ServerPlayNetworking.send(p, msg);
	}
}
