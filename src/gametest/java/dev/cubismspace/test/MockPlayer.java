package dev.cubismspace.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/** A player on the server without a client. It loads chunks and can change dimension like any other. */
record MockPlayer(ServerPlayer player, EmbeddedChannel channel) {
	static MockPlayer join(MinecraftServer server, String name, int viewDistance) {
		CommonListenerCookie cookie = new CommonListenerCookie(new GameProfile(UUID.randomUUID(), name), 0,
			new ClientInformation("en_us", viewDistance, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false), false);
		ServerPlayer player = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.CREATIVE);
		player.getAbilities().flying = true;
		return new MockPlayer(player, channel);
	}

	/**
	 * Takes what the server sent and tells where the player is, as a client would. Without it, chunks wait to be sent, the sent
	 * packets pile up, and after a teleport in the same level the chunks around the player do not load.
	 */
	void receive() {
		this.player.serverLevel().getChunkSource().move(this.player);
		this.channel.releaseOutbound();
		this.player.connection.chunkSender.onChunkBatchReceivedByClient(64.0F);
	}

	/** Teleports the player and holds it there for some ticks, as a client would. Returns whether it is still on the server. */
	boolean hold(ServerLevel level, Vec3 at, int ticks) {
		this.channel.outboundMessages().clear();
		this.player.teleportTo(level, at.x, at.y, at.z, 0.0F, 0.0F);
		return this.move(Vec3.ZERO, ticks);
	}

	/** Moves the player by the same step each tick, from where the server last put it. */
	boolean move(Vec3 step, int ticks) {
		for (int i = 0; i < ticks && !this.player.hasDisconnected(); i++) {
			this.acceptTeleports();
			Vec3 at = this.player.position().add(step);
			this.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z, false));
			this.player.tick();
			EventHooks.fireEntityTickPost(this.player);
			this.player.connection.tick();
		}
		return !this.player.hasDisconnected();
	}

	private void acceptTeleports() {
		for (Object message : List.copyOf(this.channel.outboundMessages())) {
			if (message instanceof ClientboundPlayerPositionPacket position) {
				this.channel.outboundMessages().remove(message);
				this.player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(position.getId()));
			}
		}
	}

	void leave() {
		this.player.getServer().getPlayerList().remove(this.player);
		this.channel.releaseOutbound();
	}
}
