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
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.data.Mappings;
import com.viaversion.viaversion.api.minecraft.GameMode;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes26_3;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;

public final class EntityPacketRewriter26_4 extends EntityRewriter<ClientboundPacket26_4, Protocol26_4To26_3> {

    private static final EntityDataTypes26_3 MAPPED_DATA_TYPES = VersionedTypes.V26_3.entityDataTypes;
    private static final int CANCEL_USE_ITEM_ACTION = 7;

    public EntityPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol, MAPPED_DATA_TYPES.optionalComponentType, MAPPED_DATA_TYPES.booleanType);
    }

    @Override
    public void registerPackets() {
        protocol.replaceClientbound(ClientboundPackets26_4.LOGIN, wrapper -> {
            final int entityId = wrapper.passthrough(Types.INT);
            wrapper.passthrough(Types.BOOLEAN); // Hardcore
            wrapper.passthrough(Types.STRING_ARRAY); // World List
            wrapper.passthrough(Types.VAR_INT); // Max players
            wrapper.passthrough(Types.VAR_INT); // View distance
            wrapper.passthrough(Types.VAR_INT); // Simulation distance
            wrapper.passthrough(Types.BOOLEAN); // Reduced debug info
            wrapper.passthrough(Types.BOOLEAN); // Show death screen
            wrapper.passthrough(Types.BOOLEAN); // Limited crafting

            handleCommonPlayerSpawnInfo(wrapper);
            trackPlayer(wrapper.user(), entityId);

            // Replay any commands packet that was buffered during Configuration phase
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            final PacketWrapper queuedCommands = storables.takeQueuedCommandsPacket();
            if (queuedCommands != null) {
                queuedCommands.scheduleSend(Protocol26_4To26_3.class);
            }
        });

        protocol.replaceClientbound(ClientboundPackets26_4.RESPAWN, this::handleCommonPlayerSpawnInfo);

        protocol.registerClientbound(ClientboundPackets26_4.ENTITY_POSITION_SYNC, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Entity ID
            final int pathType = wrapper.passthrough(Types.VAR_INT);
            if (pathType == 0) { // Linear
                wrapper.passthrough(Types.DOUBLE); // X
                wrapper.passthrough(Types.DOUBLE); // Y
                wrapper.passthrough(Types.DOUBLE); // Z
            } else if (pathType == 1) { // Stepped
                final int stepCount = wrapper.passthrough(Types.VAR_INT);
                for (int i = 0; i < stepCount; i++) {
                    wrapper.passthrough(Types.DOUBLE); // X
                    wrapper.passthrough(Types.DOUBLE); // Y
                    wrapper.passthrough(Types.DOUBLE); // Z
                    wrapper.passthrough(Types.VAR_INT); // Tick offset
                }
                wrapper.read(Types.BOOLEAN); // Strip startImmediately (after steps)
            }

            wrapper.passthrough(Types.FLOAT); // Y rot
            wrapper.passthrough(Types.FLOAT); // X rot
            wrapper.read(Types.FLOAT); // Strip Y head rot
            wrapper.passthrough(Types.BOOLEAN); // On ground
        });

        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS, this::handleMoveEntity);
        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS_ROT, this::handleMoveEntity);

        protocol.registerClientbound(ClientboundPackets26_4.UPDATE_MOB_EFFECT, this::handleMobEffectPacket);
        protocol.registerClientbound(ClientboundPackets26_4.REMOVE_MOB_EFFECT, this::handleMobEffectPacket);

        protocol.registerServerbound(ServerboundPackets26_3.PLAYER_ACTION, wrapper -> {
            final int action = wrapper.read(Types.VAR_INT);
            wrapper.write(Types.VAR_INT, action >= CANCEL_USE_ITEM_ACTION ? action + 1 : action);
        });
    }

    private void handleCommonPlayerSpawnInfo(final PacketWrapper wrapper) {
        final int dimensionId = wrapper.passthrough(Types.VAR_INT);
        final String world = wrapper.passthrough(Types.STRING);
        trackWorldDataByKey1_20_5(wrapper.user(), dimensionId, world);

        wrapper.write(Types.LONG, 0L); // Restore hashed seed
        final int gamemode = wrapper.passthrough(Types.VAR_INT);
        tracker(wrapper.user()).setInstaBuild(gamemode == GameMode.CREATIVE.id());
        wrapper.passthrough(Types.OPTIONAL_VAR_INT); // Previous gamemode
        wrapper.write(Types.BOOLEAN, false); // Restore isDebug
    }

    private void handleMoveEntity(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID
        final int properties = wrapper.passthrough(Types.VAR_INT);
        if ((properties >>> 1) > 0) {
            wrapper.read(Types.BOOLEAN); // Strip startImmediately (before steps)
        }
    }

    private void handleMobEffectPacket(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID
        final int effectId = wrapper.read(Types.VAR_INT);
        final Mappings mobEffectMappings = protocol.getMappingData().getMobEffectMappings();
        final int mappedId = mobEffectMappings != null ? mobEffectMappings.getNewId(effectId) : effectId;
        if (mappedId == -1) {
            wrapper.cancel();
            return;
        }
        wrapper.write(Types.VAR_INT, mappedId);
    }

    @Override
    protected void registerRewrites() {
        dataTypeMapper().register();
        registerEntityDataTypeHandler(
            MAPPED_DATA_TYPES.itemType,
            MAPPED_DATA_TYPES.blockStateType,
            MAPPED_DATA_TYPES.optionalBlockStateType,
            MAPPED_DATA_TYPES.particleType,
            MAPPED_DATA_TYPES.particlesType,
            MAPPED_DATA_TYPES.componentType,
            MAPPED_DATA_TYPES.optionalComponentType
        );

        // Zombie added DATA_FROSTBITE_CONVERSION_ID at index 19, shifting ZombieVillager 20..22 -> 19..21
        filter().type(EntityTypes26_4.ZOMBIE).removeIndex(19);
    }

    @Override
    public void onMappingDataLoaded() {
        super.onMappingDataLoaded();
        mapEntityTypeWithData(EntityTypes26_4.FROSTBITE, EntityTypes26_4.ZOMBIE).tagName();
        mapEntityTypeWithData(EntityTypes26_4.ICE_BALL, EntityTypes26_4.SNOWBALL);
    }

    @Override
    public EntityType typeFromId(final int type) {
        return EntityTypes26_4.getTypeFromId(type);
    }
}
