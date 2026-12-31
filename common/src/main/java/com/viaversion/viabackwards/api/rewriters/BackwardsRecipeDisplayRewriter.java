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
package com.viaversion.viabackwards.api.rewriters;

import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.data.BackwardsMappingData;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.fastutil.ints.IntOpenHashSet;
import com.viaversion.viaversion.libs.fastutil.ints.IntSet;
import com.viaversion.viaversion.protocols.v1_21_4to1_21_5.rewriter.RecipeDisplayRewriter1_21_5;
import java.util.ArrayList;
import java.util.List;

public class BackwardsRecipeDisplayRewriter<C extends ClientboundPacketType> extends RecipeDisplayRewriter1_21_5<C> {

    private final BackwardsProtocol<C, ?, ?, ?> backwardsProtocol;

    public BackwardsRecipeDisplayRewriter(final BackwardsProtocol<C, ?, ?, ?> protocol) {
        super(protocol);
        this.backwardsProtocol = protocol;
    }

    @Override
    public void registerUpdateRecipes(final C packetType) {
        protocol.registerClientbound(packetType, wrapper -> {
            final int size = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < size; i++) {
                wrapper.passthrough(Types.STRING);
                rewriteItemIds(wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE));
            }

            final int stonecutterRecipesSize = wrapper.passthrough(Types.VAR_INT);
            final List<int[]> ingredients = new ArrayList<>();
            for (int i = 0; i < stonecutterRecipesSize; i++) {
                final HolderSet ingredient = wrapper.passthrough(Types.HOLDER_SET);
                if (ingredient.hasIds()) {
                    ingredients.add(ingredient.ids());
                }
                handleSlotDisplay(wrapper);
            }
            rewriteStonecutterIngredients(ingredients);
        });
    }

    private void rewriteStonecutterIngredients(final List<int[]> ingredients) {
        final BackwardsMappingData mappingData = backwardsProtocol.getMappingData();
        final IntSet existingInputs = new IntOpenHashSet();
        for (final int[] ids : ingredients) {
            for (final int id : ids) {
                if (mappingData.getMappedItem(id) == null) {
                    existingInputs.add(rewriteItemId(id));
                }
            }
        }

        final int unmatchedInput = mappingData.getFullItemMappings().mappedId("barrier");
        for (final int[] ids : ingredients) {
            for (int i = 0; i < ids.length; i++) {
                final int mappedId = rewriteItemId(ids[i]);
                final boolean conflicting = mappingData.getMappedItem(ids[i]) != null && existingInputs.contains(mappedId);
                ids[i] = conflicting ? unmatchedInput : mappedId;
            }
        }
    }
}
