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
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.util.Key;
import com.viaversion.viaversion.util.TagUtil;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class ComponentRewriter26_4 extends NBTComponentRewriter<ClientboundPacket26_4> {

    public ComponentRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);
    }

    @Override
    protected void handleShowItem(final UserConnection connection, final CompoundTag itemTag, final CompoundTag componentsTag) {
        super.handleShowItem(connection, itemTag, componentsTag);
        if (componentsTag == null) {
            return;
        }

        handlePotionContents(componentsTag);
        removeFreezingEffects(TagUtil.getNamespacedCompoundTagList(componentsTag, "suspicious_stew_effects"));

        removeDataComponents(componentsTag, StructuredDataKey.DISPENSE_BEHAVIOR);
        removeDataComponents(componentsTag, "death_protection"); // May contain new mob effects
    }

    private void handlePotionContents(final CompoundTag componentsTag) {
        final Tag potionContents = TagUtil.getNamespacedTag(componentsTag, "potion_contents");
        if (potionContents instanceof final CompoundTag potionContentsTag) {
            if (isFreezingPotion(potionContentsTag.getStringTag("potion"))) {
                potionContentsTag.remove("potion");
            }
            removeFreezingEffects(potionContentsTag.getListTag("custom_effects", CompoundTag.class));
        } else if (potionContents instanceof final StringTag potionTag && isFreezingPotion(potionTag)) {
            removeDataComponents(componentsTag, "potion_contents");
        }
    }

    private boolean isFreezingPotion(@Nullable final StringTag potionTag) {
        if (potionTag == null) {
            return false;
        }

        final String potion = Key.stripMinecraftNamespace(potionTag.getValue());
        return potion.equals("freezing") || potion.equals("long_freezing");
    }

    private void removeFreezingEffects(@Nullable final ListTag<CompoundTag> effects) {
        if (effects == null) {
            return;
        }

        effects.getValue().removeIf(effectTag -> {
            final StringTag idTag = effectTag.getStringTag("id");
            return idTag != null && Key.stripMinecraftNamespace(idTag.getValue()).equals("freezing");
        });
    }
}
