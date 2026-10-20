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
import com.viaversion.viabackwards.protocol.v26_4to26_3.provider.ConnectionOptionsProvider;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockItemPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.ComponentRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.EntityPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.GameProfile;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.platform.providers.ViaProviders;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypesProvider;
import com.viaversion.viaversion.api.protocol.packet.provider.SimplePacketTypesProvider;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.api.type.types.version.VersionedTypesHolder;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.base.ServerboundLoginPackets;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ServerboundConfigurationPackets1_21_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.rewriter.RecipeDisplayRewriter26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.rewriter.ParticleRewriter;
import com.viaversion.viaversion.rewriter.RecipeDisplayRewriter;
import com.viaversion.viaversion.rewriter.TagRewriter;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import static com.viaversion.viaversion.util.ProtocolUtil.packetTypeMap;

public final class Protocol26_4To26_3 extends BackwardsProtocol<ClientboundPacket26_3, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> {

    public static final BackwardsMappingData MAPPINGS = new BackwardsMappingData("26.4", "26.3", Protocol26_3To26_4.class);
    private final EntityPacketRewriter26_4 entityRewriter = new EntityPacketRewriter26_4(this);
    private final BlockItemPacketRewriter26_4 itemRewriter = new BlockItemPacketRewriter26_4(this);
    private final ParticleRewriter<ClientboundPacket26_3> particleRewriter = new ParticleRewriter<>(this);
    private final NBTComponentRewriter<ClientboundPacket26_3> translatableRewriter = new ComponentRewriter26_4(this);
    private final TagRewriter<ClientboundPacket26_3> tagRewriter = new TagRewriter<>(this);
    private final BackwardsRegistryRewriter registryDataRewriter = new BackwardsRegistryRewriter(this);
    private final BlockPacketRewriter26_4 blockRewriter = new BlockPacketRewriter26_4(this);
    private final RecipeDisplayRewriter<ClientboundPacket26_3> recipeRewriter = new RecipeDisplayRewriter26_3<>(this);

    public Protocol26_4To26_3() {
        super(ClientboundPacket26_3.class, ClientboundPacket26_3.class, ServerboundPacket26_3.class, ServerboundPacket26_3.class);
    }

    @Override
    protected void registerPackets() {
        super.registerPackets();

        registerClientbound(ClientboundPackets26_3.TRANSFER, this::handleTransfer);
        registerClientbound(ClientboundConfigurationPackets26_3.TRANSFER, this::handleTransfer);

        blockRewriter.registerChunksBiomes(ClientboundPackets26_3.CHUNKS_BIOMES);

        appendClientbound(ClientboundPackets26_3.EXPLODE, wrapper -> {
            wrapper.resetReader();

            wrapper.passthrough(Types.DOUBLE); // X
            wrapper.passthrough(Types.DOUBLE); // Y
            wrapper.passthrough(Types.DOUBLE); // Z
            wrapper.passthrough(Types.FLOAT); // Power
            wrapper.passthrough(Types.INT); // Block count
            if (wrapper.passthrough(Types.BOOLEAN)) {
                wrapper.passthrough(Types.DOUBLE); // Knockback X
                wrapper.passthrough(Types.DOUBLE); // Knockback Y
                wrapper.passthrough(Types.DOUBLE); // Knockback Z
            }

            if (wrapper.read(Types.BOOLEAN)) {
                wrapper.passthrough(mappedTypes().particle()); // Explosion particle
            } else {
                // Air particles
                final Particle particle = new Particle(MAPPINGS.getParticleMappings().mappedId("block"));
                particle.add(Types.VAR_INT, 0);
                wrapper.write(mappedTypes().particle(), particle);
            }

            final Holder<SoundEvent> sound = wrapper.read(Types.OPTIONAL_SOUND_EVENT);
            wrapper.write(Types.SOUND_EVENT, sound != null ? sound : Holder.of(new SoundEvent("intentionally_empty", null))); // Explosion sound

            final int blockParticles = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < blockParticles; i++) {
                wrapper.passthrough(mappedTypes().particle());
                wrapper.passthrough(Types.FLOAT); // Scaling
                wrapper.passthrough(Types.FLOAT); // Speed
                wrapper.passthrough(Types.VAR_INT); // Weight
            }

            wrapper.write(Types.BOOLEAN, sound != null); // Play sound
        });

        registryDataRewriter.remove("block_sound_set");

