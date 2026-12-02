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

	/** Decay on a creature (paths/decay/Decay): intensity 0..100 and flags (1: being drained by Flesh Deterioration, by whom in drainer). */
	public record DecayS2C(int entity, float value, int flags, int drainer) implements CustomPacketPayload {
		public static final Type<DecayS2C> TYPE = ptype("decay");
		public static final StreamCodec<FriendlyByteBuf, DecayS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, DecayS2C::entity, ByteBufCodecs.FLOAT, DecayS2C::value,
				ByteBufCodecs.VAR_INT, DecayS2C::flags, ByteBufCodecs.VAR_INT, DecayS2C::drainer, DecayS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** How far a Decay walker's own body has rotted (tier 0..4) and what it wears (mode bits: 1 aura, 2 greater aura, 4 transformed, 8 the Final Decay). */
	public record DecayLookS2C(int entity, int tier, int mode) implements CustomPacketPayload {
		public static final Type<DecayLookS2C> TYPE = ptype("decay_look");
		public static final StreamCodec<FriendlyByteBuf, DecayLookS2C> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, DecayLookS2C::entity, ByteBufCodecs.VAR_INT, DecayLookS2C::tier,
				ByteBufCodecs.VAR_INT, DecayLookS2C::mode, DecayLookS2C::new);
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
		PayloadTypeRegistry.playS2C().register(DecayS2C.TYPE, rf(DecayS2C.CODEC));
		PayloadTypeRegistry.playS2C().register(DecayLookS2C.TYPE, rf(DecayLookS2C.CODEC));

		ServerPlayNetworking.registerGlobalReceiver(UnlockC2S.TYPE, (p, ctx) -> MagicServer.unlock(ctx.player(), p.node()));
		ServerPlayNetworking.registerGlobalReceiver(SetBarC2S.TYPE, (p, ctx) -> MagicServer.setBar(ctx.player(), p.slot(), p.skill()));
		ServerPlayNetworking.registerGlobalReceiver(CastC2S.TYPE, (p, ctx) -> MagicServer.cast(ctx.player(), p.slot()));
		ServerPlayNetworking.registerGlobalReceiver(ChannelC2S.TYPE, (p, ctx) -> { if (p.start()) MagicServer.startChannel(ctx.player(), p.slot()); else MagicServer.stopChannel(ctx.player()); });
		ServerPlayNetworking.registerGlobalReceiver(ChargeC2S.TYPE, (p, ctx) -> { if (p.on()) com.maxi.magic.ChargeStance.start(ctx.player()); else com.maxi.magic.ChargeStance.stop(ctx.player()); });
		ServerPlayNetworking.registerGlobalReceiver(ThrowReleaseC2S.TYPE, (p, ctx) -> com.maxi.paths.bone.Ossuary.release(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(MinionCmdC2S.TYPE, (p, ctx) -> MagicServer.minionCommand(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(WeaponSwingC2S.TYPE, (p, ctx) -> {
			var pl = ctx.player();
			com.maxi.magic.PathType[] all = com.maxi.magic.PathType.values();
			if (p.path() < 0 || p.path() >= all.length || !pl.getMainHandItem().isEmpty() || com.maxi.paths.bone.Ossuary.ripped(pl)) return;
			switch (all[p.path()]) {
				case LIGHT -> com.maxi.paths.light.Paladin.swing(pl);
				case NATURE -> com.maxi.paths.nature.Druid.shoot(pl);
				case BLOOD -> com.maxi.paths.blood.Vampire.swing(pl);
				case BONE -> com.maxi.paths.bone.Ossuary.startCharge(pl);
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

	public static void beam(ServerLevel level, Vec3 a, Vec3 b, int color, int kind) {
		BeamS2C msg = new BeamS2C(a.x, a.y, a.z, b.x, b.y, b.z, color, kind);
		for (ServerPlayer p : PlayerLookup.around(level, a, 64)) ServerPlayNetworking.send(p, msg);
	}
}
