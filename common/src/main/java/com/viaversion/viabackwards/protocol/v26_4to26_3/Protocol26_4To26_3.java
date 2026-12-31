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

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.BackwardsProtocol;
import com.viaversion.viabackwards.api.data.BackwardsMappingData;
import com.viaversion.viabackwards.api.rewriters.BackwardsRegistryRewriter;
import com.viaversion.viabackwards.api.rewriters.text.NBTComponentRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockItemPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.EntityPacketRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.ParticleRewriter26_4;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.GameProfile;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.RegistryType;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.platform.providers.ViaProviders;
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
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.ConnectionCiphers;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.LegacyEncryption;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundConfigurationPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.ConnectionOptionsProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.KeyExchangeProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.SessionAuthenticationProvider;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.CommandRewriter26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.storage.CompressionOptionsHandler;
import com.viaversion.viaversion.libs.fastutil.ints.IntArrayList;
import com.viaversion.viaversion.libs.fastutil.ints.IntList;
import com.viaversion.viaversion.rewriter.ParticleRewriter;
import com.viaversion.viaversion.rewriter.RecipeDisplayRewriter;
import com.viaversion.viaversion.rewriter.TagRewriter;
import com.viaversion.viaversion.util.ComponentUtil;
import com.viaversion.viaversion.util.Key;
import io.netty.buffer.ByteBuf;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;

import static com.viaversion.viaversion.util.ProtocolUtil.packetTypeMap;

public final class Protocol26_4To26_3 extends BackwardsProtocol<ClientboundPacket26_4, ClientboundPacket26_3, ServerboundPacket26_3, ServerboundPacket26_3> {

