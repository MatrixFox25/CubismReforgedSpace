package dev.cubismspace.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Patch;
import dev.cubismspace.geometry.Surface;
import dev.cubismspace.geometry.SurfaceMesh;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.picture.TilePayload;
import dev.cubismspace.picture.TileRequest;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;

/**
 * The ground of one planet, as the tiles that fit the distance. It asks the server for a tile when it gets close enough to
 * see it, and again from time to time. Where the server knows nothing more than the coarse ground, it goes no finer. Until
 * all four parts of a tile are there, the tile itself shows. Only the render thread uses it.
 */
final class PlanetTiles {
	/** A column is about this many times as far away as it is wide, which makes it 2 or 3 pixels wide. */
	private static final double DISTANCE_FOR_WIDTH = 300.0;
	/** The detail changes half way between two levels, by their ratio. */
	private static final double HALF_WAY = Math.sqrt(2.0);
	private static final long ASK_AGAIN = 5_000;
	private static final long CHECK_AGAIN = 20_000;
	private static final long FORGET = 30_000;
	private static final long BETWEEN_REQUESTS = 100;
	private static final int BUILDING_AT_ONCE = 4;
	/** No hill is higher. For the boxes of the tiles only. */
	private static final int HIGHEST = 320;

	private static final class Node {
		final Tile tile;
		@Nullable TileColumns columns;
		/** 0 while the server knows nothing here. */
		int stamp;
		boolean answered;
		/** Whether the mesh is that of the columns. An empty tile has none. */
		boolean built;
		@Nullable VertexBuffer mesh;
		int meshBytes;
		boolean shows;
		boolean building;
		long asked;
		long used;

		Node(Tile tile) {
			this.tile = tile;
		}
	}

	private final Map<Tile, Node> nodes = new HashMap<>();
	private final List<TileRequest.Wanted> wanted = new ArrayList<>();
	private Surface coarse;
	private int lowest;
	/** Counts the coarse grounds. */
	private int turn;
	private int building;
	private long requested;
	private long swept;
	private boolean closed;

	PlanetTiles(Surface coarse) {
		this.coarse(coarse);
	}

	/** Takes another coarse ground for the same planet. What shows stays until it is made again. */
	void coarse(Surface next) {
		this.coarse = next;
		// The ground that players dug out beside a tile can be lower than all of the coarse one.
		this.lowest = next.lowest() - 64;
		this.turn++;
		this.nodes.values().forEach(node -> node.built = false);
	}

	int half() {
		return this.coarse.half();
	}

	/** Whether the whole planet can show, be it coarse. It starts to get there. */
	boolean ready() {
		int root = Tile.rootLevel(this.coarse.half());
		boolean all = true;
		for (CubeFace face : CubeFace.values()) {
			for (int k = 0; k < 4; k++) {
				Node node = this.nodes.computeIfAbsent(new Tile(face, root, -(k >> 1), -(k & 1)), Node::new);
				node.used = Util.getMillis();
				if (!node.built && !node.building && this.building < BUILDING_AT_ONCE) {
					this.build(node);
				}
				all &= node.shows;
			}
		}
		return all;
	}

	/** The meshes to draw for a camera at a place from the center of the planet. */
	List<VertexBuffer> choose(Vec3 camera, FrustumIntersection view) {
		long now = Util.getMillis();
		List<VertexBuffer> chosen = new ArrayList<>();
		int root = Tile.rootLevel(this.coarse.half());
		for (CubeFace face : CubeFace.values()) {
			for (int k = 0; k < 4; k++) {
				this.choose(new Tile(face, root, -(k >> 1), -(k & 1)), root, camera, view, now, chosen);
			}
		}
		this.send(now);
		if (now - this.swept > 1000) {
			this.swept = now;
			this.nodes.values().removeIf(node -> {
				boolean old = now - node.used > FORGET && !node.building;
				if (old && node.mesh != null) {
					node.mesh.close();
				}
				return old;
			});
		}
		return chosen;
	}

	/** Adds what shows of a tile, and returns false when there is nothing to show yet. */
	private boolean choose(Tile tile, int root, Vec3 camera, FrustumIntersection view, long now, List<VertexBuffer> chosen) {
		Node node = this.nodes.computeIfAbsent(tile, Node::new);
		node.used = now;
		if (now - node.asked > (node.answered ? CHECK_AGAIN : ASK_AGAIN) || node.asked == 0) {
			if (this.wanted.size() < TileRequest.MOST) {
				node.asked = now;
				this.wanted.add(new TileRequest.Wanted(tile, node.stamp));
			}
		}
		double[] box = this.box(tile);
		// The whole face stands there at once from the coarse ground. Any other tile waits for its answer, as its parent shows.
		if (!node.built && !node.building && (node.answered || tile.level() == root) && this.building < BUILDING_AT_ONCE) {
			this.build(node);
		}
		if (tile.level() > 0 && node.columns != null && tile.column() > HALF_WAY * distance(box, camera) / DISTANCE_FOR_WIDTH) {
			List<VertexBuffer> finer = new ArrayList<>();
			boolean all = true;
			for (int k = 0; k < 4; k++) {
				Tile child = tile.child(k >> 1, k & 1);
				if (child.touches(this.coarse.half())) {
					all &= this.choose(child, root, camera, view, now, finer);
				}
			}
			if (all) {
				chosen.addAll(finer);
				return true;
			}
		}
		if (node.mesh != null && view.testAab((float) box[0], (float) box[1], (float) box[2], (float) box[3], (float) box[4], (float) box[5])) {
			chosen.add(node.mesh);
		}
		return node.shows;
	}

