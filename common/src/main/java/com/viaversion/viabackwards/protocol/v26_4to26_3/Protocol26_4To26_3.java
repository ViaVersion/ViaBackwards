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

import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.data.BackwardsMappingData;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockItemPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.CommandPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.ComponentRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.EntityPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.RegistryDataRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.TagRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.ParticleMappings;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.RegistryType;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypesProvider;
import com.viaversion.viaversion.api.protocol.packet.provider.SimplePacketTypesProvider;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.api.type.types.version.VersionedTypesHolder;
import com.viaversion.viaversion.connection.ProtocolStorablesBase;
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
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.LoginCompressionProvider;
import com.viaversion.viaversion.rewriter.ParticleRewriter;
import com.viaversion.viaversion.rewriter.RecipeDisplayRewriter;
import com.viaversion.viaversion.rewriter.SoundRewriter;
import com.viaversion.viaversion.rewriter.TagRewriter;
import com.viaversion.viaversion.util.ComponentUtil;

import static com.viaversion.viaversion.util.ProtocolUtil.packetTypeMap;

public final class Protocol26_4To26_3 extends BackwardsProtocol<ClientboundPacket26_4, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> {

    public static final BackwardsMappingData MAPPINGS = new BackwardsMappingData("26.4", "26.3", Protocol26_3To26_4.class);
    public static final Holder<SoundEvent> EMPTY_SOUND = Holder.of(new SoundEvent("intentionally_empty", null));
    private static final String ONLINE_MODE_DISCONNECT = "This server runs in online mode, which is not supported for 26.3 clients through ViaBackwards, as login encryption has fundamentally changed in 26.4.";
    private static final String COMPRESSION_DISCONNECT = "This platform does not support early login compression for 26.3 clients. Disable network compression on this server or use a platform supporting it.";
    private final EntityPacketRewriter26_4 entityRewriter = new EntityPacketRewriter26_4(this);
    private final BlockItemPacketRewriter26_4 itemRewriter = new BlockItemPacketRewriter26_4(this);
    private final ParticleRewriter<ClientboundPacket26_4> particleRewriter = new ParticleRewriter<>(this) {
        @Override
        public void rewriteParticle(final UserConnection connection, final Particle particle) {
            final ParticleMappings mappings = MAPPINGS.getParticleMappings();
            final int id = particle.id();
            super.rewriteParticle(connection, particle);

            if (id == mappings.id("current_down") || id == mappings.id("bubble_column_up")) {
                particle.getArguments().clear(); // Radius and pop chance
            }
        }
    };
    private final NBTComponentRewriter<ClientboundPacket26_4> translatableRewriter = new ComponentRewriter26_4(this);
    private final TagRewriter<ClientboundPacket26_4> tagRewriter = new TagRewriter26_4(this);
    private final BlockPacketRewriter26_4 blockRewriter = new BlockPacketRewriter26_4(this);
    private final BackwardsRegistryRewriter registryDataRewriter = new RegistryDataRewriter26_4(this);
    private final RecipeDisplayRewriter<ClientboundPacket26_4> recipeRewriter = new RecipeDisplayRewriter26_3<>(this);

    public Protocol26_4To26_3() {
        super(ClientboundPacket26_4.class, ClientboundPacket26_3.class, ServerboundPacket26_3.class, ServerboundPacket26_3.class);
    }

