package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.Space;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.link.CubismLink;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The server's side of the picture of the planet. It notes the top of each chunk of the overworld when the game saves or
 * unloads it, keeps that beside the world, and sends players in space or high over the planet what they ask for. Only the
 * server thread uses the fields, and only {@link #worker} uses the store.
 */
public final class PictureServer {
	private static final String VERSION = "1";
	/** More tiles than this one player cannot wait for. */
	private static final int MOST_WAITING = 4 * TileRequest.MOST;

	/** Distant Horizons goes on learning about the planet. */
	private static final long SWEEP_AGAIN = 300_000;

	private static @Nullable PictureServer current;

	private final CubismLink.Planet planet;
	private final SurfaceStore store;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Planet picture");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});
	/** The players who have the coarse ground or get it once it is made, and how many tiles each waits for. */
	private final Map<UUID, Integer> viewers = new HashMap<>();
	private @Nullable ChunkAccess unloaded;
	private @Nullable DistantSweep sweep;
	private long nextSweep;

	private PictureServer(MinecraftServer server, CubismLink.Planet planet) {
		this.planet = planet;
		Path folder = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(CubismSpace.MOD_ID).resolve("surface");
		this.store = new SurfaceStore(folder, planet.half(), CubismSpace.LOGGER);
	}

	public static void register(IEventBus modBus, IEventBus gameBus) {
		modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar(VERSION)
			.playToClient(SurfacePayload.TYPE, SurfacePayload.CODEC, (payload, context) -> {
				if (ClientPictures.receiver() != null) {
					ClientPictures.receiver().surface(payload.surface());
				}
			})
			.playToClient(TilePayload.TYPE, TilePayload.CODEC, (payload, context) -> {
				if (ClientPictures.receiver() != null) {
					ClientPictures.receiver().tile(payload);
				}
			})
			.playToServer(SurfaceRequest.TYPE, SurfaceRequest.CODEC, (payload, context) -> {
				if (context.player() instanceof ServerPlayer player) {
					view(player);
				}
			})
			.playToServer(TileRequest.TYPE, TileRequest.CODEC, (payload, context) -> {
				if (context.player() instanceof ServerPlayer player && current != null) {
					current.asked(player, payload.tiles());
				}
			}));
		gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> arrived(event.getEntity()));
		gameBus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> arrived(event.getEntity()));
		gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
			if (current != null) {
				current.viewers.remove(event.getEntity().getUUID());
			}
		});
		gameBus.addListener((ChunkEvent.Unload event) -> chunk(event.getLevel(), event.getChunk(), true));
		gameBus.addListener((ChunkDataEvent.Save event) -> chunk(event.getLevel(), event.getChunk(), false));
		gameBus.addListener((LevelEvent.Save event) -> {
			if (current != null && event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
				current.worker.execute(current.store::save);
			}
		});
		gameBus.addListener((ServerStoppedEvent event) -> stop());
		if (ModList.get().isLoaded(DistantGround.MOD_ID)) {
			gameBus.addListener((ServerTickEvent.Post event) -> {
				if (current != null) {
					current.sweep(event.getServer());
				}
			});
		}
	}

	private static @Nullable PictureServer of(MinecraftServer server) {
		if (current == null) {
			CubismLink.Planet planet = CubismLink.planet(server.overworld());
			current = planet == null ? null : new PictureServer(server, planet);
		}
		return current;
	}

	private static void stop() {
		if (current == null) {
			return;
		}
		PictureServer last = current;
		current = null;
		if (last.sweep != null) {
			last.sweep.stop();
		}
		last.worker.execute(last.store::save);
		last.worker.shutdown();
		try {
			if (!last.worker.awaitTermination(30, TimeUnit.SECONDS)) {
				CubismSpace.LOGGER.warn("The picture of the planet was not saved in time");
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static void chunk(LevelAccessor in, ChunkAccess chunk, boolean unload) {
		if (!(in instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !(chunk instanceof LevelChunk whole)) {
			return;
		}
		PictureServer pictures = of(level.getServer());
		if (pictures == null) {
			return;
		}
		// The game saves a chunk right after it unloads it. Once is enough.
		if (!unload && pictures.unloaded == chunk) {
			pictures.unloaded = null;
			return;
		}
		pictures.unloaded = unload ? chunk : null;
		CubismLink.FaceChunk place = pictures.planet.faceChunk(chunk.getPos());
		if (place != null) {
			ChunkTop top = ChunkTop.of(whole, pictures.planet, place);
			pictures.worker.execute(() -> pictures.store.note(top.face(), top.u(), top.v(), top.heights(), top.colors()));
		}
	}

	/** Takes over what Distant Horizons knows of places whose chunks were never saved, while anyone looks at the planet. */
	private void sweep(MinecraftServer server) {
		if (this.sweep != null) {
			if (this.sweep.done()) {
				this.sweep = null;
				this.nextSweep = Util.getMillis() + SWEEP_AGAIN;
			}
		} else if (!this.viewers.isEmpty() && Util.getMillis() >= this.nextSweep) {
			DistantGround ground = DistantGround.of(server.overworld());
			if (ground != null) {
				this.sweep = DistantSweep.start(ground, this.planet, this.store, this.worker);
			}
		}
	}

	private static void arrived(Player entity) {
		if (entity instanceof ServerPlayer player && player.level().dimension() == Space.LEVEL) {
			view(player);
		}
	}

	private static void view(ServerPlayer player) {
		PictureServer pictures = of(player.server);
		// A client without this mod does not know the message, and sending it would fail in the middle of the change of dimension.
		if (pictures != null && player.connection.hasChannel(SurfacePayload.TYPE) && pictures.viewers.putIfAbsent(player.getUUID(), 0) == null) {
			pictures.sendSurface(player);
		}
	}

	private void sendSurface(ServerPlayer player) {
		MinecraftServer server = player.server;
		CompletableFuture<Surface> surface = this.planet.generatedSurface(server.overworld());
		if (!surface.isDone()) {
			PacketDistributor.sendToPlayer(player, new SurfacePayload(Surface.plain(this.planet.half())));
		}
		surface.whenCompleteAsync((made, error) -> {
			if (error != null) {
				CubismSpace.LOGGER.error("There is no picture of the planet", error);
				return;
			}
			// A death makes a new player object, so the one from back then can be gone.
			ServerPlayer now = server.getPlayerList().getPlayer(player.getUUID());
			if (now != null && this.viewers.containsKey(now.getUUID())) {
				PacketDistributor.sendToPlayer(now, new SurfacePayload(made));
			}
		}, server);
	}

	private void asked(ServerPlayer player, List<TileRequest.Wanted> tiles) {
		UUID id = player.getUUID();
		Integer waiting = this.viewers.get(id);
		if (waiting == null || waiting + tiles.size() > MOST_WAITING) {
			return;
		}
		this.viewers.put(id, waiting + tiles.size());
		this.worker.execute(() -> {
			TilePayload[] answers = new TilePayload[tiles.size()];
			for (int k = 0; k < answers.length; k++) {
				answers[k] = this.answer(tiles.get(k));
			}
			player.server.execute(() -> {
				this.viewers.computeIfPresent(id, (key, count) -> count - answers.length);
				if (player.connection.isAcceptingMessages()) {
					for (TilePayload answer : answers) {
						PacketDistributor.sendToPlayer(player, answer);
					}
				}
			});
		});
	}

	private TilePayload answer(TileRequest.Wanted wanted) {
		TileColumns columns = wanted.tile().valid(this.planet.half()) ? this.store.read(wanted.tile()) : null;
		if (columns == null) {
			return new TilePayload(wanted.tile(), 0, null);
		}
		int stamp = columns.stamp();
		// A copy, as the store goes on changing its own while the network thread writes this.
		return new TilePayload(wanted.tile(), stamp, stamp == wanted.stamp() ? null : columns.copy());
	}
}
