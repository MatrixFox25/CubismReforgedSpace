package dev.cubismspace.picture;

import dev.cubismspace.CubismSpace;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A client high over the planet asks for its ground. In space it gets that without asking. */
public record SurfaceRequest() implements CustomPacketPayload {
	public static final Type<SurfaceRequest> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "surface_request"));
	public static final StreamCodec<FriendlyByteBuf, SurfaceRequest> CODEC = StreamCodec.unit(new SurfaceRequest());

	@Override
	public Type<SurfaceRequest> type() {
		return TYPE;
	}
}
