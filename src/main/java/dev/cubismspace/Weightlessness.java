package dev.cubismspace;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * No gravity in the space dimension. The mixins ask here, each time, if an entity is in space. Nothing is stored on the entity,
 * so nothing can be left over when it leaves, dies, logs out or opens in a world without this mod.
 */
public final class Weightlessness {
	static void register(IEventBus gameBus) {
		gameBus.addListener((EntityTickEvent.Post event) -> afterTick(event.getEntity()));
	}

	public static boolean in(Level level) {
		return level.dimension() == Space.LEVEL;
	}

	private static void afterTick(Entity entity) {
		if (!in(entity.level())) {
			return;
		}
		// Vanilla counts every way down as a fall. Without this, a player who sank to a deck or went home died from it.
		entity.resetFallDistance();
		// Gliding needs air. The mixin keeps players from starting it, and this ends it for those who came here gliding.
		if (!entity.level().isClientSide && entity instanceof Player player && player.isFallFlying()) {
			player.stopFallFlying();
		}
	}

	private Weightlessness() {
	}
}
