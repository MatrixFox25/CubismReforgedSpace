package dev.cubismspace.picture;

import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.link.CubismLink;
import java.util.Arrays;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.Nullable;

/**
 * What a chunk looks like from far above: a height and a color for each square of two by two blocks. It reads only the chunk
 * itself, so it never loads another one.
 *
 * @param u the lowest corner of the chunk on its face
 * @param v the same
 */
record ChunkTop(CubeFace face, int u, int v, short[] heights, int[] colors) {
	/** Leaves and plants next to grass, whose color they take. */
	private static final float LEAVES = 0.82F;

	static ChunkTop empty(CubismLink.FaceChunk place) {
		int all = SurfaceStore.CHUNK_COLUMNS * SurfaceStore.CHUNK_COLUMNS;
		ChunkTop top = new ChunkTop(place.face(), place.u(), place.v(), new short[all], new int[all]);
		Arrays.fill(top.heights, TileColumns.UNKNOWN);
		return top;
	}

	static ChunkTop of(LevelChunk chunk, CubismLink.Planet planet, CubismLink.FaceChunk place) {
		ChunkTop top = empty(place);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int blockX = chunk.getPos().getMinBlockX() + x;
				int blockZ = chunk.getPos().getMinBlockZ() + z;
				for (int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y >= chunk.getMinBuildHeight(); y--) {
					BlockState state = chunk.getBlockState(pos.set(blockX, y, blockZ));
					// Glass and the like have no color. What is under them shows.
					MapColor color = state.getMapColor(chunk, pos);
					if (color != MapColor.NONE) {
						top.raise(planet, x, z, planet.heightOfTop(y), () -> color(chunk, state, color, pos));
						break;
					}
				}
			}
		}
		return top;
	}

	/** Takes a column of blocks when it is the highest of its four, as a mean would make a tower lower. */
	void raise(CubismLink.Planet planet, int x, int z, int height, IntSupplier color) {
		// Past the diagonal the blocks belong to the next face, and this one holds only air.
		if (planet.half() + height < Math.max(Math.abs(this.u + x), Math.abs(this.v + z))) {
			return;
		}
		int at = x / Tile.FINEST * SurfaceStore.CHUNK_COLUMNS + z / Tile.FINEST;
		if (height > this.heights[at]) {
			this.heights[at] = (short) height;
			this.colors[at] = color.getAsInt();
		}
	}

	private static int color(LevelChunk chunk, BlockState state, MapColor color, BlockPos.MutableBlockPos pos) {
		Holder<Biome> biome = chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
		return color(state, color, biome.value(), pos.getX(), pos.getZ(), () -> {
			int top = pos.getY();
			while (pos.getY() > chunk.getMinBuildHeight() && chunk.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
				pos.setY(pos.getY() - 1);
			}
			return top - pos.getY();
		});
	}

	/**
	 * The color in full light. It follows the coarse map, where ground has the color of its grass.
	 *
	 * @param depth of the water, asked only for water
	 */
	static int color(BlockState state, MapColor color, @Nullable Biome biome, int x, int z, IntSupplier depth) {
		if (biome != null && (color == MapColor.GRASS || color == MapColor.PLANT)) {
			int grass = biome.getGrassColor(x, z) & 0xFFFFFF;
			return color == MapColor.GRASS ? grass : scale(grass, LEAVES);
		}
		if (biome != null && color == MapColor.WATER && state.getFluidState().is(FluidTags.WATER)) {
			// Deep water is darker, by the same rule as in the coarse map.
			return scale(biome.getWaterColor() & 0xFFFFFF, Mth.clamp(1.0F - depth.getAsInt() / 60.0F, 0.35F, 1.0F));
		}
		return color.col;
	}

	private static int scale(int color, float by) {
		return (int) ((color >> 16 & 0xFF) * by) << 16 | (int) ((color >> 8 & 0xFF) * by) << 8 | (int) ((color & 0xFF) * by);
	}
}
