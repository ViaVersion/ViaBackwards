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
package com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.rewriter;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.EntityRewriter;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.Protocol1_21_9To1_21_7;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage.MannequinData;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage.MannequinTeamStorage;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage.MannequinTeamStorage.TeamSettings;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage.PlayerRotationStorage;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage.ProtocolStorables1_21_9;
import com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.tracker.EntityTracker1_21_9;
import com.viaversion.viabackwards.utils.VelocityUtil;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.TrackedEntity;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.GameProfile;
import com.viaversion.viaversion.api.minecraft.GlobalBlockPosition;
import com.viaversion.viaversion.api.minecraft.ResolvableProfile;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes1_21_6;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes1_21_9;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes1_21_5;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v1_21_5to1_21_6.packet.ClientboundPackets1_21_6;
import com.viaversion.viaversion.protocols.v1_21_5to1_21_6.packet.ServerboundPackets1_21_6;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ClientboundPacket1_21_9;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ClientboundPackets1_21_9;
import com.viaversion.viaversion.rewriter.entitydata.EntityDataHandler;
import com.viaversion.viaversion.util.ChatColorUtil;
import com.viaversion.viaversion.util.Copyable;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class EntityPacketRewriter1_21_9 extends EntityRewriter<ClientboundPacket1_21_9, Protocol1_21_9To1_21_7> {

    public EntityPacketRewriter1_21_9(final Protocol1_21_9To1_21_7 protocol) {
        super(protocol, VersionedTypes.V1_21_9.entityDataTypes.optionalComponentType, VersionedTypes.V1_21_9.entityDataTypes.booleanType);
    }

    @Override
    public void registerPackets() {
        protocol.replaceClientbound(ClientboundPackets1_21_9.ADD_ENTITY, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT);
            final UUID uuid = wrapper.passthrough(Types.UUID);
            final int entityTypeId = wrapper.passthrough(Types.VAR_INT);

            final double x = wrapper.passthrough(Types.DOUBLE);
            final double y = wrapper.passthrough(Types.DOUBLE);
            final double z = wrapper.passthrough(Types.DOUBLE);

            final Vector3d movement = wrapper.read(Types.LOW_PRECISION_VECTOR);

            final byte pitch = wrapper.passthrough(Types.BYTE);
            final byte yaw = wrapper.passthrough(Types.BYTE);
            final byte headYaw = wrapper.passthrough(Types.BYTE);

            final int data = wrapper.passthrough(Types.VAR_INT);
            final TrackedEntity entity = trackAndRewrite(wrapper, entityTypeId, entityId);
            if (entity.entityType() == EntityTypes1_21_9.FALLING_BLOCK) {
                final int mappedBlockStateId = protocol.getMappingData().getNewBlockStateId(data);
                wrapper.set(Types.VAR_INT, 2, mappedBlockStateId);
            }

            writeMovementShorts(wrapper, movement);

            if (EntityTypes1_21_9.getTypeFromId(entityTypeId) == EntityTypes1_21_9.MANNEQUIN) {
                final String name = randomHackyEmptyName();
                final MannequinData mannequinData = new MannequinData(uuid, name);
                final TrackedEntity trackedEntity = tracker(wrapper.user()).entity(entityId);

                trackedEntity.put(mannequinData);
                final ProtocolStorables1_21_9 storables = wrapper.user().storables(protocol);
                storables.mannequinTeamStorage().addMannequin(mannequinData);
                sendInitialPlayerInfoUpdate(wrapper.user(), mannequinData, new GameProfile.Property[0]);

                mannequinData.setPosition(x, y, z);
                mannequinData.setRotation(yaw, pitch);
                mannequinData.setHeadYaw(headYaw);
            }
        });

        // Track movement
        protocol.registerClientbound(ClientboundPackets1_21_9.TELEPORT_ENTITY, this::trackMannequinTeleport);
        protocol.registerClientbound(ClientboundPackets1_21_9.ENTITY_POSITION_SYNC, this::trackMannequinTeleport);
        protocol.registerClientbound(ClientboundPackets1_21_9.MOVE_ENTITY_POS, wrapper -> storeMovementMannequinData(wrapper, true, false));
        protocol.registerClientbound(ClientboundPackets1_21_9.MOVE_ENTITY_POS_ROT, wrapper -> storeMovementMannequinData(wrapper, true, true));
        protocol.registerClientbound(ClientboundPackets1_21_9.MOVE_ENTITY_ROT, wrapper -> storeMovementMannequinData(wrapper, false, true));
        protocol.registerClientbound(ClientboundPackets1_21_9.ROTATE_HEAD, wrapper -> {
            final int vehicleId = wrapper.passthrough(Types.VAR_INT);
            final byte headRotation = wrapper.passthrough(Types.BYTE);

            final EntityTracker1_21_9 tracker = tracker(wrapper.user());
            final TrackedEntity trackedEntity = tracker.entity(vehicleId);
            if (trackedEntity != null) {
                final MannequinData data = trackedEntity.get(MannequinData.class);
                if (data != null) {
                    data.setHeadYaw(headRotation);
                }
            }
        });

        // Track passengers
        protocol.registerClientbound(ClientboundPackets1_21_9.SET_PASSENGERS, wrapper -> {
            final int vehicleId = wrapper.passthrough(Types.VAR_INT);
            final int[] passengerIds = wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE);

            final EntityTracker1_21_9 tracker = tracker(wrapper.user());
            final TrackedEntity trackedEntity = tracker.entity(vehicleId);
            if (trackedEntity != null) {
                final MannequinData data = trackedEntity.get(MannequinData.class);
                if (data != null) {
                    data.setPassengers(passengerIds);
                }
            }
        });

        // Track items
        protocol.replaceClientbound(ClientboundPackets1_21_9.SET_EQUIPMENT, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT);

            final TrackedEntity trackedEntity = tracker(wrapper.user()).entity(entityId);
            final MannequinData mannequinData = trackedEntity != null ? trackedEntity.get(MannequinData.class) : null;

            byte slot;
            do {
                slot = wrapper.passthrough(Types.BYTE);

                final Item item = protocol.getItemRewriter().handleItemToClient(wrapper.user(), wrapper.read(protocol.getItemRewriter().itemType()));
                wrapper.write(protocol.getItemRewriter().mappedItemType(), item);
                if (mannequinData != null) {
                    mannequinData.setEquipment((byte) (slot & 0x7F), item);
                }
            } while (slot < 0);
        });

        protocol.appendClientbound(ClientboundPackets1_21_9.SET_PLAYER_TEAM, wrapper -> {
            final String team = wrapper.get(Types.STRING, 0);
            final byte action = wrapper.get(Types.BYTE, 0);
            final ProtocolStorables1_21_9 storables = wrapper.user().storables(protocol);
            final MannequinTeamStorage storage = storables.mannequinTeamStorage();
            if (action == 0 || action == 2) {
                storage.updateTeam(team, new TeamSettings(
                    wrapper.get(Types.BYTE, 1),
                    wrapper.get(Types.VAR_INT, 0),
                    wrapper.get(Types.VAR_INT, 1),
                    wrapper.get(Types.VAR_INT, 2),
                    wrapper.get(Types.TRUSTED_TAG, 1).copy(),
                    wrapper.get(Types.TRUSTED_TAG, 2).copy()
                ));
            }

            final List<MannequinData> changedMannequins = switch (action) {
                case 0 -> {
                    storage.addEntries(team, wrapper.passthrough(Types.STRING_ARRAY));
                    yield storage.mannequinsIn(team);
                }
                case 1 -> storage.removeTeam(team);
                case 2 -> storage.mannequinsIn(team);
                case 3 -> storage.addEntries(team, wrapper.passthrough(Types.STRING_ARRAY));
                case 4 -> storage.removeEntries(team, wrapper.passthrough(Types.STRING_ARRAY));
                default -> List.of();
            };
            for (final MannequinData mannequinData : changedMannequins) {
                sendMannequinTeam(wrapper.user(), mannequinData);
            }
        });

        // Back to more non-mannequin things
        protocol.registerClientbound(ClientboundPackets1_21_9.SET_ENTITY_MOTION, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Entity ID
            writeMovementShorts(wrapper, wrapper.read(Types.LOW_PRECISION_VECTOR));
        });

        protocol.registerClientbound(ClientboundPackets1_21_9.PLAYER_ROTATION, wrapper -> {
            final ProtocolStorables1_21_9 storables = wrapper.user().storables(protocol);
            final PlayerRotationStorage storage = storables.playerRotationStorage();

            float yRot = wrapper.read(Types.FLOAT);
            if (wrapper.read(Types.BOOLEAN)) {
                yRot = storage.yaw() + yRot;
            }

            float xRot = wrapper.read(Types.FLOAT);
            if (wrapper.read(Types.BOOLEAN)) {
                xRot = storage.pitch() + xRot;
            }

            wrapper.write(Types.FLOAT, yRot);
            wrapper.write(Types.FLOAT, xRot);
            storage.setRotation(yRot, xRot); // Update after having used its previous data
        });

        protocol.registerClientbound(ClientboundPackets1_21_9.SET_DEFAULT_SPAWN_POSITION, wrapper -> {
            final GlobalBlockPosition pos = wrapper.read(Types.GLOBAL_POSITION);
            wrapper.write(Types.BLOCK_POSITION1_14, new BlockPosition(pos.x(), pos.y(), pos.z()));
            wrapper.passthrough(Types.FLOAT); // Yaw
            wrapper.read(Types.FLOAT); // Pitch
        });

        protocol.registerServerbound(ServerboundPackets1_21_6.MOVE_PLAYER_POS_ROT, wrapper -> {
            wrapper.passthrough(Types.DOUBLE); // X
            wrapper.passthrough(Types.DOUBLE); // Y
            wrapper.passthrough(Types.DOUBLE); // Z

            storePlayerRotation(wrapper);
        });

        protocol.registerServerbound(ServerboundPackets1_21_6.MOVE_PLAYER_ROT, this::storePlayerRotation);
    }

    private void trackMannequinTeleport(final PacketWrapper wrapper) {
        final int entityId = wrapper.passthrough(Types.VAR_INT);
        final EntityTracker1_21_9 tracker = tracker(wrapper.user());
        final TrackedEntity trackedEntity = tracker.entity(entityId);
        if (trackedEntity == null) {
            return;
        }

        final MannequinData mannequinData = trackedEntity.get(MannequinData.class);
        if (mannequinData == null) {
            return;
        }

        final double x = wrapper.passthrough(Types.DOUBLE);
        final double y = wrapper.passthrough(Types.DOUBLE);
        final double z = wrapper.passthrough(Types.DOUBLE);

        wrapper.passthrough(Types.DOUBLE); // Delta movement X
        wrapper.passthrough(Types.DOUBLE); // Delta movement Y
        wrapper.passthrough(Types.DOUBLE); // Delta movement Z

        final byte yaw = (byte) Math.floor(wrapper.passthrough(Types.FLOAT) * 256F / 360F);
        final byte pitch = (byte) Math.floor(wrapper.passthrough(Types.FLOAT) * 256F / 360F);

        mannequinData.setPosition(x, y, z);
        mannequinData.setRotation(yaw, pitch);
    }

    private void storeMovementMannequinData(final PacketWrapper wrapper, final boolean position, final boolean rotation) {
        final int entityId = wrapper.passthrough(Types.VAR_INT);

        final TrackedEntity trackedEntity = tracker(wrapper.user()).entity(entityId);
        if (trackedEntity == null) {
            return;
        }

        final MannequinData mannequinData = trackedEntity.get(MannequinData.class);
        if (mannequinData == null) {
            return;
        }

        if (position) {
            final double deltaX = wrapper.passthrough(Types.SHORT) / 4096.0;
            final double deltaY = wrapper.passthrough(Types.SHORT) / 4096.0;
            final double deltaZ = wrapper.passthrough(Types.SHORT) / 4096.0;
            mannequinData.setPosition(mannequinData.x() + deltaX, mannequinData.y() + deltaY, mannequinData.z() + deltaZ);
        }

        if (rotation) {
            final byte yaw = wrapper.passthrough(Types.BYTE);
            final byte pitch = wrapper.passthrough(Types.BYTE);
            mannequinData.setRotation(yaw, pitch);
        }
    }

    private void sendInitialPlayerInfoUpdate(final UserConnection connection, final MannequinData mannequinData, final GameProfile.Property[] properties) {
        final PacketWrapper playerInfo = PacketWrapper.create(ClientboundPackets1_21_6.PLAYER_INFO_UPDATE, connection);

        final BitSet actions = new BitSet(8);
        for (int i = 0; i < 8; i++) {
            actions.set(i);
        }
        playerInfo.write(Types.PROFILE_ACTIONS_ENUM1_21_4, actions);
        playerInfo.write(Types.VAR_INT, 1); // One entry
        playerInfo.write(Types.UUID, mannequinData.uuid());
        playerInfo.write(Types.STRING, mannequinData.name());
        playerInfo.write(Types.PROFILE_PROPERTY_ARRAY, properties);
        playerInfo.write(Types.BOOLEAN, false); // Session info
        playerInfo.write(Types.VAR_INT, 0); // Gamemode
        playerInfo.write(Types.BOOLEAN, false); // Listed
        playerInfo.write(Types.VAR_INT, 0); // Latency
        playerInfo.write(Types.TRUSTED_OPTIONAL_TAG, null);
        playerInfo.write(Types.VAR_INT, 1000); // List order
        playerInfo.write(Types.BOOLEAN, true); // Show hat
        playerInfo.send(Protocol1_21_9To1_21_7.class);

        sendMannequinTeam(connection, mannequinData);
    }

    private void sendPlayerInfoDisplayNameUpdate(final UserConnection connection, final MannequinData mannequinData, @Nullable final Tag displayName) {
        final PacketWrapper playerInfo = PacketWrapper.create(ClientboundPackets1_21_6.PLAYER_INFO_UPDATE, connection);
        final BitSet actions = new BitSet(8);
        actions.set(5);
        playerInfo.write(Types.PROFILE_ACTIONS_ENUM1_21_4, actions);
        playerInfo.write(Types.VAR_INT, 1);
        playerInfo.write(Types.UUID, mannequinData.uuid());
        playerInfo.write(Types.TRUSTED_OPTIONAL_TAG, displayName);
        playerInfo.send(Protocol1_21_9To1_21_7.class);

        sendMannequinTeam(connection, mannequinData);
    }

    private void sendMannequinTeam(final UserConnection connection, final MannequinData mannequinData) {
        // Keep mannequins in individual teams with the display name sent as part of the prefix.
        // If the server already put it into a team, copy over that team's data
        final ProtocolStorables1_21_9 storables = connection.storables(protocol);
        final TeamSettings settings = storables.mannequinTeamStorage().settings(mannequinData);
        // Clients before 1.19.3 always show the entry in the tab list, so only use the fallback name if it is visible
        final Tag name = mannequinData.displayName() != null ? mannequinData.displayName() : new StringTag(mannequinData.customNameVisible() ? "Mannequin" : "");

        final PacketWrapper addTeam = PacketWrapper.create(ClientboundPackets1_21_6.SET_PLAYER_TEAM, connection);
        addTeam.write(Types.STRING, mannequinData.name());
        addTeam.write(Types.BYTE, mannequinData.hasTeam() ? (byte) 2 : 0); // Mode
        addTeam.write(Types.TRUSTED_TAG, name.copy()); // Display Name
        addTeam.write(Types.BYTE, settings.flags());
        addTeam.write(Types.VAR_INT, mannequinData.customNameVisible() ? settings.nametagVisibility() : 1); // Nametag visibility, 1 = never
        addTeam.write(Types.VAR_INT, settings.collisionRule());
        addTeam.write(Types.VAR_INT, settings.color());
        addTeam.write(Types.TRUSTED_TAG, joinComponents(settings.prefix(), name)); // Prefix
        addTeam.write(Types.TRUSTED_TAG, settings.suffix().copy()); // Suffix
        if (!mannequinData.hasTeam()) {
            addTeam.write(Types.STRING_ARRAY, new String[]{mannequinData.name()});
            mannequinData.setHasTeam(true);
        }
        addTeam.send(Protocol1_21_9To1_21_7.class);
    }

    private Tag joinComponents(final Tag first, final Tag second) {
        // Use an empty parent so the style of the first component isn't inherited by the second
        final CompoundTag joined = new CompoundTag();
        joined.putString("text", "");
        joined.put("extra", ListTag.of(List.of(first.copy(), second.copy())));
        return joined;
    }

    private String randomHackyEmptyName() {
        final StringBuilder builder = new StringBuilder();
        // Player names cannot be updated after the initial add without fully respawning them;
        // Stack random color codes to appear as an empty name, later filled with a team prefix
        for (int i = 0; i < 7; i++) {
            final int random = ThreadLocalRandom.current().nextInt(ChatColorUtil.ALL_CODES.length());
            builder.append('§').append(ChatColorUtil.ALL_CODES.charAt(random));
        }
        builder.append("§r");
        return builder.toString();
    }

    private void writeMovementShorts(final PacketWrapper wrapper, final Vector3d movement) {
        wrapper.write(Types.SHORT, VelocityUtil.toLegacyVelocity(movement.x()));
        wrapper.write(Types.SHORT, VelocityUtil.toLegacyVelocity(movement.y()));
        wrapper.write(Types.SHORT, VelocityUtil.toLegacyVelocity(movement.z()));
    }

    private void storePlayerRotation(final PacketWrapper wrapper) {
        final float yaw = wrapper.passthrough(Types.FLOAT);
        final float pitch = wrapper.passthrough(Types.FLOAT);

        final ProtocolStorables1_21_9 storables = wrapper.user().storables(protocol);
        storables.playerRotationStorage().setRotation(yaw, pitch);
    }

    @Override
    protected void registerRewrites() {
        final EntityDataTypes1_21_5 entityDataTypes = protocol.mappedTypes().entityDataTypes();
        dataTypeMapper()
            .added(entityDataTypes.compoundTagType)
            .removed(VersionedTypes.V1_21_9.entityDataTypes.copperGolemState)
            .removed(VersionedTypes.V1_21_9.entityDataTypes.weatheringCopperState)
            .removed(VersionedTypes.V1_21_9.entityDataTypes.mannequinProfileType)
            .register();

        registerEntityDataTypeHandler(
            entityDataTypes.itemType,
            entityDataTypes.blockStateType,
            entityDataTypes.optionalBlockStateType,
            entityDataTypes.particleType,
            entityDataTypes.particlesType,
            entityDataTypes.componentType,
            entityDataTypes.optionalComponentType
        );

        filter().type(EntityTypes1_21_9.COPPER_GOLEM).cancel(16); // Weather state
        filter().type(EntityTypes1_21_9.COPPER_GOLEM).cancel(17); // Golem state

        final EntityDataHandler shoulderDataHandler = (event, data) -> {
            final CompoundTag entityTag = new CompoundTag();
            final Integer value = data.value();
            if (value != null) {
                entityTag.putString("id", "parrot");
                entityTag.putInt("Variant", value);
            }
            data.setTypeAndValue(protocol.mappedTypes().entityDataTypes.compoundTagType, entityTag);
        };
        filter().type(EntityTypes1_21_9.PLAYER).index(19).handler(shoulderDataHandler);
        filter().type(EntityTypes1_21_9.PLAYER).index(20).handler(shoulderDataHandler);
        filter().type(EntityTypes1_21_9.PLAYER).handler((event, data) -> {
            if (event.index() == 15) {
                event.setIndex(18);
            } else if (event.index() == 16) {
                event.setIndex(17);
            } else if (event.index() == 17 || event.index() == 18) {
                event.setIndex(event.index() - 2); // Move hearts and score back down
            }
        });

        filter().type(EntityTypes1_21_9.MANNEQUIN).handler((event, data) -> {
            if (event.index() == 2) { // Display name
                final Tag displayName = data.value();
                final MannequinData mannequinData = event.trackedEntity().get(MannequinData.class);
                mannequinData.setDisplayName(displayName != null ? displayName.copy() : null);
                sendPlayerInfoDisplayNameUpdate(event.user(), mannequinData, displayName);
            } else if (event.index() == 3) { // Display name visibility
                final MannequinData mannequinData = event.trackedEntity().get(MannequinData.class);
                mannequinData.setCustomNameVisible(data.value());
                sendMannequinTeam(event.user(), mannequinData);
            } else if (event.index() == 17) { // Profile
                ProtocolStorables1_21_9 storables = event.user().storables(protocol);
                final boolean isBundling = storables.bundleStateTracker().isBundling();
                if (!isBundling) {
                    final PacketWrapper bundleStart = PacketWrapper.create(ClientboundPackets1_21_6.BUNDLE_DELIMITER, event.user());
                    bundleStart.send(Protocol1_21_9To1_21_7.class);
                }

                final ResolvableProfile profile = data.value();
                final MannequinData mannequinData = event.trackedEntity().get(MannequinData.class);
                final UUID uuid = mannequinData.uuid();

                // Remove the old entity
                final PacketWrapper removeEntityPacket = PacketWrapper.create(ClientboundPackets1_21_6.REMOVE_ENTITIES, event.user());
                removeEntityPacket.write(Types.VAR_INT_ARRAY_PRIMITIVE, new int[]{event.entityId()});
                removeEntityPacket.send(Protocol1_21_9To1_21_7.class);

                final PacketWrapper playerInfoRemove = PacketWrapper.create(ClientboundPackets1_21_6.PLAYER_INFO_REMOVE, event.user());
                playerInfoRemove.write(Types.UUID_ARRAY, new UUID[]{uuid});
                playerInfoRemove.send(Protocol1_21_9To1_21_7.class);

                // Spawn new entity
                sendInitialPlayerInfoUpdate(event.user(), mannequinData, profile.profile().properties());

                final PacketWrapper spawnEntityPacket = PacketWrapper.create(ClientboundPackets1_21_6.ADD_ENTITY, event.user());
                spawnEntityPacket.write(Types.VAR_INT, event.entityId());
                spawnEntityPacket.write(Types.UUID, mannequinData.uuid());
                spawnEntityPacket.write(Types.VAR_INT, EntityTypes1_21_6.PLAYER.getId());
                spawnEntityPacket.write(Types.DOUBLE, mannequinData.x());
                spawnEntityPacket.write(Types.DOUBLE, mannequinData.y());
                spawnEntityPacket.write(Types.DOUBLE, mannequinData.z());
                spawnEntityPacket.write(Types.BYTE, mannequinData.pitch());
                spawnEntityPacket.write(Types.BYTE, mannequinData.yaw());
                spawnEntityPacket.write(Types.BYTE, mannequinData.headYaw());
                spawnEntityPacket.write(Types.VAR_INT, 0); // Data
                spawnEntityPacket.write(Types.SHORT, (short) 0); // Velocity X
                spawnEntityPacket.write(Types.SHORT, (short) 0); // Velocity Y
                spawnEntityPacket.write(Types.SHORT, (short) 0); // Velocity Z
                spawnEntityPacket.send(Protocol1_21_9To1_21_7.class);

                // Re-apply entity data previously set
                final PacketWrapper setEntityDataPacket = PacketWrapper.create(ClientboundPackets1_21_6.SET_ENTITY_DATA, event.user());
                setEntityDataPacket.write(Types.VAR_INT, event.entityId());
                setEntityDataPacket.write(VersionedTypes.V1_21_6.entityDataList, mannequinData.entityData());
                setEntityDataPacket.send(Protocol1_21_9To1_21_7.class);

                // Re-attach all passengers
                if (mannequinData.passengers() != null) {
                    final PacketWrapper setPassengersPacket = PacketWrapper.create(ClientboundPackets1_21_6.SET_PASSENGERS, event.user());
                    setPassengersPacket.write(Types.VAR_INT, event.entityId());
                    setPassengersPacket.write(Types.VAR_INT_ARRAY_PRIMITIVE, mannequinData.passengers());
                    setPassengersPacket.send(Protocol1_21_9To1_21_7.class);
                }

                // Put on items
                if (!mannequinData.itemMap().isEmpty()) {
                    final PacketWrapper equipment = PacketWrapper.create(ClientboundPackets1_21_6.SET_EQUIPMENT, event.user());
                    equipment.write(Types.VAR_INT, event.entityId());
                    int i = 0;
                    for (final Map.Entry<Byte, Item> itemEntry : mannequinData.itemMap().entrySet()) {
                        final boolean more = i < mannequinData.itemMap().size() - 1;
                        equipment.write(Types.BYTE, more ? (byte) (itemEntry.getKey() | -128) : itemEntry.getKey());
                        equipment.write(protocol.getItemRewriter().mappedItemType(), itemEntry.getValue());
                        i++;
                    }
                    equipment.send(Protocol1_21_9To1_21_7.class);
                }

                if (!isBundling) {
                    final PacketWrapper bundleStart = PacketWrapper.create(ClientboundPackets1_21_6.BUNDLE_DELIMITER, event.user());
                    bundleStart.send(Protocol1_21_9To1_21_7.class);
                }

                event.cancel();
            } else if (event.index() == 15) {
                event.setIndex(18);
            } else if (event.index() == 16) {
                event.setIndex(17);
            } else if (event.index() == 18) {
                // TODO Immovable?
                event.cancel();
            } else if (event.index() == 19) {
                event.cancel(); // Description
            }
        });
    }

    @Override
    public void handleEntityData(final int entityId, final List<EntityData> dataList, final UserConnection connection) {
        super.handleEntityData(entityId, dataList, connection);

        final EntityTracker1_21_9 tracker = tracker(connection);
        final EntityType entityType = tracker.entityType(entityId);
        if (entityType == null || !entityType.isOrHasParent(EntityTypes1_21_9.MANNEQUIN)) {
            return;
        }

        final MannequinData mannequinData = tracker.entity(entityId).get(MannequinData.class);
        if (mannequinData == null) {
            return;
        }

        final List<EntityData> entityData = mannequinData.entityData();
        entityData.removeIf(first -> dataList.stream().anyMatch(second -> first.id() == second.id()));
        for (final EntityData data : dataList) {
            final Object value = data.value();
            entityData.add(new EntityData(data.id(), data.dataType(), Copyable.copy(value)));
        }
    }

    @Override
    public void onMappingDataLoaded() {
        super.onMappingDataLoaded();
        mapEntityTypeWithData(EntityTypes1_21_9.COPPER_GOLEM, EntityTypes1_21_9.FROG).tagName();
        mapEntityTypeWithData(EntityTypes1_21_9.MANNEQUIN, EntityTypes1_21_9.PLAYER);
    }

    @Override
    public EntityType typeFromId(final int type) {
        return EntityTypes1_21_9.getTypeFromId(type);
    }
}
