package gr1mly4memes.felt.mixin.core.commands;

import com.mojang.brigadier.arguments.ArgumentType;
import io.papermc.paper.command.brigadier.argument.SerializableArgumentMapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net.minecraft.commands.CommandBox$NodeConverter")
public abstract class CommandNodeConverterMixin {
    @ModifyVariable(method = "convert(Lcom/mojang/brigadier/arguments/ArgumentType;)Lcom/mojang/brigadier/arguments/ArgumentType;",
        at = @At("HEAD"), argsOnly = true)
    private ArgumentType<?> felt$convertPluginArgument(ArgumentType<?> argument) {
        return SerializableArgumentMapper.canMapToSerializable(argument)
            ? SerializableArgumentMapper.serializableOrThrow(argument) : argument;
    }
}
