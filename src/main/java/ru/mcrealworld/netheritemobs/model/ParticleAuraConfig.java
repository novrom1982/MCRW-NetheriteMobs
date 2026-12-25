package ru.mcrealworld.netheritemobs.model;

import org.bukkit.Particle;

public record ParticleAuraConfig(
        Particle particle,
        int count,
        long intervalTicks,
        double radiusXz,
        double radiusY
) {
}