        // Server-side, hold back the threshold, then send the login finished and read the acknowledgement in the compressed format without actually compressing.
        // Client-side, the platform applies it through the ConnectionOptionsProvider.
        registerClientbound(State.LOGIN, ClientboundLoginPackets.SETUP_COMPRESSION, wrapper -> {
            wrapper.cancel();

            final ProtocolStorables26_4 storables = wrapper.user().storables(Protocol26_4To26_3.this);
            storables.setCompressionThreshold(wrapper.read(Types.VAR_INT));
        });
        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED, wrapper -> {
            final UUID uuid = wrapper.passthrough(Types.UUID);
            final String name = wrapper.passthrough(Types.STRING);
            final GameProfile.Property[] properties = wrapper.passthrough(Types.PROFILE_PROPERTY_ARRAY);
            final UUID sessionId = wrapper.passthrough(Types.UUID);
            final byte options = wrapper.read(Types.BYTE);

            final ProtocolStorables26_4 storables = wrapper.user().storables(Protocol26_4To26_3.this);
            if ((options & ConnectionOptionsProvider.COMPRESSION) == 0 || storables.compressionThreshold() == -1) {
                return;
            }

            if (wrapper.user().isClientSide()) {
                // Compression is applied after the acknowledgement
                final ConnectionOptionsProvider provider = Via.getManager().getProviders().get(ConnectionOptionsProvider.class);
                provider.applyInbound(wrapper.user(), ConnectionOptionsProvider.COMPRESSION, storables.compressionThreshold());
                storables.setPendingOutboundCompression(true);
                return;
            }

            wrapper.cancel();

            final PacketWrapper setupCompression = wrapper.create(ClientboundLoginPackets.SETUP_COMPRESSION);
            setupCompression.write(Types.VAR_INT, storables.compressionThreshold());
            setupCompression.send(Protocol26_4To26_3.class);

            final PacketWrapper loginFinished = wrapper.create(ClientboundLoginPackets.LOGIN_FINISHED);
            loginFinished.write(Types.UUID, uuid);
            loginFinished.write(Types.STRING, name);
            loginFinished.write(Types.PROFILE_PROPERTY_ARRAY, properties);
            loginFinished.write(Types.UUID, sessionId);
            sendWithUncompressedHeader(loginFinished);

            // Clients older than 1.20.2 don't send the acknowledgement themselves
            storables.setCompressedLoginAcknowledgement(wrapper.user().getProtocolInfo().protocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_20_2));
        });

        // The compression header's data length is read as the packet id
        registerServerbound(State.LOGIN, ServerboundLoginPackets.HELLO, this::handleCompressedLoginAcknowledgement);
        registerServerbound(State.LOGIN, ServerboundLoginPackets.ENCRYPTION_KEY, this::handleCompressedLoginAcknowledgement);

        registerServerbound(State.LOGIN, ServerboundLoginPackets.LOGIN_ACKNOWLEDGED, wrapper -> {
            final ProtocolStorables26_4 storables = wrapper.user().storables(Protocol26_4To26_3.this);
            if (!storables.pendingOutboundCompression()) {
                return;
            }

            // Send the acknowledgement before outbound compression is applied
            storables.setPendingOutboundCompression(false);
            wrapper.sendToServer(Protocol26_4To26_3.class);
            wrapper.cancel();

            final ConnectionOptionsProvider provider = Via.getManager().getProviders().get(ConnectionOptionsProvider.class);
            provider.applyOutbound(wrapper.user(), ConnectionOptionsProvider.COMPRESSION, storables.compressionThreshold());
        });

        registerClientbound(State.LOGIN, ClientboundLoginPackets.APPLY_OPTIONS, wrapper -> {
            wrapper.cancel();

            final UserConnection user = wrapper.user();
            final byte options = wrapper.read(Types.BYTE);
            final int compressionThreshold = user.<ProtocolStorables26_4>storables(Protocol26_4To26_3.this).compressionThreshold();
            final ConnectionOptionsProvider provider = Via.getManager().getProviders().get(ConnectionOptionsProvider.class);
            if (user.isClientSide()) {
                provider.applyInbound(user, options, compressionThreshold);
            }

            final PacketWrapper optionsApplied = wrapper.create(ServerboundLoginPackets.OPTIONS_APPLIED);
            optionsApplied.sendToServer(Protocol26_4To26_3.class);

            if (user.isClientSide()) {
                provider.applyOutbound(user, options, compressionThreshold);
            }
        });
    }

    private void sendWithUncompressedHeader(final PacketWrapper wrapper) {
        final UserConnection user = wrapper.user();
        final List<Protocol> protocols = new ArrayList<>();
        for (final Protocol protocol : user.getProtocolInfo().getPipeline().pipes(Protocol26_4To26_3.class, true, Direction.CLIENTBOUND)) {
            if (!protocol.isBaseProtocol()) {
                protocols.add(protocol);
            }
        }

        try {
            wrapper.apply(Direction.CLIENTBOUND, State.LOGIN, protocols);
        } catch (final CancelException e) {
            return;
        }

        final ByteBuf buf = user.getChannel().alloc().buffer();
        try {
            Types.VAR_INT.writePrimitive(buf, 0); // Data length, 0 for uncompressed
            wrapper.writeToBuffer(buf);
            user.sendRawPacket(buf.retain());
        } finally {
            buf.release();
        }
    }

    private void handleCompressedLoginAcknowledgement(final PacketWrapper wrapper) {
        final ProtocolStorables26_4 storables = wrapper.user().storables(this);
        if (!storables.compressedLoginAcknowledgement()) {
            return;
        }

        storables.setCompressedLoginAcknowledgement(false);

        final int dataLength = wrapper.getId();
        final byte[] data = wrapper.read(Types.REMAINING_BYTES);
        final byte[] packet;
        if (dataLength == 0) {
            packet = data;
        } else if (dataLength == 1) {
            packet = inflate(data, dataLength);
        } else {
            throw new IllegalArgumentException("Unexpected data length " + dataLength + " for login acknowledgement");
        }

        if (packet.length != 1 || packet[0] != ServerboundLoginPackets.LOGIN_ACKNOWLEDGED.getId()) {
            throw new IllegalArgumentException("Expected login acknowledgement");
        }

        wrapper.setPacketType(ServerboundLoginPackets.LOGIN_ACKNOWLEDGED);
        wrapper.user().getProtocolInfo().setState(State.CONFIGURATION); // Base protocol tracking only saw the header
    }

    private static byte[] inflate(final byte[] data, final int dataLength) {
        final Inflater inflater = new Inflater();
        try {
            inflater.setInput(data);
            final byte[] output = new byte[dataLength];
            if (inflater.inflate(output) != dataLength) {
                throw new IllegalArgumentException("Badly compressed login acknowledgement");
            }
            return output;
        } catch (final DataFormatException e) {
            throw new IllegalArgumentException("Badly compressed login acknowledgement", e);
        } finally {
            inflater.end();
        }
    }

    private void handleTransfer(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.STRING); // Host
        wrapper.passthrough(Types.VAR_INT); // Port

        final int properties = wrapper.read(Types.VAR_INT);
        for (int i = 0; i < properties; i++) {
            wrapper.read(Types.STRING); // Key
            wrapper.read(Types.STRING); // Value
        }
    }

    @Override
    public void register(final ViaProviders providers) {
        providers.register(ConnectionOptionsProvider.class, ConnectionOptionsProvider.NOOP);
    }

    @Override
    public ProtocolStorables26_4 createStorables() {
        return new ProtocolStorables26_4();
    }

    @Override
    public void init(final UserConnection connection) {
        addEntityTracker(connection);
        addItemHasher(connection);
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
    public RecipeDisplayRewriter<ClientboundPacket26_3> getRecipeRewriter() {
        return recipeRewriter;
    }

    @Override
    public BackwardsRegistryRewriter getRegistryDataRewriter() {
        return registryDataRewriter;
    }

    @Override
    public ParticleRewriter<ClientboundPacket26_3> getParticleRewriter() {
        return particleRewriter;
    }

    @Override
    public NBTComponentRewriter<ClientboundPacket26_3> getComponentRewriter() {
        return translatableRewriter;
    }

    @Override
    public TagRewriter<ClientboundPacket26_3> getTagRewriter() {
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
    protected PacketTypesProvider<ClientboundPacket26_3, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> createPacketTypesProvider() {
        return new SimplePacketTypesProvider<>(
            packetTypeMap(unmappedClientboundPacketType, ClientboundPackets26_3.class, ClientboundConfigurationPackets26_3.class),
            packetTypeMap(mappedClientboundPacketType, ClientboundPackets26_3.class, ClientboundConfigurationPackets26_3.class),
            packetTypeMap(mappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class),
            packetTypeMap(unmappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class)
        );
    }
}
