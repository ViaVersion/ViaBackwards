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
package com.viaversion.viabackwards.protocol.v26_1to1_21_11.rewriter;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.protocol.v26_1to1_21_11.Protocol26_1To1_21_11;
import com.viaversion.viaversion.util.Key;

public final class RegistryDataRewriter26_1 extends BackwardsRegistryRewriter {

    public RegistryDataRewriter26_1(final Protocol26_1To1_21_11 protocol) {
        super(protocol);
    }

    @Override
    public void updateEnchantmentTerm(final CompoundTag term) {
        if (isUnsupported(term)) {
            // Only needed by the server
            term.clear();
            term.putString("condition", "minecraft:all_of");
            term.put("terms", new ListTag<>(CompoundTag.class));
            return;
        }

        super.updateEnchantmentTerm(term);
    }

    private static boolean isUnsupported(final CompoundTag term) {
        return switch (Key.stripMinecraftNamespace(term.getString("condition", ""))) {
            case "environment_attribute_check" -> true;
            case "value_check", "random_chance", "time_check", "entity_scores" -> hasNewNumberProvider(term);
            default -> false;
        };
    }

    private static boolean hasNewNumberProvider(final Tag tag) {
        if (tag instanceof final CompoundTag compoundTag) {
            final String type = compoundTag.getString("type");
            if (Key.equals(type, "sum") || Key.equals(type, "environment_attribute")) {
                return true;
            }

            for (final Tag value : compoundTag.values()) {
                if (hasNewNumberProvider(value)) {
                    return true;
                }
            }
        }
        return false;
    }
}
