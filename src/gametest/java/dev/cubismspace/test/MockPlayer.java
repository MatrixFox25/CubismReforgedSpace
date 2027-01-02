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
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import qouteall.imm_ptl.core.ducks.IEPlayerMoveC2SPacket;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.portal.global_portals.GlobalPortalStorage;
import qouteall.imm_ptl.core.teleportation.ServerTeleportationManager;

/** A player on the server without a client. It loads chunks and can change dimension like any other. */
record MockPlayer(ServerPlayer player, EmbeddedChannel channel) {
	static MockPlayer join(MinecraftServer server, String name, int viewDistance) {
		CommonListenerCookie cookie = new CommonListenerCookie(new GameProfile(UUID.randomUUID(), name), 0,
			new ClientInformation("en_us", viewDistance, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false), false);
		ServerPlayer player = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		// As if the client had the same mods. Immersive Portals sends its packets to everyone.
		NetworkRegistry.configureMockConnection(connection);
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

	/**
	 * Moves the player by the same step each tick, from where the server last put it. Like the client of Immersive Portals, it
	 * tells the server when its eye went through a portal, and goes on behind it.
	 */
	boolean move(Vec3 step, int ticks) {
		for (int i = 0; i < ticks && !this.player.hasDisconnected(); i++) {
			this.acceptTeleports();
			Vec3 at = this.player.position().add(step);
			Vec3 eye = this.player.getEyePosition();
			ServerLevel level = this.player.serverLevel();
			for (Portal portal : GlobalPortalStorage.getGlobalPortals(level)) {
				if (portal.isMovedThroughPortal(eye, eye.add(step))) {
					ServerTeleportationManager.of(level.getServer()).onPlayerTeleportedInClient(this.player, level.dimension(), eye, portal.getUUID());
					at = portal.transformPoint(eye.add(step)).subtract(0.0, this.player.getEyeHeight(), 0.0);
					break;
				}
			}
			ServerboundMovePlayerPacket packet = new ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z, false);
			((IEPlayerMoveC2SPacket) packet).ip_setPlayerDimension(this.player.level().dimension());
			this.player.connection.handleMovePlayer(packet);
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
