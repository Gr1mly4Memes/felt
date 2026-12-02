package gr1mly4memes.felt.mixin.core.server.jsonrpc.methods;

import gr1mly4memes.felt.bridge.core.server.network.ServerCommonPacketListenerImplBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.jsonrpc.methods.IpBanlistService;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.event.player.PlayerKickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(IpBanlistService.class)
public abstract class IpBanlistServiceMixin {
    @Redirect(method = {"lambda$add$1", "lambda$set$7"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"),
        require = 2)
    private static void felt$reportKickCause(ServerGamePacketListenerImpl connection, Component reason) {
        ((ServerCommonPacketListenerImplBridge) connection).bridge$disconnect(reason, PlayerKickEvent.Cause.IP_BANNED);
    }
}
