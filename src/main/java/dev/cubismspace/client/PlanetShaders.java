package dev.cubismspace.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.cubismspace.CubismSpace;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.jetbrains.annotations.Nullable;

/** The shaders of the picture of a planet. They are made again at each reload of the resources. */
final class PlanetShaders {
	static @Nullable ShaderInstance ground;
	static @Nullable ShaderInstance air;

	static void register(RegisterShadersEvent event) {
		event.registerShader(load(event, "planet", DefaultVertexFormat.POSITION_COLOR_NORMAL), shader -> ground = shader);
		event.registerShader(load(event, "planet_air", DefaultVertexFormat.POSITION), shader -> air = shader);
	}

	private static ShaderInstance load(RegisterShadersEvent event, String name, VertexFormat format) {
		try {
			return new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, name), format);
		} catch (IOException e) {
			throw new UncheckedIOException("Could not load the shader " + name, e);
		}
	}

	private PlanetShaders() {
	}
}
