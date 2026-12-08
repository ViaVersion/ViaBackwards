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
import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.util.Key;
import com.viaversion.viaversion.util.TagUtil;

public final class ComponentRewriter26_4 extends NBTComponentRewriter<ClientboundPacket26_4> {

    public ComponentRewriter26_4(final BackwardsProtocol<ClientboundPacket26_4, ?, ?, ?> protocol) {
        super(protocol);
    }

    @Override
    protected void handleShowItem(final UserConnection connection, final CompoundTag itemTag, final CompoundTag componentsTag) {
        super.handleShowItem(connection, itemTag, componentsTag);
        if (componentsTag == null) {
            return;
        }

        removeDataComponents(componentsTag, "dispense_behavior");

        final CompoundTag tooltipDisplay = TagUtil.getNamespacedCompoundTag(componentsTag, "tooltip_display");
        if (tooltipDisplay != null) {
            tooltipDisplay.remove("split_lines");
        }

        final CompoundTag consumable = TagUtil.getNamespacedCompoundTag(componentsTag, "consumable");
        if (consumable != null) {
            rewriteSoundField(consumable, "sound");
        }

        final CompoundTag equippable = TagUtil.getNamespacedCompoundTag(componentsTag, "equippable");
        if (equippable != null) {
            rewriteSoundField(equippable, "equip_sound");
            rewriteSoundField(equippable, "shearing_sound");
        }

        final CompoundTag potionContents = TagUtil.getNamespacedCompoundTag(componentsTag, "potion_contents");
        if (potionContents != null) {
            final String potion = potionContents.getString("potion");
            if (potion != null) {
                final String stripped = Key.stripMinecraftNamespace(potion);
                if (stripped.equals("freezing") || stripped.equals("long_freezing")) {
                    potionContents.remove("potion");
                }
            }
            stripFreezingEffects(potionContents.getListTag("custom_effects", CompoundTag.class));
        }

        final ListTag<CompoundTag> stewEffects = TagUtil.getNamespacedCompoundTagList(componentsTag, "suspicious_stew_effects");
        stripFreezingEffects(stewEffects);
    }

    private void rewriteSoundField(final CompoundTag tag, final String key) {
        final FullMappings soundMappings = protocol.getMappingData().getFullSoundMappings();
        if (soundMappings == null) {
            return;
        }
        final Tag soundTag = tag.get(key);
        if (soundTag instanceof final StringTag stringTag) {
            final String identifier = stringTag.getValue();
            if (soundMappings.id(identifier) != -1) {
                final String mapped = soundMappings.mappedIdentifier(identifier);
                stringTag.setValue(mapped == null || mapped.isEmpty() ? "minecraft:intentionally_empty" : mapped);
            }
        }
    }

    private static void stripFreezingEffects(final ListTag<CompoundTag> effects) {
        if (effects == null) {
            return;
        }
        effects.getValue().removeIf(effect -> {
            final String id = effect.getString("id");
            return id != null && Key.equals(id, "freezing");
        });
    }
}