    public static final BackwardsMappingData MAPPINGS = new BackwardsMappingData("26.4", "26.3", Protocol26_3To26_4.class);
    private static final String LEGACY_SERVER_ID = "";
    private static final Supplier<KeyPair> LEGACY_KEY_PAIR = Suppliers.memoize(LegacyEncryption::createKeyPair);
    private final EntityPacketRewriter26_4 entityRewriter = new EntityPacketRewriter26_4(this);
    private final BlockItemPacketRewriter26_4 itemRewriter = new BlockItemPacketRewriter26_4(this);
    private final ParticleRewriter<ClientboundPacket26_4> particleRewriter = new ParticleRewriter26_4(this);
    private final NBTComponentRewriter<ClientboundPacket26_4> translatableRewriter = new NBTComponentRewriter<>(this);
    private final TagRewriter<ClientboundPacket26_4> tagRewriter = new TagRewriter<>(this) {
        @Override
        public void handle(final PacketWrapper wrapper, final RegistryType registryType) {
            if (registryType != RegistryType.FLUID) {
                super.handle(wrapper, registryType);
                return;
            }

            // Add back flowing water and lava as separate fluids
            final int tagsSize = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < tagsSize; i++) {
                wrapper.passthrough(Types.STRING);
                final int[] ids = wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE);
                final IntList mappedIds = new IntArrayList(ids.length * 2);
                for (final int id : ids) {
                    if (id == 0) {
                        mappedIds.add(0); // Empty
                    } else if (id == 1 || id == 2) {
                        mappedIds.add(id * 2 - 1); // Flowing
                        mappedIds.add(id * 2); // Source
                    }
                }
                wrapper.write(Types.VAR_INT_ARRAY_PRIMITIVE, mappedIds.toIntArray());
            }
        }
    };
    private final BackwardsRegistryRewriter registryDataRewriter = new BackwardsRegistryRewriter(this);
    private final BlockPacketRewriter26_4 blockRewriter = new BlockPacketRewriter26_4(this);
    private final RecipeDisplayRewriter<ClientboundPacket26_4> recipeRewriter = new RecipeDisplayRewriter26_3<>(this);

    public Protocol26_4To26_3() {
        super(ClientboundPacket26_4.class, ClientboundPacket26_3.class, ServerboundPacket26_3.class, ServerboundPacket26_3.class);
    }

    @Override
    protected void registerPackets() {
        super.registerPackets();

        tagRewriter.renameTag(RegistryType.ENTITY, "immune_to_freezing", "freeze_immune_entity_types");

        registerClientbound(ClientboundPackets26_4.TRANSFER, this::handleTransfer);
        registerClientbound(ClientboundConfigurationPackets26_4.TRANSFER, this::handleTransfer);

        blockRewriter.registerChunksBiomes(ClientboundPackets26_4.CHUNKS_BIOMES);

        appendClientbound(ClientboundPackets26_4.EXPLODE, wrapper -> {
            wrapper.resetReader();

            wrapper.passthrough(Types.DOUBLE); // X
            wrapper.passthrough(Types.DOUBLE); // Y
            wrapper.passthrough(Types.DOUBLE); // Z
            wrapper.passthrough(Types.FLOAT); // Power
            wrapper.passthrough(Types.INT); // Block count
            wrapper.write(Types.BOOLEAN, false); // Player knockback, now sent as added entity motion

            if (wrapper.read(Types.BOOLEAN)) {
                wrapper.passthrough(mappedTypes().particle()); // Explosion particle
            } else {
                wrapper.write(mappedTypes().particle(), airParticle());
            }

            final Holder<SoundEvent> sound = wrapper.read(Types.OPTIONAL_SOUND_EVENT);
            wrapper.write(Types.SOUND_EVENT, sound != null ? sound : emptySound()); // Explosion sound

            final int blockParticles = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < blockParticles; i++) {
                wrapper.passthrough(mappedTypes().particle());
                wrapper.passthrough(Types.FLOAT); // Scaling
                wrapper.passthrough(Types.FLOAT); // Speed
                wrapper.passthrough(Types.VAR_INT); // Weight
            }

            wrapper.write(Types.BOOLEAN, sound != null); // Play sound
        });

        // Only sent for the player's knockback, emulate via an explosion
        registerClientbound(ClientboundPackets26_4.ADD_ENTITY_MOTION, ClientboundPackets26_3.EXPLODE, wrapper -> {
            final int entityId = wrapper.read(Types.VAR_INT);
            final Vector3d impulse = wrapper.read(Types.LOW_PRECISION_VECTOR);
            final EntityTracker tracker = entityRewriter.tracker(wrapper.user());
            if (!tracker.hasClientEntityId() || tracker.clientEntityId() != entityId) {
                wrapper.cancel();
                return;
            }

            wrapper.write(Types.DOUBLE, 0D); // X
            wrapper.write(Types.DOUBLE, 20_000D); // Y
            wrapper.write(Types.DOUBLE, 0D); // Z
            wrapper.write(Types.FLOAT, 0F); // Power
            wrapper.write(Types.INT, 0); // Block count
            wrapper.write(Types.BOOLEAN, true);
            wrapper.write(Types.DOUBLE, impulse.x());
            wrapper.write(Types.DOUBLE, impulse.y());
            wrapper.write(Types.DOUBLE, impulse.z());
            wrapper.write(mappedTypes().particle(), airParticle()); // Explosion particle
            wrapper.write(Types.SOUND_EVENT, emptySound()); // Explosion sound
            wrapper.write(Types.VAR_INT, 0); // Block particles
            wrapper.write(Types.BOOLEAN, false); // Play sound
        });

        final CommandRewriter26_4<ClientboundPacket26_4> commandRewriter = new CommandRewriter26_4<>(this) {
            @Override
            public void handleArgument(final PacketWrapper wrapper, final String argumentType) {
                switch (argumentType) {
                    case "minecraft:time" -> {
                        final byte flags = wrapper.read(Types.BYTE);
                        final int minimum = (flags & 0x01) != 0 ? wrapper.read(Types.INT) : Integer.MIN_VALUE;
                        if ((flags & 0x02) != 0) {
                            wrapper.read(Types.INT); // Maximum
                        }
                        wrapper.write(Types.INT, minimum);
                    }
                    case "minecraft:vec2", "minecraft:vec3" -> wrapper.read(Types.BOOLEAN); // Auto center
                    case "minecraft:loot_table", "minecraft:loot_predicate", "minecraft:loot_modifier", "minecraft:context_float_provider",
                         "minecraft:context_int_provider", "minecraft:slot_source" -> wrapper.read(Types.VAR_INT); // Context key set
                    case "minecraft:pattern" -> {
                        wrapper.read(Types.STRING); // Pattern
                        wrapper.read(Types.TRUSTED_OPTIONAL_TAG); // Error message
                        wrapper.write(Types.VAR_INT, 1); // Quotable string
                    }
                    case "minecraft:word" -> wrapper.write(Types.VAR_INT, 0); // String type
                    case "minecraft:quoted_string" -> wrapper.write(Types.VAR_INT, 1); // String type
                    case "minecraft:greedy_string" -> wrapper.write(Types.VAR_INT, 2); // String type
                    default -> super.handleArgument(wrapper, argumentType);
                }
            }

            @Override
            protected void handleSuggestionType(final PacketWrapper wrapper) {
                final int suggestionType = wrapper.read(Types.VAR_INT);
                if (suggestionType == 4) { // Literal suggestion
                    wrapper.read(Types.STRING_ARRAY); // Values
                }

                final String suggestionTypeKey = switch (suggestionType) {
                    case 1 -> "minecraft:available_sounds";
                    case 2 -> "minecraft:summonable_entities";
                    case 3 -> "minecraft:post_effects";
                    default -> "minecraft:ask_server";
                };
                wrapper.write(Types.STRING, suggestionTypeKey);
            }

            @Override
            protected void writeQuotableStringArgument(final PacketWrapper wrapper) {
                wrapper.write(Types.VAR_INT, mappedArgumentTypeId("brigadier:string"));
                wrapper.write(Types.VAR_INT, 1); // Quotable string
            }
        };
        replaceClientbound(ClientboundPackets26_4.COMMANDS, commandRewriter::handle1_19);
        cancelClientbound(ClientboundConfigurationPackets26_4.COMMANDS);

        registryDataRewriter.remove("block_sound_set");
        registryDataRewriter.remove("dispense_behavior");
        registryDataRewriter.addEnchantmentEffectRewriter("apply_mob_effect", this::rewriteApplyMobEffect);

        // Server-side, hold back the threshold, then send the login finished and read the acknowledgement in the compressed format ourselves.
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
            sendCompressionFramed(loginFinished, storables.compressionThreshold());

            // Clients older than 1.20.2 don't send the acknowledgement themselves
            storables.setCompressedLoginAcknowledgement(wrapper.user().getProtocolInfo().protocolVersion().newerThanOrEqualTo(ProtocolVersion.v1_20_2));
        });

        // The compression header's data length is read as the packet id
        registerServerbound(State.LOGIN, ServerboundLoginPackets.HELLO, wrapper -> {
            if (handleCompressedLoginAcknowledgement(wrapper)) {
                return;
            }

            final ProtocolStorables26_4 storables = wrapper.user().storables(Protocol26_4To26_3.this);
            storables.setUsername(wrapper.passthrough(Types.STRING));
        });
        registerServerbound(State.LOGIN, ServerboundLoginPackets.ENCRYPTION_KEY, wrapper -> {
            if (!handleCompressedLoginAcknowledgement(wrapper)) {
                handleEncryptionResponse(wrapper);
            }
        });

        // The key exchange changed considerably and can't be translated directly
        registerClientbound(State.LOGIN, ClientboundLoginPackets.KEY, this::handleEncryptionRequest);

        registerServerbound(State.LOGIN, ServerboundLoginPackets.LOGIN_ACKNOWLEDGED, wrapper -> {
            final ProtocolStorables26_4 storables = wrapper.user().storables(Protocol26_4To26_3.this);
            if (!storables.pendingOutboundCompression()) {
                return;
            }

            // Send the acknowledgement before outbound compression is applied
            storables.setPendingOutboundCompression(false);

            // The base protocol has already switched the connection to CONFIGURATION.
            // Restore the packet type so sendToServer uses the LOGIN state, otherwise
            // the acknowledgement (0x03) is interpreted as FINISH_CONFIGURATION (0x03).
            wrapper.setPacketType(ServerboundLoginPackets.LOGIN_ACKNOWLEDGED);
            wrapper.sendToServer(Protocol26_4To26_3.class);
            wrapper.cancel();

            final ConnectionOptionsProvider provider = Via.getManager().getProviders().get(ConnectionOptionsProvider.class);
            provider.applyOutbound(wrapper.user(), ConnectionOptionsProvider.COMPRESSION, storables.compressionThreshold());
        });

        appendServerbound(ServerboundConfigurationPackets1_21_9.FINISH_CONFIGURATION, wrapper -> sendEmptyModList(wrapper.user()));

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
            } else if ((options & ConnectionOptionsProvider.ENCRYPTION) != 0) {
                final ProtocolStorables26_4 storables = user.storables(Protocol26_4To26_3.this);
                if (storables.pendingCipherSwap()) {
                    // The server enabled its encryption, keep the client's
                    storables.setPendingCipherSwap(false);
                    ConnectionCiphers.removeServerCiphers(user.getChannel().pipeline());
                }
            }
        });
    }

    private void rewriteApplyMobEffect(final CompoundTag effect) {
        final Tag toApply = effect.get("to_apply");
        if (toApply instanceof StringTag stringTag) {
            if (isFreezingEffect(stringTag.getValue())) {
                stringTag.setValue("minecraft:slowness");
            }
        } else if (toApply instanceof ListTag<?> listTag && listTag.getElementType() == StringTag.class) {
            for (final Tag entry : listTag) {
                final StringTag stringTag = (StringTag) entry;
                if (isFreezingEffect(stringTag.getValue())) {
                    stringTag.setValue("minecraft:slowness");
                }
            }
        }
    }

    private static boolean isFreezingEffect(final String value) {
        return !value.startsWith("#") && Key.stripMinecraftNamespace(value).equals("freezing");
    }

    private static Particle airParticle() {
        final Particle particle = new Particle(MAPPINGS.getParticleMappings().mappedId("block"));
        particle.add(Types.VAR_INT, 0);
        return particle;
    }

    private static Holder<SoundEvent> emptySound() {
        return Holder.of(new SoundEvent("intentionally_empty", null));
    }

    private void sendCompressionFramed(final PacketWrapper wrapper, final int threshold) {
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
            wrapper.writeToBuffer(buf);
            user.sendRawPacket(CompressionOptionsHandler.frame(user.getChannel().alloc(), buf, threshold));
        } finally {
            buf.release();
        }
    }

    private boolean handleCompressedLoginAcknowledgement(final PacketWrapper wrapper) {
        final ProtocolStorables26_4 storables = wrapper.user().storables(this);
        if (!storables.compressedLoginAcknowledgement()) {
            return false;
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
        return true;
    }

    private void sendEmptyModList(final UserConnection user) {
        final ProtocolStorables26_4 storables = user.storables(this);
        if (storables.modListSent()) {
            // Only sent once per connection, not again when reconfiguring
            return;
        }

        storables.setModListSent(true);
        final PacketWrapper modList = PacketWrapper.create(ServerboundConfigurationPackets1_21_9.CUSTOM_PAYLOAD, user);
        modList.write(Types.STRING, "minecraft:mod_list");
        modList.write(Types.VAR_INT, 0); // Entries
        modList.sendToServer(Protocol26_4To26_3.class);
    }

    private void handleEncryptionRequest(final PacketWrapper wrapper) {
        final long salt = wrapper.read(Types.LONG);
        final String serverId = wrapper.read(Types.STRING);
        final byte[] serverKeyBytes = wrapper.read(Types.BYTE_ARRAY_PRIMITIVE);
        final boolean shouldAuthenticate = wrapper.read(Types.BOOLEAN);

        final UserConnection user = wrapper.user();
        final ProtocolStorables26_4 storables = user.storables(this);
        try {
            final PublicKey serverKey = SessionKeys26_4.decodePublicKey(serverKeyBytes);
            if (user.isClientSide()) {
                // The platform has to perform the new key exchange itself
                wrapper.cancel();

                final String username = Objects.requireNonNull(storables.username(), "Player name not initialized");
                final KeyPair keyPair = SessionKeys26_4.createKeyPair();
                final SessionKeys26_4 sessionKeys = SessionKeys26_4.create(
                    false, keyPair, username, serverKey, serverId, user.getProtocolInfo().serverProtocolVersion().getOriginalVersion(), salt, shouldAuthenticate
                );
                final KeyExchangeProvider.KeyExchange keyExchange = new KeyExchangeProvider.KeyExchange(Protocol26_4To26_3.class, user, sessionKeys, keyPair.getPublic(), shouldAuthenticate);
                Via.getManager().getProviders().get(KeyExchangeProvider.class).handleKeyExchange(user, keyExchange);
                return;
            }

            if (shouldAuthenticate && !Via.getManager().getProviders().get(SessionAuthenticationProvider.class).isSupported()) {
                wrapper.setPacketType(ClientboundLoginPackets.LOGIN_DISCONNECT);
                wrapper.write(Types.COMPONENT, ComponentUtil.plainToJson("This server does not support online mode logins of clients older than 26.4"));
                return;
            }

            final byte[] challenge = LegacyEncryption.createChallenge();
            storables.setKeyExchange(new ProtocolStorables26_4.KeyExchange(salt, serverId, serverKey, shouldAuthenticate, challenge));

            wrapper.write(Types.STRING, LEGACY_SERVER_ID);
            wrapper.write(Types.BYTE_ARRAY_PRIMITIVE, LEGACY_KEY_PAIR.get().getPublic().getEncoded());
            wrapper.write(Types.BYTE_ARRAY_PRIMITIVE, challenge);
            wrapper.write(Types.BOOLEAN, shouldAuthenticate);
        } catch (final GeneralSecurityException e) {
            throw new IllegalStateException("Failed to handle encryption request", e);
        }
    }

    private void handleEncryptionResponse(final PacketWrapper wrapper) {
        final UserConnection user = wrapper.user();
        if (user.isClientSide()) {
            return;
        }

        final byte[] encryptedSecretKey = wrapper.read(Types.BYTE_ARRAY_PRIMITIVE);
        final byte[] encryptedChallenge = wrapper.read(Types.BYTE_ARRAY_PRIMITIVE);
        final ProtocolStorables26_4 storables = user.storables(this);
        final ProtocolStorables26_4.KeyExchange keyExchange = Objects.requireNonNull(storables.keyExchange(), "Not in key exchange");
        final String username = Objects.requireNonNull(storables.username(), "Player name not initialized");
        storables.setKeyExchange(null);
        try {
            final KeyPair legacyKeyPair = LEGACY_KEY_PAIR.get();
            // 1.19-1.19.2 clients that sign the challenge instead have it passed on as is by earlier protocols
            final byte[] challenge = encryptedChallenge.length == keyExchange.challenge().length
                ? encryptedChallenge : LegacyEncryption.decrypt(legacyKeyPair.getPrivate(), encryptedChallenge);
            if (!MessageDigest.isEqual(keyExchange.challenge(), challenge)) {
                wrapper.cancel();
                disconnect(user, "Invalid key exchange");
                return;
            }

            final SecretKey secretKey = LegacyEncryption.decodeSecretKey(LegacyEncryption.decrypt(legacyKeyPair.getPrivate(), encryptedSecretKey));
            final KeyPair keyPair = SessionKeys26_4.createKeyPair();
            final SessionKeys26_4 sessionKeys = SessionKeys26_4.create(
                false, keyPair, username, keyExchange.serverKey(), keyExchange.serverId(),
                user.getProtocolInfo().serverProtocolVersion().getOriginalVersion(), keyExchange.salt(), keyExchange.shouldAuthenticate()
            );
            if (keyExchange.shouldAuthenticate()) {
                final String clientHash = LegacyEncryption.serverHash(LEGACY_SERVER_ID, legacyKeyPair.getPublic(), secretKey);
                Via.getManager().getProviders().get(SessionAuthenticationProvider.class).redirectSessionCheck(user, sessionKeys.authenticationDigest(), clientHash);
            }

            // Old clients enable encryption right after sending the key, the server only once the options have been applied
            ConnectionCiphers.add(user.getChannel().pipeline(),
                LegacyEncryption.cipher(Cipher.DECRYPT_MODE, secretKey), LegacyEncryption.cipher(Cipher.ENCRYPT_MODE, secretKey));
            storables.setPendingCipherSwap(true);

            wrapper.write(Types.BYTE_ARRAY_PRIMITIVE, keyPair.getPublic().getEncoded());
            wrapper.write(Types.KEY_SIGNATURE_BYTES, sessionKeys.integrityDigest());
        } catch (final GeneralSecurityException e) {
            wrapper.cancel();
            disconnect(user, "Invalid key exchange");
        }
    }

    private static void disconnect(final UserConnection user, final String reason) {
        final PacketWrapper disconnect = PacketWrapper.create(ClientboundLoginPackets.LOGIN_DISCONNECT, user);
        disconnect.write(Types.COMPONENT, ComponentUtil.plainToJson(reason));
        disconnect.sendFuture(Protocol26_4To26_3.class).addListener(future -> user.getChannel().close());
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
        providers.register(KeyExchangeProvider.class, KeyExchangeProvider.UNSUPPORTED);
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
