package dev.cubismspace.picture;

import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import org.slf4j.Logger;

/**
 * The tops of all chunks that the game saved, as tiles on all levels of detail, in files beside the world. Only one thread may
 * use it. It knows nothing of the game.
 */
final class SurfaceStore {
	/** The columns of a chunk along a side, on the finest level. */
	static final int CHUNK_COLUMNS = 16 / Tile.FINEST;
	private static final int VERSION = 1;
	/** About 6 MB. */
	private static final int KEPT = 256;

	private static final class Entry {
		/** Null when there is no such tile yet. */
		TileColumns columns;
		boolean changed;
	}

	private final Path folder;
	private final int rootLevel;
	private final Logger logger;
	private final LinkedHashMap<Tile, Entry> entries = new LinkedHashMap<>(16, 0.75F, true);

	SurfaceStore(Path folder, int half, Logger logger) {
		this.folder = folder;
		this.rootLevel = Tile.rootLevel(half);
		this.logger = logger;
	}

	/** The columns of a tile, or null when nothing in it is known. They must not be changed. */
	TileColumns read(Tile tile) {
		return this.entry(tile).columns;
	}

	/**
	 * Takes the columns of a chunk whose lowest corner is at (u, v) on a face. An unknown one stays as it was.
	 *
	 * @return whether the picture changed
	 */
	boolean note(CubeFace face, int u, int v, short[] heights, int[] colors) {
		Tile tile = new Tile(face, 0, Math.floorDiv(u, Tile.COLUMNS * Tile.FINEST), Math.floorDiv(v, Tile.COLUMNS * Tile.FINEST));
		int i = (u - tile.u()) / Tile.FINEST;
		int j = (v - tile.v()) / Tile.FINEST;
		Entry entry = null;
		boolean changed = false;
		for (int k = 0; k < heights.length; k++) {
			if (heights[k] != TileColumns.UNKNOWN) {
				if (entry == null) {
					entry = this.open(tile);
				}
				changed |= entry.columns.set(i + k / CHUNK_COLUMNS, j + k % CHUNK_COLUMNS, heights[k], colors[k]);
			}
		}
		if (!changed) {
			return false;
		}
		entry.changed = true;
		this.carryUp(tile, entry, i, j, CHUNK_COLUMNS);
		return true;
	}

	/** Whether any column of the chunk whose lowest corner is at (u, v) on a face is known. */
	boolean knows(CubeFace face, int u, int v) {
		Tile tile = new Tile(face, 0, Math.floorDiv(u, Tile.COLUMNS * Tile.FINEST), Math.floorDiv(v, Tile.COLUMNS * Tile.FINEST));
		TileColumns columns = this.read(tile);
		if (columns != null) {
			int i = (u - tile.u()) / Tile.FINEST;
			int j = (v - tile.v()) / Tile.FINEST;
			for (int k = 0; k < CHUNK_COLUMNS * CHUNK_COLUMNS; k++) {
				if (columns.heights[TileColumns.index(i + k / CHUNK_COLUMNS, j + k % CHUNK_COLUMNS)] != TileColumns.UNKNOWN) {
					return true;
				}
			}
		}
		return false;
	}

	/** Brings a changed square of a tile to the coarser levels. */
	private void carryUp(Tile tile, Entry entry, int i, int j, int size) {
		TileColumns columns = entry.columns;
		while (tile.level() < this.rootLevel) {
			Tile parent = tile.parent();
			// Opening a tile can push the last one out of memory, but the columns here are still those that were written.
			Entry coarser = this.open(parent);
			int fromI = i & ~1;
			int fromJ = j & ~1;
			int startI = (tile.i() & 1) * Tile.COLUMNS / 2;
			int startJ = (tile.j() & 1) * Tile.COLUMNS / 2;
			boolean changed = false;
			for (int a = fromI; a < i + size; a += 2) {
				for (int b = fromJ; b < j + size; b += 2) {
					changed |= coarser.columns.setFrom(startI + a / 2, startJ + b / 2, columns, a, b);
				}
			}
			if (!changed) {
				return;
			}
			coarser.changed = true;
			tile = parent;
			columns = coarser.columns;
			i = startI + fromI / 2;
			j = startJ + fromJ / 2;
			size = Math.max(size / 2, 1);
		}
	}

	/** The entry of a tile, with columns in any case. */
	private Entry open(Tile tile) {
		Entry entry = this.entry(tile);
		if (entry.columns == null) {
			entry.columns = new TileColumns();
		}
		return entry;
	}

	private Entry entry(Tile tile) {
		Entry entry = this.entries.get(tile);
		if (entry == null) {
			entry = new Entry();
			entry.columns = this.load(tile);
			this.entries.put(tile, entry);
			Iterator<Map.Entry<Tile, Entry>> oldest = this.entries.entrySet().iterator();
			while (this.entries.size() > KEPT) {
				Map.Entry<Tile, Entry> out = oldest.next();
				this.save(out.getKey(), out.getValue());
				oldest.remove();
			}
		}
		return entry;
	}

	/** Writes all that changed. */
	void save() {
		this.entries.forEach(this::save);
	}

	private Path file(Tile tile) {
		return this.folder.resolve(tile.face().name().toLowerCase(java.util.Locale.ROOT)).resolve(Integer.toString(tile.level())).resolve(tile.i() + "." + tile.j() + ".bin");
	}

	private TileColumns load(Tile tile) {
		Path file = this.file(tile);
		if (!Files.isRegularFile(file)) {
			return null;
		}
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(Files.newInputStream(file))))) {
			if (in.readInt() != VERSION) {
				return null;
			}
			TileColumns columns = new TileColumns();
			for (int k = 0; k < TileColumns.ALL; k++) {
				columns.heights[k] = in.readShort();
			}
			for (int k = 0; k < TileColumns.ALL; k++) {
				columns.colors[k] = in.readInt();
			}
			return columns;
		} catch (IOException e) {
			// The next time that its chunks are saved, they fill it again.
			this.logger.warn("Could not read a part of the picture of the planet: {}", file, e);
			return null;
		}
	}

	private void save(Tile tile, Entry entry) {
		if (!entry.changed) {
			return;
		}
		Path file = this.file(tile);
		Path next = file.resolveSibling(file.getFileName() + ".new");
		try {
			Files.createDirectories(file.getParent());
			Deflater fast = new Deflater(Deflater.BEST_SPEED);
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(next), fast)))) {
				out.writeInt(VERSION);
				for (short height : entry.columns.heights) {
					out.writeShort(height);
				}
				for (int color : entry.columns.colors) {
					out.writeInt(color);
				}
			} finally {
				fast.end();
			}
			// A game that stops in the middle leaves the last whole file.
			Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
			entry.changed = false;
		} catch (IOException e) {
			this.logger.warn("Could not save a part of the picture of the planet: {}", file, e);
		}
	}
}
