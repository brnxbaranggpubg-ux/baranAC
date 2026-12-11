package com.baranac.access;

/**
 * Access bridge implemented by the ChunkData block-entity Mixin.
 * This interface deliberately lives outside com.baranac.mixin so ordinary
 * runtime classes can reference it without triggering Mixin package guards.
 */
public interface ChunkBlockEntityDataAccess {
    int baranac$getLocalXz();
    int baranac$getY();
}