    @Override
    protected void registerPackets() {
        super.registerPackets();

        registerLoginPackets();

        // Newly synchronized registries
        registryDataRewriter.remove("block_sound_set");
        registryDataRewriter.remove("dispense_behavior");
        tagRewriter.removeTags("block_sound_set");
        tagRewriter.removeTags("dispense_behavior");

        tagRewriter.renameTag(RegistryType.ENTITY, "immune_to_freezing", "freeze_immune_entity_types");
        // Both only contain undead mobs, unlike the new poison immunity tag
        tagRewriter.renameTag(RegistryType.ENTITY, "immune_to_regeneration", "ignores_poison_and_regen");

        final CommandPacketRewriter26_4 commandRewriter = new CommandPacketRewriter26_4(this);
        replaceClientbound(ClientboundPackets26_4.COMMANDS, commandRewriter::handle26_4);
        // Only sent by servers during configuration for dialogs, the command tree is sent again in play
        cancelClientbound(ClientboundConfigurationPackets26_4.COMMANDS);

        blockRewriter.registerChunksBiomes(ClientboundPackets26_4.CHUNKS_BIOMES);

        registerClientbound(ClientboundPackets26_4.TRANSFER, this::removeTransferProperties);
        registerClientbound(ClientboundConfigurationPackets26_4.TRANSFER, this::removeTransferProperties);

        final SoundRewriter<ClientboundPacket26_4> soundRewriter = new SoundRewriter<>(this);
        replaceClientbound(ClientboundPackets26_4.EXPLODE, wrapper -> {
            wrapper.passthrough(Types.DOUBLE); // X
            wrapper.passthrough(Types.DOUBLE); // Y
            wrapper.passthrough(Types.DOUBLE); // Z
            wrapper.passthrough(Types.FLOAT); // Radius
            wrapper.passthrough(Types.INT); // Block count
            wrapper.write(Types.BOOLEAN, false); // Player knockback, sent in its own packet before the explosion

            if (wrapper.read(Types.BOOLEAN)) {
                particleRewriter.passthroughParticle(wrapper);
            } else {
                wrapper.write(particleRewriter.mappedParticleType(), invisibleParticle());
            }

            // The play sound boolean has been replaced by an optional sound
            final Holder<SoundEvent> sound = wrapper.read(Types.OPTIONAL_SOUND_EVENT);
            final Holder<SoundEvent> mappedSound = sound != null ? soundRewriter.rewriteSoundHolder(sound) : null;
            wrapper.write(Types.SOUND_EVENT, mappedSound != null ? mappedSound : EMPTY_SOUND);

            final int blockParticles = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < blockParticles; i++) {
                particleRewriter.passthroughParticle(wrapper);
                wrapper.passthrough(Types.FLOAT); // Scaling
                wrapper.passthrough(Types.FLOAT); // Speed
                wrapper.passthrough(Types.VAR_INT); // Weight
            }

            wrapper.write(Types.BOOLEAN, mappedSound != null); // Play sound
        });
    }

    private void registerLoginPackets() {
        // Login encryption now uses key agreement with different session server hashes, none of which can be translated
        registerClientbound(State.LOGIN, ClientboundLoginPackets.HELLO, wrapper -> {
            wrapper.cancel();
            disconnectDuringLogin(wrapper.user(), ONLINE_MODE_DISCONNECT);
        });
        // Only sent after encryption, which can't be reached
        cancelClientbound(State.LOGIN, ClientboundLoginPackets.APPLY_OPTIONS.getId());

        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_COMPRESSION, wrapper -> {
            final int threshold = wrapper.passthrough(Types.VAR_INT);
            if (threshold < 0) {
                return;
            }

            // 26.4 servers only enable compression after the login has been acknowledged, while older clients enable it right away
            final LoginCompressionProvider provider = Via.getManager().getProviders().get(LoginCompressionProvider.class);
            if (!provider.compressEarly(wrapper.user(), threshold)) {
                wrapper.cancel();
                disconnectDuringLogin(wrapper.user(), COMPRESSION_DISCONNECT);
            }
        });

        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED, wrapper -> {
            wrapper.passthrough(Types.UUID); // UUID
            wrapper.passthrough(Types.STRING); // Name
            wrapper.passthrough(Types.PROFILE_PROPERTY_ARRAY);
            wrapper.passthrough(Types.UUID); // Session id
            wrapper.read(Types.BYTE); // Options to enable
        });
    }

    private void disconnectDuringLogin(final UserConnection connection, final String message) {
        final PacketWrapper disconnect = PacketWrapper.create(ClientboundLoginPackets.LOGIN_DISCONNECT, connection);
        disconnect.write(Types.COMPONENT, ComponentUtil.plainToJson(message));
        disconnect.sendFutureRaw().addListener(future -> connection.getChannel().close());
    }

    private void removeTransferProperties(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.STRING); // Host
        wrapper.passthrough(Types.VAR_INT); // Port

        final int properties = wrapper.read(Types.VAR_INT);
        for (int i = 0; i < properties; i++) {
            wrapper.read(Types.STRING); // Key
            wrapper.read(Types.STRING); // Value
        }
    }

    /**
     * Returns a particle to use where older clients require one, but newer servers can omit it. Air block particles are
     * not spawned by the client.
     *
     * @return particle not spawned by the client
     */
    public Particle invisibleParticle() {
        final Particle particle = new Particle(MAPPINGS.getParticleMappings().mappedId("block"));
        particle.add(Types.VAR_INT, 0); // Air
        return particle;
    }

    @Override
    public void init(final UserConnection connection) {
        addEntityTracker(connection);
        addItemHasher(connection);
    }

    @Override
    public ProtocolStorablesBase createStorables() {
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
    public BlockPacketRewriter26_4 getBlockRewriter() {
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
