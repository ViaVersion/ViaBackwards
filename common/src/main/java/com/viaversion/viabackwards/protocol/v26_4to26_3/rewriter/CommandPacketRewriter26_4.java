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

import com.google.common.base.Preconditions;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.CommandRewriter26_4;
import com.viaversion.viaversion.rewriter.CommandRewriter;
import com.viaversion.viaversion.util.Key;

public final class CommandPacketRewriter26_4 extends CommandRewriter<ClientboundPacket26_4> {

    private static final String PATTERN_ARGUMENT_TYPE = "minecraft:pattern";
    private static final int SINGLE_WORD = 0;
    private static final int QUOTABLE_PHRASE = 1;
    private static final int GREEDY_PHRASE = 2;
    private static final byte MIN_BOUND = 0x01;
    private static final byte MAX_BOUND = 0x02;

    public CommandPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);

        // Number bounds are unchanged
        this.parserHandlers.put("minecraft:double", parserHandlers.get("brigadier:double"));
        this.parserHandlers.put("minecraft:float", parserHandlers.get("brigadier:float"));
        this.parserHandlers.put("minecraft:integer", parserHandlers.get("brigadier:integer"));
        this.parserHandlers.put("minecraft:long", parserHandlers.get("brigadier:long"));

        // The string type has been split into separate argument types
        this.parserHandlers.put("minecraft:word", wrapper -> wrapper.write(Types.VAR_INT, SINGLE_WORD));
        this.parserHandlers.put("minecraft:quoted_string", wrapper -> wrapper.write(Types.VAR_INT, QUOTABLE_PHRASE));
        this.parserHandlers.put("minecraft:greedy_string", wrapper -> wrapper.write(Types.VAR_INT, GREEDY_PHRASE));

        // Only the minimum tick count was set before
        this.parserHandlers.put("minecraft:time", wrapper -> {
            final byte flags = wrapper.read(Types.BYTE);
            final int min = (flags & MIN_BOUND) != 0 ? wrapper.read(Types.INT) : 0;
            if ((flags & MAX_BOUND) != 0) {
                wrapper.read(Types.INT);
            }
            wrapper.write(Types.INT, min);
        });

        // Older clients always centered the coordinates
        this.parserHandlers.put("minecraft:vec2", wrapper -> wrapper.read(Types.BOOLEAN));
        this.parserHandlers.put("minecraft:vec3", wrapper -> wrapper.read(Types.BOOLEAN));

        // Arguments are now validated in the context the server uses them in
        for (final String validatedArgumentType : new String[]{"loot_table", "loot_predicate", "loot_modifier", "context_float_provider", "context_int_provider", "slot_source"}) {
            this.parserHandlers.put(Key.namespaced(validatedArgumentType), wrapper -> wrapper.read(Types.VAR_INT)); // Context key set
        }
    }

    public void handle26_4(final PacketWrapper wrapper) {
        final int size = wrapper.passthrough(Types.VAR_INT);
        for (int i = 0; i < size; i++) {
            final byte flags = wrapper.passthrough(Types.BYTE);
            final int[] children = wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE);
            if ((flags & 0x08) != 0) {
                wrapper.passthrough(Types.VAR_INT); // Redirect node index
            }

            final byte nodeType = (byte) (flags & 0x03);
            if (nodeType == 1 || nodeType == 2) { // Literal/argument node
                wrapper.passthrough(Types.STRING); // Name
            }

            if (nodeType != 2) {
                continue;
            }

            final int argumentTypeId = wrapper.read(Types.VAR_INT);
            final String argumentType = argumentType(argumentTypeId);
            if (argumentType == null) {
                // Modded servers may send unknown argument types that are ignored by the client
                wrapper.write(Types.VAR_INT, mapInvalidArgumentType(argumentTypeId));
                continue;
            }

            final String newArgumentType = handleArgumentType(argumentType);
            Preconditions.checkNotNull(newArgumentType, "No mapping for argument type %s", argumentType);
            wrapper.write(Types.VAR_INT, mappedArgumentTypeId(newArgumentType));
            if (argumentType.equals(PATTERN_ARGUMENT_TYPE)) {
                // Regex validated strings, greedy strings are only allowed as the last argument
                wrapper.read(Types.STRING); // Pattern
                wrapper.read(Types.TRUSTED_OPTIONAL_TAG); // Error message
                wrapper.write(Types.VAR_INT, children.length == 0 ? GREEDY_PHRASE : SINGLE_WORD);
            } else {
                handleArgument(wrapper, argumentType);
            }

            if ((flags & 0x10) != 0) {
                // Suggestion types are now registry entries with data, literal suggestions are handled by the server instead
                final int suggestionType = wrapper.read(Types.VAR_INT);
                if (suggestionType == CommandRewriter26_4.LITERAL_SUGGESTION) {
                    wrapper.read(Types.STRING_ARRAY); // Literals
                }

                final boolean knownType = suggestionType >= 0 && suggestionType < CommandRewriter26_4.SUGGESTION_TYPES.size() && suggestionType != CommandRewriter26_4.LITERAL_SUGGESTION;
                final String suggestionTypeName = CommandRewriter26_4.SUGGESTION_TYPES.get(knownType ? suggestionType : CommandRewriter26_4.ASK_SERVER_SUGGESTION);
                wrapper.write(Types.STRING, Key.namespaced(suggestionTypeName));
            }
        }

        wrapper.passthrough(Types.VAR_INT); // Root node index
    }
}
