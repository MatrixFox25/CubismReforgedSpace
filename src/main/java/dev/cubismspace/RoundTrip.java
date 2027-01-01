package dev.cubismspace;

import dev.cubismspace.link.CubismLink;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Moves a player who passes the place of a portal to the same place in the other dimension. The planet stands in the middle of
 * the space dimension. Later, real portals take this over.
 */
public final class RoundTrip {
	static void register(IEventBus gameBus) {
		// Not the event of the player tick: in that one the server has moved the player by a guess of its own, which it takes back.
		gameBus.addListener((EntityTickEvent.Post event) -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				tick(player);
			}
		});
	}

	private static void tick(ServerPlayer player) {
		// A rider goes where its vehicle goes, and vehicles do not cross yet.
		if (player.isPassenger() || player.isOnPortalCooldown() || !player.isAlive()) {
			return;
		}
		ServerLevel level = player.serverLevel();
		boolean out = level.dimension() == Level.OVERWORLD;
		if (!out && level.dimension() != Space.LEVEL) {
			return;
		}
		ServerLevel home = player.server.overworld();
		CubismLink.Planet planet = CubismLink.planet(home);
		Vec3 at = planet == null ? null : out ? planet.fromCenter(player.position()) : player.position();
		if (at == null) {
			return;
		}
		// The movement that the client sent. The server does not keep the speed of a player.
		Vec3 step = player.getKnownMovement();
		if (out ? planet.portals().passesOut(at.x, at.y, at.z, step.x, step.y, step.z) : planet.portals().passesIn(at.x, at.y, at.z, step.x, step.y, step.z)) {
			cross(player, out ? player.server.getLevel(Space.LEVEL) : home, out ? at : planet.stored(at), step);
		}
	}

	private static void cross(ServerPlayer player, ServerLevel to, Vec3 position, Vec3 speed) {
		// Another mod can stop the change of dimension. This keeps the next try from coming in the next tick.
		player.setPortalCooldown();
		// Vanilla drops the speed of a player, and the client stops at the teleport. So it gets its speed again after that.
		player.changeDimension(new DimensionTransition(to, position, speed, player.getYRot(), player.getXRot(), moved -> {
			moved.setDeltaMovement(speed);
			((ServerPlayer) moved).connection.send(new ClientboundSetEntityMotionPacket(moved));
		}));
	}

	private RoundTrip() {
	}
}
