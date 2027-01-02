package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.Tile;
import java.util.ArrayList;
import java.util.List;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A client asks for tiles of the planet, and tells by their stamps which ones it has. */
public record TileRequest(List<Wanted> tiles) implements CustomPacketPayload {
	/** @param stamp of the columns that the client has, or 0 */
	public record Wanted(Tile tile, int stamp) {
	}

	public static final int MOST = 32;
	public static final Type<TileRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "tile_request"));
	public static final StreamCodec<FriendlyByteBuf, TileRequest> CODEC = StreamCodec.of(TileRequest::write, TileRequest::read);

	private static void write(FriendlyByteBuf out, TileRequest request) {
		out.writeVarInt(request.tiles.size());
		for (Wanted wanted : request.tiles) {
			out.writeLong(wanted.tile.pack());
			out.writeInt(wanted.stamp);
		}
	}

	private static TileRequest read(FriendlyByteBuf in) {
		int count = in.readVarInt();
		if (count < 0 || count > MOST) {
			throw new DecoderException("A request for " + count + " tiles");
		}
		List<Wanted> tiles = new ArrayList<>(count);
		for (int k = 0; k < count; k++) {
			tiles.add(new Wanted(tile(in), in.readInt()));
		}
		return new TileRequest(tiles);
	}

	static Tile tile(FriendlyByteBuf in) {
		Tile tile = Tile.unpack(in.readLong());
		if (tile == null) {
			throw new DecoderException("Not a tile");
		}
		return tile;
	}

	@Override
	public Type<TileRequest> type() {
		return TYPE;
	}
}
