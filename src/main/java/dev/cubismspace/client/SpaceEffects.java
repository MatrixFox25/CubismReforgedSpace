package dev.cubismspace.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The look of space: black, without clouds. {@link SpaceSky} draws what is in it. */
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
	public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view, Camera camera, Matrix4f projection, boolean isFoggy, Runnable setupFog) {
		SpaceSky.draw(level, view, camera, projection);
		return true;
	}

	/**
	 * The biome of space has no rain, but a place whose chunk is not there yet counts as plains. So a storm at home showed for
	 * a moment after each arrival. This and the next method say that there is nothing for vanilla to draw.
	 */
	@Override
	public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture, double camX, double camY, double camZ) {
		return true;
	}

	@Override
	public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
		return true;
	}

	@Override
	public boolean isFoggyAt(int x, int y) {
		return false;
	}
}
