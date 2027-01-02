package com.ctux.ae2craftingtime.mc1201;

import java.util.UUID;

/** Job-local pause state on qualified Forge crafting logic. */
public interface CraftingSuspensionAccess {
    boolean ae2craftingtime$suspended();

    UUID ae2craftingtime$jobId();

    boolean ae2craftingtime$setSuspended(boolean desired);
}
