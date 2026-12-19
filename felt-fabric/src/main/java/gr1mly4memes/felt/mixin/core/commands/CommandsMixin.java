package gr1mly4memes.felt.mixin.core.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.ContextChain;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import gr1mly4memes.felt.bridge.core.commands.CommandSourceStackBridge;
import gr1mly4memes.felt.bridge.core.commands.CommandsBridge;
import gr1mly4memes.felttools.mixin.Decorate;
import gr1mly4memes.felttools.mixin.DecorationOps;
import gr1mly4memes.felttools.mixin.Local;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.event.command.UnknownCommandEvent;
import org.spigotmc.SpigotConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(Commands.class)
public abstract class CommandsMixin implements CommandsBridge {

    @Shadow @Final @Mutable private net.minecraft.commands.ParseBox parseBox;
    @Shadow @Final @Mutable private net.minecraft.commands.SuggestionBox suggestionBox;
    @Unique private CommandDispatcher<CommandSourceStack> felt$dispatcher;
    @Unique private boolean felt$commandTreeDirty;

    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "<init>",
        at = @At(value = "NEW", target = "()Lcom/mojang/brigadier/CommandDispatcher;", remap = false))
    private CommandDispatcher<CommandSourceStack> felt$captureDispatcher(
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<CommandDispatcher<CommandSourceStack>> original) {
        var root = new io.papermc.paper.command.brigadier.UpstreamRootNode(() -> this.felt$commandTreeDirty = true);
        this.felt$dispatcher = new CommandDispatcher<>(root);
        return this.felt$dispatcher;
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void felt$finishConstruction(java.util.function.Consumer<CommandDispatcher<CommandSourceStack>> registrar, CallbackInfo ci) {
        this.felt$commandTreeDirty = false;
    }

    @Override
    public CommandDispatcher<CommandSourceStack> bridge$getDispatcher() {
        return this.felt$dispatcher;
    }

    @Unique
    private void felt$refreshTrees() {
        if (this.felt$commandTreeDirty) {
            this.parseBox = net.minecraft.commands.ParseBox.fromFullTree(this.felt$dispatcher);
            this.suggestionBox = net.minecraft.commands.SuggestionBox.fromFullTree(this.felt$dispatcher);
            this.felt$commandTreeDirty = false;
        }
    }

    @Inject(method = "parseBox", at = @At("HEAD"))
    private void felt$refreshParseBox(CallbackInfoReturnable<net.minecraft.commands.ParseBox> cir) {
        this.felt$refreshTrees();
    }

    @Inject(method = "suggestionBox", at = @At("HEAD"))
    private void felt$refreshSuggestionBox(CallbackInfoReturnable<net.minecraft.commands.SuggestionBox> cir) {
        this.felt$refreshTrees();
    }

    @Inject(method = "performPrefixedCommand", at = @At("HEAD"))
    private void felt$refreshBeforeExecuting(CommandSourceStack source, String input, CallbackInfo ci) {
        this.felt$refreshTrees();
    }

    @Decorate(method = "finishParsing", inject = true,
        at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/exceptions/CommandSyntaxException;getRawMessage()Lcom/mojang/brigadier/Message;", remap = false))
    private static void felt$unknownCommand(net.minecraft.commands.ParseBox.Result command, CommandSourceStack sender,
            @Local(ordinal = 0) CommandSyntaxException exception) throws Throwable {
        felt$sendUnknownCommand(sender, command.commandString(), exception);
        DecorationOps.cancel().invoke((ContextChain<CommandSourceStack>) null);
    }

    @Unique
    private static void felt$sendUnknownCommand(CommandSourceStack sender, String commandString, CommandSyntaxException exception) {
        var builder = net.kyori.adventure.text.Component.text()
            .color(net.kyori.adventure.text.format.NamedTextColor.RED)
            .append(MessageComponentSerializer.message().deserialize(exception.getRawMessage()));
        if (exception.getInput() != null && exception.getCursor() >= 0) {
            int cursor = Math.min(exception.getInput().length(), exception.getCursor());
            MutableComponent context = Component.empty()
                .withStyle(ChatFormatting.GRAY)
                .withStyle(style -> style.withClickEvent(new ClickEvent.SuggestCommand("/" + commandString)));
            if (cursor > 10) {
                context.append(CommonComponents.ELLIPSIS);
            }
            context.append(exception.getInput().substring(Math.max(0, cursor - 10), cursor));
            if (cursor < exception.getInput().length()) {
                context.append(Component.literal(exception.getInput().substring(cursor)).withStyle(ChatFormatting.RED, ChatFormatting.UNDERLINE));
            }
            context.append(Component.translatable("command.context.here").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
            builder.append(net.kyori.adventure.text.Component.newline()).append(PaperAdventure.asAdventure(context));
        }
        var event = new UnknownCommandEvent((io.papermc.paper.command.brigadier.CommandSourceStack) (Object) sender, commandString,
            SpigotConfig.unknownCommandMessage.isEmpty() ? null : builder.build());
        Bukkit.getPluginManager().callEvent(event);
        var message = event.message();
        if (message != null) {
            // Do not add a red parent style to the listener's replacement component.
            ((CommandSourceStackBridge) sender).bridge$sendFailure(PaperAdventure.asVanilla(message), false);
        }
    }

    /**
     * @author Felt
     * @reason Dispatch Paper and Bukkit tree events around the vanilla 26.4.1 suggestion tree.
     */
    @org.spongepowered.asm.mixin.Overwrite
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void sendCommands(ServerPlayer player) {
        this.felt$refreshTrees();
        var connection = player.connection;
        if (SpigotConfig.tabComplete < 0) {
            connection.send(new net.minecraft.network.protocol.game.ClientboundCommandsPacket(
                new com.mojang.brigadier.tree.RootCommandNode<>(), SuggestionBoxAccessor.felt$inspector()));
            return;
        }
        var context = new net.minecraft.commands.ServerPlayerSuggestionContext(player);
        var source = this.suggestionBox.dispatcher.getRoot();
        ((gr1mly4memes.felt.bridge.core.commands.CommandsSendTreeBridge) this).bridge$sendCommandTree(player, output -> {
            java.util.Map nodes = new java.util.IdentityHashMap();
            nodes.put(source, output);
            SuggestionBoxAccessor.felt$fillRoot(source, (com.mojang.brigadier.tree.CommandNode) output, context, nodes);
        }, (output, names) -> {
            var bukkitPlayer = ((gr1mly4memes.felt.bridge.core.server.level.ServerPlayerBridge) player).bridge$getBukkitEntity();
            var event = new org.bukkit.event.player.PlayerCommandSendEvent(bukkitPlayer, new java.util.LinkedHashSet<>(names));
            event.callEvent();
            for (String name : names) {
                if (!event.getCommands().contains(name)) {
                    gr1mly4memes.felt.mod.compat.CommandNodeHooks.removeCommand(output, name);
                }
            }
            if (player.connection == connection) {
                connection.send(new net.minecraft.network.protocol.game.ClientboundCommandsPacket(
                    (com.mojang.brigadier.tree.RootCommandNode) output, SuggestionBoxAccessor.felt$inspector()));
            }
        });
    }
}
