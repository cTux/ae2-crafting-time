package com.ctux.backport.core;

import com.ctux.ae2craftingtime.core.CoreSettingsPolicy;
import com.ctux.ae2craftingtime.core.CoreSettingsValues;
import com.ctux.ae2craftingtime.core.CoreSettingsWire;
import com.ctux.ae2craftingtime.core.CoreSettingsWire.Action;
import com.ctux.ae2craftingtime.core.CoreSettingsWire.Message;
import com.ctux.ae2craftingtime.mc1201.NetworkHistory;
import java.io.IOException;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;

public final class SettingsPacket {
    private static final Map<ServerPlayer, Integer> lastWrite = new WeakHashMap<>();
    private final byte[] data;

    public SettingsPacket(Message message) {
        data = CoreSettingsWire.encode(message);
    }

    public SettingsPacket(FriendlyByteBuf buf) {
        data = buf.readByteArray(CoreSettingsWire.MAX_BYTES);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByteArray(data);
    }

    public Message snapshot() {
        return CoreSettingsWire.decodeClientSnapshot(
                data, CoreSettingsValues.REGISTRY, Settings.owners());
    }

    public SettingsPacket handle(ServerPlayer player) {
        if (player == null
                || player.getServer() == null
                || player.getServer().getPlayerList().getPlayer(player.getUUID()) != player)
            return null;
        boolean editable =
                player.hasPermissions(4)
                        || player.getServer().isSingleplayerOwner(player.getGameProfile())
                        // A local integrated host can have a different profile in offline packs.
                        || (!player.getServer().isDedicatedServer()
                                && player.connection.connection.isMemoryConnection());
        int request = 0;
        try {
            Action action =
                    data.length > 5 && data[5] == Action.UPDATE.ordinal()
                            ? Action.UPDATE
                            : Action.REQUEST;
            Message input =
                    CoreSettingsWire.decode(
                            data, action, CoreSettingsValues.REGISTRY, Settings.owners());
            if (action == Action.UPDATE
                    && input.requestId() > 0
                    && CoreSettingsPolicy.decide(editable, Settings.revision(), input.revision())
                            == CoreSettingsPolicy.Decision.ACCEPT
                    && player.tickCount - lastWrite.getOrDefault(player, -10) >= 5) {
                lastWrite.put(player, player.tickCount);
                Settings.update(input.values());
                NetworkHistory history = NetworkHistory.of(player.getServer().overworld());
                history.profiler.configure(Settings.server());
                history.recipes.configure(Settings.server());
                history.accuracy.configure(Settings.server().maxSamples());
                history.setDirty();
                request = input.requestId();
            }
        } catch (IllegalArgumentException invalid) {
            return null;
        } catch (IOException error) {
            LogManager.getLogger("ae2craftingcore").error("Could not write server settings", error);
        }
        return new SettingsPacket(
                new Message(
                        Action.SNAPSHOT,
                        Settings.revision(),
                        editable,
                        request,
                        CoreSettingsValues.server(Settings.server(), Settings.owners())));
    }
}
