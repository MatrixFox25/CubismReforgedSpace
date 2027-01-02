package dev.cubismspace.picture;

import dev.cubismspace.geometry.Surface;
import org.jetbrains.annotations.Nullable;

/** Hands what the server sent to the drawing code, without naming a client class here, which a dedicated server loads. */
public interface ClientPictures {
	void surface(Surface surface);

	void tile(TilePayload tile);

	static void receiver(ClientPictures to) {
		Holder.receiver = to;
	}

	static @Nullable ClientPictures receiver() {
		return Holder.receiver;
	}

	final class Holder {
		private static @Nullable ClientPictures receiver;

		private Holder() {
		}
	}
}
