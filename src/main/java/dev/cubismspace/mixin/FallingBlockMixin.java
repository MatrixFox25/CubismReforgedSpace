package dev.cubismspace.mixin;

import dev.cubismspace.Weightlessness;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FallingBlock.class)
public abstract class FallingBlockMixin {
	/**
	 * Sand without a block under it stays a block. As a falling block it would float in its place for 30 seconds and then turn into
	 * an item, which is what vanilla does with one that does not land. There is no event for it.
	 */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void cubismspace$staysUp(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (Weightlessness.in(level)) {
			ci.cancel();
		}
	}
}
