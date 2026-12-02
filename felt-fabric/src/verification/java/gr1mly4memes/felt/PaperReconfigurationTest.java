package gr1mly4memes.felt;

import com.mojang.authlib.GameProfile;
import gr1mly4memes.felt.bridge.core.network.ConnectionBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerCommonPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.network.ServerConfigurationPacketListenerImplBridge;
import gr1mly4memes.felt.bridge.core.server.players.PlayerListBridge;
import gr1mly4memes.felt.mod.util.ConnectionLoginValidation;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.connection.PaperPlayerGameConnection;
import io.papermc.paper.event.connection.configuration.PlayerConnectionReconfigureEvent;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.timeout.ReadTimeoutException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.jsonrpc.api.PlayerDto;
import net.minecraft.server.jsonrpc.internalapi.MinecraftApi;
import net.minecraft.server.jsonrpc.methods.BanlistService;
import net.minecraft.server.jsonrpc.methods.ClientInfo;
import net.minecraft.server.jsonrpc.methods.IpBanlistService;
import net.minecraft.server.jsonrpc.methods.PlayerService;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.UpdateInterval;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;

final class PaperReconfigurationTest {
    static void verifyTracking(ServerLevel world) {
        var connection = new CapturingConnection();
        var player = setupPlayer(world, connection, "TrackingFixture").player;
        var pig = java.util.Objects.requireNonNull(EntityTypes.PIG.create(world, EntitySpawnReason.COMMAND));
        pig.setPos(15, 90, -29);
        var movement = new ArrayList<Packet<?>>();
        var tracker = new ServerEntity(world, pig, UpdateInterval.NEVER, false, new ServerEntity.Synchronizer() {
            @Override public void sendToTrackingPlayers(Packet<? super ClientGamePacketListener> packet) {
                movement.add(packet);
            }

            @Override public void sendToTrackingPlayersAndSelf(Packet<? super ClientGamePacketListener> packet) {
                movement.add(packet);
            }

            @Override public void sendToTrackingPlayersFiltered(Packet<? super ClientGamePacketListener> packet,
                                                                 Predicate<ServerPlayer> filter) {
                if (filter.test(player)) {
                    movement.add(packet);
                }
            }
        });
        pig.setPos(109, 85, -34);
        tracker.addPairing(player);
        var pairing = (ClientboundBundlePacket) connection.sent.getFirst();
        ClientboundAddEntityPacket spawn = null;
        for (var packet : pairing.subPackets()) {
            if (packet instanceof ClientboundAddEntityPacket addEntity) {
                spawn = addEntity;
                break;
            }
        }
        check(spawn != null && spawn.getX() == 109 && spawn.getY() == 85 && spawn.getZ() == -34,
            "A new observer's spawn packet used the old tracker position");
        tracker.sendChanges();
        check(movement.stream().anyMatch(packet -> packet instanceof ClientboundEntityPositionSyncPacket position
            && position.position().endPosition().equals(pig.trackingPosition())),
            "Pairing did not send an absolute movement reset outside the normal update interval");
        movement.clear();
        tracker.sendChanges();
        check(movement.stream().noneMatch(ClientboundEntityPositionSyncPacket.class::isInstance),
            "Movement resync stayed active after its first update");
        var frame = java.util.Objects.requireNonNull(EntityTypes.ITEM_FRAME.create(world, EntitySpawnReason.COMMAND));
        check(frame.getRequiresPrecisePosition(), "Item frames still allow stale relative movement");
        System.out.println("Paper entity tracking: live spawn position, one-shot absolute resync and precise item frames passed");
    }

