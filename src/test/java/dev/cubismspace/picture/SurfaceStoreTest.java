package dev.cubismspace.picture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

class SurfaceStoreTest {
	private static final int HALF = 192;
	private static final int SIDE = SurfaceStore.CHUNK_COLUMNS;

	@TempDir
	Path folder;

	private SurfaceStore store() {
		return new SurfaceStore(this.folder, HALF, LoggerFactory.getLogger("test"));
	}

	private static short[] flat(int height) {
		short[] heights = new short[SIDE * SIDE];
		Arrays.fill(heights, (short) height);
		return heights;
	}

	private static int[] color(int color) {
		int[] colors = new int[SIDE * SIDE];
		Arrays.fill(colors, color);
		return colors;
	}

	/** Every chunk of a planet, in a random order and with a new store half way. Each level has to hold the mean of the blocks under it. */
	@Test
	void allLevelsAgreeWithTheChunks() {
		Random random = new Random(4);
		Map<Long, Integer> heights = new HashMap<>();
		SurfaceStore store = this.store();
		java.util.List<int[]> chunks = new java.util.ArrayList<>();
		for (int u = -HALF; u < HALF; u += 16) {
			for (int v = -HALF; v < HALF; v += 16) {
				chunks.add(new int[] {u, v});
			}
		}
		java.util.Collections.shuffle(chunks, random);
		for (int k = 0; k < chunks.size(); k++) {
			int[] at = chunks.get(k);
			int height = random.nextInt(200) - 50;
			heights.put((long) at[0] << 32 | at[1] & 0xFFFFFFFFL, height);
			assertTrue(store.note(CubeFace.WEST, at[0], at[1], flat(height), color(0x102030)));
			assertFalse(store.note(CubeFace.WEST, at[0], at[1], flat(height), color(0x102030)), "the same chunk again changes nothing");
			if (k == chunks.size() / 2) {
				store.save();
				store = this.store();
			}
		}
		for (int level = 0; level <= Tile.rootLevel(HALF); level++) {
			int found = 0;
			int width = Tile.FINEST << level;
			for (int i = -8; i < 8; i++) {
				for (int j = -8; j < 8; j++) {
					Tile tile = new Tile(CubeFace.WEST, level, i, j);
					TileColumns columns = tile.valid(HALF) ? store.read(tile) : null;
					if (columns == null) {
						continue;
					}
					for (int a = 0; a < Tile.COLUMNS; a++) {
						for (int b = 0; b < Tile.COLUMNS; b++) {
							int u = tile.u() + a * width;
							int v = tile.v() + b * width;
							Integer height = heights.get((long) Math.floorDiv(u, 16) * 16 << 32 | Math.floorDiv(v, 16) * 16 & 0xFFFFFFFFL);
							int at = TileColumns.index(a, b);
							if (height == null) {
								assertEquals(TileColumns.UNKNOWN, columns.heights[at]);
							} else {
								found++;
								assertEquals(0x102030, columns.colors[at]);
								// Up to 16 blocks wide, a column lies in one chunk.
								assertEquals(height.intValue(), columns.heights[at], "level " + level + " at " + u + ", " + v);
							}
						}
					}
				}
			}
			assertEquals((2 * HALF / width) * (2 * HALF / width), found, "columns of level " + level);
		}
		assertNull(store.read(new Tile(CubeFace.EAST, 0, 0, 0)), "nobody was on the east face");
	}

	@Test
	void aTowerReachesTheCoarsestLevel() {
		SurfaceStore store = this.store();
		store.note(CubeFace.UP, 0, 0, flat(0), color(0x00FF00));
		TileColumns before = store.read(new Tile(CubeFace.UP, 2, 0, 0)).copy();
		short[] tower = flat(0);
		tower[0] = 64;
		assertTrue(store.note(CubeFace.UP, 0, 0, tower, color(0x00FF00)));
		TileColumns after = store.read(new Tile(CubeFace.UP, 2, 0, 0));
		assertEquals(4, after.heights[0]);
		assertEquals(0, after.heights[1]);
		assertTrue(before.stamp() != after.stamp());
	}

	@Test
	void unknownColumnsKeepWhatWasThere() {
		SurfaceStore store = this.store();
		store.note(CubeFace.UP, -16, 32, flat(7), color(1));
		short[] part = flat(TileColumns.UNKNOWN);
		part[3] = 9;
		store.note(CubeFace.UP, -16, 32, part, color(2));
		TileColumns columns = store.read(new Tile(CubeFace.UP, 0, -1, 0));
		assertNotNull(columns);
		assertEquals(7, columns.heights[TileColumns.index(56, 16)]);
		assertEquals(9, columns.heights[TileColumns.index(56, 19)]);
		assertFalse(store.note(CubeFace.DOWN, 0, 0, flat(TileColumns.UNKNOWN), color(0)));
		assertNull(store.read(new Tile(CubeFace.DOWN, 0, 0, 0)));
	}

	@Test
	void tilesGoThroughANumber() {
		for (CubeFace face : CubeFace.values()) {
			for (int level = 0; level < 9; level++) {
				for (int i : new int[] {-300, -1, 0, 1, 299}) {
					Tile tile = new Tile(face, level, i, -i - 1);
					assertEquals(tile, Tile.unpack(tile.pack()));
				}
			}
		}
		assertNull(Tile.unpack(-1L));
		assertFalse(new Tile(CubeFace.UP, 0, 100, 0).valid(HALF));
		assertFalse(new Tile(CubeFace.UP, 9, 0, 0).valid(HALF));
	}

	@Test
	void savedColumnsComeBack() {
		SurfaceStore store = this.store();
		store.note(CubeFace.SOUTH, 48, -64, flat(-3), color(0xABCDEF));
		store.save();
		Tile tile = new Tile(CubeFace.SOUTH, 1, 0, -1);
		TileColumns first = store.read(tile);
		TileColumns second = this.store().read(tile);
		assertArrayEquals(first.heights, second.heights);
		assertArrayEquals(first.colors, second.colors);
		assertEquals(first.stamp(), second.stamp());
	}
}
