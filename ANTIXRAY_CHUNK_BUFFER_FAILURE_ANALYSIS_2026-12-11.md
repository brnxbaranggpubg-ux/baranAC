# Anti-Xray chunk packet failure analysis — 2026-12-11

## Reported symptom

The earlier server report included the following Netty failure while serializing a 1.21.4 chunk section:

```
java.lang.IndexOutOfBoundsException:
writerIndex(20261) + minWritableBytes(1) exceeds maxCapacity(20261)
```

The packet was `clientbound/minecraft:level_chunk_with_light`. The available excerpt did not include the full nested `Caused by` chain, so it is strong evidence of a fixed-capacity chunk section write, but not proof that every subsequent reproduction has the identical trigger.

## Why Alpha.32 did not resolve this failure

The preceding Alpha.28–31 changes addressed palette growth, exact palette byte-size equality, exception fallback around palette sanitization and cleanup of the per-thread chunk context. Alpha.32 then changed dependency packaging and made the palette Mixin more composable.

Those changes did **not** replace the `ChunkData.sectionsData` byte array that Minecraft 1.21.4 allocates before calling `ChunkData.writeSections`. The actual Netty writer therefore still had a fixed `maxCapacity`. If the complete section writer attempted one additional byte after reaching that capacity, the original vanilla writer could still throw the same `IndexOutOfBoundsException`, even when the Anti-Xray fallback itself was correct.

## Alpha.34 change

Alpha.34 changes the chunk-data write boundary rather than adding another palette-size heuristic:

1. It first executes the original `ChunkData.writeSections` wrapper chain against vanilla's preallocated buffer. Normal chunks retain this path.
2. If the operation throws `IndexOutOfBoundsException`, it resets the original buffer's writer index to the point where section writing began.
3. It replays the complete wrapped operation into a growable buffer. The buffer is capped at Minecraft 1.21.4's `MAX_SECTIONS_DATA_SIZE` limit of 2 MiB.
4. After a successful replay, it stores the exact bytes that were written and replaces `ChunkData.sectionsData` in the constructor's tail injection. The packet data length is therefore derived from the actual serialized bytes rather than the earlier estimate.
5. The retry uses the same MixinExtras `Operation` chain, so other compatible wrappers around the same method are not intentionally bypassed.
6. A rate-limited diagnostic records the original estimate, actual byte count and chunk coordinates. `/baranac status` exposes the resize count.

The original palette-size invariant and fail-open fallback remain in place. If the growable replay also fails, that exception still reaches the packet encoder rather than being hidden.

## CI checks

The Alpha.34 Gradle verification additionally checks that:
- the remapped Mixin refmap contains the 1.21.4 `ChunkData.writeSections` and constructor mappings;
- the compiled release contains `ChunkDataMixin.class`;
- the source implementation still shadows `sectionsData` and invokes the full wrapped chain in the dynamic retry;
- existing server metadata, external Fabric API dependency, nested GrimAC, license and ChunkSection refmap checks still pass.

## Limits and required reproduction

CI cannot validate a live packet encode on the target server. This branch has not yet been confirmed against the user's actual world, loader build, server mods and client. A successful CI build must not be described as proof that the runtime issue is fixed.

After installing Alpha.34, test chunk generation, relogging and crossing chunk borders. Run `/baranac status` and inspect the server log for the rate-limited buffer-resize message.

If the same packet error persists, capture the **complete** server `latest.log` from startup through the crash, plus the full crash report if present. The nested `Caused by` section and the exact stack frames are needed to distinguish a chunk section buffer overflow from a separate block-entity, heightmap, light-data or third-party Mixin failure.