    static void verify(ServerLevel world, Plugin plugin) {
        var blocked = new CapturingConnection();
        var blockedListener = setupPlayer(world, blocked, "LegacyFixture");
        ConnectionLoginValidation.markLegacyLoginEvent(blocked);
        new PaperPlayerGameConnection(blockedListener).reenterConfiguration();
        check(blocked.sent.isEmpty() && blocked.outbound == null, "Legacy login connection switched to configuration");

        var connection = new CapturingConnection();
        var listener = setupPlayer(world, connection, "ReconfigureFixture");
        var player = listener.player;
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(world.getRespawnData().pos()));
        world.addNewPlayer(player);
        var reported = new AtomicReference<PlayerConnectionReconfigureEvent>();
        var handler = new RegisteredListener(new Listener() {}, (ignored, raw) -> {
            var event = (PlayerConnectionReconfigureEvent) raw;
            check(reported.compareAndSet(null, event), "Configuration acknowledgement dispatched more than one event");
            check(connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl,
                "Reconfigure event was dispatched before configuration took ownership");
        }, EventPriority.NORMAL, plugin, false);
        var handlers = PlayerConnectionReconfigureEvent.getHandlerList();
        handlers.register(handler);
        try {
            new PaperPlayerGameConnection(listener).reenterConfiguration();
            check(player.isRemoved() && connection.sent.contains(ClientboundStartConfigurationPacket.INSTANCE)
                && connection.outbound == ConfigurationProtocols.CLIENTBOUND && reported.get() == null,
                "The Paper API did not take the vanilla play-to-configuration path");
            listener.handleConfigurationAcknowledged(ServerboundConfigurationAcknowledgedPacket.INSTANCE);
            check(connection.inbound == ConfigurationProtocols.SERVERBOUND && reported.get() != null,
                "The acknowledged configuration transition never reached its Paper event");
            reported.get().getConnection().completeReconfiguration();
            var configuration = (ServerConfigurationPacketListenerImpl) connection.getPacketListener();
            check(configuration.currentTask != null, "Completing reconfiguration did not queue a return to the world");
        } finally {
            handlers.unregister(handler);
            if (!player.isRemoved()) {
                world.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        }
        System.out.println("Paper configuration reentry: legacy guard, native stage switch, plugin event and return task passed");
    }

    static ServerPlayer createTestPlayer(ServerLevel world, String name) {
        return setupPlayer(world, new CapturingConnection(), name).player;
    }

    @SuppressWarnings("unchecked")
    static void verifyCommandKickCauses(ServerLevel world, Plugin plugin) throws Exception {
        String address = "192.0.2.123";
        var connection = new CapturingConnection();
        connection.remoteAddress = new InetSocketAddress(address, 25565);
        var player = setupPlayer(world, connection, "KickFixture").player;
        var server = world.getServer();
        var playerList = server.getPlayerList();
        var online = ((PlayerListBridge) playerList).bridge$getPlayers();
        var lookupField = PlayerList.class.getDeclaredField("playersByUUID");
        lookupField.setAccessible(true);
        var byId = (Map<UUID, ServerPlayer>) lookupField.get(playerList);
        var causes = new ArrayList<PlayerKickEvent.Cause>();
        var reason = new AtomicReference<Component>();
        try (var listener = PaperEventHooksTest.listen(PlayerKickEvent.getHandlerList(), PlayerKickEvent.class, plugin, event -> {
            check(event.getPlayer() == player.getBukkitEntity(), "Kick command event reported the wrong player");
            causes.add(event.getCause());
            reason.set(event.reason());
            event.setCancelled(true);
        })) {
            online.add(player);
            byId.put(player.getUUID(), player);
            var source = server.createCommandSourceStack();
            server.getCommands().performPrefixedCommand(source, "kick KickFixture");
            server.getCommands().performPrefixedCommand(source, "ban @a[name=KickFixture]");
            server.getCommands().performPrefixedCommand(source, "ban-ip " + address);
            check(causes.equals(List.of(PlayerKickEvent.Cause.KICKED, PlayerKickEvent.Cause.BANNED, PlayerKickEvent.Cause.IP_BANNED)),
                "Commands reported the wrong Paper kick causes: " + causes);
            causes.clear();
            playerList.getBans().remove(player.nameAndId());
            playerList.getIpBans().remove(address);
            verifyWhitelistKickCause(world, player, causes, reason);
            causes.clear();
            verifyManagementKickCauses(world, player, address, causes);
            check(connection.sent.stream().noneMatch(ClientboundDisconnectPacket.class::isInstance),
                "A canceled administrative kick still sent a disconnect packet");
        } finally {
            online.remove(player);
            byId.remove(player.getUUID(), player);
            playerList.getBans().remove(player.nameAndId());
            playerList.getIpBans().remove(address);
        }
        System.out.println("Paper command kick API: kick, ban and ban-ip causes and cancellation passed");
    }

