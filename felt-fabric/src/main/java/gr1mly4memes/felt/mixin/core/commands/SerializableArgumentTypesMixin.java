package gr1mly4memes.felt.mixin.core.commands;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gr1mly4memes.felt.mod.util.VelocitySupport;
import io.netty.buffer.ByteBuf;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.SerializableArgumentTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spigotmc.SpigotConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SerializableArgumentTypes.class)
public abstract class SerializableArgumentTypesMixin {

    @Unique
    private static final int FELT_WRAP_INDEX = -256;

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/network/codec/StreamCodec;dispatch(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> felt$wrapArguments(
        StreamCodec<RegistryFriendlyByteBuf, SerializableArgument<?>> codec) {
        return StreamCodec.of((buffer, argument) -> {
            var type = argument.type();
            var key = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getKey(type);
            if (!(SpigotConfig.bungee || VelocitySupport.isEnabled()) || key == null
                || key.getNamespace().equals("minecraft") || key.getNamespace().equals("brigadier")) {
                codec.encode(buffer, argument);
                return;
            }
            felt$encodeWrappedArgument(buffer, type, argument);
        }, codec::decode);
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static <A extends SerializableArgument<?>> void felt$encodeWrappedArgument(
        RegistryFriendlyByteBuf buffer, SerializableArgument.Type<A> type, SerializableArgument<?> argument) {
        ByteBuf payload = buffer.alloc().buffer();
        try {
            var argumentBuffer = new RegistryFriendlyByteBuf(payload, buffer.registries(), buffer.ids());
            type.streamCodec().encode(argumentBuffer, (A) argument);
            buffer.writeVarInt(FELT_WRAP_INDEX);
            buffer.writeVarInt(buffer.ids().idMapOrThrow(Registries.COMMAND_ARGUMENT_TYPE).getIdOrThrow(type));
            buffer.writeVarInt(payload.readableBytes());
            buffer.writeBytes(payload);
        } finally {
            payload.release();
        }
    }
}
