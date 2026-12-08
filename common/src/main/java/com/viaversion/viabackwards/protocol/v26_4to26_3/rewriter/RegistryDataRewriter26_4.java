/*
 * This file is part of ViaBackwards - https://github.com/ViaVersion/ViaBackwards
 * Copyright (C) 2016-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class RegistryDataRewriter26_4 extends BackwardsRegistryRewriter {

    private static final String EMPTY_SOUND = "minecraft:intentionally_empty";
    private static final String[] CAT_SOUNDS = {"ambient_sound", "stray_ambient_sound", "hiss_sound", "hurt_sound", "death_sound", "eat_sound", "beg_for_food_sound", "purr_sound", "purreow_sound"};
    private static final String[] CHICKEN_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound"};
    private static final String[] COW_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound"};
    private static final String[] PIG_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound", "eat_sound"};
    private static final String[] WOLF_SOUNDS = {"ambient_sound", "death_sound", "growl_sound", "hurt_sound", "pant_sound", "whine_sound", "step_sound"};
    private static final String[] SULFUR_CUBE_SOUNDS = {"hit_sound", "push_sound"};

    public RegistryDataRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);

        // Sounds have become optional, while 26.3 still requires them. Newly added sounds have to be remapped as well
        addHandler("cat_sound_variant", (key, tag) -> updateAgeableSounds(tag, CAT_SOUNDS));
        addHandler("chicken_sound_variant", (key, tag) -> updateAgeableSounds(tag, CHICKEN_SOUNDS));
        addHandler("cow_sound_variant", (key, tag) -> updateRequiredSounds(tag, COW_SOUNDS));
        addHandler("pig_sound_variant", (key, tag) -> updateAgeableSounds(tag, PIG_SOUNDS));
        addHandler("wolf_sound_variant", (key, tag) -> updateAgeableSounds(tag, WOLF_SOUNDS));
        addHandler("sulfur_cube_archetype", (key, tag) -> updateRequiredSounds(tag.getCompoundTag("sound_settings"), SULFUR_CUBE_SOUNDS));
        addHandler("instrument", (key, tag) -> updateSoundEvent(tag, "sound_event"));
        this.<ListTag<?>>addTagHandler("block_transformer", (key, tag) -> {
            for (final Tag transformer : tag) {
                if (transformer instanceof final CompoundTag transformerTag && transformerTag.contains("sound")) {
                    updateSoundEvent(transformerTag, "sound");
                }
            }
        });
        addEnchantmentEffectRewriter("explode", effect -> {
            updateRequiredParticle(effect, "small_particle", "minecraft:explosion");
            updateRequiredParticle(effect, "large_particle", "minecraft:explosion_emitter");
            updateRequiredSounds(effect, "sound");
        });
    }

    private void updateAgeableSounds(final CompoundTag tag, final String... names) {
        updateRequiredSounds(tag.getCompoundTag("adult_sounds"), names);
        updateRequiredSounds(tag.getCompoundTag("baby_sounds"), names);
    }

    private void updateRequiredSounds(@Nullable final CompoundTag tag, final String... names) {
        if (tag == null) {
            return;
        }

        for (final String name : names) {
            if (tag.contains(name)) {
                updateSoundEvent(tag, name);
            } else {
                tag.putString(name, EMPTY_SOUND);
            }
        }
    }

    private void updateSoundEvent(final CompoundTag tag, final String name) {
        if (tag.get(name) instanceof final CompoundTag soundEvent) {
            updateSound(soundEvent, "sound_id");
        } else {
            updateSound(tag, name);
        }
    }

    private void updateRequiredParticle(final CompoundTag effect, final String name, final String particle) {
        if (effect.get(name) instanceof final CompoundTag particleData) {
            handleParticleData(particleData);
            return;
        }

        final CompoundTag particleTag = new CompoundTag();
        particleTag.putString("type", particle);
        effect.put(name, particleTag);
    }
}
