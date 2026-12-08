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
import com.viaversion.viaversion.api.minecraft.RegistryType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.rewriter.TagRewriter;
import java.util.Arrays;

public final class TagRewriter26_4 extends TagRewriter<ClientboundPacket26_4> {

    // Flowing fluids have been merged into their source fluids, the old ids for empty, water, and lava
    private static final int[][] FLUIDS = {{0}, {1, 2}, {3, 4}};

    public TagRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);
    }

    @Override
    public void handle(final PacketWrapper wrapper, final RegistryType registryType) {
        if (registryType != RegistryType.FLUID) {
            super.handle(wrapper, registryType);
            return;
        }

        final int size = wrapper.passthrough(Types.VAR_INT);
        for (int i = 0; i < size; i++) {
            wrapper.passthrough(Types.STRING); // Tag key
            final int[] ids = wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE);
            wrapper.write(Types.VAR_INT_ARRAY_PRIMITIVE, Arrays.stream(ids)
                .filter(id -> id >= 0 && id < FLUIDS.length)
                .flatMap(id -> Arrays.stream(FLUIDS[id]))
                .toArray());
        }
    }
}
