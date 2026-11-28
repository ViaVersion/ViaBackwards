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

package com.viaversion.viabackwards.protocol.v1_11_1to1_11.rewriter;

import com.viaversion.viabackwards.api.rewriters.LegacyEntityRewriter;
import com.viaversion.viabackwards.protocol.v1_11_1to1_11.Protocol1_11_1To1_11;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes1_11;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_9_1to1_9_3.packet.ClientboundPackets1_9_3;

public class EntityPacketRewriter1_11_1 extends LegacyEntityRewriter<ClientboundPackets1_9_3, Protocol1_11_1To1_11> {

    public EntityPacketRewriter1_11_1(Protocol1_11_1To1_11 protocol) {
        super(protocol);
    }

    @Override
    protected void registerPackets() {
        registerLegacyAddEntity(ClientboundPackets1_9_3.ADD_ENTITY);
        protocol.appendClientbound(ClientboundPackets1_9_3.ADD_ENTITY, objectTrackerHandler());
        protocol.appendClientbound(ClientboundPackets1_9_3.ADD_ENTITY, getObjectRewriter(EntityTypes1_11.ObjectType::findById));

        registerTracker(ClientboundPackets1_9_3.ADD_EXPERIENCE_ORB, EntityTypes1_11.EntityType.EXPERIENCE_ORB);
        registerTracker(ClientboundPackets1_9_3.ADD_GLOBAL_ENTITY, EntityTypes1_11.EntityType.LIGHTNING_BOLT);

        registerLegacyAddMob(ClientboundPackets1_9_3.ADD_MOB, Types.ENTITY_DATA_LIST1_9, Types.ENTITY_DATA_LIST1_9);
        protocol.appendClientbound(ClientboundPackets1_9_3.ADD_MOB, getTrackerHandler());
        protocol.appendClientbound(ClientboundPackets1_9_3.ADD_MOB, getMobSpawnRewriter1_11(Types.ENTITY_DATA_LIST1_9));

        registerTracker(ClientboundPackets1_9_3.ADD_PAINTING, EntityTypes1_11.EntityType.PAINTING);
        registerJoinGame(ClientboundPackets1_9_3.LOGIN, EntityTypes1_11.EntityType.PLAYER);
        registerRespawn(ClientboundPackets1_9_3.RESPAWN);

        registerLegacyAddPlayer(ClientboundPackets1_9_3.ADD_PLAYER, Types.ENTITY_DATA_LIST1_9, Types.ENTITY_DATA_LIST1_9);
        protocol.appendClientbound(ClientboundPackets1_9_3.ADD_PLAYER, trackerAndRewriterHandler(Types.ENTITY_DATA_LIST1_9, EntityTypes1_11.EntityType.PLAYER));

        registerRemoveEntities(ClientboundPackets1_9_3.REMOVE_ENTITIES);
        registerSetEntityData(ClientboundPackets1_9_3.SET_ENTITY_DATA, Types.ENTITY_DATA_LIST1_9);
    }

    @Override
    protected void registerRewrites() {
        // Handle non-existing firework entity data (index 7 entity id for boosting)
        filter().type(EntityTypes1_11.EntityType.FIREWORK_ROCKET).cancel(7);

        // Handle non-existing pig entity data (index 14 - boost time)
        filter().type(EntityTypes1_11.EntityType.PIG).cancel(14);
    }

    @Override
    public EntityType typeFromId(int typeId) {
        return EntityTypes1_11.EntityType.findById(typeId);
    }

    @Override
    public EntityType objectTypeFromId(int typeId, int data) {
        return EntityTypes1_11.ObjectType.getEntityType(typeId, data);
    }
}
