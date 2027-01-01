package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.Tile;
import dev.cubismspace.geometry.TileColumns;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The answer to a {@link TileRequest}.
 *
 * @param stamp   0 when nothing in the tile is known
 * @param columns null when nothing is known, or when the client has these columns already
 */
public record TilePayload(Tile tile, int stamp, @Nullable TileColumns columns) implements CustomPacketPayload {
	public static final Type<TilePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "tile"));
	public static final StreamCodec<FriendlyByteBuf, TilePayload> CODEC = StreamCodec.of(TilePayload::write, TilePayload::read);

	private static void write(FriendlyByteBuf out, TilePayload payload) {
		out.writeLong(payload.tile.pack());
		out.writeInt(payload.stamp);
		out.writeBoolean(payload.columns != null);
		if (payload.columns != null) {
			for (short height : payload.columns.heights) {
				out.writeShort(height);
			}
			for (int color : payload.columns.colors) {
				out.writeMedium(color);
			}
		}
	}

	private static TilePayload read(FriendlyByteBuf in) {
		Tile tile = TileRequest.tile(in);
		int stamp = in.readInt();
		if (!in.readBoolean()) {
			return new TilePayload(tile, stamp, null);
		}
		TileColumns columns = new TileColumns();
		for (int k = 0; k < TileColumns.ALL; k++) {
			columns.heights[k] = in.readShort();
		}
		for (int k = 0; k < TileColumns.ALL; k++) {
			columns.colors[k] = in.readUnsignedMedium();
		}
		return new TilePayload(tile, stamp, columns);
	}

	@Override
	public Type<TilePayload> type() {
		return TYPE;
	}
}
