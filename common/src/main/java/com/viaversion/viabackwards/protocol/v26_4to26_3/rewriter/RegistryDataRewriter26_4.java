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
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.util.Key;

public final class RegistryDataRewriter26_4 extends BackwardsRegistryRewriter {

    private static final String INTENTIONALLY_EMPTY = "minecraft:intentionally_empty";

    private static final String[] COW_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound"};
    private static final String[] CHICKEN_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound"};
    private static final String[] PIG_SOUNDS = {"ambient_sound", "hurt_sound", "death_sound", "step_sound", "eat_sound"};
    private static final String[] CAT_SOUNDS = {
        "ambient_sound", "stray_ambient_sound", "hiss_sound", "hurt_sound", "death_sound",
        "eat_sound", "beg_for_food_sound", "purr_sound", "purreow_sound"
    };
    private static final String[] WOLF_SOUNDS = {
        "ambient_sound", "death_sound", "growl_sound", "hurt_sound", "pant_sound", "whine_sound", "step_sound"
    };
    private static final String[] SULFUR_CUBE_SOUNDS = {"hit_sound", "push_sound"};

    public RegistryDataRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);

        // In 26.4, sound fields in animal sound variants and sulfur_cube_archetype became optional,
        // whereas 26.3 requires every field. Also remap any 26.4-only sound event identifiers.
        addHandler("cow_sound_variant", (key, tag) -> ensureAndRewriteSounds(tag, COW_SOUNDS));
        addHandler("chicken_sound_variant", (key, tag) -> ensureNestedSoundSets(tag, CHICKEN_SOUNDS));
        addHandler("pig_sound_variant", (key, tag) -> ensureNestedSoundSets(tag, PIG_SOUNDS));
        addHandler("cat_sound_variant", (key, tag) -> ensureNestedSoundSets(tag, CAT_SOUNDS));
        addHandler("wolf_sound_variant", (key, tag) -> ensureNestedSoundSets(tag, WOLF_SOUNDS));
        addHandler("sulfur_cube_archetype", (key, tag) -> {
            tag.remove("location_based_effects");
            final CompoundTag soundSettings = tag.getCompoundTag("sound_settings");
            if (soundSettings != null) {
                ensureAndRewriteSounds(soundSettings, SULFUR_CUBE_SOUNDS);
            }
        });
        addTagHandler("block_transformer", (key, tag) -> {
            if (tag instanceof final ListTag<?> listTag) {
                for (final Tag element : listTag) {
                    if (element instanceof final CompoundTag transformData) {
                        rewriteOptionalSound(transformData, "sound");
                        final CompoundTag blockStateProvider = transformData.getCompoundTag("block_state_provider");
                        if (blockStateProvider != null) {
                            updateBlockStateProvider(blockStateProvider);
                        }
                    }
                }
            }
        });
    }

    @Override
    protected void handleParticleData(final CompoundTag particleData) {
        final String type = particleData.getString("type");
        super.handleParticleData(particleData);

        if (type != null) {
            final String stripped = Key.stripMinecraftNamespace(type);
            if (stripped.equals("current_down")) {
                particleData.remove("radius");
            } else if (stripped.equals("bubble_column_up")) {
                particleData.remove("pop_chance");
            }
        }
    }

    private void ensureNestedSoundSets(final CompoundTag tag, final String[] soundFields) {
        final CompoundTag adultSounds = tag.getCompoundTag("adult_sounds");
        if (adultSounds != null) {
            ensureAndRewriteSounds(adultSounds, soundFields);
        }
        final CompoundTag babySounds = tag.getCompoundTag("baby_sounds");
        if (babySounds != null) {
            ensureAndRewriteSounds(babySounds, soundFields);
        }
    }

    private void ensureAndRewriteSounds(final CompoundTag tag, final String[] soundFields) {
        for (final String field : soundFields) {
            if (!tag.contains(field)) {
                tag.putString(field, INTENTIONALLY_EMPTY);
            } else {
                rewriteOptionalSound(tag, field);
            }
        }
    }

    private void rewriteOptionalSound(final CompoundTag tag, final String field) {
        final Tag soundTag = tag.get(field);
        if (soundTag == null) {
            return;
        }

        final FullMappings soundMappings = Protocol26_4To26_3.MAPPINGS.getFullSoundMappings();
        if (soundMappings == null) {
            return;
        }

        if (soundTag instanceof final StringTag stringTag) {
            rewriteSoundString(stringTag, soundMappings);
        } else if (soundTag instanceof final CompoundTag compoundTag) {
            final StringTag soundIdTag = compoundTag.getStringTag("sound_id");
            if (soundIdTag != null) {
                rewriteSoundString(soundIdTag, soundMappings);
            }
        }
    }

    private static void rewriteSoundString(final StringTag soundTag, final FullMappings soundMappings) {
        final String identifier = soundTag.getValue();
        if (soundMappings.id(identifier) == -1) {
            return; // Custom sound, leave untouched
        }
        final String mapped = soundMappings.mappedIdentifier(identifier);
        soundTag.setValue(mapped == null || mapped.isEmpty() ? INTENTIONALLY_EMPTY : mapped);
    }
}
