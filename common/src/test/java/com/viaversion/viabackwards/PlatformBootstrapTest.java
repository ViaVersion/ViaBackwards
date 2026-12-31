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
package com.viaversion.viabackwards;

import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.protocol.v1_21_4to1_21_2.Protocol1_21_4To1_21_2;
import com.viaversion.viabackwards.protocol.v26_2to26_1.Protocol26_2To26_1;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.ViaManagerImpl;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.platform.ViaPlatformLoader;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.commands.ViaCommandHandler;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.platform.NoopInjector;
import com.viaversion.viaversion.protocols.v1_21_11to26_1.packet.ClientboundPackets26_1;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ClientboundPackets1_21_2;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlatformBootstrapTest {

    @Test
    void platformLoads(@TempDir final File dataFolder) throws CancelException {
        try {
            ViaManagerImpl.initAndLoad(new TestViaVersionPlatform(), new NoopInjector(), new ViaCommandHandler(false), ViaPlatformLoader.NOOP, () -> {
                new TestViaBackwardsPlatform(dataFolder).init(new File(dataFolder, "config.yml"));
                awaitMappings();
            });
        } catch (final CompletionException e) {
            throw new AssertionError("Protocol or mapping loading failed", e.getCause());
        }

        stonecutterInputsStayConsistent();
    }

    private static void stonecutterInputsStayConsistent() throws CancelException {
        assertStonecutterInputs(Protocol26_4To26_3.class, ClientboundPackets26_4.UPDATE_RECIPES,
            List.of(List.of("packed_ice_bricks"), List.of("packed_ice"), List.of("packed_ice", "packed_ice_bricks"), List.of("polished_calcite_bricks")),
            List.of("packed_ice", "polished_calcite_bricks"));
        assertStonecutterInputs(Protocol26_2To26_1.class, ClientboundPackets26_1.UPDATE_RECIPES,
            List.of(List.of("cinnabar"), List.of("granite"), List.of("bricks", "cinnabar_bricks")),
            List.of("granite", "bricks"));
        assertStonecutterInputs(Protocol1_21_4To1_21_2.class, ClientboundPackets1_21_2.UPDATE_RECIPES,
            List.of(List.of("resin_bricks"), List.of("red_nether_bricks")),
            List.of("red_nether_bricks"));
    }

    private static void assertStonecutterInputs(final Class<? extends BackwardsProtocol<?, ?, ?, ?>> protocolClass, final ClientboundPacketType packetType,
                                                final List<List<String>> recipes, final List<String> inputs) throws CancelException {
        final Protocol<?, ?, ?, ?> protocol = Via.getManager().getProtocolManager().getProtocol(protocolClass);
        final FullMappings items = protocol.getMappingData().getFullItemMappings();
        final FullMappings displays = protocol.getMappingData().getSlotDisplayMappings();
        final PacketWrapper wrapper = PacketWrapper.create(packetType, new UserConnectionImpl(null));
        wrapper.write(Types.VAR_INT, 1);
        wrapper.write(Types.STRING, "minecraft:furnace_input");
        wrapper.write(Types.VAR_INT_ARRAY_PRIMITIVE, new int[]{items.id("stone")});
        wrapper.write(Types.VAR_INT, recipes.size());
        for (final List<String> ingredient : recipes) {
            wrapper.write(Types.HOLDER_SET, HolderSet.of(ingredient.stream().mapToInt(items::id).toArray()));
            wrapper.write(Types.VAR_INT, displays.id("item"));
            wrapper.write(Types.VAR_INT, items.id("stone"));
        }
        wrapper.resetReader();
        protocol.transform(Direction.CLIENTBOUND, State.PLAY, wrapper);
        wrapper.resetReader();

        assertEquals(1, wrapper.read(Types.VAR_INT));
        assertEquals("minecraft:furnace_input", wrapper.read(Types.STRING));
        assertArrayEquals(new int[]{items.mappedId("stone")}, wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE));
        assertEquals(recipes.size(), wrapper.read(Types.VAR_INT));
        final List<int[]> mappedIngredients = new ArrayList<>();
        for (int i = 0; i < recipes.size(); i++) {
            mappedIngredients.add(wrapper.read(Types.HOLDER_SET).ids());
            assertEquals(displays.mappedId("item"), wrapper.read(Types.VAR_INT));
            assertEquals(items.mappedId("stone"), wrapper.read(Types.VAR_INT));
        }

        for (final String input : inputs) {
            final int mappedInput = protocol.getMappingData().getNewItemId(items.id(input));
            for (int i = 0; i < recipes.size(); i++) {
                final boolean clientMatches = Arrays.stream(mappedIngredients.get(i)).anyMatch(id -> id == mappedInput);
                assertEquals(recipes.get(i).contains(input), clientMatches, input + " in " + recipes.get(i));
            }
        }
    }

    private static void awaitMappings() {
        while (!Via.getManager().getProtocolManager().checkForMappingCompletion(true)) {
            try {
                Thread.sleep(100);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }
}
