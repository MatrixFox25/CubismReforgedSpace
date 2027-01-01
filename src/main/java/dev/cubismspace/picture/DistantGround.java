package dev.cubismspace.picture;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.link.CubismLink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/**
 * The ground that Distant Horizons keeps of a level of this server. It knows places whose chunks the game never saved. Reading
 * only looks into its database: it loads no chunk, and does not make Distant Horizons generate one. This is the only class
 * that names classes of Distant Horizons, and nothing may touch it when that mod is not there.
 */
final class DistantGround {
	static final String MOD_ID = "distanthorizons";

	private final IDhApiLevelWrapper level;
	private final IDhApiTerrainDataCache cache = DhApi.Delayed.terrainRepo.createSoftCache();

	private DistantGround(IDhApiLevelWrapper level) {
		this.level = level;
	}

	/** Null while Distant Horizons has not loaded the level. */
	static @Nullable DistantGround of(ServerLevel level) {
		if (DhApi.Delayed.worldProxy == null || DhApi.Delayed.terrainRepo == null || !DhApi.Delayed.worldProxy.worldLoaded()) {
			return null;
		}
		for (IDhApiLevelWrapper wrapper : DhApi.Delayed.worldProxy.getAllLoadedLevelWrappers()) {
			// In singleplayer there can be one of the client too.
			if (wrapper.getWrappedMcObject() == level) {
				return new DistantGround(wrapper);
			}
		}
		return null;
	}

	/** The top of a chunk, or null when nothing is known of it. This can wait for a file. */
	@Nullable ChunkTop read(ChunkPos chunk, CubismLink.Planet planet, CubismLink.FaceChunk place) {
		DhApiResult<DhApiTerrainDataPoint[][][]> result = DhApi.Delayed.terrainRepo.getAllTerrainDataAtChunkPos(this.level, chunk.x, chunk.z, this.cache);
		if (!result.success || result.payload == null) {
			return null;
		}
		ChunkTop top = ChunkTop.empty(place);
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				DhApiTerrainDataPoint[] column = result.payload[x][z];
				if (column != null) {
					this.column(top, planet, chunk, x, z, column);
				}
			}
		}
		for (short height : top.heights()) {
			if (height != TileColumns.UNKNOWN) {
				return top;
			}
		}
		return null;
	}

	private void column(ChunkTop top, CubismLink.Planet planet, ChunkPos chunk, int x, int z, DhApiTerrainDataPoint[] column) {
		// From the top down.
		for (int k = 0; k < column.length; k++) {
			DhApiTerrainDataPoint point = column[k];
			BlockState state = state(point);
			if (state == null) {
				continue;
			}
			MapColor color = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			if (color == MapColor.NONE) {
				continue;
			}
			int from = k;
			top.raise(planet, x, z, planet.heightOfTop(point.topYBlockPos - 1),
				() -> ChunkTop.color(state, color, biome(point), chunk.getMinBlockX() + x, chunk.getMinBlockZ() + z, () -> depth(column, from)));
			return;
		}
	}

	/** Of all the water from a point down. Plants in it cut it into more than one. */
	private static int depth(DhApiTerrainDataPoint[] column, int from) {
		int bottom = column[from].topYBlockPos;
		for (int k = from; k < column.length; k++) {
			BlockState state = state(column[k]);
			if (state == null || !state.getFluidState().is(FluidTags.WATER)) {
				break;
			}
			bottom = column[k].bottomYBlockPos;
		}
		return column[from].topYBlockPos - bottom;
	}

	/** Null for air. */
	private static @Nullable BlockState state(@Nullable DhApiTerrainDataPoint point) {
		return point != null && point.blockStateWrapper != null && point.blockStateWrapper.getWrappedMcObject() instanceof BlockState state ? state : null;
	}

	@SuppressWarnings("unchecked")
	private static @Nullable Biome biome(DhApiTerrainDataPoint point) {
		Object biome = point.biomeWrapper == null ? null : point.biomeWrapper.getWrappedMcObject();
		return biome instanceof Holder<?> holder ? ((Holder<Biome>) holder).value() : biome instanceof Biome plain ? plain : null;
	}

	/** Frees what was read. Without this it stays until the memory runs short. */
	void forget() {
		this.cache.clear();
	}
}
