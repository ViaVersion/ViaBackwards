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

import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.DataPaletteImpl;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_1;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.rewriter.block.BlockRewriter1_21_5;

public final class BlockPacketRewriter26_4 extends BlockRewriter1_21_5<ClientboundPacket26_4> {

    public BlockPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol, ChunkType26_4::new, ChunkType26_1::new);
    }

    @Override
    public Chunk handleChunk1_18(final PacketWrapper wrapper) {
        final Chunk chunk = super.handleChunk1_18(wrapper);
        for (final ChunkSection section : chunk.getSections()) {
            final DataPalette biomes = section.palette(PaletteType.BIOMES);
            if (biomes != null) {
                section.addPalette(PaletteType.BIOMES, downsampleBiomePalette(biomes));
            }
        }
        return chunk;
    }

    /**
     * Downsamples a 16x16x16 biome palette (4096 entries, 26.4+) into a 4x4x4 biome palette (64 entries, 26.3 and older).
     *
     * @param biomePalette 16x16x16 biome palette
     * @return downsampled 4x4x4 biome palette
     */
    public static DataPalette downsampleBiomePalette(final DataPalette biomePalette) {
        final int size = biomePalette.size();
        if (size <= 1) {
            final DataPaletteImpl downsampled = new DataPaletteImpl(ChunkSection.BIOME_SIZE, 1);
            if (size == 1) {
                downsampled.addId(biomePalette.idByIndex(0));
            }
            return downsampled;
        }

        final DataPaletteImpl downsampled = new DataPaletteImpl(ChunkSection.BIOME_SIZE, Math.min(size, ChunkSection.BIOME_SIZE));
        for (int qy = 0; qy < 4; qy++) {
            final int srcY = qy << 10; // (qy << 2) << 8
            for (int qz = 0; qz < 4; qz++) {
                final int srcYZ = srcY | (qz << 6); // (qz << 2) << 4
                for (int qx = 0; qx < 4; qx++) {
                    final int biomeId = biomePalette.idAt(srcYZ | (qx << 2));
                    downsampled.setIdAt((qy << 2 | qz) << 2 | qx, biomeId);
                }
            }
        }
        return downsampled;
    }
}
