package dev.cubismspace.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cubismspace.link.CubismLink;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

/**
 * What shows in space behind all blocks: the stars, the sun and the planet. They go by the clock that the levels share and not
 * by the sky of this level, so the weather at home does not change them.
 */
final class SpaceSky {
	private static final ResourceLocation SUN = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
	/** The stars of a clear night in vanilla, and the size and distance of its sun. */
	private static final float STARS = 0.5F;
	private static final float SUN_SIZE = 30.0F;
	private static final float SUN_DISTANCE = 100.0F;

	static void draw(ClientLevel level, float partialTick, Matrix4f view, Camera camera, Matrix4f projection) {
		if (camera.getEntity() instanceof LivingEntity entity && (entity.hasEffect(MobEffects.BLINDNESS) || entity.hasEffect(MobEffects.DARKNESS))) {
			return;
		}
		// Cubism lets the sun move between two ticks in the same way.
		double ticks = level.getDayTime() + partialTick;
		Matrix4f sky = new Matrix4f(view).mul(new Matrix4f(CubismLink.skyTurn(ticks)));
		float fogStart = RenderSystem.getShaderFogStart();
		FogRenderer.setupNoFog();
		RenderSystem.depthMask(false);
		RenderSystem.disableDepthTest();
		RenderSystem.disableCull();
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
		stars(sky, projection);
		sun(sky);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
		RenderSystem.enableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		// The planet stands in the middle of this dimension.
		PlanetPicture.draw(view, projection, camera.getPosition(), CubismLink.sunDirection(ticks), 1.0F);
		RenderSystem.setShaderFogStart(fogStart);
	}

	private static void stars(Matrix4f sky, Matrix4f projection) {
		VertexBuffer stars = Minecraft.getInstance().levelRenderer.starBuffer;
		if (stars == null) {
			return;
		}
		RenderSystem.setShaderColor(STARS, STARS, STARS, STARS);
		stars.bind();
		stars.drawWithShader(sky, projection, GameRenderer.getPositionShader());
		VertexBuffer.unbind();
	}

	private static void sun(Matrix4f sky) {
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		RenderSystem.setShaderTexture(0, SUN);
		BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
		quad.addVertex(sky, -SUN_SIZE, SUN_DISTANCE, -SUN_SIZE).setUv(0.0F, 0.0F);
		quad.addVertex(sky, SUN_SIZE, SUN_DISTANCE, -SUN_SIZE).setUv(1.0F, 0.0F);
		quad.addVertex(sky, SUN_SIZE, SUN_DISTANCE, SUN_SIZE).setUv(1.0F, 1.0F);
		quad.addVertex(sky, -SUN_SIZE, SUN_DISTANCE, SUN_SIZE).setUv(0.0F, 1.0F);
		BufferUploader.drawWithShader(quad.buildOrThrow());
	}

	private SpaceSky() {
	}
}
