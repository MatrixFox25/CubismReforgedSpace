package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.link.CubismLink;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.Util;

/**
 * One walk over the whole planet, which asks {@link DistantGround} for each chunk that the store does not know. What the game
 * saved stays, as it is at least as new. It has a thread of its own: an answer can take long while Distant Horizons is busy,
 * and the questions of players must not wait for that.
 */
final class DistantSweep implements Runnable {
	private static final int CHUNK = 16;

	private final DistantGround ground;
	private final CubismLink.Planet planet;
	private final SurfaceStore store;
	/** The only thread that may use the store. */
	private final Executor worker;
	private volatile boolean done;

	private DistantSweep(DistantGround ground, CubismLink.Planet planet, SurfaceStore store, Executor worker) {
		this.ground = ground;
		this.planet = planet;
		this.store = store;
		this.worker = worker;
	}

	static DistantSweep start(DistantGround ground, CubismLink.Planet planet, SurfaceStore store, Executor worker) {
		DistantSweep sweep = new DistantSweep(ground, planet, store, worker);
		Thread thread = new Thread(sweep, "Planet picture from Distant Horizons");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		thread.start();
		return sweep;
	}

	boolean done() {
		return this.done;
	}

	void stop() {
		this.done = true;
	}

	@Override
	public void run() {
		long began = Util.getMillis();
		int found = 0;
		int end = Math.ceilDiv(this.planet.half() + Tile.REACH, Tile.COLUMNS * Tile.FINEST);
		try {
			for (CubeFace face : CubeFace.values()) {
				for (int i = -end; i < end; i++) {
					for (int j = -end; j < end && !this.done; j++) {
						found += this.read(new Tile(face, 0, i, j));
					}
				}
			}
			if (found > 0) {
				CubismSpace.LOGGER.info("Took {} chunks for the picture of the planet from Distant Horizons in {} ms", found, Util.getMillis() - began);
			}
		} catch (RejectedExecutionException e) {
			// The server stopped.
		} finally {
			this.done = true;
		}
	}

	private int read(Tile tile) {
		int found = 0;
		for (CubismLink.FaceChunk place : CompletableFuture.supplyAsync(() -> this.unknown(tile), this.worker).join()) {
			ChunkTop top = this.done ? null : this.ground.read(this.planet.chunkAt(place.face(), place.u(), place.v()), this.planet, place);
			if (top != null) {
				found++;
				this.worker.execute(() -> {
					// The game can have saved it in the meantime.
					if (!this.store.knows(place.face(), place.u(), place.v())) {
						this.store.note(place.face(), place.u(), place.v(), top.heights(), top.colors());
					}
				});
			}
		}
		this.ground.forget();
		return found;
	}

	private List<CubismLink.FaceChunk> unknown(Tile tile) {
		List<CubismLink.FaceChunk> unknown = new ArrayList<>();
		for (int u = tile.u(); u < tile.u() + tile.size(); u += CHUNK) {
			for (int v = tile.v(); v < tile.v() + tile.size(); v += CHUNK) {
				if (!this.outside(u) && !this.outside(v) && !this.store.knows(tile.face(), u, v)) {
					unknown.add(new CubismLink.FaceChunk(tile.face(), u, v));
				}
			}
		}
		return unknown;
	}

	private boolean outside(int from) {
		int end = this.planet.half() + Tile.REACH;
		return from >= end || from + CHUNK <= -end;
	}
}
