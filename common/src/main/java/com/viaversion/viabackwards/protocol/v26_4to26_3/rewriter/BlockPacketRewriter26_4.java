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
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.DataPaletteImpl;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType1_21_5;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType26_4;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_1;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.rewriter.block.BlockRewriter1_21_5;

import static com.viaversion.viaversion.util.MathUtil.ceilLog2;

public final class BlockPacketRewriter26_4 extends BlockRewriter1_21_5<ClientboundPacket26_4> {

    public BlockPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol, ChunkType26_4::new, ChunkType26_1::new);
    }

    public void registerChunksBiomes(final ClientboundPacket26_4 packetType) {
        protocol.registerClientbound(packetType, wrapper -> {
            final EntityTracker tracker = protocol.getEntityRewriter().tracker(wrapper.user());
            final int globalPaletteBiomeBits = ceilLog2(tracker.biomesSent());
            final Type<DataPalette[]> biomesType = new ChunkBiomesType26_4(tracker.currentWorldSectionHeight(), globalPaletteBiomeBits);
            final Type<DataPalette[]> newBiomesType = new ChunkBiomesType1_21_5(tracker.currentWorldSectionHeight(), globalPaletteBiomeBits);

            final int size = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < size; i++) {
                wrapper.passthrough(Types.CHUNK_POSITION);
                final DataPalette[] biomes = wrapper.passthroughAndMap(biomesType, newBiomesType);
                for (int j = 0; j < biomes.length; j++) {
                    biomes[j] = shrinkBiomes(biomes[j]);
                }
            }
        });
    }

    @Override
    public Chunk handleChunk1_18(final PacketWrapper wrapper) {
        final Chunk chunk = super.handleChunk1_18(wrapper);
        final ChunkSection[] sections = chunk.getSections();
        if (wrapper.user().getProtocolInfo().protocolVersion().olderThan(ProtocolVersion.v1_15) && sections.length >= 4) {
            // only do this here, biomes packet gets canceled later on
            shrinkBiomes1_15(sections);
            return chunk;
        }
        for (final ChunkSection section : sections) {
            section.addPalette(PaletteType.BIOMES, shrinkBiomes(section.palette(PaletteType.BIOMES)));
        }
        return chunk;
    }

    private static DataPalette shrinkBiomes(final DataPalette biomes) {
        final DataPaletteImpl shrunk = new DataPaletteImpl(ChunkSection.BIOME_SIZE, Math.min(biomes.size(), ChunkSection.BIOME_SIZE));
        if (biomes.size() == 1) {
            shrunk.addId(biomes.idByIndex(0));
            return shrunk;
        }

        for (int y = 0; y < 4; y++) {
            for (int z = 0; z < 4; z++) {
                for (int x = 0; x < 4; x++) {
                    shrunk.setIdAt(shrunk.index(x, y, z), biomes.idAt(biomes.index(x << 2 | 2, y << 2 | 2, z << 2 | 2)));
                }
            }
        }
        return shrunk;
    }

    private static void shrinkBiomes1_15(final ChunkSection[] sections) {
        // 1.15 needs one row slice, use 16x16 at y=0 to match pre-26.4 behavior. like in vv 26.3->26.4 abuse palette
        // container to store data in 1.15's layout
        final DataPalette firstRow = sections[0].palette(PaletteType.BIOMES);
        for (int i = 0; i < 4; i++) {
            sections[i].addPalette(PaletteType.BIOMES, new DataPaletteImpl(ChunkSection.BIOME_SIZE, 0));
        }
        for (int i = 4; i < sections.length; i++) {
            final DataPaletteImpl dummy = new DataPaletteImpl(ChunkSection.BIOME_SIZE, 1);
            dummy.addId(0);
            sections[i].addPalette(PaletteType.BIOMES, dummy);
        }
        for (int sz = 0; sz < 4; sz++) {
            final DataPalette palette = sections[sz].palette(PaletteType.BIOMES);
            for (int pz = 0; pz < 4; pz++) {
                for (int x = 0; x < 16; x++) {
                    palette.setIdAt(pz * 16 + x, firstRow.idAt(firstRow.index(x, 0, sz * 4 + pz)));
                }
            }
        }
    }
}
