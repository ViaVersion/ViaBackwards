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
import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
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

        removeDataComponents(componentsTag, StructuredDataKey.DISPENSE_BEHAVIOR);

        final CompoundTag tooltipDisplay = TagUtil.getNamespacedCompoundTag(componentsTag, "tooltip_display");
        if (tooltipDisplay != null) {
            tooltipDisplay.remove("split_lines");
        }

        // Freezing potions and effects don't exist in 26.3
        final CompoundTag potionContents = TagUtil.getNamespacedCompoundTag(componentsTag, "potion_contents");
        if (potionContents != null) {
            final String potion = potionContents.getString("potion");
            if (potion != null && BlockItemPacketRewriter26_4.isFreezingPotion(Key.stripMinecraftNamespace(potion))) {
                potionContents.remove("potion");
            }
            removeFreezingEffects(potionContents.getListTag("custom_effects"), "id");
        }
        removeFreezingEffects(TagUtil.getNamespacedTagList(componentsTag, "suspicious_stew_effects"), "id");
    }

    private void removeFreezingEffects(final ListTag<?> effects, final String key) {
        if (effects == null) {
            return;
        }

        effects.getValue().removeIf(effect -> effect instanceof final CompoundTag effectTag && isFreezingEffect(effectTag.get(key)));
    }

    private boolean isFreezingEffect(final Tag tag) {
        return tag != null && tag.getValue() instanceof final String effect && Key.equals(effect, BlockItemPacketRewriter26_4.FREEZING);
    }
}
