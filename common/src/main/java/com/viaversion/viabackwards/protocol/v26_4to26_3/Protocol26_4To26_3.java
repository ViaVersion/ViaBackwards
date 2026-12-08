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
package com.viaversion.viabackwards.protocol.v26_4to26_3;

import com.google.common.base.Preconditions;
import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.data.BackwardsMappingData;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockItemPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.ComponentRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.EntityPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.RegistryDataRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.RegistryType;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypesProvider;
import com.viaversion.viaversion.api.protocol.packet.provider.SimplePacketTypesProvider;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.api.type.types.version.VersionedTypesHolder;
import com.viaversion.viaversion.libs.fastutil.ints.IntArrayList;
import com.viaversion.viaversion.libs.fastutil.ints.IntList;
import com.viaversion.viaversion.libs.fastutil.ints.IntOpenHashSet;
import com.viaversion.viaversion.libs.fastutil.ints.IntSet;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ServerboundConfigurationPackets1_21_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.rewriter.RecipeDisplayRewriter26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundConfigurationPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.CommandRewriter26_4;
import com.viaversion.viaversion.rewriter.BlockRewriter;
import com.viaversion.viaversion.rewriter.ParticleRewriter;
import com.viaversion.viaversion.rewriter.RecipeDisplayRewriter;
import com.viaversion.viaversion.rewriter.TagRewriter;

import static com.viaversion.viaversion.util.ProtocolUtil.packetTypeMap;

public final class Protocol26_4To26_3 extends BackwardsProtocol<ClientboundPacket26_4, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> {

    public static final BackwardsMappingData MAPPINGS = new BackwardsMappingData("26.4", "26.3", Protocol26_3To26_4.class);
    private static final int DEBUG_SUBSCRIPTION_ENTITY_PATHS = 5;
    private static final int FLUID_FLOWING_WATER_26_3 = 1;
    private static final int FLUID_WATER_26_3 = 2;
    private static final int FLUID_FLOWING_LAVA_26_3 = 3;
    private static final int FLUID_LAVA_26_3 = 4;

