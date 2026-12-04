package com.griffenders.sora.util;

import com.griffenders.sora.Sora;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class Effects {
    private static final Set<String> warned = new HashSet<>();

    private Effects() {
    }

    public static class Entry {
        public String effect;
        public int amplifier;

        public Entry() {
        }

        public Entry(String effect, int amplifier) {
            this.effect = effect;
            this.amplifier = amplifier;
        }
    }

    private static Optional<Holder<MobEffect>> lookup(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        Optional<Holder<MobEffect>> effect = location == null ? Optional.empty()
                : BuiltInRegistries.MOB_EFFECT.getHolder(location).map(h -> h);
        if (effect.isEmpty() && warned.add(id)) {
            Sora.LOGGER.warn("Unknown effect '{}' in a Sora config, it will be skipped", id);
        }
        return effect;
    }

    /** Hidden particles: events shouldn't fill the screen with swirls. */
    public static void apply(LivingEntity entity, List<Entry> effects, int durationTicks) {
        for (Entry entry : effects) {
            lookup(entry.effect).ifPresent(effect ->
                    entity.addEffect(new MobEffectInstance(effect, durationTicks, entry.amplifier, true, false)));
        }
    }
}
