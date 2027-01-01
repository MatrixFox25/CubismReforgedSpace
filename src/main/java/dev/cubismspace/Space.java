package dev.cubismspace;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * The space dimension. Its files are in {@code data/cubismspace}, and JSON has no room for these reasons:
 * <ul>
 * <li>The ground of the generator is solid and made of air. Where its ground is not solid, vanilla puts lava under Y -54.</li>
 * <li>The sun always stands at noon, so that stations are lit. This fixes only the angle of the sun: the clock of the
 * level stays that of the overworld, and the planets go by it.</li>
 * <li>It is not the flat generator, as that one reports a bottom of Y 0.</li>
 * </ul>
 */
public final class Space {
	/** The id of the dimension, and of its type, its biome and its look on the client. */
	public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(CubismSpace.MOD_ID, "space");
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ID);

	private Space() {
	}
}
