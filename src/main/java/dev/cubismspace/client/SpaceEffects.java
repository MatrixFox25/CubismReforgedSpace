package dev.cubismspace.client;

import dev.cubismspace.Space;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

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
		// Not the level of the camera's entity: that one is on the other side while the view through a portal is drawn.
		if (Minecraft.getInstance().level.dimension() == Space.LEVEL && camera.getFluidInCamera() == FogType.NONE) {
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

	/**
	 * The client has one weather for all dimensions, and dims the light of the sky by it. In space the sun always has its full
	 * strength, so this puts back what the storm at home took, and leaves out its lightning.
	 */
	@Override
	public void adjustLightmapColors(
		ClientLevel level, float partialTicks, float skyDarken, float blockLightRedFlicker, float skyLight, int pixelX, int pixelY, Vector3f colors
	) {
		float full = LightTexture.getBrightness(level.dimensionType(), pixelY);
		// As in LightTexture.updateLightTexture, which also makes a dim sky bluish and mixes a bit of grey in.
		float warm = skyLight * (skyDarken * 0.65F + 0.35F);
		colors.add((full - warm) * 0.96F, (full - warm) * 0.96F, (full - skyLight) * 0.96F);
	}

	@Override
	public boolean isFoggyAt(int x, int y) {
		return false;
	}
}
