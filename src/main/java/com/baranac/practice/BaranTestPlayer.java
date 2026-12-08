package com.baranac.practice;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Stationary player-shaped target for BaranAC staff testing.
 *
 * Damage is passed through the normal ServerPlayerEntity damage path so
 * hit handling and damage callbacks still run. Health is restored after
 * each accepted hit, keeping the target available for repeated tests.
 */
public final class BaranTestPlayer extends FakePlayer {
    public static final String PROFILE_NAME = "BaranAC_Test";
    private static final UUID PROFILE_ID = UUID.nameUUIDFromBytes(
            "baranac:practice-target".getBytes(StandardCharsets.UTF_8));

    public BaranTestPlayer(ServerWorld world) {
        super(world, new GameProfile(PROFILE_ID, PROFILE_NAME));

        var maxHealth = getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(1024.0);
        }

        var knockback = getAttributeInstance(EntityAttributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            knockback.setBaseValue(1.0);
        }

        setInvulnerable(false);
        setNoGravity(false);
        setCustomName(Text.literal("§6BaranAC • Combat Test"));
        setCustomNameVisible(true);
        setHealth(getMaxHealth());
    }

    /**
     * Keep the target damageable so normal hit processing still occurs,
     * but do not let the accepted hit consume its health.
     */
    @Override
    public boolean isInvulnerableTo(ServerWorld world, DamageSource source) {
        return false;
    }

    @Override
    public boolean damage(ServerWorld world, DamageSource source, float amount) {
        if (isInvulnerableTo(world, source)) {
            return false;
        }

        boolean accepted = super.damage(world, source, amount);
        if (accepted && !isRemoved() && getHealth() > 0.0F) {
            setHealth(getMaxHealth());
        }
        return accepted;
    }
}
