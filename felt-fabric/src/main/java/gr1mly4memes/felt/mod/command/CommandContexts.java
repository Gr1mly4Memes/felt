package gr1mly4memes.felt.mod.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;
import org.jetbrains.annotations.Nullable;

public final class CommandContexts {
    private CommandContexts() {}

    public static @Nullable CommandSourceStack source(PermissionSetSupplier context) {
        if (context instanceof CommandSourceStack stack) {
            return stack;
        }
        if (context instanceof SuggestionContext suggestions && suggestions.entity() instanceof ServerPlayer player) {
            return player.createCommandSourceStack();
        }
        if (context.permissions() instanceof CommandPermissionSet permissions) {
            return permissions.source();
        }
        return null;
    }
}
