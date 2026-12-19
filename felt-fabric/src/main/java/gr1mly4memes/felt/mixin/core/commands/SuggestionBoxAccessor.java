package gr1mly4memes.felt.mixin.core.commands;

import com.mojang.brigadier.tree.CommandNode;
import java.util.Map;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.permissions.PermissionSetSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SuggestionBox.class)
public interface SuggestionBoxAccessor {
    @Accessor("COMMAND_NODE_INSPECTOR")
    static ClientboundCommandsPacket.NodeInspector<PermissionSetSupplier> felt$inspector() {
        throw new AssertionError();
    }

    @Invoker("fillUsableCommands")
    static <S> void felt$fillRoot(CommandNode<S> source, CommandNode<S> output, S context,
                                  Map<CommandNode<S>, CommandNode<S>> nodes) {
        throw new AssertionError();
    }
}
