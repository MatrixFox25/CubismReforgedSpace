package dev.cubismspace.client;

import dev.cubismspace.Weightlessness;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** Jump and sneak push a floating player up and down. Players move on their own client, so the server needs no part in it. */
final class SpaceSwimming {
	/** The push per tick in Cubism's space next to a planet, so that nothing changes on the way out. */
	private static final double PUSH = 0.04;

	static void onInput(MovementInputUpdateEvent event) {
		if (!(event.getEntity() instanceof LocalPlayer player) || !Weightlessness.in(player.level())
			|| player.getAbilities().flying || player.isPassenger() || player.isSpectator()) {
			return;
		}
		boolean up = event.getInput().jumping;
		if (up != event.getInput().shiftKeyDown) {
			player.setDeltaMovement(player.getDeltaMovement().add(0.0, up ? PUSH : -PUSH, 0.0));
		}
	}

	private SpaceSwimming() {
	}
}
