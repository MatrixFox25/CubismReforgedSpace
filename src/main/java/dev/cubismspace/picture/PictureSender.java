package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.link.CubismLink;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Sends each player in space the ground of the planet, once for each login. A client keeps it until it leaves the server. */
public final class PictureSender {
	private static final String VERSION = "1";
	/** Who has it, or gets it once it is made. Only the server thread uses this. */
	private static final Set<UUID> SENT = new HashSet<>();

	public static void register(IEventBus modBus, IEventBus gameBus) {
		modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(VERSION).playToClient(SurfacePayload.TYPE, SurfacePayload.CODEC,
			(payload, context) -> ClientPictures.receive(payload.surface())));
		gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> arrived(event.getEntity()));
		gameBus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> arrived(event.getEntity()));
		gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> SENT.remove(event.getEntity().getUUID()));
		gameBus.addListener((ServerStoppedEvent event) -> SENT.clear());
	}

	private static void arrived(Player entity) {
		if (!(entity instanceof ServerPlayer player) || player.level().dimension() != Space.LEVEL) {
			return;
		}
		// A client without this mod does not know the message, and sending it would fail in the middle of the change of dimension.
		if (!player.connection.hasChannel(SurfacePayload.TYPE) || !SENT.add(player.getUUID())) {
			return;
		}
		MinecraftServer server = player.server;
		ServerLevel home = server.overworld();
		CubismLink.Planet planet = CubismLink.planet(home);
		if (planet == null) {
			return;
		}
		CompletableFuture<Surface> surface = planet.generatedSurface(home);
		if (!surface.isDone()) {
			PacketDistributor.sendToPlayer(player, new SurfacePayload(Surface.plain(planet.half())));
		}
		surface.whenCompleteAsync((made, error) -> {
			if (error != null) {
				CubismSpace.LOGGER.error("There is no picture of the planet", error);
				return;
			}
			// A death makes a new player object, so the one from back then can be gone.
			ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
			if (now != null && SENT.contains(now.getUUID())) {
				PacketDistributor.sendToPlayer(now, new SurfacePayload(made));
			}
		}, server);
	}

	private PictureSender() {
	}
}
