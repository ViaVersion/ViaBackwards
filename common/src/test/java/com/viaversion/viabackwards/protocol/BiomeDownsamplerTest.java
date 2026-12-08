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
package com.viaversion.viabackwards.protocol;

import com.viaversion.viabackwards.protocol.v26_4to26_3.data.BiomeDownsampler;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.DataPaletteImpl;
import com.viaversion.viaversion.protocols.v26_3to26_4.data.BiomeZoomer;
import java.util.Random;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

final class BiomeDownsamplerTest {

    private static final int SECTIONS = 4;

    @Test
    void testSingleBiome() {
        final DataPaletteImpl biomes = new DataPaletteImpl(ChunkSection.SIZE, 1);
        biomes.addId(7);

        final DataPalette noiseBiomes = BiomeDownsampler.downsample(biomes);
        Assertions.assertEquals(1, noiseBiomes.size());
        Assertions.assertEquals(7, noiseBiomes.idAt(noiseBiomes.index(3, 3, 3)));
    }

    @Test
    void testUniformQuarts() {
        final DataPaletteImpl biomes = new DataPaletteImpl(ChunkSection.SIZE);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    biomes.setIdAt(biomes.index(x, y, z), quartBiome(x >> 2, y >> 2, z >> 2));
                }
            }
        }

        final DataPalette noiseBiomes = BiomeDownsampler.downsample(biomes);
        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 4; z++) {
                for (int x = 0; x < 4; x++) {
                    Assertions.assertEquals(quartBiome(x, y, z), noiseBiomes.idAt(noiseBiomes.index(x, y, z)), "Biome mismatch at quart " + x + " " + y + " " + z);
                }
            }
        }
    }

    @Test
    void testRestoresZoomedNoiseBiomes() {
        // Per block biomes are zoomed from noise biomes with a seeded random offset, which can move the sampled block
        // into a neighboring quart. With a different random biome in every quart, almost all are still restored
        final Random random = new Random(42);
        int quarts = 0;
        int mismatches = 0;
        for (int run = 0; run < 16; run++) {
            final DataPalette[] noiseBiomes = new DataPalette[SECTIONS];
            for (int i = 0; i < SECTIONS; i++) {
                final DataPaletteImpl palette = new DataPaletteImpl(ChunkSection.BIOME_SIZE);
                for (int j = 0; j < ChunkSection.BIOME_SIZE; j++) {
                    palette.setIdAt(j, random.nextInt(50));
                }
                noiseBiomes[i] = palette;
            }

            final DataPalette[] biomes = BiomeZoomer.zoom(noiseBiomes, random.nextInt(2000) - 1000, random.nextInt(2000) - 1000, -2, random.nextLong());
            for (int i = 0; i < SECTIONS; i++) {
                final DataPalette restored = BiomeDownsampler.downsample(biomes[i]);
                for (int j = 0; j < ChunkSection.BIOME_SIZE; j++) {
                    quarts++;
                    if (restored.idAt(j) != noiseBiomes[i].idAt(j)) {
                        mismatches++;
                    }
                }
            }
        }

        Assertions.assertTrue(mismatches * 100 < quarts, "Too many mismatches: " + mismatches + " of " + quarts);
    }

    private static int quartBiome(final int x, final int y, final int z) {
        return (y * 4 + z) * 4 + x;
    }
}
