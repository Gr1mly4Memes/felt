package gr1mly4memes.felt.mixin.core.server.network;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import gr1mly4memes.felt.bridge.core.network.ConnectionBridge;
import gr1mly4memes.felt.bridge.core.server.level.ServerPlayerBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerCommonPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerConfigurationPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerGamePacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerConfigurationPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerGamePacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.MinecraftServerBridge;
import gr1mly4memes.felt.mod.mixins.annotation.CreateConstructor;
import gr1mly4memes.felt.mod.mixins.annotation.ShadowConstructor;
import gr1mly4memes.felt.mod.server.FeltServer;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.adventure.providers.ClickCallbackProviderImpl;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.event.player.PaperPlayerCustomClickEvent;
import io.netty.channel.ChannelFutureListener;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket;
import net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.util.StringUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.Waitable;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin implements ServerCommonPacketListenerImplBridge, PacketListener, CraftPlayer.TransferCookieConnection {

    // @formatter:off
    @Shadow @Final public Connection connection;
    @Shadow @Final protected MinecraftServer server;
    @Shadow public abstract void send(Packet<?> p_300558_);
    @Shadow protected abstract boolean isSingleplayerOwner();
    @Shadow @Final private static Logger LOGGER;
    @Shadow @Final private boolean transferred;
    @Shadow public abstract void disconnect(DisconnectionDetails disconnectionDetails);
    @Shadow public abstract void onDisconnect(DisconnectionDetails disconnectionDetails);
    @Shadow public abstract void disconnect(Component component);
    // @formatter:on

    protected ServerPlayer player;
    public CraftServer cserver;

    public boolean processedDisconnect;
    @Unique private PlayerKickEvent.Cause felt$kickCause = PlayerKickEvent.Cause.UNKNOWN;

    @ModifyExpressionValue(method = "disconnectForShutdown", at = @At(value = "FIELD",
        target = "Lnet/minecraft/server/network/ServerCommonPacketListenerImpl;SHUTDOWN_DISCONNECTION_DETAILS:Lnet/minecraft/network/DisconnectionDetails;"))
    private DisconnectionDetails felt$restartDisconnectMessage(DisconnectionDetails original) {
        if (!((MinecraftServerBridge) this.server).bridge$isRestarting()) {
            return original;
        }
        Component message = PaperAdventure.asVanilla(LegacyComponentSerializer.legacySection().deserialize(SpigotConfig.restartMessage));
        return new DisconnectionDetails(message, original.report(), original.bugReportLink());
    }

    @Override
    public void bridge$registerResourcePackCallback(java.util.UUID id, net.kyori.adventure.resource.ResourcePackCallback callback) {
        ((ConnectionBridge) this.connection).bridge$getResourcePackCallbacks().register(id, callback);
    }

    public CraftPlayer getCraftPlayer() {
        return (this.player == null) ? null : ((ServerPlayerBridge) this.player).bridge$getBukkitEntity();
    }

    @ShadowConstructor
    public abstract void felt$this(MinecraftServer server, Connection connection, CommonListenerCookie cookie);

    @CreateConstructor
    public void felt$constructor(MinecraftServer server, Connection connection, CommonListenerCookie cookie, ServerPlayer player) {
        felt$this(server, connection, cookie);
        this.player = player;
        ((ServerPlayerBridge) player).bridge$setTransferCookieConnection(this);
        this.cserver = (CraftServer) Bukkit.getServer(); // TODO: Use MinecraftServerBridge.bridge$getServer()
    }

    @Override
    public Connection bridge$getConnection() {
        return this.connection;
    }

    @Override
    public CraftServer bridge$getCraftServer() {
        return cserver;
    }

    @Override
    public CraftPlayer bridge$getCraftPlayer() {
        return getCraftPlayer();
    }

    @Override
    public ServerPlayer bridge$getPlayer() {
        return player;
    }

    @Override
    public void bridge$setPlayer(ServerPlayer player) {
        this.player = player;
        ((ServerPlayerBridge) this.player).bridge$setTransferCookieConnection(this);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void felt$init(MinecraftServer p_299469_, Connection p_300872_, CommonListenerCookie p_300277_, CallbackInfo ci) {
        this.cserver = ((CraftServer) Bukkit.getServer());
    }

    @ModifyConstant(method = "keepConnectionAlive", constant = @Constant(longValue = 15000L), require = 0)  // qyl27: No-op if conflicts.
    private long felt$incrKeepaliveTimeout(long l) {
        return 25000L;
    }

    @Override
    public boolean bridge$processedDisconnect() {
        return this.processedDisconnect;
    }

    public final boolean isDisconnected() {
        return !((ServerPlayerBridge) this.player).bridge$isJoining() && !this.connection.isConnected();
    }

    @Override
    public boolean bridge$isDisconnected() {
        return this.isDisconnected();
    }

    public void disconnect(String s) {
        this.disconnect(Component.literal(s));
    }

    @Override
    public void bridge$disconnect(String s) {
        disconnect(s);
    }

    @Override
    public void bridge$disconnect(Component component, PlayerKickEvent.Cause cause) {
        if (!this.cserver.isPrimaryThread()) {
            Waitable<?> waitable = new Waitable<>() {
                @Override
                protected Object evaluate() {
                    bridge$disconnect(component, cause);
                    return null;
                }
            };
            ((MinecraftServerBridge) this.server).bridge$queuedProcess(waitable);
            try {
                waitable.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
            return;
        }
        PlayerKickEvent.Cause previousCause = this.felt$kickCause;
        this.felt$kickCause = cause;
        try {
            this.disconnect(component);
        } finally {
            this.felt$kickCause = previousCause;
        }
    }

    @Override
    public void bridge$disconnectAsync(Component reason, PlayerKickEvent.Cause cause) {
        if (this.cserver.isPrimaryThread()) {
            this.bridge$disconnect(reason, cause);
            return;
        }
        var channel = this.connection.channel;
        boolean resumeReads = channel != null && channel.config().isAutoRead();
        this.connection.setReadOnly();
        ((MinecraftServerBridge) this.server).bridge$queuedProcess(() -> {
            try {
                this.bridge$disconnect(reason, cause);
            } finally {
                if (resumeReads && this.connection.channel == channel && channel.isActive() && !this.processedDisconnect) {
                    channel.config().setAutoRead(true);
                }
            }
        });
    }

    @Inject(method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At("HEAD"), cancellable = true)
    private void felt$kickEvent(CallbackInfo ci, @Local(argsOnly = true) LocalRef<DisconnectionDetails> details) {
        if (this.processedDisconnect || !this.connection.isConnected()) {
            ci.cancel();
            return;
        }
        DisconnectionDetails original = details.get();
        if (!this.cserver.isPrimaryThread()) {
            Waitable<?> waitable = new Waitable<>() {
                @Override
                protected Object evaluate() {
                    disconnect(original);
                    return null;
                }
            };

            ((MinecraftServerBridge) this.server).bridge$queuedProcess(waitable);

            try {
                waitable.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
            ci.cancel();
            return;
        }
        if (this instanceof ServerGamePacketListenerImplBridge) {
            // Consume before callbacks so an ordinary reentrant disconnect remains UNKNOWN.
            PlayerKickEvent.Cause cause = this.felt$kickCause;
            this.felt$kickCause = PlayerKickEvent.Cause.UNKNOWN;
            CraftPlayer player = this.getCraftPlayer();
            var name = GlobalConfiguration.get().messages.useDisplayNameInQuitMessage
                ? player.displayName() : net.kyori.adventure.text.Component.text(this.player.getScoreboardName());
            var leaveMessage = net.kyori.adventure.text.Component.translatable("multiplayer.player.left", NamedTextColor.YELLOW, name);
            PlayerKickEvent event = new PlayerKickEvent(player, PaperAdventure.asAdventure(original.reason()), leaveMessage, cause);
            if (this.cserver.getServer().isRunning()) {
                this.cserver.getPluginManager().callEvent(event);
            }
            if (event.isCancelled()) {
                ci.cancel();
                return;
            }
            ((ServerPlayerBridge) this.player).bridge$setQuitContext(
                new ServerPlayerBridge.QuitContext(PlayerQuitEvent.QuitReason.KICKED, event.leaveMessage()));
            switch (cause) {
                case FLYING_PLAYER -> LOGGER.warn("{} was kicked for floating too long!", this.player.getPlainTextName());
                case FLYING_VEHICLE -> LOGGER.warn("{} was kicked for floating a vehicle too long!", this.player.getPlainTextName());
                default -> {}
            }
            details.set(new DisconnectionDetails(PaperAdventure.asVanilla(event.reason()), original.report(), original.bugReportLink()));
        }
    }

    @Inject(method = "disconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/network/Connection;send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V"))
    private void felt$finishGameDisconnect(DisconnectionDetails details, CallbackInfo ci) {
        if (this instanceof ServerGamePacketListenerImplBridge) {
            this.onDisconnect(details);
        }
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", cancellable = true, at = @At("HEAD"))
    private void felt$updateCompassTarget(Packet<?> packetIn, ChannelFutureListener listener, CallbackInfo ci) {
        if (packetIn == null || processedDisconnect) {
            ci.cancel();
            return;
        }
        if (packetIn instanceof ClientboundSetDefaultSpawnPositionPacket packet6) {
            var pos = packet6.respawnData().pos();
            ((ServerPlayerBridge) this.player).bridge$setCompassTarget(new Location(this.getCraftPlayer().getWorld(), pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    @Inject(method = "handleResourcePackResponse", at = @At("RETURN"))
    private void felt$handleResourcePackStatus(ServerboundResourcePackPacket packetIn, CallbackInfo ci) {
        var callback = ((ConnectionBridge) this.connection).bridge$getResourcePackCallbacks()
            .response(packetIn.id(), packetIn.action().isTerminal());
        if (callback != null) {
            Audience audience = this instanceof ServerConfigurationPacketListenerImplBridge configurationListener
                ? configurationListener.bridge$getConfigurationConnection().getAudience()
                : this.getCraftPlayer();
            callback.packEventReceived(packetIn.id(), net.kyori.adventure.resource.ResourcePackStatus.valueOf(packetIn.action().name()), audience);
        }
        var status = PlayerResourcePackStatusEvent.Status.valueOf(packetIn.action().name());
        ((ConnectionBridge) this.connection).bridge$setResourcePackStatus(status);
        if (this instanceof ServerGamePacketListenerImplBridge) {
            this.cserver.getPluginManager().callEvent(new PlayerResourcePackStatusEvent(this.getCraftPlayer(), packetIn.id(), status));
        }
    }

    @WrapOperation(method = "handleResourcePackResponse", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerCommonPacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private void felt$requiredPackDisconnect(ServerCommonPacketListenerImpl listener, Component message, Operation<Void> original) {
        PlayerKickEvent.Cause previous = this.felt$kickCause;
        this.felt$kickCause = PlayerKickEvent.Cause.RESOURCE_PACK_REJECTION;
        try {
            original.call(listener, message);
        } finally {
            this.felt$kickCause = previous;
        }
    }

    @Inject(method = "handleCustomClickAction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/MinecraftServer;handleCustomClickAction(Lnet/minecraft/resources/Identifier;Ljava/util/Optional;)V",
        shift = At.Shift.AFTER))
    private void felt$paperCustomClick(ServerboundCustomClickActionPacket packet, CallbackInfo ci) {
        PlayerCommonConnection connection;
        Audience audience;
        if (this instanceof ServerConfigurationPacketListenerImplBridge configuration) {
            var configurationConnection = configuration.bridge$getConfigurationConnection();
            connection = configurationConnection;
            audience = configurationConnection.getAudience();
        } else if (this instanceof ServerGamePacketListenerImplBridge game) {
            connection = game.bridge$getGameConnection();
            audience = this.getCraftPlayer();
        } else {
            return;
        }
        new PaperPlayerCustomClickEvent(PaperAdventure.asAdventure(packet.id()), connection, packet.payload().orElse(null)).callEvent();
        ClickCallbackProviderImpl.DIALOG_CLICK_MANAGER.tryRunCallback(audience, packet.id(), packet.payload());
        ClickCallbackProviderImpl.ADVENTURE_CLICK_MANAGER.tryRunCallback(audience, packet.id(), packet.payload());
    }

    @Inject(method = "handleCookieResponse", cancellable = true, at = @At("HEAD"))
    private void felt$handleCookie(ServerboundCookieResponsePacket serverboundCookieResponsePacket, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(serverboundCookieResponsePacket, (ServerCommonPacketListenerImpl) (Object) this, this.server.packetProcessor());
        if (((gr1mly4memes.felt.bridge.core.network.ConnectionBridge) this.connection).bridge$getCookieRequests()
            .handleResponse(serverboundCookieResponsePacket.key(), serverboundCookieResponsePacket.payload())) {
            ci.cancel();
        }
    }

    // Plugin channel impl moved to PSI
    // @Inject(method = "handleCustomPayload", at = @At("HEAD"))
    // private void felt$customPayload(ServerboundCustomPayloadPacket packet, CallbackInfo ci)

    @Override
    public boolean isTransferred() {
        return this.transferred;
    }

    @Override
    public ConnectionProtocol getProtocol() {
        return this.protocol();
    }

    @Override
    public void sendPacket(Packet<?> packet) {
        this.send(packet);
    }

    @Override
    public void kickPlayer(Component component) {
        disconnect(component);
    }

    public void disconnect(net.minecraft.network.chat.Component component, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        this.bridge$disconnect(component, cause);
    }

    public void disconnect(net.kyori.adventure.text.Component component, org.bukkit.event.player.PlayerKickEvent.Cause cause) {
        this.bridge$disconnect(io.papermc.paper.adventure.PaperAdventure.asVanilla(component), cause);
    }

}
