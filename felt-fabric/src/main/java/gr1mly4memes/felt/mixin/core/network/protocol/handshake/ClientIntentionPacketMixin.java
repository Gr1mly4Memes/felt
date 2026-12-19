package gr1mly4memes.felt.mixin.core.network.protocol.handshake;

import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientIntentionPacket.class)
public class ClientIntentionPacketMixin {

    @ModifyArg(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/codec/ByteBufCodecs;stringUtf8(I)Lnet/minecraft/network/codec/StreamCodec;"))
    private static int felt$bungeeHostname(int maxLength) {
        return Short.MAX_VALUE;
    }
}
