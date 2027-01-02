package dev.cubismspace.test;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;

/** What the ships of {@link CrewTests} carry through the portals: a full chest, a motor with a fan, an engine that burns coal and a seat with a rider. */
public final class CargoTests {
	private static BlockPos on(ServerSubLevel ship, int x, int z) {
		var box = ship.getPlot().getBoundingBox();
		return new BlockPos(box.minX() + x, box.minY() + 1, box.minZ() + z);
	}

	static BlockState block(String id) {
		Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
		if (block == Blocks.AIR) {
			throw new IllegalStateException("no block " + id);
		}
		return block.defaultBlockState();
	}

	public static void load(ServerLevel level, ServerSubLevel ship) {
		level.setBlock(on(ship, 0, 0), Blocks.CHEST.defaultBlockState(), 3);
		ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(on(ship, 0, 0));
		for (int i = 0; i < chest.getContainerSize(); i++) {
			chest.setItem(i, new ItemStack(Items.DIAMOND, i + 1));
		}
		level.setBlock(on(ship, 2, 0), block("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.EAST), 3);
		level.setBlock(on(ship, 3, 0), block("create:shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
		level.setBlock(on(ship, 4, 0), block("create:encased_fan").setValue(BlockStateProperties.FACING, Direction.EAST), 3);
		BlockPos engine = on(ship, 6, 0);
		level.setBlock(engine, block("simulated:red_portable_engine"), 3);
		var fuel = level.getCapability(Capabilities.ItemHandler.BLOCK, engine, Direction.UP);
		ItemStack rest = new ItemStack(Items.COAL, 16);
		for (int i = 0; i < fuel.getSlots() && !rest.isEmpty(); i++) {
			rest = fuel.insertItem(i, rest, false);
		}
		level.setBlock(on(ship, 0, 2), block("create:white_seat"), 3);
		Entity rider = EntityType.SHEEP.create(level);
		rider.setPos(ship.logicalPose().transformPosition(on(ship, 0, 2).getCenter()));
		level.addFreshEntity(rider);
		SeatBlock.sitDown(level, on(ship, 0, 2), rider);
	}

	static void check(GameTestHelper helper, ServerLevel level, ServerSubLevel ship) {
		helper.assertTrue(level.getBlockEntity(on(ship, 0, 0)) instanceof ChestBlockEntity, "the chest is gone");
		ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(on(ship, 0, 0));
		for (int i = 0; i < chest.getContainerSize(); i++) {
			helper.assertTrue(chest.getItem(i).is(Items.DIAMOND) && chest.getItem(i).getCount() == i + 1, "slot " + i + " holds " + chest.getItem(i));
		}
		helper.assertTrue(speed(level, on(ship, 4, 0)) != 0.0F, "the fan stands still: " + data(level, on(ship, 4, 0)));
		helper.assertTrue(speed(level, on(ship, 6, 0)) != 0.0F, "the engine stands still: " + data(level, on(ship, 6, 0)));
	}

	private static CompoundTag data(ServerLevel level, BlockPos pos) {
		BlockEntity entity = level.getBlockEntity(pos);
		return entity == null ? new CompoundTag() : entity.saveWithoutMetadata(level.registryAccess());
	}

	private static float speed(ServerLevel level, BlockPos pos) {
		return data(level, pos).getFloat("Speed");
	}

	private CargoTests() {
	}
}