	/** The box around a tile, in the axes of the planet: three lowest and three highest coordinates. */
	private double[] box(Tile tile) {
		int half = this.coarse.half();
		int end = half + Tile.REACH;
		double u0 = Math.max(tile.u(), -end);
		double u1 = Math.min(tile.u() + tile.size(), end);
		double v0 = Math.max(tile.v(), -end);
		double v1 = Math.min(tile.v() + tile.size(), end);
		CubeFace face = tile.face();
		double low = Math.max(half + this.lowest, 0);
		double high = half + HIGHEST;
		double ax = face.x(u0, low, v0), ay = face.y(u0, low, v0), az = face.z(u0, low, v0);
		double bx = face.x(u1, high, v1), by = face.y(u1, high, v1), bz = face.z(u1, high, v1);
		return new double[] {Math.min(ax, bx), Math.min(ay, by), Math.min(az, bz), Math.max(ax, bx), Math.max(ay, by), Math.max(az, bz)};
	}

	private static double distance(double[] box, Vec3 from) {
		double x = Math.max(Math.max(box[0] - from.x, from.x - box[3]), 0.0);
		double y = Math.max(Math.max(box[1] - from.y, from.y - box[4]), 0.0);
		double z = Math.max(Math.max(box[2] - from.z, from.z - box[5]), 0.0);
		return Math.sqrt(x * x + y * y + z * z);
	}

	private void send(long now) {
		if (!this.wanted.isEmpty() && now - this.requested > BETWEEN_REQUESTS) {
			this.requested = now;
			PacketDistributor.sendToServer(new TileRequest(List.copyOf(this.wanted)));
			this.wanted.clear();
		}
	}

	void receive(TilePayload payload) {
		Node node = this.nodes.get(payload.tile());
		if (node == null) {
			return;
		}
		node.answered = true;
		if (payload.stamp() == node.stamp) {
			return;
		}
		if (payload.columns() == null && payload.stamp() != 0) {
			// It is the answer to an older question. The next one brings the columns.
			return;
		}
		node.stamp = payload.stamp();
		node.columns = payload.columns();
		node.built = false;
	}

	private void build(Node node) {
		TileColumns columns = node.columns;
		node.building = true;
		// What comes while this builds sets it back, and the mesh is made again.
		node.built = true;
		this.building++;
		Surface ground = this.coarse;
		int under = this.lowest;
		int began = this.turn;
		CompletableFuture.supplyAsync(() -> Built.of(patch(node.tile, columns, ground), ground.half(), under), Util.backgroundExecutor()).whenCompleteAsync((built, error) -> {
			this.building--;
			node.building = false;
			if (began != this.turn) {
				node.built = false;
			}
			if (error != null) {
				CubismSpace.LOGGER.error("Could not build a part of the planet: {}", node.tile, error);
				return;
			}
			try (built) {
				if (!this.closed) {
					if (node.mesh != null) {
						node.mesh.close();
					}
					node.meshBytes = built.data == null ? 0 : built.data.vertexBuffer().remaining();
					node.mesh = built.data == null ? null : upload(built.data);
					node.shows = true;
				}
			}
		}, Minecraft.getInstance());
	}

	private static @Nullable Patch patch(Tile tile, @Nullable TileColumns columns, Surface coarse) {
		return columns != null ? columns.patch(tile, coarse) : coarse.patch(tile.face(), tile.u(), tile.v(), tile.size());
	}

	void close() {
		this.closed = true;
		for (Node node : this.nodes.values()) {
			if (node.mesh != null) {
				node.mesh.close();
				node.mesh = null;
			}
		}
		this.nodes.clear();
	}

	/** For measurements. */
	String describe(Collection<VertexBuffer> shown) {
		long detailed = this.nodes.values().stream().filter(node -> node.columns != null).count();
		long waiting = this.nodes.values().stream().filter(node -> !node.answered || !node.built || node.building).count();
		return shown.size() + " tiles drawn, " + this.nodes.size() + " kept, " + detailed + " of them detailed, " + waiting + " waiting, "
			+ this.nodes.values().stream().mapToLong(node -> node.meshBytes).sum() / 1000 + " kB of meshes";
	}

	static VertexBuffer upload(MeshData data) {
		VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
		buffer.bind();
		buffer.upload(data);
		VertexBuffer.unbind();
		return buffer;
	}

	/** The vertices of a mesh, null when there are none, and the memory that holds them. */
	private record Built(ByteBufferBuilder bytes, @Nullable MeshData data) implements AutoCloseable {
		static Built of(@Nullable Patch patch, int half, int lowest) {
			ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 18);
			BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_NORMAL);
			if (patch != null) {
				SurfaceMesh.build(patch, half, lowest, (corners, x, y, z, color) -> {
					int count = corners.length / 3;
					// A fan of quads. The last one is a triangle when the corners are odd, with a corner twice.
					for (int k = 1; k + 1 < count; k += 2) {
						for (int corner : new int[] {0, k, k + 1, Math.min(k + 2, count - 1)}) {
							builder.addVertex((float) corners[3 * corner], (float) corners[3 * corner + 1], (float) corners[3 * corner + 2])
								.setColor(0xFF000000 | color).setNormal((float) x, (float) y, (float) z);
						}
					}
				});
			}
			return new Built(bytes, builder.build());
		}

		@Override
		public void close() {
			if (this.data != null) {
				this.data.close();
			}
			this.bytes.close();
		}
	}
}
