package gr1mly4memes.felt.mixin.core.server.commands;

import gr1mly4memes.felt.bridge.core.server.network.ServerCommonPacketListenerImplBridge;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.BanPlayerCommands;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.bukkit.event.player.PlayerKickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BanPlayerCommands.class)
public abstract class BanPlayerCommandsMixin {
    @Redirect(method = "banPlayers", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private static void felt$reportKickCause(ServerGamePacketListenerImpl connection, Component reason) {
        ((ServerCommonPacketListenerImplBridge) connection).bridge$disconnect(reason, PlayerKickEvent.Cause.BANNED);
    }
}
