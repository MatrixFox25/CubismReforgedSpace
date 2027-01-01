package dev.cubismspace.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.cubismspace.Weightlessness;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow public ServerPlayer player;

	/**
	 * Without allow-flight, vanilla kicks a player who floats for 80 ticks. It does not without gravity, but it goes on counting,
	 * and the count kicked the player in the first tick at home. This stops the count. There is no event for it.
	 */
	@ModifyExpressionValue(method = "tick", at = {
		@At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;clientIsFloating:Z", opcode = Opcodes.GETFIELD),
		@At(value = "FIELD", target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;clientVehicleIsFloating:Z", opcode = Opcodes.GETFIELD)
	})
	private boolean cubismspace$mayFloat(boolean floating) {
		return floating && !Weightlessness.in(this.player.level());
	}
}
