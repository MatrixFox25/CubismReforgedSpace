package dev.cubismspace.client;

import dev.cubismspace.Space;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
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

	/**
	 * Vanilla mixes the sky color of the biome in, and a place whose chunk is not there yet counts as plains. So space was blue
	 * for a moment after each arrival.
	 */
	static void onFogColor(ViewportEvent.ComputeFogColor event) {
		Camera camera = event.getCamera();
		if (camera.getEntity().level().dimension() == Space.LEVEL && camera.getFluidInCamera() == FogType.NONE) {
			event.setRed(0.0F);
			event.setGreen(0.0F);
			event.setBlue(0.0F);
		}
	}

	@Override
	public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view, Camera camera, Matrix4f projection, boolean isFoggy, Runnable setupFog) {
		SpaceSky.draw(level, partialTick, view, camera, projection);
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