    private final EntityPacketRewriter26_4 entityRewriter = new EntityPacketRewriter26_4(this);
    private final BlockItemPacketRewriter26_4 itemRewriter = new BlockItemPacketRewriter26_4(this);
    private final ParticleRewriter<ClientboundPacket26_4> particleRewriter = new ParticleRewriter<>(this) {
        @Override
        public void rewriteParticle(final UserConnection connection, final Particle particle) {
            final ParticleMappings mappings = MAPPINGS.getParticleMappings();
            final int id = particle.id();
            if (id == mappings.id("current_down") || id == mappings.id("bubble_column_up")) {
                // 26.4 added float arguments (radius / popChance) that 26.3 does not expect
                particle.getArguments().clear();
            }
            super.rewriteParticle(connection, particle);
        }
    };
    private final NBTComponentRewriter<ClientboundPacket26_4> translatableRewriter = new ComponentRewriter26_4(this);
    private final TagRewriter<ClientboundPacket26_4> tagRewriter = new TagRewriter<>(this) {
        @Override
        public void handle(final PacketWrapper wrapper, final RegistryType registryType) {
            if (registryType != RegistryType.FLUID) {
                super.handle(wrapper, registryType);
                return;
            }
            // In 26.4, flowing_water and flowing_lava were merged into water (1) and lava (2).
            // Re-add the flowing fluid ids for 26.3 clients so fluid tags (e.g. water/lava) match both still and flowing fluids.
            final int tagsSize = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < tagsSize; i++) {
                wrapper.passthrough(Types.STRING);
                final int[] ids = wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE);
                final IntList mapped = new IntArrayList(ids.length * 2);
                final IntSet seen = new IntOpenHashSet(ids.length * 2);
                for (final int id : ids) {
                    final int mappedId = MAPPINGS.getNewFluidId(id);
                    if (mappedId != -1 && seen.add(mappedId)) {
                        mapped.add(mappedId);
                        if (mappedId == FLUID_WATER_26_3 && seen.add(FLUID_FLOWING_WATER_26_3)) {
                            mapped.add(FLUID_FLOWING_WATER_26_3);
                        } else if (mappedId == FLUID_LAVA_26_3 && seen.add(FLUID_FLOWING_LAVA_26_3)) {
                            mapped.add(FLUID_FLOWING_LAVA_26_3);
                        }
                    }
                }
                wrapper.write(Types.VAR_INT_ARRAY_PRIMITIVE, mapped.toIntArray());
            }
        }
    };
    private final BlockRewriter<ClientboundPacket26_4> blockRewriter = new BlockPacketRewriter26_4(this);
    private final BackwardsRegistryRewriter registryDataRewriter = new RegistryDataRewriter26_4(this);
    private final RecipeDisplayRewriter<ClientboundPacket26_4> recipeRewriter = new RecipeDisplayRewriter26_3<>(this);

    public Protocol26_4To26_3() {
        super(ClientboundPacket26_4.class, ClientboundPacket26_3.class, ServerboundPacket26_3.class, ServerboundPacket26_3.class);
    }

    @Override
    protected void registerPackets() {
        super.registerPackets();

        registryDataRewriter.remove("block_sound_set");
        registryDataRewriter.remove("dispense_behavior");

        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED, wrapper -> {
            wrapper.passthrough(Types.UUID); // UUID
            wrapper.passthrough(Types.STRING); // Name
            wrapper.passthrough(Types.PROFILE_PROPERTY_ARRAY);
            wrapper.passthrough(Types.UUID); // Session ID
            wrapper.read(Types.BYTE); // Strip connection options
        });
        cancelClientbound(State.LOGIN, ClientboundLoginPackets.APPLY_OPTIONS.getId());

        registerClientbound(ClientboundConfigurationPackets26_4.TRANSFER, this::handleTransfer);
        registerClientbound(ClientboundPackets26_4.TRANSFER, this::handleTransfer);

        replaceClientbound(ClientboundPackets26_4.COMMANDS, wrapper -> {
            final ProtocolStorables26_4 storables = wrapper.user().storables(this);
            storables.setQueuedCommandsPacket(null);
            handleCommands(wrapper, wrapper);
        });
        registerClientbound(ClientboundConfigurationPackets26_4.COMMANDS, null, wrapper -> {
            // 26.3 only accepts COMMANDS in Play phase; downgrade and replay right after Play LOGIN
            final PacketWrapper playCommands = PacketWrapper.create(ClientboundPackets26_3.COMMANDS, wrapper.user());
            handleCommands(wrapper, playCommands);
            final ProtocolStorables26_4 storables = wrapper.user().storables(this);
            storables.setQueuedCommandsPacket(playCommands);
            wrapper.cancel();
        });

        registerClientbound(ClientboundPackets26_4.DEBUG_ENTITY_VALUE, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Entity ID
            final int subscriptionId = wrapper.passthrough(Types.VAR_INT);
            if (subscriptionId == DEBUG_SUBSCRIPTION_ENTITY_PATHS && wrapper.passthrough(Types.BOOLEAN)) {
                passthroughDebugPath(wrapper);
                wrapper.passthrough(Types.FLOAT); // Max node distance
                wrapper.read(Types.VAR_INT); // Strip stuck countdown
            }
        });
    }

    private void handleTransfer(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.STRING); // Host
        wrapper.passthrough(Types.VAR_INT); // Port
        final int propertyCount = wrapper.read(Types.VAR_INT);
        for (int i = 0; i < propertyCount; i++) {
            wrapper.read(Types.STRING); // Key
            wrapper.read(Types.STRING); // Value
        }
    }

    private void handleCommands(final PacketWrapper in, final PacketWrapper out) {
        final FullMappings argumentMappings = MAPPINGS.getArgumentTypeMappings();
        final int brigadierStringId = argumentMappings.mappedId("brigadier:string");
        final int size = copy(in, out, Types.VAR_INT);
        for (int i = 0; i < size; i++) {
            final byte flags = copy(in, out, Types.BYTE);
            copy(in, out, Types.VAR_INT_ARRAY_PRIMITIVE); // Children indices
            if ((flags & 0x08) != 0) {
                copy(in, out, Types.VAR_INT); // Redirect node index
            }

            final byte nodeType = (byte) (flags & 0x03);
            if (nodeType == 1 || nodeType == 2) {
                copy(in, out, Types.STRING); // Name
            }

            if (nodeType == 2) {
                final int argumentTypeId = in.read(Types.VAR_INT);
                final String argumentType = argumentMappings.identifier(argumentTypeId);
                if (argumentType == null) {
                    Preconditions.checkArgument(argumentTypeId >= argumentMappings.size(), "Unknown argument type id %s", argumentTypeId);
                    final int idx = argumentTypeId - argumentMappings.size();
                    out.write(Types.VAR_INT, argumentMappings.mappedSize() + idx);
                } else {
                    handleCommandArgument(in, out, argumentMappings, argumentType, brigadierStringId);
                }

                if ((flags & 0x10) != 0) {
                    final int suggestionTypeId = in.read(Types.VAR_INT);
                    final String suggestionId = switch (suggestionTypeId) {
                        case CommandRewriter26_4.SUGGESTION_AVAILABLE_SOUNDS -> "minecraft:available_sounds";
                        case CommandRewriter26_4.SUGGESTION_SUMMONABLE_ENTITIES -> "minecraft:summonable_entities";
                        case CommandRewriter26_4.SUGGESTION_POST_EFFECTS -> "minecraft:post_effects";
                        case CommandRewriter26_4.SUGGESTION_LITERAL -> {
                            in.read(Types.STRING_ARRAY); // Literal strings have no 26.3 wire representation
                            yield "minecraft:ask_server";
                        }
                        default -> "minecraft:ask_server";
                    };
                    out.write(Types.STRING, suggestionId);
                }
            }
        }

        copy(in, out, Types.VAR_INT); // Root node index
    }

    private void handleCommandArgument(
        final PacketWrapper in,
        final PacketWrapper out,
        final FullMappings argumentMappings,
        final String argumentType,
        final int brigadierStringId
    ) {
        switch (argumentType) {
            case "minecraft:word" -> {
                out.write(Types.VAR_INT, brigadierStringId);
                out.write(Types.VAR_INT, 0); // SINGLE_WORD
            }
            case "minecraft:quoted_string" -> {
                out.write(Types.VAR_INT, brigadierStringId);
                out.write(Types.VAR_INT, 1); // QUOTABLE_PHRASE
            }
            case "minecraft:greedy_string" -> {
                out.write(Types.VAR_INT, brigadierStringId);
                out.write(Types.VAR_INT, 2); // GREEDY_PHRASE
            }
            case "minecraft:pattern" -> {
                in.read(Types.STRING); // Regex pattern
                in.read(Types.TRUSTED_OPTIONAL_TAG); // Optional error message
                out.write(Types.VAR_INT, brigadierStringId);
                out.write(Types.VAR_INT, 1); // QUOTABLE_PHRASE
            }
            case "minecraft:resource", "minecraft:resource_or_tag", "minecraft:resource_selector" -> {
                final String registry = in.read(Types.STRING);
                if (registryDataRewriter.shouldRemoveRegistry(registry)) {
                    out.write(Types.VAR_INT, brigadierStringId);
                    out.write(Types.VAR_INT, 1); // QUOTABLE_PHRASE
                } else {
                    final String mappedType = argumentMappings.mappedIdentifier(argumentType);
                    Preconditions.checkNotNull(mappedType, "No mapping for argument type %s", argumentType);
                    out.write(Types.VAR_INT, argumentMappings.mappedId(mappedType));
                    out.write(Types.STRING, registry);
                }
            }
            default -> {
                final String mappedType = argumentMappings.mappedIdentifier(argumentType);
                Preconditions.checkNotNull(mappedType, "No mapping for argument type %s", argumentType);
                out.write(Types.VAR_INT, argumentMappings.mappedId(mappedType));
                handleCommandArgumentPayload(in, out, argumentType);
            }
        }
    }

    private static void handleCommandArgumentPayload(final PacketWrapper in, final PacketWrapper out, final String argumentType) {
        switch (argumentType) {
            case "minecraft:double" -> {
                final byte propertyFlags = copy(in, out, Types.BYTE);
                if ((propertyFlags & 0x01) != 0) {
                    copy(in, out, Types.DOUBLE);
                }
                if ((propertyFlags & 0x02) != 0) {
                    copy(in, out, Types.DOUBLE);
                }
            }
            case "minecraft:float" -> {
                final byte propertyFlags = copy(in, out, Types.BYTE);
                if ((propertyFlags & 0x01) != 0) {
                    copy(in, out, Types.FLOAT);
                }
                if ((propertyFlags & 0x02) != 0) {
                    copy(in, out, Types.FLOAT);
                }
            }
            case "minecraft:integer" -> {
                final byte propertyFlags = copy(in, out, Types.BYTE);
                if ((propertyFlags & 0x01) != 0) {
                    copy(in, out, Types.INT);
                }
                if ((propertyFlags & 0x02) != 0) {
                    copy(in, out, Types.INT);
                }
            }
            case "minecraft:long" -> {
                final byte propertyFlags = copy(in, out, Types.BYTE);
                if ((propertyFlags & 0x01) != 0) {
                    copy(in, out, Types.LONG);
                }
                if ((propertyFlags & 0x02) != 0) {
                    copy(in, out, Types.LONG);
                }
            }
            case "minecraft:time" -> {
                final byte propertyFlags = in.read(Types.BYTE);
                final int min = (propertyFlags & 0x01) != 0 ? in.read(Types.INT) : 0;
                if ((propertyFlags & 0x02) != 0) {
                    in.read(Types.INT); // Drop max bound
                }
                out.write(Types.INT, min);
            }
            case "minecraft:vec2", "minecraft:vec3" -> in.read(Types.BOOLEAN); // Strip centerCorrect
            case "minecraft:context_float_provider", "minecraft:context_int_provider", "minecraft:loot_modifier",
                 "minecraft:loot_predicate", "minecraft:loot_table", "minecraft:slot_source" -> in.read(Types.VAR_INT); // Strip contextKeySetId
            case "minecraft:entity", "minecraft:score_holder" -> copy(in, out, Types.BYTE);
        }
    }

    private static <T> T copy(final PacketWrapper in, final PacketWrapper out, final Type<T> type) {
        final T value = in.read(type);
        out.write(type, value);
        return value;
    }

    private static void passthroughDebugPath(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.BOOLEAN); // Reached
        wrapper.passthrough(Types.INT); // Next node index
        wrapper.passthrough(Types.BLOCK_POSITION1_14); // Target
        passthroughDebugNodes(wrapper); // Nodes
        passthroughDebugNodes(wrapper); // Open set
        passthroughDebugNodes(wrapper); // Closed set
        passthroughDebugNodes(wrapper); // Target nodes
    }

    private static void passthroughDebugNodes(final PacketWrapper wrapper) {
        final int count = wrapper.passthrough(Types.VAR_INT);
        for (int i = 0; i < count; i++) {
            wrapper.passthrough(Types.INT); // X
            wrapper.passthrough(Types.INT); // Y
            wrapper.passthrough(Types.INT); // Z
            wrapper.passthrough(Types.FLOAT); // Walked distance
            wrapper.passthrough(Types.FLOAT); // Cost malus
            wrapper.passthrough(Types.BOOLEAN); // Closed
            wrapper.passthrough(Types.VAR_INT); // PathType
            wrapper.passthrough(Types.FLOAT); // f
        }
    }

    @Override
    public void init(final UserConnection connection) {
        addEntityTracker(connection);
        addItemHasher(connection);
    }

    @Override
    public ProtocolStorables26_4 createStorables() {
        return new ProtocolStorables26_4();
    }

    @Override
    public BackwardsMappingData getMappingData() {
        return MAPPINGS;
    }

    @Override
    public EntityPacketRewriter26_4 getEntityRewriter() {
        return entityRewriter;
    }

    @Override
    public BlockItemPacketRewriter26_4 getItemRewriter() {
        return itemRewriter;
    }

    @Override
    public BlockRewriter<ClientboundPacket26_4> getBlockRewriter() {
        return blockRewriter;
    }

    @Override
    public RecipeDisplayRewriter<ClientboundPacket26_4> getRecipeRewriter() {
        return recipeRewriter;
    }

    @Override
    public BackwardsRegistryRewriter getRegistryDataRewriter() {
        return registryDataRewriter;
    }

    @Override
    public ParticleRewriter<ClientboundPacket26_4> getParticleRewriter() {
        return particleRewriter;
    }

    @Override
    public NBTComponentRewriter<ClientboundPacket26_4> getComponentRewriter() {
        return translatableRewriter;
    }

    @Override
    public TagRewriter<ClientboundPacket26_4> getTagRewriter() {
        return tagRewriter;
    }

    @Override
    public VersionedTypesHolder types() {
        return VersionedTypes.V26_4;
    }

    @Override
    public VersionedTypesHolder mappedTypes() {
        return VersionedTypes.V26_3;
    }

    @Override
    protected PacketTypesProvider<ClientboundPacket26_4, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> createPacketTypesProvider() {
        return new SimplePacketTypesProvider<>(
            packetTypeMap(unmappedClientboundPacketType, ClientboundPackets26_4.class, ClientboundConfigurationPackets26_4.class),
            packetTypeMap(mappedClientboundPacketType, ClientboundPackets26_3.class, ClientboundConfigurationPackets26_3.class),
            packetTypeMap(mappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class),
            packetTypeMap(unmappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class)
        );
    }
}
