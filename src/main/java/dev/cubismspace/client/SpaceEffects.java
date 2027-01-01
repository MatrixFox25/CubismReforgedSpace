package dev.cubismspace.client;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;

/** The look of space: black, without clouds. */
final class SpaceEffects extends DimensionSpecialEffects {
	SpaceEffects() {
		// Vanilla draws no clouds at the height NaN. With no sky type it draws no sky, and the fog color fills the screen.
		super(Float.NaN, false, SkyType.NONE, false, false);
	}

	@Override
	public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
		return Vec3.ZERO;
	}

	@Override
	public boolean isFoggyAt(int x, int y) {
		return false;
	}
}
