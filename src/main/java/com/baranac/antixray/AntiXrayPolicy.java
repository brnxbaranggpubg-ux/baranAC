package com.baranac.antixray;

/** Pure neighbour policy for conservative chunk-boundary masking. */
final class AntiXrayPolicy {
    private AntiXrayPolicy() {}

    static boolean neighbourAllowsObfuscation(boolean loaded, boolean opaqueFullCube,
                                               boolean enabledTarget) {
        // Unknown neighbouring chunks are treated as opaque. Never load a chunk
        // merely to serialize another chunk's packet.
        return !loaded || opaqueFullCube || enabledTarget;
    }
}