    private static void verifyWhitelistKickCause(ServerLevel world, ServerPlayer player, List<PlayerKickEvent.Cause> causes,
                                                 AtomicReference<Component> reason) {
        var server = world.getServer();
        var ops = server.getPlayerList().getOps();
        boolean enforced = server.isEnforceWhitelist();
        boolean enabled = server.isUsingWhitelist();
        try {
            ops.add(new ServerOpListEntry(player.nameAndId(), LevelBasedPermissionSet.OWNER, false));
            server.setUsingWhitelist(true);
            server.setEnforceWhitelist(true);
            server.kickUnlistedPlayers();
            check(causes.isEmpty(), "Whitelist enforcement kicked an operator");
            ops.remove(player.nameAndId());
            server.kickUnlistedPlayers();
            check(causes.equals(List.of(PlayerKickEvent.Cause.WHITELIST))
                && Component.text(org.spigotmc.SpigotConfig.whitelistMessage).equals(reason.get()),
                "Whitelist enforcement missed the Paper cause or configured message");
        } finally {
            ops.remove(player.nameAndId());
            server.setEnforceWhitelist(enforced);
            server.setUsingWhitelist(enabled);
        }
        System.out.println("Paper whitelist kick API: operator exemption, configured reason and WHITELIST cause passed");
    }

    private static void verifyManagementKickCauses(ServerLevel world, ServerPlayer player, String address, List<PlayerKickEvent.Cause> causes) {
        var server = world.getServer();
        var playerList = server.getPlayerList();
        server.services().nameToIdCache().add(player.nameAndId());
        var api = MinecraftApi.of(server.notificationManager());
        var client = ClientInfo.of(1);
        var target = PlayerDto.from(player);
        var cachedTarget = new PlayerDto(Optional.empty(), target.name());
        var ban = new BanlistService.UserBanDto(cachedTarget, Optional.empty(), Optional.empty(), Optional.empty());
        var ipBan = new IpBanlistService.IpBanDto(address, Optional.empty(), Optional.empty(), Optional.empty());
        BanlistService.add(api, List.of(ban), client);
        playerList.getBans().remove(player.nameAndId());
        var accountBans = new ArrayList<>(BanlistService.get(api));
        accountBans.add(ban);
        BanlistService.set(api, accountBans, client);

        var incoming = new IpBanlistService.IncomingIpBanDto(Optional.empty(), Optional.of(address), Optional.empty(), Optional.empty(), Optional.empty());
        IpBanlistService.add(api, List.of(incoming), client);
        playerList.getIpBans().remove(address);
        var ipBans = new ArrayList<>(IpBanlistService.get(api));
        ipBans.add(ipBan);
        IpBanlistService.set(api, ipBans, client);

        check(PlayerService.kick(api, List.of(new PlayerService.KickDto(target, Optional.empty())), client).equals(List.of(target)),
            "Management service did not find and kick the fixture player");
        check(causes.equals(List.of(PlayerKickEvent.Cause.BANNED, PlayerKickEvent.Cause.BANNED, PlayerKickEvent.Cause.IP_BANNED,
            PlayerKickEvent.Cause.IP_BANNED, PlayerKickEvent.Cause.KICKED)), "Management services reported the wrong Paper kick causes: " + causes);
        System.out.println("Paper management kick API: kick, account ban add/set and IP ban add/set causes and cancellation passed");
    }

