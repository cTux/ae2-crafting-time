package com.ctux.ae2craftingtime.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded Core settings schema. Legacy Time's fixed options packet is unrelated. */
public final class CoreSettingsWire {
    public static final int SCHEMA = 1;
    public static final int MAX_BYTES = 8192;
    public enum Action { REQUEST, SNAPSHOT, UPDATE }
    public record Message(Action action, int revision, boolean editable, int requestId,
            Map<String, String> values) { }

    public static byte[] encode(Message message) {
        return encode(message, raw -> raw);
    }

    static byte[] encode(Message message, java.util.function.Function<ByteArrayOutputStream, OutputStream> output) {
        try {
            var raw = new ByteArrayOutputStream();
            var out = new DataOutputStream(output.apply(raw));
            out.writeInt(0x41453243);
            out.writeByte(SCHEMA);
            out.writeByte(message.action().ordinal());
            out.writeInt(message.revision());
            out.writeBoolean(message.action() == Action.SNAPSHOT && message.editable());
            out.writeInt(message.requestId());
            if (message.values().size() > 64) throw new IllegalArgumentException("too many settings");
            out.writeByte(message.values().size());
            for (var entry : message.values().entrySet()) {
                if (entry.getKey().length() > 64 || entry.getValue().length() > 32)
                    throw new IllegalArgumentException("setting too long");
                out.writeUTF(entry.getKey());
                out.writeUTF(entry.getValue());
            }
            out.flush();
            if (raw.size() > MAX_BYTES) throw new IllegalArgumentException("settings packet too large");
            return raw.toByteArray();
        } catch (IOException error) { throw new IllegalStateException(error); }
    }

    public static Message decode(byte[] bytes, Action expected, SplitSettingsRegistry registry) {
        return decode(bytes, expected, registry, java.util.Set.of(SplitSettingsRegistry.CORE));
    }

    public static Message decode(byte[] bytes, Action expected, SplitSettingsRegistry registry,
            java.util.Set<String> installedOwners) {
        return decode(bytes, expected, registry, installedOwners, false);
    }

    /**
     * A client may lack an optional server owner. Keep its bounded values unchanged so
     * an authorized edit of Core settings can round-trip the server's complete update.
     * The server still decodes UPDATE strictly against its own installed schema.
     */
    public static Message decodeClientSnapshot(byte[] bytes, SplitSettingsRegistry registry,
            java.util.Set<String> installedOwners) {
        return decode(bytes, Action.SNAPSHOT, registry, installedOwners, true);
    }

    private static Message decode(byte[] bytes, Action expected, SplitSettingsRegistry registry,
            java.util.Set<String> installedOwners, boolean opaqueUnknownOwners) {
        if (bytes == null || bytes.length > MAX_BYTES) throw new IllegalArgumentException("settings packet size");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (in.readInt() != 0x41453243 || in.readUnsignedByte() != SCHEMA)
                throw new IllegalArgumentException("unknown Core settings schema");
            int ordinal = in.readUnsignedByte();
            if (ordinal >= Action.values().length || Action.values()[ordinal] != expected)
                throw new IllegalArgumentException("settings packet action");
            int revision = in.readInt();
            boolean editable = in.readBoolean();
            int requestId = in.readInt();
            if (revision < 0 || requestId < 0 || (expected != Action.SNAPSHOT && editable)
                    || (expected == Action.REQUEST && requestId != 0))
                throw new IllegalArgumentException("settings packet envelope");
            int count = in.readUnsignedByte();
            if (count > 64 || (expected == Action.REQUEST && count != 0))
                throw new IllegalArgumentException("settings count");
            var values = new LinkedHashMap<String, String>();
            for (int index = 0; index < count; index++) {
                String id = in.readUTF();
                String value = in.readUTF();
                if (id.length() > 64 || value.length() > 32 || values.containsKey(id))
                    throw new IllegalArgumentException("duplicate or oversized setting");
                if (opaqueUnknownOwners && !registryHasOwner(registry, owner(id))
                        && !installedOwners.contains(owner(id))) {
                    if (!id.matches("[a-z0-9_]+:[a-zA-Z][a-zA-Z0-9]*")
                            || value.chars().anyMatch(Character::isISOControl))
                        throw new IllegalArgumentException("invalid opaque setting");
                    values.put(id, value);
                    continue;
                }
                var entry = registry.require(id, SplitSettingsRegistry.Scope.SERVER);
                if (!installedOwners.contains(entry.owner()))
                    throw new IllegalArgumentException("unregistered server owner");
                values.put(id, entry.validate(value));
            }
            if (expected == Action.UPDATE && values.size() != registry.visible(
                    installedOwners, SplitSettingsRegistry.Scope.SERVER).size())
                throw new IllegalArgumentException("incomplete Core settings update");
            if (expected == Action.SNAPSHOT) {
                var presentOwners = new java.util.HashSet<String>();
                int knownCount = 0;
                for (var id : values.keySet()) {
                    if (opaqueUnknownOwners && !registryHasOwner(registry, owner(id))) continue;
                    presentOwners.add(registry.require(id, SplitSettingsRegistry.Scope.SERVER).owner());
                    knownCount++;
                }
                if (!presentOwners.contains(SplitSettingsRegistry.CORE)
                        || knownCount != registry.visible(presentOwners,
                        SplitSettingsRegistry.Scope.SERVER).size())
                    throw new IllegalArgumentException("incomplete Core settings snapshot");
            }
            if (in.available() != 0) throw new IllegalArgumentException("trailing settings bytes");
            return new Message(expected, revision, editable, requestId, Map.copyOf(values));
        } catch (IOException error) { throw new IllegalArgumentException("invalid Core settings packet", error); }
    }

    private static String owner(String id) {
        int separator = id.indexOf(':');
        return separator < 0 ? id : id.substring(0, separator);
    }

    private static boolean registryHasOwner(SplitSettingsRegistry registry, String owner) {
        var owners = java.util.Set.of(owner);
        return !registry.visible(owners, SplitSettingsRegistry.Scope.SERVER).isEmpty()
                || !registry.visible(owners, SplitSettingsRegistry.Scope.CLIENT).isEmpty();
    }

    /** Only a response correlation hint; it carries no authority or accepted values. */
    public static int requestIdHint(byte[] bytes) {
        if (bytes == null || bytes.length < 15 || bytes.length > MAX_BYTES) return 0;
        var in = ByteBuffer.wrap(bytes);
        if (in.getInt() != 0x41453243 || Byte.toUnsignedInt(in.get()) != SCHEMA
                || Byte.toUnsignedInt(in.get()) != Action.UPDATE.ordinal()) return 0;
        in.getInt();
        if (in.get() != 0) return 0;
        return Math.max(0, in.getInt());
    }

    private CoreSettingsWire() { }
}
