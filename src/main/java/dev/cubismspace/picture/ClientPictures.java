package dev.cubismspace.picture;

import dev.cubismspace.geometry.Surface;
import java.util.function.Consumer;

/** Hands what the server sent to the drawing code, without naming a client class here, which a dedicated server loads. */
public final class ClientPictures {
	private static Consumer<Surface> receiver = surface -> {
	};

	public static void onReceive(Consumer<Surface> to) {
		receiver = to;
	}

	static void receive(Surface surface) {
		receiver.accept(surface);
	}

	private ClientPictures() {
	}
}