    static void verifyTickKickCauses(ServerLevel world, Plugin plugin) throws Exception {
        var connection = new CapturingConnection();
        var game = setupPlayer(world, connection, "TickKickFixture");
        var player = game.player;
        world.addNewPlayer(player);
        var server = world.getServer();
        var boat = EntityTypes.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
        check(boat != null, "Could not create the flight check's boat");
        boat.setPos(player.position());

        var kickConfig = GlobalConfiguration.get().messages.kick;
        var previousFlight = kickConfig.flyingPlayer;
        var previousVehicle = kickConfig.flyingVehicle;
        int idleTimeout = server.playerIdleTimeout();
        var reasons = new ArrayList<PlayerKickEvent.Cause>();
        var messages = new ArrayList<Component>();
        try (var listener = PaperEventHooksTest.listen(PlayerKickEvent.getHandlerList(), PlayerKickEvent.class, plugin, event -> {
            check(event.getPlayer() == player.getBukkitEntity(), "Tick kick reported the wrong player");
            reasons.add(event.getCause());
            messages.add(event.reason());
            event.setCancelled(true);
        })) {
            var flight = Component.text("Fixture flight timeout").hoverEvent(Component.text("Flying player"));
            var vehicle = Component.text("Fixture vehicle timeout").hoverEvent(Component.text("Flying vehicle"));
            kickConfig.flyingPlayer = flight;
            kickConfig.flyingVehicle = vehicle;
            server.setPlayerIdleTimeout(1);
            setFixtureField(ServerPlayer.class, player, "lastActionTime", net.minecraft.util.Util.getMillis() - 120_000L);
            game.tick();
            server.setPlayerIdleTimeout(0);
            setFixtureField(ServerGamePacketListenerImpl.class, game, "clientIsFloating", true);
            setFixtureField(ServerGamePacketListenerImpl.class, game, "aboveGroundTickCount", 1000);
            game.tick();
            check(player.startRiding(boat, true, false), "Could not mount the flight check's boat");
            setFixtureField(ServerGamePacketListenerImpl.class, game, "clientVehicleIsFloating", true);
            setFixtureField(ServerGamePacketListenerImpl.class, game, "aboveGroundVehicleTickCount", 1000);
            game.tick();
            check(reasons.equals(List.of(PlayerKickEvent.Cause.IDLING, PlayerKickEvent.Cause.FLYING_PLAYER, PlayerKickEvent.Cause.FLYING_VEHICLE)),
                "Tick kicks reported the wrong causes: " + reasons);
            check(messages.equals(List.of(Component.translatable("multiplayer.disconnect.idling"), flight, vehicle)),
                "Tick kicks lost their default or configured Adventure messages");
            check(connection.sent.stream().noneMatch(ClientboundDisconnectPacket.class::isInstance), "A canceled tick kick still disconnected");
        } finally {
            server.setPlayerIdleTimeout(idleTimeout);
            kickConfig.flyingPlayer = previousFlight;
            kickConfig.flyingVehicle = previousVehicle;
            player.stopRiding();
            boat.discard();
            world.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        System.out.println("Paper tick kick API: idle and both floating causes, configured messages and cancellation passed");
    }

    private static void setFixtureField(Class<?> owner, Object fixture, String name, Object value) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(fixture, value);
    }

