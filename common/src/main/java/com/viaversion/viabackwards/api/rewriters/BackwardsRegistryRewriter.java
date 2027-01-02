/*
 * This file is part of ViaBackwards - https://github.com/ViaVersion/ViaBackwards
 * Copyright (C) 2016-2027 ViaVersion and contributors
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
package com.viaversion.viabackwards.api.rewriters;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.minecraft.RegistryEntry;
import com.viaversion.viaversion.rewriter.RegistryDataRewriter;
import com.viaversion.viaversion.util.Key;
import com.viaversion.viaversion.util.TagUtil;
import java.util.Map;

public class BackwardsRegistryRewriter extends RegistryDataRewriter {

    private final BackwardsProtocol<?, ?, ?, ?> protocol;

    public BackwardsRegistryRewriter(final BackwardsProtocol<?, ?, ?, ?> protocol) {
        super(protocol);
        this.protocol = protocol;
    }

    @Override
    public RegistryEntry[] handle(final UserConnection connection, final String key, final RegistryEntry[] entries) {
        final String strippedKey = Key.stripMinecraftNamespace(key);
        if (strippedKey.endsWith("_sound_variant")) {
            for (final RegistryEntry entry : entries) {
                if (entry.tag() == null) {
                    continue;
                }

                for (final Map.Entry<String, Tag> soundsEntry : ((CompoundTag) entry.tag()).entrySet()) {
                    if (soundsEntry.getValue() instanceof CompoundTag sounds) {
                        updateSoundEvents(sounds);
                    }
                }
            }
        } else if (strippedKey.equals("worldgen/biome")) {
            for (final RegistryEntry entry : entries) {
                final CompoundTag biome = (CompoundTag) entry.tag();
                if (biome == null) {
                    continue;
                }

                final CompoundTag effects = biome.getCompoundTag("effects");
                updateBiomeEffects(effects);

                final CompoundTag attributes = biome.getCompoundTag("attributes");
                if (attributes != null) {
                    updateAttributes(attributes);
                }
            }
        }
        return super.handle(connection, key, entries);
    }

    @Override
    public void updateJukeboxSongs(final UserConnection connection, final RegistryEntry[] entries) {
        super.updateJukeboxSongs(connection, entries);
        for (final RegistryEntry entry : entries) {
            if (entry.tag() == null) {
                continue;
            }

            updateSound((CompoundTag) entry.tag(), "sound_event");
        }
    }

    @Override
    protected boolean updateBlockState(final Tag blockStateTag) {
        if (!(blockStateTag instanceof CompoundTag blockState) || blockState.getStringTag("Name") == null) {
            return super.updateBlockState(blockStateTag);
        }

        // Up to 26.2, block states use "Name" and "Properties" instead of "id" and "properties"
        final FullMappings blockMappings = protocol.getMappingData().getFullBlockMappings();
        if (blockMappings == null) {
            return false;
        }

        final int blockId = blockMappings.id(blockState.getString("Name"));
        if (blockId == -1 || protocol.getMappingData().hasBlockChanged(blockId)) {
            // Replace unknown or changed blocks with a dummy state, else the client will fail to load the registry
            blockState.putString("Name", "minecraft:dirt");
            blockState.remove("Properties");
            return true;
        }
        return false;
    }

    private void updateBiomeEffects(final CompoundTag effects) {
        updateSound(effects.getCompoundTag("mood_sound"), "sound");
        updateSound(effects.getCompoundTag("additions_sound"), "sound");
        updateSound(effects.getCompoundTag("music"), "sound");
        final ListTag<CompoundTag> weightedMusic = effects.getListTag("music", CompoundTag.class);
        if (weightedMusic != null) {
            for (final CompoundTag entry : weightedMusic) {
                updateSound(entry.getCompoundTag("data"), "sound");
            }
        }
        updateSound(effects, "ambient_sound");
    }

    private void updateAttributes(final CompoundTag attributes) {
        final CompoundTag backgroundMusic = TagUtil.getNamespacedCompoundTag(attributes, "audio/background_music");
        if (backgroundMusic != null) {
            updateSound(backgroundMusic.getCompoundTag("default"), "sound");
            updateSound(backgroundMusic.getCompoundTag("creative"), "sound");
            updateSound(backgroundMusic.getCompoundTag("underwater"), "sound");
        }

        final CompoundTag ambientSounds = TagUtil.getNamespacedCompoundTag(attributes, "audio/ambient_sounds");
        if (ambientSounds != null) {
            updateSound(ambientSounds, "loop");
            updateSound(ambientSounds.getCompoundTag("mood"), "sound");

            // Either a single entry or a list
            updateSound(ambientSounds.getCompoundTag("additions"), "sound");
            final ListTag<CompoundTag> additions = ambientSounds.getListTag("additions", CompoundTag.class);
            if (additions != null) {
                for (final CompoundTag entry : additions) {
                    updateSound(entry, "sound");
                }
            }
        }
    }

    private void updateSoundEvents(final CompoundTag sounds) {
        for (final Map.Entry<String, Tag> entry : sounds.entrySet()) {
            if (entry.getValue() instanceof StringTag) {
                updateSound(sounds, entry.getKey());
            } else if (entry.getValue() instanceof CompoundTag soundEvent) {
                updateSound(soundEvent, "sound_id");
            }
        }
    }

    private void updateSound(final CompoundTag tag, final String name) {
        if (tag == null) {
            return;
        }

        final String sound = tag.getString(name);
        if (sound == null) {
            return;
        }

        final String mappedSound = protocol.getMappingData().getMappedNamedSound(sound);
        if (mappedSound != null) {
            tag.putString(name, mappedSound);
        } else if (name.equals("sound_id")) {
            // If it's already an inlined sound
            tag.putString(name, "minecraft:intentionally_empty");
        } else {
            // Write as custom sound, so the id doesn't actually need to exist later on
            final CompoundTag soundEvent = new CompoundTag();
            soundEvent.putString("sound_id", "minecraft:intentionally_empty");
            tag.put(name, soundEvent);
        }
    }
}
