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
package com.viaversion.viabackwards.protocol.v26_4to26_3.data;

import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.DataPaletteImpl;

/**
 * Converts per block biomes, as sent to 26.4 clients, back to noise biomes (one per 4x4x4 quart).
 * <p>
 * Older clients pick the biome of a block out of the surrounding quarts with a seeded random offset. Each quart is
 * sampled at the block that this lookup anchors to the quart itself, which keeps the original noise biome in almost
 * all cases when the server derived the per block biomes from noise biomes.
 */
public final class BiomeDownsampler {

    private static final int QUARTS_PER_AXIS = 4;
    private static final int QUART_CENTER = 2;

    private BiomeDownsampler() {
    }

    /**
     * Converts the per block biomes of a section to noise biomes.
     *
     * @param biomes per block biome palette of a section
     * @return noise biome palette of the section
     */
    public static DataPalette downsample(final DataPalette biomes) {
        if (biomes.size() == 1) {
            final DataPaletteImpl palette = new DataPaletteImpl(ChunkSection.BIOME_SIZE, 1);
            palette.addId(biomes.idByIndex(0));
            return palette;
        }

        final DataPaletteImpl palette = new DataPaletteImpl(ChunkSection.BIOME_SIZE, Math.min(biomes.size(), ChunkSection.BIOME_SIZE));
        for (int y = 0; y < QUARTS_PER_AXIS; y++) {
            for (int z = 0; z < QUARTS_PER_AXIS; z++) {
                for (int x = 0; x < QUARTS_PER_AXIS; x++) {
                    final int biome = biomes.idAt(toBlock(x), toBlock(y), toBlock(z));
                    palette.setIdAt(palette.index(x, y, z), biome);
                }
            }
        }
        return palette;
    }

    private static int toBlock(final int quart) {
        return (quart << 2) + QUART_CENTER;
    }
}