    static void verifyQuitEvents(ServerLevel world, Plugin plugin) throws Exception {
        var server = world.getServer();
        var online = ((PlayerListBridge) server.getPlayerList()).bridge$getPlayers();
        var observer = new CapturingConnection();
        var viewing = setupPlayer(world, observer, "QuitObserver").player;
        online.add(viewing);
        try {
            for (var expected : PlayerQuitEvent.QuitReason.values()) {
                boolean accept = expected == PlayerQuitEvent.QuitReason.KICKED;
                var connection = new CapturingConnection();
                var game = setupPlayer(world, connection, "QuitFixture" + expected.ordinal());
                var player = game.player;
                player.getBukkitEntity().setPersistent(false);
                world.addNewPlayer(player);
                online.add(player);
                var original = Component.text("Original").hoverEvent(Component.text("Original hover"));
                var replacement = Component.text("Replacement").clickEvent(ClickEvent.suggestCommand("/help"));
                var leave = Component.text("Kick leave").hoverEvent(Component.text("Leave hover"));
                var broadcast = Component.text("Quit broadcast").clickEvent(ClickEvent.suggestCommand("/help"));
                var quit = new AtomicReference<PlayerQuitEvent>();
                try (var kickListener = PaperEventHooksTest.listen(PlayerKickEvent.getHandlerList(), PlayerKickEvent.class, plugin, kick -> {
                    check(kick.getCause() == PlayerKickEvent.Cause.PLUGIN && kick.reason().equals(original),
                        "Plugin kick lost its cause or original Adventure message");
                    kick.reason(replacement);
                    kick.leaveMessage(leave);
                    kick.setCancelled(!accept);
                }); var quitListener = PaperEventHooksTest.listen(PlayerQuitEvent.getHandlerList(), PlayerQuitEvent.class, plugin, event -> {
                    check(event.getPlayer() == player.getBukkitEntity(), "Quit event reported the wrong player");
                    check(accept ? leave.equals(event.quitMessage()) : !leave.equals(event.quitMessage()),
                        "The quit event lost an accepted leave component or reused a canceled one");
                    check(quit.compareAndSet(null, event), "One disconnect fired multiple quit events");
                    event.quitMessage(expected == PlayerQuitEvent.QuitReason.ERRONEOUS_STATE ? null : broadcast);
                })) {
                    observer.sent.clear();
                    switch (expected) {
                        case KICKED -> {
                            player.getBukkitEntity().kick(original, PlayerKickEvent.Cause.PLUGIN);
                            check(connection.sent.stream().filter(ClientboundDisconnectPacket.class::isInstance)
                                .map(ClientboundDisconnectPacket.class::cast).anyMatch(packet -> replacement.equals(PaperAdventure.asAdventure(packet.reason()))),
                                "The disconnect packet lost the plugin's Adventure replacement");
                        }
                        case DISCONNECTED -> {
                            player.getBukkitEntity().kick(original, PlayerKickEvent.Cause.PLUGIN);
                            check(quit.get() == null && connection.sent.stream().noneMatch(ClientboundDisconnectPacket.class::isInstance),
                                "Canceled kick closed the play connection");
                            game.onDisconnect(new DisconnectionDetails(net.minecraft.network.chat.Component.literal("Fixture closed")));
                        }
                        case TIMED_OUT -> closeTestTransport(connection, game, ReadTimeoutException.INSTANCE);
                        case ERRONEOUS_STATE -> closeTestTransport(connection, game, new IOException("Fixture transport failure"));
                    }
                    check(quit.get() != null && quit.get().getReason() == expected, "PlayerQuitEvent did not report " + expected);
                    var packets = observer.sent.stream().filter(ClientboundSystemChatPacket.class::isInstance)
                        .map(ClientboundSystemChatPacket.class::cast).toList();
                    if (expected == PlayerQuitEvent.QuitReason.ERRONEOUS_STATE) {
                        check(packets.isEmpty(), "Setting a null quit message still broadcast a message");
                    } else {
                        check(packets.stream().anyMatch(packet -> broadcast.equals(PaperAdventure.asAdventure(packet.content()))),
                            "The broadcast lost the plugin's Adventure quit component");
                    }
                } finally {
                    online.remove(player);
                    if (!player.isRemoved()) {
                        world.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                    }
                }
            }
        } finally {
            online.remove(viewing);
        }
        System.out.println("Paper quit API: Adventure messages, cancellation and all four quit reasons passed");
    }

