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
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.Vector3d;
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
import java.util.Arrays;

public final class EntityPacketRewriter26_4 extends EntityRewriter<ClientboundPacket26_4, Protocol26_4To26_3> {

    private static final EntityDataTypes26_3 MAPPED_DATA_TYPES = VersionedTypes.V26_3.entityDataTypes;
    private static final int STEPPED_POSITION_PATH = 1;
    private static final int CANCEL_USE_ITEM_ACTION = 7;
    private static final int ENTITY_PATHS_DEBUG_SUBSCRIPTION = 5;
    private static final int FREEZING_EFFECT = 40;
    private static final int SOUND_ICICLE_LAND = 1055;
    private static final int SOUND_ZOMBIE_TO_FROSTBITE = 1056;
    private static final int SOUND_FROSTBITE_TO_ZOMBIE = 1057;
    private static final int SOUND_DROWNED_TO_ZOMBIE = 1058;
    private static final int SOUND_HUSK_TO_ZOMBIE = 1041;
    private static final int SOUND_POINTED_DRIPSTONE_LAND = 1045;
    private static final int SOUND_SKELETON_TO_STRAY = 1048;

    public EntityPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol, MAPPED_DATA_TYPES.optionalComponentType, MAPPED_DATA_TYPES.booleanType);
    }

    @Override
    public void registerPackets() {
        protocol.appendClientbound(ClientboundPackets26_4.LOGIN, wrapper -> {
            wrapper.rewindReader(1); // Game mode
            handleSpawnInfo(wrapper);
        });
        protocol.appendClientbound(ClientboundPackets26_4.RESPAWN, wrapper -> {
            wrapper.rewindReader(1); // Game mode
            handleSpawnInfo(wrapper);
        });

        protocol.registerClientbound(ClientboundPackets26_4.ADD_ENTITY_MOTION, ClientboundPackets26_3.EXPLODE, wrapper -> {
            final int entityId = wrapper.read(Types.VAR_INT);
            final Vector3d impulse = wrapper.read(Types.MOVEMENT_VECTOR);
            final EntityTracker tracker = tracker(wrapper.user());
            if (!tracker.hasClientEntityId() || entityId != tracker.clientEntityId()) {
                // Only vehicles controlled by the player, which didn't receive explosion knockback before
                wrapper.cancel();
                return;
            }

            // Explosions are the only way to add to the player's velocity
            wrapper.write(Types.DOUBLE, 0D); // Center x
            wrapper.write(Types.DOUBLE, 20_000D); // Center y
            wrapper.write(Types.DOUBLE, 0D); // Center z
            wrapper.write(Types.FLOAT, 0F); // Radius
            wrapper.write(Types.INT, 0); // Block count
            wrapper.write(Types.BOOLEAN, true); // Player knockback
            wrapper.write(Types.DOUBLE, impulse.x());
            wrapper.write(Types.DOUBLE, impulse.y());
            wrapper.write(Types.DOUBLE, impulse.z());
            wrapper.write(protocol.getParticleRewriter().mappedParticleType(), protocol.invisibleParticle());
            wrapper.write(Types.SOUND_EVENT, Protocol26_4To26_3.EMPTY_SOUND);
            wrapper.write(Types.VAR_INT, 0); // Block particles
            wrapper.write(Types.BOOLEAN, false); // Play sound
        });

        protocol.registerClientbound(ClientboundPackets26_4.ENTITY_POSITION_SYNC, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT);
            final int pathType = wrapper.passthrough(Types.VAR_INT);
            if (pathType == STEPPED_POSITION_PATH) {
                final int steps = wrapper.passthrough(Types.VAR_INT);
                for (int i = 0; i < steps; i++) {
                    wrapper.passthrough(Types.DOUBLE); // X
                    wrapper.passthrough(Types.DOUBLE); // Y
                    wrapper.passthrough(Types.DOUBLE); // Z
                    wrapper.passthrough(Types.VAR_INT); // Tick offset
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

            // The head rotation is no longer sent separately after syncing the position
            final PacketWrapper rotateHead = wrapper.create(ClientboundPackets26_3.ROTATE_HEAD);
            rotateHead.write(Types.VAR_INT, entityId);
            rotateHead.write(Types.BYTE, (byte) Math.floor(yHeadRot * 256F / 360F));
            rotateHead.scheduleSend(Protocol26_4To26_3.class);
        });

        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS, this::handleMovementSteps);
        protocol.registerClientbound(ClientboundPackets26_4.MOVE_ENTITY_POS_ROT, this::handleMovementSteps);

        protocol.registerClientbound(ClientboundPackets26_4.UPDATE_MOB_EFFECT, this::handleMobEffect);
        protocol.registerClientbound(ClientboundPackets26_4.REMOVE_MOB_EFFECT, this::handleMobEffect);

        protocol.appendClientbound(ClientboundPackets26_4.LEVEL_EVENT, wrapper -> {
            final int event = wrapper.get(Types.INT, 0);
            final int mappedEvent = switch (event) {
                case SOUND_ICICLE_LAND -> SOUND_POINTED_DRIPSTONE_LAND;
                case SOUND_ZOMBIE_TO_FROSTBITE, SOUND_FROSTBITE_TO_ZOMBIE -> SOUND_SKELETON_TO_STRAY;
                case SOUND_DROWNED_TO_ZOMBIE -> SOUND_HUSK_TO_ZOMBIE;
                default -> event;
            };
            wrapper.set(Types.INT, 0, mappedEvent);
        });

        protocol.registerServerbound(ServerboundPackets26_3.PLAYER_ACTION, wrapper -> {
            final int action = wrapper.read(Types.VAR_INT);
            wrapper.write(Types.VAR_INT, action >= CANCEL_USE_ITEM_ACTION ? action + 1 : action);
        });

        protocol.registerServerbound(ServerboundPackets26_3.DEBUG_SUBSCRIPTION_REQUEST, wrapper -> {
            // Entity path debug values have an additional field, don't let the server send them
            final int[] subscriptions = wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE);
            wrapper.write(Types.VAR_INT_ARRAY_PRIMITIVE, Arrays.stream(subscriptions).filter(id -> id != ENTITY_PATHS_DEBUG_SUBSCRIPTION).toArray());
        });
    }

    private void handleSpawnInfo(final PacketWrapper wrapper) {
        // Biomes are now resolved per block on the server, so the client no longer needs the seed for biome zooming
        wrapper.write(Types.LONG, 0L); // Seed
        wrapper.passthrough(Types.VAR_INT); // Game mode
        wrapper.passthrough(Types.OPTIONAL_VAR_INT); // Previous game mode
        wrapper.write(Types.BOOLEAN, false); // Debug
    }

    private void handleMovementSteps(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID
        final int properties = wrapper.passthrough(Types.VAR_INT);
        final int steps = properties >>> 1;
        if (steps > 0) {
            wrapper.read(Types.BOOLEAN); // Start immediately
        }
    }

    private void handleMobEffect(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID
        final int effectId = wrapper.passthrough(Types.VAR_INT);
        if (effectId == FREEZING_EFFECT) {
            wrapper.cancel();
        }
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

        // Frostbite conversion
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
