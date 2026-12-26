package com.ctux.ae2craftingtime.core;

import java.nio.ByteBuffer;
import java.util.UUID;

/** Owned by one AE2 grid. Joining nodes cannot replace an identity already in use. */
public final class ControllerlessNetworkId {
    private UUID id;

    public String getOrCreate(Runnable markDirty) {
        if (id == null) {
            id = UUID.randomUUID();
            markDirty.run();
        }
        return "grid:" + id;
    }

    public void restore(byte[] data) {
        if (id != null || data.length != 16) return;
        var bytes = ByteBuffer.wrap(data);
        var saved = new UUID(bytes.getLong(), bytes.getLong());
        if (saved.version() == 4 && saved.variant() == 2) id = saved;
    }

    public byte[] save() {
        return id == null ? new byte[0] : ByteBuffer.allocate(16)
                .putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array();
    }
}
