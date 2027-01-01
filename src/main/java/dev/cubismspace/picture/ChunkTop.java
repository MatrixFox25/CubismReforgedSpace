package dev.cubismspace.picture;

import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import dev.cubismspace.link.CubismLink;
import java.util.Arrays;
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

	static ChunkTop of(LevelChunk chunk, CubismLink.Planet planet, CubismLink.FaceChunk place) {
		int side = SurfaceStore.CHUNK_COLUMNS;
		short[] heights = new short[side * side];
		int[] colors = new int[side * side];
		Arrays.fill(heights, TileColumns.UNKNOWN);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int blockX = chunk.getPos().getMinBlockX() + x;
				int blockZ = chunk.getPos().getMinBlockZ() + z;
				BlockState state = null;
				MapColor color = MapColor.NONE;
				int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				for (; y >= chunk.getMinBuildHeight(); y--) {
					state = chunk.getBlockState(pos.set(blockX, y, blockZ));
					// Glass and the like have no color. What is under them shows.
					color = state.getMapColor(chunk, pos);
					if (color != MapColor.NONE) {
						break;
					}
				}
				int height = planet.heightOfTop(y);
				// Past the diagonal the blocks belong to the next face, and this one holds only air.
				if (color == MapColor.NONE || planet.half() + height < Math.max(Math.abs(place.u() + x), Math.abs(place.v() + z))) {
					continue;
				}
				int at = x / Tile.FINEST * side + z / Tile.FINEST;
				// The highest of the four, as a mean would make a tower lower.
				if (height > heights[at]) {
					heights[at] = (short) height;
					colors[at] = color(chunk, state, color, pos);
				}
			}
		}
		return new ChunkTop(place.face(), place.u(), place.v(), heights, colors);
	}

	/** The color in full light. It follows the coarse map, where ground has the color of its grass. */
	private static int color(LevelChunk chunk, BlockState state, MapColor color, BlockPos.MutableBlockPos pos) {
		if (color == MapColor.GRASS || color == MapColor.PLANT || color == MapColor.WATER) {
			Holder<Biome> biome = chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
			if (color != MapColor.WATER) {
				int grass = biome.value().getGrassColor(pos.getX(), pos.getZ()) & 0xFFFFFF;
				return color == MapColor.GRASS ? grass : scale(grass, LEAVES);
			}
			if (state.getFluidState().is(FluidTags.WATER)) {
				int top = pos.getY();
				while (pos.getY() > chunk.getMinBuildHeight() && chunk.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
					pos.setY(pos.getY() - 1);
				}
				// Deep water is darker, by the same rule as in the coarse map.
				return scale(biome.value().getWaterColor() & 0xFFFFFF, Mth.clamp(1.0F - (top - pos.getY()) / 60.0F, 0.35F, 1.0F));
			}
		}
		return color.col;
	}

	private static int scale(int color, float by) {
		return (int) ((color >> 16 & 0xFF) * by) << 16 | (int) ((color >> 8 & 0xFF) * by) << 8 | (int) ((color & 0xFF) * by);
	}
}
