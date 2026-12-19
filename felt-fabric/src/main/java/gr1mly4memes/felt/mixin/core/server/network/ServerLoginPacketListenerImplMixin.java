package gr1mly4memes.felt.mixin.core.server.network;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import gr1mly4memes.felt.bridge.core.network.ConnectionBridge;
import gr1mly4memes.felt.bridge.core.server.level.ServerPlayerBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerCommonPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerLoginPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.MinecraftServerBridge;
import gr1mly4memes.felt.bridge.core.server.players.PlayerListBridge;
import gr1mly4memes.felt.mod.util.VelocitySupport;
import net.minecraft.DefaultUncaughtExceptionHandler;
import net.minecraft.util.Util;
import net.minecraft.util.crypto.SessionKeys;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.network.protocol.login.ServerLoginPacketListener;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.Waitable;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerPreLoginEvent;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import javax.annotation.Nullable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin implements ServerLoginPacketListenerImplBridge, CraftPlayer.TransferCookieConnection, PacketProcessor.Handler {

    // @formatter:off
    @Shadow private ServerLoginPacketListenerImpl.State state;
    @Shadow @Final private MinecraftServer server;
    @Shadow @Final public Connection connection;
    @Shadow @Final private static AtomicInteger UNIQUE_THREAD_ID;
    @Shadow @Final private static Logger LOGGER;
    @Shadow public abstract void disconnect(Component reason);
    @Shadow public abstract String getUserName();
    @Shadow @Nullable public String requestedUsername;
    @Shadow private void startOfflineClientVerification(GameProfile profile) {}
    @Shadow private void applyConnectionOptions(byte options) {}
    @Shadow protected abstract boolean isPlayerAlreadyInWorld(GameProfile p_298499_);
    @Shadow @Nullable private GameProfile resolvedUserProfile;
    @Shadow @Final public boolean transferred;
    // @formatter:on

    private static final java.util.regex.Pattern PROP_PATTERN = java.util.regex.Pattern.compile("\\w{0,16}");

    private ServerPlayer player;
    // Shared by the authenticator and server tick; pending logins must not start another task.
    @Unique private volatile boolean felt$preLoginStarted;
    @Unique private volatile boolean felt$preLoginComplete;
    @Unique private final AtomicBoolean felt$appliedConnectionOptions = new AtomicBoolean();
    @Unique protected int velocityLoginMessageId = -1; // Paper added

    @Inject(method = "onDisconnect(Lnet/minecraft/network/DisconnectionDetails;)V", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
    private void felt$retireLoginPlayerScheduler(DisconnectionDetails details, CallbackInfo ci) {
        if (this.player == null || this.connection.getPacketListener() != (Object) this) {
            return;
        }
        var bridge = (ServerPlayerBridge) this.player;
        if (bridge.bridge$getTransferCookieConnection() != (Object) this) {
            return;
        }
        // canPlayerLogin creates the wrapper before returning this player; do not create a fallback.
        var craft = bridge.bridge$getBukkitEntity();
        if (craft.getHandleRaw() == this.player && !craft.taskScheduler.isRetired()) {
            craft.taskScheduler.retire();
        }
    }

    @Override
    public Connection bridge$getConnection() {
        return this.connection;
    }

    @Override
    public @Nullable GameProfile bridge$getAuthenticatedProfile() {
        return this.resolvedUserProfile;
    }

    @Override
    public int bridge$getVelocityLoginId() {
        return this.velocityLoginMessageId;
    }

    public java.util.UUID requestedUuid;

    @Override
    public java.util.UUID bridge$getRequestedUuid() {
        return this.requestedUuid;
    }

    @Override
    public String bridge$getRequestedUsername() {
        return this.requestedUsername;
    }

    @Override
    public void bridge$disconnect(String s) {
        this.disconnect(Component.literal(s));
    }

    public void disconnect(final String s) {
        bridge$disconnect(s);
    }

    @Inject(method = "handleHello", at = @At(value = "FIELD",
        target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;requestedUsername:Ljava/lang/String;",
        opcode = org.objectweb.asm.Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void felt$captureRequestedProfile(ServerboundHelloPacket packet, CallbackInfo ci) {
        this.requestedUuid = packet.profileId();
    }

    @Inject(method = "handleHello", cancellable = true, at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;startOfflineClientVerification(Lcom/mojang/authlib/GameProfile;)V"))
    private void felt$handleOfflineLogin(ServerboundHelloPacket packet, CallbackInfo ci) {
        ci.cancel();
        if (VelocitySupport.isEnabled()) {
            this.velocityLoginMessageId = ThreadLocalRandom.current().nextInt();
            this.connection.send(new ClientboundCustomQueryPacket(this.velocityLoginMessageId, VelocitySupport.createPacket()));
            return;
        }
        var thread = bridge$newHandleThread("User Authenticator #" + UNIQUE_THREAD_ID.incrementAndGet(), () -> {
            try {
                this.bridge$preLogin(felt$createOfflineProfile(this.connection, packet.name()));
            } catch (Exception failure) {
                this.disconnect(Component.translatable("multiplayer.disconnect.unverified_username"));
                LOGGER.warn("Exception verifying {}", packet.name(), failure);
            }
        });
        thread.setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LOGGER));
        thread.start();
    }

    private static GameProfile felt$createOfflineProfile(Connection connection, String name) {
        UUID uuid;
        if (((ConnectionBridge) connection).bridge$getSpoofedUUID() != null) {
            uuid = ((ConnectionBridge) connection).bridge$getSpoofedUUID();
        } else {
            uuid = UUIDUtil.createOfflinePlayerUUID(name);
        }

        var properties = com.google.common.collect.ImmutableMultimap
            .<String, Property>builder();

        if (((ConnectionBridge) connection).bridge$getSpoofedProfile() != null) {
            for (Property property : ((ConnectionBridge) connection).bridge$getSpoofedProfile()) {
                if (!PROP_PATTERN.matcher(property.name()).matches()) continue;
                properties.put(property.name(), property);
            }
        }

        return new GameProfile(
            uuid,
            name,
            new com.mojang.authlib.properties.PropertyMap(properties.build())
        );
    }

    @Inject(method = "verifyLoginAndFinishConnectionSetup", at = @At("HEAD"), cancellable = true)
    private void felt$ensurePreLogin(GameProfile gameProfile, CallbackInfo ci) {
        if (!this.connection.isConnected()) {
            ci.cancel();
            return;
        }
        if (this.felt$preLoginComplete) {
            return;
        }
        ci.cancel();
        if (!this.felt$preLoginStarted) {
            // EasyAuth can set VERIFYING directly, bypassing both pre-login and startClientVerification.
            // Retry on a later tick: blocking here would deadlock synchronous pre-login listeners.
            this.felt$preLoginStarted = true;
            var thread = bridge$newHandleThread("User Authenticator #" + UNIQUE_THREAD_ID.incrementAndGet(), () -> {
                try {
                    bridge$preLogin(gameProfile);
                } catch (Exception ex) {
                    disconnect(Component.translatable("multiplayer.disconnect.unverified_username"));
                    LOGGER.warn("Exception verifying {} ", gameProfile.name(), ex);
                }
            });
            thread.setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LOGGER));
            thread.start();
        }
    }

    @Redirect(method = "verifyLoginAndFinishConnectionSetup", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;canPlayerLogin(Ljava/net/SocketAddress;Lnet/minecraft/server/players/NameAndId;)Lnet/minecraft/network/chat/Component;"))
    private Component felt$canLogin(PlayerList instance, SocketAddress socketAddress, net.minecraft.server.players.NameAndId nameAndId, GameProfile gameProfile) {
        if (this.player == null) {
            this.player = ((PlayerListBridge) instance).bridge$canPlayerLogin(socketAddress, gameProfile, (ServerLoginPacketListenerImpl) (Object) this);
        }
        return null;
    }

    @Inject(method = "verifyLoginAndFinishConnectionSetup", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER, target = "Lnet/minecraft/server/players/PlayerList;canPlayerLogin(Ljava/net/SocketAddress;Lnet/minecraft/server/players/NameAndId;)Lnet/minecraft/network/chat/Component;"))
    private void felt$returnIfFail(GameProfile p_299507_, CallbackInfo ci) {
        if (this.player == null) {
            ci.cancel();
        } else {
            if (((CraftPlayer) this.player.bridge$getBukkitEntity()).isAwaitingCookies()) {
                ci.cancel();
            }
        }
    }

    @Redirect(method = "verifyLoginAndFinishConnectionSetup", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;disconnectAllPlayersWithProfile(Ljava/util/UUID;)Z"))
    private boolean felt$skipKick(PlayerList instance, UUID profileId) {
        return this.isPlayerAlreadyInWorld(Objects.requireNonNull(this.resolvedUserProfile));
    }

    @Redirect(method = "handleLoginAcknowledgement", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;applyConnectionOptions(B)V"))
    private void felt$applyOptionsOnce(ServerLoginPacketListenerImpl listener, byte options) {
        if (!this.felt$appliedConnectionOptions.getAndSet(true)) {
            this.applyConnectionOptions(options);
        }
    }

    @Inject(method = "handleLoginAcknowledgement", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;applyConnectionOptions(B)V", shift = At.Shift.AFTER))
    private void felt$mainThreadConfiguration(ServerboundLoginAcknowledgedPacket serverboundLoginAcknowledgedPacket, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(serverboundLoginAcknowledgedPacket,
            (ServerLoginPacketListener & PacketProcessor.Handler) (Object) this, this.server.packetProcessor());
    }

    @Inject(method = "handleLoginAcknowledgement", locals = LocalCapture.CAPTURE_FAILHARD, at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;setupInboundProtocol(Lnet/minecraft/network/ProtocolInfo;Lnet/minecraft/network/PacketListener;)V"))
    private void felt$setPlayer(ServerboundLoginAcknowledgedPacket p_298815_, CallbackInfo ci, CommonListenerCookie cookie, ServerConfigurationPacketListenerImpl listener) {
        ((ServerCommonPacketListenerImplBridge) listener).bridge$setPlayer(this.player);
    }

    @Inject(method = "handleCookieResponse", cancellable = true, at = @At("HEAD"))
    private void felt$cookieResponse(ServerboundCookieResponsePacket packet, CallbackInfo ci) {
        PacketUtils.ensureRunningOnSameThread(packet,
            (ServerLoginPacketListener & PacketProcessor.Handler) (Object) this, this.server.packetProcessor());
        if (this.player != null && ((CraftPlayer) this.player.bridge$getBukkitEntity()).handleCookieResponse(packet)) {
            ci.cancel();
        }
    }

    @Override
    public void onPacketError(Packet<?> packet, Exception exception) {
        this.disconnect(Connection.PACKET_HANDLER_ERROR_DISCONNECT_REASON);
    }

    @Inject(method = "applyConnectionEncryption", at = @At("HEAD"), cancellable = true)
    private void felt$verifyAuthenticatedLogin(GameProfile profile, SessionKeys keys, CallbackInfo ci) {
        try {
            if (!this.felt$allowPreLogin(profile)) {
                ci.cancel();
            }
        } catch (Exception failure) {
            ci.cancel();
            this.disconnect(Component.translatable("multiplayer.disconnect.unverified_username"));
            LOGGER.warn("Exception verifying {}", profile.name(), failure);
        }
    }

    @Unique
    public void bridge$preLogin(GameProfile gameProfile) throws Exception {
        if (this.felt$allowPreLogin(gameProfile)) {
            LOGGER.info("UUID of player {} is {}", gameProfile.name(), gameProfile.id());
            this.startOfflineClientVerification(gameProfile);
        }
    }

    @Unique
    private boolean felt$allowPreLogin(GameProfile profile) throws Exception {
        this.felt$preLoginStarted = true;
        if (this.velocityLoginMessageId == -1 && VelocitySupport.isEnabled()) {
            this.disconnect("This server requires you to connect with Velocity.");
            return false;
        }
        if (!this.connection.isConnected() || !this.callPlayerPreLoginEvents(profile) || !this.connection.isConnected()) {
            return false;
        }
        this.felt$preLoginComplete = true;
        return true;
    }

    private boolean callPlayerPreLoginEvents(GameProfile profile) throws Exception {
        String playerName = profile.name();
        InetAddress address = ((InetSocketAddress) connection.getRemoteAddress()).getAddress();
        UUID uniqueId = profile.id();
        CraftServer craftServer = (CraftServer) Bukkit.getServer();
        AsyncPlayerPreLoginEvent asyncEvent = new AsyncPlayerPreLoginEvent(playerName, address, uniqueId, this.transferred);
        craftServer.getPluginManager().callEvent(asyncEvent);
        if (PlayerPreLoginEvent.getHandlerList().getRegisteredListeners().length != 0) {
            PlayerPreLoginEvent event = new PlayerPreLoginEvent(playerName, address, uniqueId);
            if (asyncEvent.getResult() != PlayerPreLoginEvent.Result.ALLOWED) {
                event.disallow(asyncEvent.getResult(), asyncEvent.getKickMessage());
            }
            class SyncPreLogin extends Waitable<PlayerPreLoginEvent.Result> {

                @Override
                protected PlayerPreLoginEvent.Result evaluate() {
                    craftServer.getPluginManager().callEvent(event);
                    return event.getResult();
                }
            }
            Waitable<PlayerPreLoginEvent.Result> waitable = new SyncPreLogin();
            ((MinecraftServerBridge) server).bridge$queuedProcess(waitable);
            if (waitable.get() != PlayerPreLoginEvent.Result.ALLOWED) {
                disconnect(event.getKickMessage());
                return false;
            }
        } else if (asyncEvent.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            disconnect(asyncEvent.getKickMessage());
            return false;
        }
        return true;
    }

    /*
     * Forgified Fabric API (FFAPI) will actively record every custom query and awaits all responses
     * before we enter the configuration stage. Due to their powerful control on queries we must allow
     * them to at least have a glance on what they receive.
     * FFAPI selected its injection point at the HEAD of this method. Thus, we selected INVOKE disconnect
     * to ensure a defined injection order.
     * Due to limited custom-query support in some environments, FFAPI aggressively deserialize all CustomQA
     * payload into its own kind; it is thus needed to take special care when processing the payload.
     * Fallback implementation will log a loud warning and try to serialize the custom payload to recreate
     * original answer data. This does not work for FFAPI since their payload is a buffer wrapper and has
     * consumed the buffer by the end of their handler.
     * See custom query deserialization & FeltCustomQueryAnswerPayload.
     * See FFAPI compat impl for customQAData & onCustomQA.
     */
    @Inject(method = "handleCustomQueryPacket", cancellable = true, at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerLoginPacketListenerImpl;disconnect(Lnet/minecraft/network/chat/Component;)V"))
    private void felt$modernForwardReply(ServerboundCustomQueryAnswerPacket packet, CallbackInfo ci) {
        if (VelocitySupport.isEnabled() && packet.transactionId() == this.bridge$getVelocityLoginId()) {
            var payload = felt$platform$customQAData(packet);
            if (payload == null) {
                this.bridge$disconnect("This server requires you to connect with Velocity.");
                ci.cancel();
                return;
            }
            var buf = payload.readNullable(r -> {
                int i = r.readableBytes();
                if (i >= 0 && i <= 1048576) {
                    return new FriendlyByteBuf(r.readBytes(i));
                } else {
                    throw new IllegalArgumentException("Payload may not be larger than 1048576 bytes");
                }
            });
            if (buf == null) {
                this.bridge$disconnect("This server requires you to connect with Velocity.");
                ci.cancel();
                return;
            }

            if (!VelocitySupport.checkIntegrity(buf)) {
                this.bridge$disconnect("Unable to verify player details");
                ci.cancel();
                return;
            }

            int version = buf.readVarInt();
            if (version > VelocitySupport.MAX_SUPPORTED_FORWARDING_VERSION) {
                throw new IllegalStateException("Unsupported forwarding version " + version + ", wanted upto " + VelocitySupport.MAX_SUPPORTED_FORWARDING_VERSION);
            }
            java.net.SocketAddress listening = this.connection.getRemoteAddress();
            int port = 0;
            if (listening instanceof java.net.InetSocketAddress) {
                port = ((java.net.InetSocketAddress) listening).getPort();
            }
            this.connection.address = new java.net.InetSocketAddress(VelocitySupport.readAddress(buf), port);
            this.resolvedUserProfile = VelocitySupport.createProfile(buf);

            // Proceed with login
            Util.backgroundExecutor().execute(() -> {
                try {
                    this.bridge$preLogin(this.resolvedUserProfile);
                } catch (Exception ex) {
                    disconnect(Component.translatable("multiplayer.disconnect.unverified_username"));
                    LOGGER.warn("Exception verifying {} ", this.resolvedUserProfile.name(), ex);
                }
            });
            this.felt$platform$onCustomQA(packet);
            ci.cancel();
        }
    }

    @Override
    public boolean isTransferred() {
        return this.transferred;
    }

    @Override
    public ConnectionProtocol getProtocol() {
        return ConnectionProtocol.LOGIN;
    }

    @Override
    public void sendPacket(Packet<?> packet) {
        this.connection.send(packet);
    }

    @Override
    public void kickPlayer(Component component) {
        disconnect(component);
    }
}
