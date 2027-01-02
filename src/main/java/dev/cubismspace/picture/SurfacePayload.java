package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import dev.cubismspace.geometry.CubeFace;
import dev.cubismspace.geometry.Surface;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The ground of the planet, for a client in space. It takes the place of the one sent before. */
public record SurfacePayload(Surface surface) implements CustomPacketPayload {
	public static final Type<SurfacePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "surface"));
	public static final StreamCodec<FriendlyByteBuf, SurfacePayload> CODEC = StreamCodec.of(SurfacePayload::write, SurfacePayload::read);
	/** Keeps a packet well under the limit of vanilla, which is 1 MiB. */
	private static final int MAX_CELLS = 128;

	private static void write(FriendlyByteBuf out, SurfacePayload payload) {
		Surface surface = payload.surface;
		out.writeVarInt(surface.half());
		out.writeVarInt(surface.cells());
		for (double border : surface.borders()) {
			out.writeDouble(border);
		}
		for (short height : surface.heights()) {
			out.writeShort(height);
		}
		for (int color : surface.colors()) {
			out.writeMedium(color);
		}
	}

	private static SurfacePayload read(FriendlyByteBuf in) {
		int half = in.readVarInt();
		int cells = in.readVarInt();
		if (half < 1 || cells < 1 || cells > MAX_CELLS) {
			throw new DecoderException("A planet of half " + half + " with " + cells + " cells");
		}
		double[] borders = new double[cells + 1];
		for (int k = 0; k < borders.length; k++) {
			borders[k] = in.readDouble();
		}
		short[] heights = new short[CubeFace.values().length * cells * cells];
		for (int k = 0; k < heights.length; k++) {
			heights[k] = in.readShort();
		}
		int[] colors = new int[heights.length];
		for (int k = 0; k < colors.length; k++) {
			colors[k] = in.readUnsignedMedium();
		}
		return new SurfacePayload(new Surface(half, borders, heights, colors));
	}

	@Override
	public Type<SurfacePayload> type() {
		return TYPE;
	}
}