    private static void closeTestTransport(CapturingConnection connection, ServerGamePacketListenerImpl game, Throwable cause) throws Exception {
        setFixtureField(Connection.class, connection, "packetListener", game);
        var channel = new EmbeddedChannel();
        connection.channel = channel;
        try {
            connection.exceptionCaught(channel.pipeline().firstContext(), cause);
            channel.close();
            connection.handleDisconnection();
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    static void verifyResourcePackStages(ServerLevel world, Plugin plugin) throws Exception {
        var connection = new CapturingConnection();
        var game = setupPlayer(world, connection, "PackFixture");
        var configuration = new ServerConfigurationPacketListenerImpl(world.getServer(), connection,
            CommonListenerCookie.createInitial(game.player.getGameProfile(), false));
        var configurationAudience = ((ServerConfigurationPacketListenerImplBridge) configuration).bridge$getConfigurationConnection().getAudience();
        UUID id = UUID.randomUUID();
        var callbacks = new ArrayList<net.kyori.adventure.resource.ResourcePackStatus>();
        var reported = new ArrayList<PlayerResourcePackStatusEvent.Status>();
        ((ServerCommonPacketListenerImplBridge) configuration).bridge$registerResourcePackCallback(id, (pack, status, audience) -> {
            check(pack.equals(id) && audience == configurationAudience, "Configuration resource pack callback lost its connection");
            callbacks.add(status);
        });
        try (var listener = PaperEventHooksTest.listen(PlayerResourcePackStatusEvent.getHandlerList(), PlayerResourcePackStatusEvent.class, plugin, event -> {
            check(event.getPlayer() == game.player.getBukkitEntity() && event.getID().equals(id),
                "Play resource pack event lost its player or pack UUID");
            reported.add(event.getStatus());
        })) {
            configuration.handleResourcePackResponse(new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.ACCEPTED));
            configuration.handleResourcePackResponse(new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED));
            check(callbacks.equals(List.of(net.kyori.adventure.resource.ResourcePackStatus.ACCEPTED,
                net.kyori.adventure.resource.ResourcePackStatus.SUCCESSFULLY_LOADED)) && reported.isEmpty(),
                "Configuration emitted a null-player Bukkit event or missed its Adventure responses");
            check(((ConnectionBridge) connection).bridge$getResourcePackStatus() == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED,
                "Configuration resource pack status did not carry over to the play connection");
            ((ServerCommonPacketListenerImplBridge) game).bridge$registerResourcePackCallback(id, (pack, status, audience) -> {
                check(pack.equals(id) && audience == game.player.getBukkitEntity() && reported.isEmpty(),
                    "Play resource pack callback ran after the Bukkit event or with the wrong audience");
                callbacks.add(status);
            });
            var downloaded = new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED);
            game.handleResourcePackResponse(downloaded);
            game.handleResourcePackResponse(downloaded);
            check(callbacks.size() == 3 && reported.equals(List.of(PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED,
                PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED)), "A terminal resource pack callback was retained or play status was skipped");
        }
        System.out.println("Paper resource pack API: configuration and play audiences, shared status and terminal callbacks passed");
    }

    private static ServerGamePacketListenerImpl setupPlayer(ServerLevel world, CapturingConnection connection, String name) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        var player = new ServerPlayer(world.getServer(), world, profile, ClientInformation.createDefault());
        var listener = new ServerGamePacketListenerImpl(world.getServer(), connection, player, CommonListenerCookie.createInitial(profile, false));
        player.connection = listener;
        connection.listener = listener;
        return listener;
    }

    private static final class CapturingConnection extends Connection {
        private final List<Packet<?>> sent = new ArrayList<>();
        private PacketListener listener;
        private SocketAddress remoteAddress;
        private ProtocolInfo<?> inbound;
        private ProtocolInfo<?> outbound;

        CapturingConnection() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override public boolean isConnected() {
            return true;
        }

        @Override public PacketListener getPacketListener() {
            return this.listener;
        }

        @Override public SocketAddress getRemoteAddress() {
            return this.remoteAddress == null ? super.getRemoteAddress() : this.remoteAddress;
        }

        @Override public void send(Packet<?> packet, ChannelFutureListener callback, boolean flush) {
            this.sent.add(packet);
        }

        @Override public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
            this.inbound = protocol;
            this.listener = listener;
        }

        @Override public void setupOutboundProtocol(ProtocolInfo<?> protocol) {
            this.outbound = protocol;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
