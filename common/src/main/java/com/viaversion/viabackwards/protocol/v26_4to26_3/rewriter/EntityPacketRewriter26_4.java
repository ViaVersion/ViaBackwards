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

import com.viaversion.viabackwards.api.rewriters.EntityRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes26_3;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;

public final class EntityPacketRewriter26_4 extends EntityRewriter<ClientboundPacket26_4, Protocol26_4To26_3> {

    private static final EntityDataTypes26_3 MAPPED_DATA_TYPES = VersionedTypes.V26_3.entityDataTypes;
    private static final int ENTITY_PATHS_SUBSCRIPTION_ID = 5;
    private static final int CANCEL_USE_ITEM_ACTION = 7;

    public EntityPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol, MAPPED_DATA_TYPES.optionalComponentType, MAPPED_DATA_TYPES.booleanType);
    }

    @Override
    public void registerPackets() {
        protocol.appendClientbound(ClientboundPackets26_4.RESPAWN, wrapper -> {
            wrapper.resetReader();

            wrapper.passthrough(Types.VAR_INT); // Dimension
            wrapper.passthrough(Types.STRING); // World

            wrapper.write(Types.LONG, 0L); // Seed
            wrapper.passthrough(Types.VAR_INT); // Gamemode
            wrapper.passthrough(Types.OPTIONAL_VAR_INT); // Previous gamemode
            wrapper.write(Types.BOOLEAN, false); // Debug
        });
        protocol.appendClientbound(ClientboundPackets26_4.LOGIN, wrapper -> {
            wrapper.resetReader();

            wrapper.passthrough(Types.INT); // Entity ID
            wrapper.passthrough(Types.BOOLEAN); // Hardcore
            wrapper.passthrough(Types.STRING_ARRAY); // World List
            wrapper.passthrough(Types.VAR_INT); // Max players
            wrapper.passthrough(Types.VAR_INT); // View distance
            wrapper.passthrough(Types.VAR_INT); // Simulation distance
            wrapper.passthrough(Types.BOOLEAN); // Reduced debug info
            wrapper.passthrough(Types.BOOLEAN); // Show death screen
            wrapper.passthrough(Types.BOOLEAN); // Limited crafting

            wrapper.passthrough(Types.VAR_INT); // Dimension
            wrapper.passthrough(Types.STRING); // World

            wrapper.write(Types.LONG, 0L); // Seed
            wrapper.passthrough(Types.VAR_INT); // Gamemode
            wrapper.passthrough(Types.OPTIONAL_VAR_INT); // Previous gamemode
            wrapper.write(Types.BOOLEAN, false); // Debug
        });

        protocol.registerServerbound(ServerboundPackets26_3.PLAYER_ACTION, wrapper -> {
            final int action = wrapper.read(Types.VAR_INT);
            wrapper.write(Types.VAR_INT, action >= CANCEL_USE_ITEM_ACTION ? action + 1 : action);
        });

        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS, this::handleVecDelta);
        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS_ROT, this::handleVecDelta);
        protocol.registerClientbound(ClientboundPackets26_4.ENTITY_POSITION_SYNC, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT); // Entity ID

            final int pathType = wrapper.passthrough(Types.VAR_INT);
            if (pathType == 1) { // Stepped path
                final int steps = wrapper.passthrough(Types.VAR_INT);
                for (int i = 0; i < steps; i++) {
                    wrapper.passthrough(Types.DOUBLE); // X
                    wrapper.passthrough(Types.DOUBLE); // Y
                    wrapper.passthrough(Types.DOUBLE); // Z
                    wrapper.passthrough(Types.VAR_INT); // Ticks
                }

                wrapper.read(Types.BOOLEAN); // Start immediately
            } else {
                wrapper.passthrough(Types.DOUBLE); // X
                wrapper.passthrough(Types.DOUBLE); // Y
                wrapper.passthrough(Types.DOUBLE); // Z
            }

            wrapper.passthrough(Types.FLOAT); // Y rot
            wrapper.passthrough(Types.FLOAT); // X rot
            final float yHeadRot = wrapper.read(Types.FLOAT);
            wrapper.passthrough(Types.BOOLEAN); // On ground

            // The server doesn't send the head rotation again if it was included here
            final PacketWrapper rotateHead = wrapper.create(ClientboundPackets26_3.ROTATE_HEAD);
            rotateHead.write(Types.VAR_INT, entityId);
            rotateHead.write(Types.BYTE, (byte) Math.floor(yHeadRot * 256F / 360F));
            rotateHead.send(Protocol26_4To26_3.class);
        });

        protocol.registerClientbound(ClientboundPackets26_4.DEBUG_ENTITY_VALUE, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Entity id
            final int subscriptionId = wrapper.passthrough(Types.VAR_INT);
            final boolean hasValue = wrapper.passthrough(Types.BOOLEAN);
            if (!hasValue || subscriptionId != ENTITY_PATHS_SUBSCRIPTION_ID) {
                return;
            }

            // Path
            wrapper.passthrough(Types.BOOLEAN); // Reached
            wrapper.passthrough(Types.INT); // Next node index
            wrapper.passthrough(Types.BLOCK_POSITION1_14); // Target
            passthroughNodes(wrapper); // Nodes
            passthroughNodes(wrapper); // Open set
            passthroughNodes(wrapper); // Closed set
            passthroughNodes(wrapper); // Target nodes

            wrapper.passthrough(Types.FLOAT); // Max node distance
            wrapper.read(Types.VAR_INT); // Stuck countdown
        });
    }

    private void handleVecDelta(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID

        final int flags = wrapper.passthrough(Types.VAR_INT);
        if ((flags >> 1) != 0) {
            wrapper.read(Types.BOOLEAN); // Start immediately
        }
    }

    private void passthroughNodes(final PacketWrapper wrapper) {
        final int size = wrapper.passthrough(Types.VAR_INT);
        for (int i = 0; i < size; i++) {
            wrapper.passthrough(Types.INT); // X
            wrapper.passthrough(Types.INT); // Y
            wrapper.passthrough(Types.INT); // Z
            wrapper.passthrough(Types.FLOAT); // Walked distance
            wrapper.passthrough(Types.FLOAT); // Cost malus
            wrapper.passthrough(Types.BOOLEAN); // Closed
            wrapper.passthrough(Types.VAR_INT); // Path type
            wrapper.passthrough(Types.FLOAT); // F
        }
    }

    @Override
    protected void registerRewrites() {
        dataTypeMapper().register();
        registerEntityDataTypeHandler1_20_3(
            MAPPED_DATA_TYPES.itemType,
            MAPPED_DATA_TYPES.blockStateType,
            MAPPED_DATA_TYPES.optionalBlockStateType,
            MAPPED_DATA_TYPES.particleType,
            MAPPED_DATA_TYPES.particlesType,
            MAPPED_DATA_TYPES.componentType,
            MAPPED_DATA_TYPES.optionalComponentType
        );

        filter().type(EntityTypes26_4.ZOMBIE).removeIndex(19); // Frotsbite conversion
    }

    @Override
    public EntityType typeFromId(final int type) {
        return EntityTypes26_4.getTypeFromId(type);
    }
}
