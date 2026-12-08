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
package com.viaversion.viabackwards;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viabackwards.api.data.TranslatableMappings;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viabackwards.protocol.v26_4to26_3.rewriter.BlockPacketRewriter26_4;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.RegistryEntry;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.DataPaletteImpl;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffectData;
import com.viaversion.viaversion.api.minecraft.item.data.SuspiciousStewEffect;
import com.viaversion.viaversion.api.minecraft.item.data.TooltipDisplay;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ApplyStatusEffects;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ConsumeEffect;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType1_21_5;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType26_4;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.exception.CancelException;
import com.viaversion.viaversion.libs.fastutil.ints.IntLinkedOpenHashSet;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundConfigurationPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.CommandRewriter26_4;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

final class Protocol26_4To26_3Test {

    @BeforeAll
    static void initPlatform() throws InterruptedException, IOException {
        PlatformTestBase.ensureLoaded();
    }

    private static Protocol26_4To26_3 protocol() {
        return Via.getManager().getProtocolManager().getProtocol(Protocol26_4To26_3.class);
    }

    private static RecordingUserConnection createConnection() {
        final RecordingUserConnection connection = new RecordingUserConnection();
        connection.getProtocolInfo().setProtocolVersion(ProtocolVersion.v26_3);
        connection.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_4);
        final ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(connection);
        pipeline.add(protocol());
        final CompoundTag overworldTag = new CompoundTag();
        overworldTag.putInt("min_y", -64);
        overworldTag.putInt("height", 384);
        protocol().getRegistryDataRewriter().handle(connection, "minecraft:dimension_type", new RegistryEntry[]{new RegistryEntry("minecraft:overworld", overworldTag)});
        return connection;
    }

    private static ByteBuf transformPacket(
        final RecordingUserConnection connection,
        final Direction direction,
        final State state,
        final int packetId,
        final ByteBuf payload
    ) {
        final PacketWrapperImpl wrapper = new PacketWrapperImpl(packetId, payload, connection);
        try {
            protocol().transform(direction, state, wrapper);
        } catch (final CancelException e) {
            return null;
        }
        if (wrapper.isCancelled()) {
            return null;
        }
        final ByteBuf out = Unpooled.buffer();
        wrapper.writeToBuffer(out);
        return out;
    }

    @Test
    void testBootstrapAndMappings() {
        final List<ProtocolPathEntry> path = Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v26_3, ProtocolVersion.v26_4);
        Assertions.assertNotNull(path);
        Assertions.assertEquals(1, path.size());
        Assertions.assertInstanceOf(Protocol26_4To26_3.class, path.get(0).protocol());

        Assertions.assertNotNull(Protocol26_4To26_3.MAPPINGS.getFluidMappings());
        Assertions.assertEquals(2, Protocol26_4To26_3.MAPPINGS.getNewFluidId(1)); // water -> 2
        Assertions.assertEquals(4, Protocol26_4To26_3.MAPPINGS.getNewFluidId(2)); // lava -> 4

        Assertions.assertNotNull(Protocol26_4To26_3.MAPPINGS.getMobEffectMappings());
        Assertions.assertEquals(-1, Protocol26_4To26_3.MAPPINGS.getMobEffectMappings().getNewId(40)); // freezing removed
        Assertions.assertEquals(1, Protocol26_4To26_3.MAPPINGS.getMobEffectMappings().getNewId(1));

        Assertions.assertNotNull(Protocol26_4To26_3.MAPPINGS.getPotionMappings());
        Assertions.assertEquals(-1, Protocol26_4To26_3.MAPPINGS.getPotionMappings().getNewId(46)); // freezing
        Assertions.assertEquals(-1, Protocol26_4To26_3.MAPPINGS.getPotionMappings().getNewId(47)); // long_freezing

        final Map<String, String> translations = TranslatableMappings.getTranslatableMappings("26.4");
        Assertions.assertNotNull(translations);
        Assertions.assertEquals("Icicle", translations.get("block.minecraft.icicle"));
        Assertions.assertEquals("Frostbite", translations.get("entity.minecraft.frostbite"));
        Assertions.assertEquals("Freezing", translations.get("effect.minecraft.freezing"));
        Assertions.assertEquals("Music Disc", translations.get("item.minecraft.music_disc_flurry"));
    }

    @Test
    void testLoginFinishedAndTransfer() {
        final RecordingUserConnection connection = createConnection();
        final UUID profileId = UUID.randomUUID();
        final UUID sessionId = UUID.randomUUID();

        final ByteBuf loginIn = Unpooled.buffer();
        Types.UUID.write(loginIn, profileId);
        Types.STRING.write(loginIn, "Bridge");
        Types.VAR_INT.writePrimitive(loginIn, 0);
        Types.UUID.write(loginIn, sessionId);
        loginIn.writeByte(0x02); // Connection options

        final ByteBuf loginOut = transformPacket(connection, Direction.CLIENTBOUND, State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED.getId(), loginIn);
        Assertions.assertNotNull(loginOut);
        Assertions.assertEquals(ClientboundLoginPackets.LOGIN_FINISHED.getId(), Types.VAR_INT.readPrimitive(loginOut));
        Assertions.assertEquals(profileId, Types.UUID.read(loginOut));
        Assertions.assertEquals("Bridge", Types.STRING.read(loginOut));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(loginOut));
        Assertions.assertEquals(sessionId, Types.UUID.read(loginOut));
        Assertions.assertEquals(0, loginOut.readableBytes());

        // APPLY_OPTIONS in State.LOGIN is cancelled
        final ByteBuf applyOptions = Unpooled.buffer();
        applyOptions.writeByte(0x02);
        Assertions.assertNull(transformPacket(connection, Direction.CLIENTBOUND, State.LOGIN, ClientboundLoginPackets.APPLY_OPTIONS.getId(), applyOptions));

        // Configuration TRANSFER strips properties map
        final ByteBuf transferIn = Unpooled.buffer();
        Types.STRING.write(transferIn, "play.example.com");
        Types.VAR_INT.writePrimitive(transferIn, 25565);
        Types.VAR_INT.writePrimitive(transferIn, 2);
        Types.STRING.write(transferIn, "k1");
        Types.STRING.write(transferIn, "v1");
        Types.STRING.write(transferIn, "k2");
        Types.STRING.write(transferIn, "v2");

        final ByteBuf transferOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.CONFIGURATION, ClientboundConfigurationPackets26_4.TRANSFER.getId(), transferIn
        );
        Assertions.assertNotNull(transferOut);
        Assertions.assertEquals(ClientboundConfigurationPackets26_3.TRANSFER.getId(), Types.VAR_INT.readPrimitive(transferOut));
        Assertions.assertEquals("play.example.com", Types.STRING.read(transferOut));
        Assertions.assertEquals(25565, Types.VAR_INT.readPrimitive(transferOut));
        Assertions.assertEquals(0, transferOut.readableBytes());
    }

    @Test
    void testCommandsDowngradeAndConfigBuffering() {
        final RecordingUserConnection connection = createConnection();
        final FullMappings argMappings = Protocol26_4To26_3.MAPPINGS.getArgumentTypeMappings();
        final int brigadierString26_3 = argMappings.mappedId("brigadier:string");

        // Build 26.4 commands packet covering string split, pattern, time bounds, vec2/vec3, validatable arg, removed registry, and suggestions
        final ByteBuf payload = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(payload, 9);

        // 0: root
        payload.writeByte(0x00);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[]{1, 2, 3, 4, 5, 6, 7, 8});

        // 1: word + literal suggestion
        payload.writeByte(0x12);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "w");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:word"));
        Types.VAR_INT.writePrimitive(payload, CommandRewriter26_4.SUGGESTION_LITERAL);
        Types.STRING_ARRAY.write(payload, new String[]{"alpha", "beta"});

        // 2: quoted_string + available_sounds suggestion
        payload.writeByte(0x12);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "q");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:quoted_string"));
        Types.VAR_INT.writePrimitive(payload, CommandRewriter26_4.SUGGESTION_AVAILABLE_SOUNDS);

        // 3: greedy_string
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "g");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:greedy_string"));

        // 4: pattern (regex + optional component errorMessage)
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "pat");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:pattern"));
        Types.STRING.write(payload, "[a-z]+");
        Types.TRUSTED_OPTIONAL_TAG.write(payload, new StringTag("Invalid"));

        // 5: time Bounds<Int> (min=10, max=200)
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "t");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:time"));
        payload.writeByte(0x03); // hasMin + hasMax
        payload.writeInt(10);
        payload.writeInt(200);

        // 6: vec3 (centerCorrect=false)
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "pos");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:vec3"));
        payload.writeBoolean(false);

        // 7: loot_table (contextKeySetId=1)
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "lt");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:loot_table"));
        Types.VAR_INT.writePrimitive(payload, 1);

        // 8: resource referencing removed registry minecraft:block_sound_set -> brigadier:string(1)
        payload.writeByte(0x02);
        Types.VAR_INT_ARRAY_PRIMITIVE.write(payload, new int[0]);
        Types.STRING.write(payload, "bss");
        Types.VAR_INT.writePrimitive(payload, argMappings.id("minecraft:resource"));
        Types.STRING.write(payload, "minecraft:block_sound_set");

        Types.VAR_INT.writePrimitive(payload, 0); // Root index

        // Send in CONFIGURATION -> must be cancelled and buffered
        final ByteBuf configOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.CONFIGURATION, ClientboundConfigurationPackets26_4.COMMANDS.getId(), payload
        );
        Assertions.assertNull(configOut);
        Assertions.assertTrue(connection.sentPackets().isEmpty());

        // Now send Play LOGIN -> should replay buffered COMMANDS as Play 26.3 COMMANDS!
        final ByteBuf loginPlay = buildMinimalLogin26_4(77);
        final ByteBuf loginPlayOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.LOGIN.getId(), loginPlay
        );
        Assertions.assertNotNull(loginPlayOut);
        connection.runPendingTasks();

        Assertions.assertEquals(1, connection.sentPackets().size());
        final ByteBuf replayed = connection.sentPackets().get(0);
        Assertions.assertEquals(ClientboundPackets26_3.COMMANDS.getId(), Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(9, Types.VAR_INT.readPrimitive(replayed));

        // 0: root
        Assertions.assertEquals(0x00, replayed.readByte());
        Assertions.assertEquals(8, Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed).length);

        // 1: word -> brigadier:string(0) + ask_server
        Assertions.assertEquals(0x12, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("w", Types.STRING.read(replayed));
        Assertions.assertEquals(brigadierString26_3, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals("minecraft:ask_server", Types.STRING.read(replayed));

        // 2: quoted_string -> brigadier:string(1) + available_sounds
        Assertions.assertEquals(0x12, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("q", Types.STRING.read(replayed));
        Assertions.assertEquals(brigadierString26_3, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals("minecraft:available_sounds", Types.STRING.read(replayed));

        // 3: greedy_string -> brigadier:string(2)
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("g", Types.STRING.read(replayed));
        Assertions.assertEquals(brigadierString26_3, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(replayed));

        // 4: pattern -> brigadier:string(1)
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("pat", Types.STRING.read(replayed));
        Assertions.assertEquals(brigadierString26_3, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(replayed));

        // 5: time -> int min=10
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("t", Types.STRING.read(replayed));
        Assertions.assertEquals(argMappings.mappedId("minecraft:time"), Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(10, replayed.readInt());

        // 6: vec3 -> no payload
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("pos", Types.STRING.read(replayed));
        Assertions.assertEquals(argMappings.mappedId("minecraft:vec3"), Types.VAR_INT.readPrimitive(replayed));

        // 7: loot_table -> no payload
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("lt", Types.STRING.read(replayed));
        Assertions.assertEquals(argMappings.mappedId("minecraft:loot_table"), Types.VAR_INT.readPrimitive(replayed));

        // 8: removed registry resource -> brigadier:string(1)
        Assertions.assertEquals(0x02, replayed.readByte());
        Types.VAR_INT_ARRAY_PRIMITIVE.read(replayed);
        Assertions.assertEquals("bss", Types.STRING.read(replayed));
        Assertions.assertEquals(brigadierString26_3, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(replayed));

        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(replayed));
        Assertions.assertEquals(0, replayed.readableBytes());
    }

    @Test
    void testExplodeAndAddEntityMotion() {
        final RecordingUserConnection connection = createConnection();
        protocol().getEntityRewriter().tracker(connection).setClientEntityId(42);

        // 1. EXPLODE with absent particle & absent sound -> fallback air particle + intentionally_empty + playSound=false
        final ByteBuf explodeEmpty = Unpooled.buffer();
        explodeEmpty.writeDouble(1.0);
        explodeEmpty.writeDouble(2.0);
        explodeEmpty.writeDouble(3.0);
        explodeEmpty.writeFloat(4.0F);
        explodeEmpty.writeInt(5);
        explodeEmpty.writeBoolean(false); // No particle
        explodeEmpty.writeBoolean(false); // No sound
        Types.VAR_INT.writePrimitive(explodeEmpty, 0); // No block particles

        final ByteBuf explodeEmptyOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.EXPLODE.getId(), explodeEmpty
        );
        Assertions.assertNotNull(explodeEmptyOut);
        Assertions.assertEquals(ClientboundPackets26_3.EXPLODE.getId(), Types.VAR_INT.readPrimitive(explodeEmptyOut));
        Assertions.assertEquals(1.0, explodeEmptyOut.readDouble());
        Assertions.assertEquals(2.0, explodeEmptyOut.readDouble());
        Assertions.assertEquals(3.0, explodeEmptyOut.readDouble());
        Assertions.assertEquals(4.0F, explodeEmptyOut.readFloat());
        Assertions.assertEquals(5, explodeEmptyOut.readInt());
        Assertions.assertFalse(explodeEmptyOut.readBoolean()); // playerKnockback empty
        final Particle fallbackParticle = VersionedTypes.V26_3.particle.read(explodeEmptyOut);
        Assertions.assertEquals(Protocol26_4To26_3.MAPPINGS.getParticleMappings().mappedId("block"), fallbackParticle.id());
        Assertions.assertEquals(0, fallbackParticle.<Integer>getArgument(0).getValue());
        final Holder<SoundEvent> fallbackSound = Types.SOUND_EVENT.read(explodeEmptyOut);
        Assertions.assertEquals(Protocol26_3To26_4.MAPPINGS.intentionallyEmptySoundId(), fallbackSound.id());
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(explodeEmptyOut));
        Assertions.assertFalse(explodeEmptyOut.readBoolean()); // playSound=false
        Assertions.assertEquals(0, explodeEmptyOut.readableBytes());

        // 2. ADD_ENTITY_MOTION for local player -> silent EXPLODE with playerKnockback
        final ByteBuf motionLocal = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(motionLocal, 42);
        Types.LOW_PRECISION_VECTOR.write(motionLocal, new Vector3d(0.5, 1.25, -0.25));

        final ByteBuf motionOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.ADD_ENTITY_MOTION.getId(), motionLocal
        );
        Assertions.assertNotNull(motionOut);
        Assertions.assertEquals(ClientboundPackets26_3.EXPLODE.getId(), Types.VAR_INT.readPrimitive(motionOut));
        Assertions.assertEquals(0.0, motionOut.readDouble());
        Assertions.assertEquals(-1000.0, motionOut.readDouble());
        Assertions.assertEquals(0.0, motionOut.readDouble());
        Assertions.assertEquals(0.0F, motionOut.readFloat());
        Assertions.assertEquals(0, motionOut.readInt());
        Assertions.assertTrue(motionOut.readBoolean()); // playerKnockback present
        Assertions.assertEquals(0.5, motionOut.readDouble(), 0.01);
        Assertions.assertEquals(1.25, motionOut.readDouble(), 0.01);
        Assertions.assertEquals(-0.25, motionOut.readDouble(), 0.01);
        VersionedTypes.V26_3.particle.read(motionOut);
        Types.SOUND_EVENT.read(motionOut);
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(motionOut));
        Assertions.assertFalse(motionOut.readBoolean()); // playSound=false
        Assertions.assertEquals(0, motionOut.readableBytes());

        // 3. ADD_ENTITY_MOTION for non-player entity -> cancelled
        final ByteBuf motionOther = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(motionOther, 999);
        Types.LOW_PRECISION_VECTOR.write(motionOther, new Vector3d(1.0, 0.0, 0.0));
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.ADD_ENTITY_MOTION.getId(), motionOther
        ));

        // 4. EXPLODE with removed direct 26.4 sound (block.ice.ambient) -> playSound=false + intentionally_empty
        final ByteBuf explodeRemovedSound = Unpooled.buffer();
        explodeRemovedSound.writeDouble(0.0);
        explodeRemovedSound.writeDouble(0.0);
        explodeRemovedSound.writeDouble(0.0);
        explodeRemovedSound.writeFloat(1.0F);
        explodeRemovedSound.writeInt(0);
        explodeRemovedSound.writeBoolean(false); // No particle
        explodeRemovedSound.writeBoolean(true); // Direct removed sound
        Types.SOUND_EVENT.write(explodeRemovedSound, Holder.of(new SoundEvent("minecraft:block.ice.ambient", null)));
        Types.VAR_INT.writePrimitive(explodeRemovedSound, 0);

        final ByteBuf explodeRemovedOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.EXPLODE.getId(), explodeRemovedSound
        );
        Assertions.assertNotNull(explodeRemovedOut);
        Types.VAR_INT.readPrimitive(explodeRemovedOut); // id
        explodeRemovedOut.readDouble();
        explodeRemovedOut.readDouble();
        explodeRemovedOut.readDouble();
        explodeRemovedOut.readFloat();
        explodeRemovedOut.readInt();
        Assertions.assertFalse(explodeRemovedOut.readBoolean()); // no knockback
        VersionedTypes.V26_3.particle.read(explodeRemovedOut);
        Assertions.assertEquals(Protocol26_3To26_4.MAPPINGS.intentionallyEmptySoundId(), Types.SOUND_EVENT.read(explodeRemovedOut).id());
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(explodeRemovedOut));
        Assertions.assertFalse(explodeRemovedOut.readBoolean()); // playSound=false
        Assertions.assertEquals(0, explodeRemovedOut.readableBytes());
    }

    @Test
    void testBiomeDownsampling16To4() {
        final RecordingUserConnection connection = createConnection();
        final EntityTracker tracker = protocol().getEntityRewriter().tracker(connection);
        tracker.setBiomesSent(68);
        tracker.setCurrentWorldSectionHeight(2);

        // Section 0: single-value palette (biome 5)
        final DataPaletteImpl single = new DataPaletteImpl(ChunkSection.SIZE, 1);
        single.addId(5);

        // Section 1: 20 distinct biomes in 16x16x16 (5-bit indirect in 26.4 -> direct/global 7-bit in 26.3!)
        final DataPaletteImpl multi = new DataPaletteImpl(ChunkSection.SIZE, 20);
        for (int qy = 0; qy < 4; qy++) {
            for (int qz = 0; qz < 4; qz++) {
                for (int qx = 0; qx < 4; qx++) {
                    final int biomeId = ((qy * 16 + qz * 4 + qx) % 20);
                    multi.setIdAt((qy << 10) | (qz << 6) | (qx << 2), biomeId);
                }
            }
        }

        final ChunkBiomesType26_4 type26_4 = new ChunkBiomesType26_4(2, 7);
        final ByteBuf in = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(in, 1); // 1 chunk
        in.writeLong(0L); // ChunkPos(0, 0)
        type26_4.write(in, new DataPalette[]{single, multi});

        final ByteBuf out = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.CHUNKS_BIOMES.getId(), in
        );
        Assertions.assertNotNull(out);
        Assertions.assertEquals(ClientboundPackets26_3.CHUNKS_BIOMES.getId(), Types.VAR_INT.readPrimitive(out));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(out));
        Assertions.assertEquals(0L, out.readLong());

        final ChunkBiomesType1_21_5 type26_3 = new ChunkBiomesType1_21_5(2, 7);
        final DataPalette[] decoded = type26_3.read(out);
        Assertions.assertEquals(0, out.readableBytes());
        Assertions.assertEquals(2, decoded.length);
        Assertions.assertEquals(1, decoded[0].size());
        Assertions.assertEquals(5, decoded[0].idByIndex(0));

        for (int qy = 0; qy < 4; qy++) {
            for (int qz = 0; qz < 4; qz++) {
                for (int qx = 0; qx < 4; qx++) {
                    final int expected = (qy * 16 + qz * 4 + qx) % 20;
                    Assertions.assertEquals(expected, decoded[1].idAt((qy << 2 | qz) << 2 | qx));
                }
            }
        }

        // Also test round-trip against ViaVersion's upscaleBiomePalette
        final DataPalette upscaled = com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockPacketRewriter26_4.upscaleBiomePalette(decoded[1]);
        final DataPalette downsampledAgain = BlockPacketRewriter26_4.downsampleBiomePalette(upscaled);
        for (int i = 0; i < ChunkSection.BIOME_SIZE; i++) {
            Assertions.assertEquals(decoded[1].idAt(i), downsampledAgain.idAt(i));
        }
    }

    @Test
    void testMovementSpawnInfoAndPlayerAction() {
        final RecordingUserConnection connection = createConnection();

        // 1. RESPAWN restores seed=0L and isDebug=false
        final ByteBuf respawnIn = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(respawnIn, 0); // dimensionType
        Types.STRING.write(respawnIn, "minecraft:overworld");
        Types.VAR_INT.writePrimitive(respawnIn, 1); // gameType (creative)
        Types.OPTIONAL_VAR_INT.write(respawnIn, 0); // previousGameType
        respawnIn.writeBoolean(false); // isFlat
        respawnIn.writeBoolean(false); // lastDeathLocation absent
        Types.VAR_INT.writePrimitive(respawnIn, 0); // portalCooldown
        Types.VAR_INT.writePrimitive(respawnIn, 63); // seaLevel
        respawnIn.writeByte(0x03); // dataToKeep

        final ByteBuf respawnOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.RESPAWN.getId(), respawnIn
        );
        Assertions.assertNotNull(respawnOut);
        Assertions.assertEquals(ClientboundPackets26_3.RESPAWN.getId(), Types.VAR_INT.readPrimitive(respawnOut));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(respawnOut));
        Assertions.assertEquals("minecraft:overworld", Types.STRING.read(respawnOut));
        Assertions.assertEquals(0L, respawnOut.readLong()); // seed restored
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(respawnOut));
        Assertions.assertEquals(0, Types.OPTIONAL_VAR_INT.read(respawnOut));
        Assertions.assertFalse(respawnOut.readBoolean()); // isDebug restored
        Assertions.assertFalse(respawnOut.readBoolean()); // isFlat
        Assertions.assertFalse(respawnOut.readBoolean()); // lastDeathLocation
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(respawnOut));
        Assertions.assertEquals(63, Types.VAR_INT.readPrimitive(respawnOut));
        Assertions.assertEquals(0x03, respawnOut.readByte());
        Assertions.assertEquals(0, respawnOut.readableBytes());

        // 2. ENTITY_POSITION_SYNC Stepped strips startImmediately (AFTER steps) and yHeadRot
        final ByteBuf syncIn = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(syncIn, 50);
        Types.VAR_INT.writePrimitive(syncIn, 1); // Stepped
        Types.VAR_INT.writePrimitive(syncIn, 1); // 1 step
        syncIn.writeDouble(10.0);
        syncIn.writeDouble(64.0);
        syncIn.writeDouble(-5.0);
        Types.VAR_INT.writePrimitive(syncIn, 3);
        syncIn.writeBoolean(true); // startImmediately (after steps)
        syncIn.writeFloat(90.0F); // yRot
        syncIn.writeFloat(15.0F); // xRot
        syncIn.writeFloat(120.0F); // yHeadRot
        syncIn.writeBoolean(true); // onGround

        final ByteBuf syncOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.ENTITY_POSITION_SYNC.getId(), syncIn
        );
        Assertions.assertNotNull(syncOut);
        Assertions.assertEquals(ClientboundPackets26_3.ENTITY_POSITION_SYNC.getId(), Types.VAR_INT.readPrimitive(syncOut));
        Assertions.assertEquals(50, Types.VAR_INT.readPrimitive(syncOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(syncOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(syncOut));
        Assertions.assertEquals(10.0, syncOut.readDouble());
        Assertions.assertEquals(64.0, syncOut.readDouble());
        Assertions.assertEquals(-5.0, syncOut.readDouble());
        Assertions.assertEquals(3, Types.VAR_INT.readPrimitive(syncOut));
        Assertions.assertEquals(90.0F, syncOut.readFloat());
        Assertions.assertEquals(15.0F, syncOut.readFloat());
        Assertions.assertTrue(syncOut.readBoolean());
        Assertions.assertEquals(0, syncOut.readableBytes());

        // 3. MOVE_ENTITY_POS_ROT Stepped strips startImmediately (BEFORE steps)
        final ByteBuf moveIn = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(moveIn, 50);
        Types.VAR_INT.writePrimitive(moveIn, (1 << 1) | 1); // 1 step, onGround=true
        moveIn.writeBoolean(true); // startImmediately (before steps)
        Types.VAR_INT.writePrimitive(moveIn, 2); // ticks
        moveIn.writeShort(10);
        moveIn.writeShort(20);
        moveIn.writeShort(30);
        moveIn.writeByte(40); // yRot
        moveIn.writeByte(50); // xRot

        final ByteBuf moveOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.MOVE_ENTITY_POS_ROT.getId(), moveIn
        );
        Assertions.assertNotNull(moveOut);
        Assertions.assertEquals(ClientboundPackets26_3.MOVE_ENTITY_POS_ROT.getId(), Types.VAR_INT.readPrimitive(moveOut));
        Assertions.assertEquals(50, Types.VAR_INT.readPrimitive(moveOut));
        Assertions.assertEquals(3, Types.VAR_INT.readPrimitive(moveOut));
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(moveOut));
        Assertions.assertEquals(10, moveOut.readShort());
        Assertions.assertEquals(20, moveOut.readShort());
        Assertions.assertEquals(30, moveOut.readShort());
        Assertions.assertEquals(40, moveOut.readByte());
        Assertions.assertEquals(50, moveOut.readByte());
        Assertions.assertEquals(0, moveOut.readableBytes());

        // 4. Serverbound PLAYER_ACTION: 6->6, 7->8 (SWAP_ITEM_WITH_OFFHAND), 8->9 (STAB)
        for (final int[] pair : new int[][]{{6, 6}, {7, 8}, {8, 9}}) {
            final ByteBuf actIn = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(actIn, pair[0]);
            Types.BLOCK_POSITION1_14.write(actIn, new BlockPosition(1, 2, 3));
            actIn.writeByte(0);
            Types.VAR_INT.writePrimitive(actIn, 1);

            final ByteBuf actOut = transformPacket(
                connection, Direction.SERVERBOUND, State.PLAY, ServerboundPackets26_3.PLAYER_ACTION.getId(), actIn
            );
            Assertions.assertNotNull(actOut);
            Assertions.assertEquals(ServerboundPackets26_3.PLAYER_ACTION.getId(), Types.VAR_INT.readPrimitive(actOut));
            Assertions.assertEquals(pair[1], Types.VAR_INT.readPrimitive(actOut));
        }
    }

    @Test
    void testEntityDataAndMobEffects() {
        final RecordingUserConnection connection = createConnection();
        final EntityTracker tracker = protocol().getEntityRewriter().tracker(connection);
        tracker.addEntity(100, EntityTypes26_4.ZOMBIE_VILLAGER);
        tracker.addEntity(101, EntityTypes26_4.FROSTBITE);

        // ZombieVillager: index 19 (DATA_FROSTBITE_CONVERSION_ID) removed, 20..22 -> 19..21
        final List<EntityData> zvData = new ArrayList<>();
        zvData.add(new EntityData(18, VersionedTypes.V26_4.entityDataTypes.booleanType, true));
        zvData.add(new EntityData(19, VersionedTypes.V26_4.entityDataTypes.booleanType, true)); // removed
        zvData.add(new EntityData(20, VersionedTypes.V26_4.entityDataTypes.booleanType, false)); // -> 19
        zvData.add(new EntityData(22, VersionedTypes.V26_4.entityDataTypes.booleanType, true)); // -> 21
        protocol().getEntityRewriter().handleEntityData(100, zvData, connection);

        Assertions.assertEquals(3, zvData.size());
        Assertions.assertEquals(18, zvData.get(0).id());
        Assertions.assertEquals(19, zvData.get(1).id());
        Assertions.assertEquals(21, zvData.get(2).id());

        // Frostbite: index 19 removed; mapEntityTypeWithData(...).tagName() adds custom name data (index 2 & 3)
        final List<EntityData> fbData = new ArrayList<>();
        fbData.add(new EntityData(16, VersionedTypes.V26_4.entityDataTypes.booleanType, false));
        fbData.add(new EntityData(19, VersionedTypes.V26_4.entityDataTypes.booleanType, true));
        protocol().getEntityRewriter().handleEntityData(101, fbData, connection);
        Assertions.assertTrue(fbData.stream().noneMatch(d -> d.id() == 19));
        Assertions.assertTrue(fbData.stream().anyMatch(d -> d.id() == 16));
        Assertions.assertTrue(fbData.stream().anyMatch(d -> d.id() == 2));

        // UPDATE_MOB_EFFECT & REMOVE_MOB_EFFECT: freezing (40) cancelled, speed (1) passed through
        final ByteBuf freezeUpdate = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(freezeUpdate, 100);
        Types.VAR_INT.writePrimitive(freezeUpdate, 40);
        Types.VAR_INT.writePrimitive(freezeUpdate, 0);
        Types.VAR_INT.writePrimitive(freezeUpdate, 200);
        freezeUpdate.writeByte(0);
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.UPDATE_MOB_EFFECT.getId(), freezeUpdate
        ));

        final ByteBuf freezeRemove = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(freezeRemove, 100);
        Types.VAR_INT.writePrimitive(freezeRemove, 40);
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.REMOVE_MOB_EFFECT.getId(), freezeRemove
        ));

        final ByteBuf speedRemove = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(speedRemove, 100);
        Types.VAR_INT.writePrimitive(speedRemove, 1);
        final ByteBuf speedRemoveOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.REMOVE_MOB_EFFECT.getId(), speedRemove
        );
        Assertions.assertNotNull(speedRemoveOut);
        Assertions.assertEquals(ClientboundPackets26_3.REMOVE_MOB_EFFECT.getId(), Types.VAR_INT.readPrimitive(speedRemoveOut));
        Assertions.assertEquals(100, Types.VAR_INT.readPrimitive(speedRemoveOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(speedRemoveOut));
    }

    @Test
    void testItemsDataComponentsAndJukeboxMenu() {
        final RecordingUserConnection connection = createConnection();
        final StructuredDataContainer container = new StructuredDataContainer();
        container.setIdLookup(protocol(), false);

        container.set(StructuredDataKey.TOOLTIP_DISPLAY26_4, new TooltipDisplay(false, false, new IntLinkedOpenHashSet()));
        container.set(StructuredDataKey.CONSUMABLE26_4, new Consumable1_21_2(
            1.6F, 1, null, true,
            new ConsumeEffect<?>[]{
                new ConsumeEffect<>(0, ApplyStatusEffects.TYPE, new ApplyStatusEffects(
                    new PotionEffect[]{
                        new PotionEffect(40, new PotionEffectData(0, 100, false, true, true, null)),
                        new PotionEffect(1, new PotionEffectData(0, 200, false, true, true, null))
                    },
                    1.0F
                ))
            }
        ));
        container.set(StructuredDataKey.EQUIPPABLE26_4, new Equippable(0, null, null, null, null, true, true, true, true, false, null));
        container.set(StructuredDataKey.POTION_CONTENTS1_21_2, new PotionContents(
            46, null,
            new PotionEffect[]{
                new PotionEffect(40, new PotionEffectData(0, 100, false, true, true, null)),
                new PotionEffect(5, new PotionEffectData(0, 200, false, true, true, null))
            },
            null
        ));
        container.set(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffect[]{
            new SuspiciousStewEffect(40, 160),
            new SuspiciousStewEffect(10, 160)
        });

        final StructuredItem item = new StructuredItem(1, 1, container);
        protocol().getItemRewriter().handleItemToClient(connection, item);

        // Verify downgraded components
        final TooltipDisplay display26_3 = item.dataContainer().get(StructuredDataKey.TOOLTIP_DISPLAY);
        Assertions.assertNotNull(display26_3);
        Assertions.assertFalse(item.dataContainer().has(StructuredDataKey.TOOLTIP_DISPLAY26_4));

        final Consumable1_21_2 consumable26_3 = item.dataContainer().get(StructuredDataKey.CONSUMABLE26_3);
        Assertions.assertNotNull(consumable26_3);
        Assertions.assertNotNull(consumable26_3.sound());
        Assertions.assertEquals(Protocol26_3To26_4.MAPPINGS.intentionallyEmptySoundId(), consumable26_3.sound().id());
        final ApplyStatusEffects apply26_3 = (ApplyStatusEffects) consumable26_3.consumeEffects()[0].value();
        Assertions.assertEquals(1, apply26_3.effects().length);
        Assertions.assertEquals(1, apply26_3.effects()[0].effect());

        final Equippable equippable26_3 = item.dataContainer().get(StructuredDataKey.EQUIPPABLE1_21_6);
        Assertions.assertNotNull(equippable26_3);
        Assertions.assertNotNull(equippable26_3.soundEvent());
        Assertions.assertNotNull(equippable26_3.shearingSound());

        final PotionContents potion26_3 = item.dataContainer().get(StructuredDataKey.POTION_CONTENTS1_21_2);
        Assertions.assertNotNull(potion26_3);
        Assertions.assertNull(potion26_3.potion()); // freezing (46) stripped
        Assertions.assertEquals(1, potion26_3.customEffects().length);
        Assertions.assertEquals(5, potion26_3.customEffects()[0].effect());

        final SuspiciousStewEffect[] stew26_3 = item.dataContainer().get(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS);
        Assertions.assertNotNull(stew26_3);
        Assertions.assertEquals(1, stew26_3.length);
        Assertions.assertEquals(10, stew26_3[0].mobEffect());

        // Round-trip back to server -> restores splitLines=false, null sounds, and backed up freezing potion 46!
        protocol().getItemRewriter().handleItemToServer(connection, item);
        final TooltipDisplay displayRestored = item.dataContainer().get(StructuredDataKey.TOOLTIP_DISPLAY26_4);
        Assertions.assertNotNull(displayRestored);
        Assertions.assertFalse(displayRestored.splitLines());
        final Consumable1_21_2 consumableRestored = item.dataContainer().get(StructuredDataKey.CONSUMABLE26_4);
        Assertions.assertNotNull(consumableRestored);
        Assertions.assertNull(consumableRestored.sound());
        final Equippable equippableRestored = item.dataContainer().get(StructuredDataKey.EQUIPPABLE26_4);
        Assertions.assertNotNull(equippableRestored);
        Assertions.assertNull(equippableRestored.soundEvent());
        Assertions.assertNull(equippableRestored.shearingSound());
        final PotionContents potionRestored = item.dataContainer().get(StructuredDataKey.POTION_CONTENTS1_21_2);
        Assertions.assertNotNull(potionRestored);
        Assertions.assertEquals(46, potionRestored.potion());

        // Jukebox menu (id 8 -> generic_9x3 = 2) cancels CONTAINER_SET_DATA for its containerId
        final ByteBuf openJukebox = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(openJukebox, 5); // containerId
        Types.VAR_INT.writePrimitive(openJukebox, 8); // jukebox
        Types.TRUSTED_TAG.write(openJukebox, new StringTag("Jukebox"));
        final ByteBuf openOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.OPEN_SCREEN.getId(), openJukebox
        );
        Assertions.assertNotNull(openOut);
        Assertions.assertEquals(ClientboundPackets26_3.OPEN_SCREEN.getId(), Types.VAR_INT.readPrimitive(openOut));
        Assertions.assertEquals(5, Types.VAR_INT.readPrimitive(openOut));
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(openOut)); // generic_9x3

        final ByteBuf setDataJukebox = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(setDataJukebox, 5);
        setDataJukebox.writeShort(0);
        setDataJukebox.writeShort(3);
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.CONTAINER_SET_DATA.getId(), setDataJukebox
        ));

        final ByteBuf setDataOther = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(setDataOther, 6);
        setDataOther.writeShort(0);
        setDataOther.writeShort(3);
        Assertions.assertNotNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.CONTAINER_SET_DATA.getId(), setDataOther
        ));
    }

    @Test
    void testParticlesRegistriesFluidTagsDebugAndLevelEvent() {
        final RecordingUserConnection connection = createConnection();

        // 1. Particles: current_down and bubble_column_up strip float; freezing -> snowflake
        final Particle currentDown = new Particle(Protocol26_4To26_3.MAPPINGS.getParticleMappings().id("current_down"));
        currentDown.add(Types.FLOAT, 0.75F);
        protocol().getParticleRewriter().rewriteParticle(connection, currentDown);
        Assertions.assertTrue(currentDown.getArguments().isEmpty());

        final Particle bubbleUp = new Particle(Protocol26_4To26_3.MAPPINGS.getParticleMappings().id("bubble_column_up"));
        bubbleUp.add(Types.FLOAT, 0.5F);
        protocol().getParticleRewriter().rewriteParticle(connection, bubbleUp);
        Assertions.assertTrue(bubbleUp.getArguments().isEmpty());

        final Particle freezing = new Particle(Protocol26_4To26_3.MAPPINGS.getParticleMappings().id("freezing"));
        protocol().getParticleRewriter().rewriteParticle(connection, freezing);
        Assertions.assertEquals(Protocol26_4To26_3.MAPPINGS.getParticleMappings().mappedId("snowflake"), freezing.id());

        // 2. Registries: block_sound_set & dispense_behavior removed; dimension_type strips has_sky_occluder;
        //    chicken_sound_variant fills omitted sounds & remaps chicken_picky.step; sulfur_cube_archetype backfills sounds
        final ByteBuf bssPacket = Unpooled.buffer();
        Types.STRING.write(bssPacket, "minecraft:block_sound_set");
        Types.REGISTRY_ENTRY_ARRAY.write(bssPacket, new RegistryEntry[]{new RegistryEntry("minecraft:stone", new CompoundTag())});
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.CONFIGURATION, ClientboundConfigurationPackets26_4.REGISTRY_DATA.getId(), bssPacket
        ));

        final ByteBuf dbPacket = Unpooled.buffer();
        Types.STRING.write(dbPacket, "minecraft:dispense_behavior");
        Types.REGISTRY_ENTRY_ARRAY.write(dbPacket, new RegistryEntry[]{new RegistryEntry("minecraft:boat", new ListTag<>(CompoundTag.class))});
        Assertions.assertNull(transformPacket(
            connection, Direction.CLIENTBOUND, State.CONFIGURATION, ClientboundConfigurationPackets26_4.REGISTRY_DATA.getId(), dbPacket
        ));

        final CompoundTag dimTag = new CompoundTag();
        dimTag.putInt("min_y", -64);
        dimTag.putInt("height", 384);
        final CompoundTag dimAttrs = new CompoundTag();
        dimAttrs.putBoolean("minecraft:visual/has_sky_occluder", true);
        dimAttrs.putInt("minecraft:visual/sky_color", 123);
        dimTag.put("attributes", dimAttrs);
        protocol().getRegistryDataRewriter().handle(connection, "minecraft:dimension_type", new RegistryEntry[]{new RegistryEntry("minecraft:overworld", dimTag)});
        Assertions.assertFalse(dimAttrs.contains("minecraft:visual/has_sky_occluder"));
        Assertions.assertTrue(dimAttrs.contains("minecraft:visual/sky_color"));

        final CompoundTag chickenTag = new CompoundTag();
        final CompoundTag adult = new CompoundTag();
        adult.putString("step_sound", "minecraft:entity.chicken_picky.step");
        chickenTag.put("adult_sounds", adult);
        final CompoundTag baby = new CompoundTag();
        baby.putString("ambient_sound", "minecraft:block.ice.ambient"); // removed 26.4 sound -> intentionally_empty
        chickenTag.put("baby_sounds", baby);
        protocol().getRegistryDataRewriter().handle(connection, "minecraft:chicken_sound_variant", new RegistryEntry[]{new RegistryEntry("minecraft:picky", chickenTag)});
        Assertions.assertEquals("minecraft:intentionally_empty", adult.getString("ambient_sound"));
        Assertions.assertEquals("minecraft:intentionally_empty", adult.getString("hurt_sound"));
        Assertions.assertEquals("minecraft:intentionally_empty", adult.getString("death_sound"));
        Assertions.assertEquals("minecraft:entity.chicken.step", adult.getString("step_sound"));
        Assertions.assertEquals("minecraft:intentionally_empty", baby.getString("ambient_sound"));

        // 3. UPDATE_TAGS: strips block_sound_set and expands fluid water(1) -> [2, 1], lava(2) -> [4, 3]
        final ByteBuf tagsIn = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(tagsIn, 2);
        Types.STRING.write(tagsIn, "minecraft:block_sound_set");
        Types.VAR_INT.writePrimitive(tagsIn, 1);
        Types.STRING.write(tagsIn, "minecraft:sounds_wooden");
        Types.VAR_INT_ARRAY_PRIMITIVE.write(tagsIn, new int[]{0});
        Types.STRING.write(tagsIn, "minecraft:fluid");
        Types.VAR_INT.writePrimitive(tagsIn, 2);
        Types.STRING.write(tagsIn, "minecraft:water");
        Types.VAR_INT_ARRAY_PRIMITIVE.write(tagsIn, new int[]{1});
        Types.STRING.write(tagsIn, "minecraft:lava");
        Types.VAR_INT_ARRAY_PRIMITIVE.write(tagsIn, new int[]{2});

        final ByteBuf tagsOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.CONFIGURATION, ClientboundConfigurationPackets26_4.UPDATE_TAGS.getId(), tagsIn
        );
        Assertions.assertNotNull(tagsOut);
        Assertions.assertEquals(ClientboundConfigurationPackets26_3.UPDATE_TAGS.getId(), Types.VAR_INT.readPrimitive(tagsOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(tagsOut));
        Assertions.assertEquals("minecraft:fluid", Types.STRING.read(tagsOut));
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(tagsOut));
        Assertions.assertEquals("minecraft:water", Types.STRING.read(tagsOut));
        Assertions.assertArrayEquals(new int[]{2, 1}, Types.VAR_INT_ARRAY_PRIMITIVE.read(tagsOut));
        Assertions.assertEquals("minecraft:lava", Types.STRING.read(tagsOut));
        Assertions.assertArrayEquals(new int[]{4, 3}, Types.VAR_INT_ARRAY_PRIMITIVE.read(tagsOut));

        // 4. DEBUG_ENTITY_VALUE (ENTITY_PATHS = 5): strips multi-byte VarInt stuckCountdown
        final ByteBuf debugIn = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(debugIn, 12); // entityId
        Types.VAR_INT.writePrimitive(debugIn, 5); // ENTITY_PATHS
        debugIn.writeBoolean(true); // present
        debugIn.writeBoolean(false); // reached
        debugIn.writeInt(0); // nextNodeIndex
        Types.BLOCK_POSITION1_14.write(debugIn, new BlockPosition(1, 2, 3));
        Types.VAR_INT.writePrimitive(debugIn, 1); // 1 node
        writeDebugNode(debugIn, 1, 2, 3);
        Types.VAR_INT.writePrimitive(debugIn, 0); // openSet
        Types.VAR_INT.writePrimitive(debugIn, 0); // closedSet
        Types.VAR_INT.writePrimitive(debugIn, 1); // 1 targetNode
        writeDebugNode(debugIn, 4, 5, 6);
        debugIn.writeFloat(0.75F); // maxNodeDistance
        Types.VAR_INT.writePrimitive(debugIn, 300); // multi-byte stuckCountdown

        final ByteBuf debugOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.DEBUG_ENTITY_VALUE.getId(), debugIn
        );
        Assertions.assertNotNull(debugOut);
        Assertions.assertEquals(ClientboundPackets26_3.DEBUG_ENTITY_VALUE.getId(), Types.VAR_INT.readPrimitive(debugOut));
        Assertions.assertEquals(12, Types.VAR_INT.readPrimitive(debugOut));
        Assertions.assertEquals(5, Types.VAR_INT.readPrimitive(debugOut));
        Assertions.assertTrue(debugOut.readBoolean());
        Assertions.assertFalse(debugOut.readBoolean());
        Assertions.assertEquals(0, debugOut.readInt());
        Assertions.assertEquals(new BlockPosition(1, 2, 3), Types.BLOCK_POSITION1_14.read(debugOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(debugOut));
        readDebugNode(debugOut);
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(debugOut));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(debugOut));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(debugOut));
        readDebugNode(debugOut);
        Assertions.assertEquals(0.75F, debugOut.readFloat());
        Assertions.assertEquals(0, debugOut.readableBytes());

        // 5. LEVEL_EVENT 2014 remaps block state ID
        final int stone26_4 = Protocol26_4To26_3.MAPPINGS.getBlockStateMappings().size() > 1 ? 1 : 0;
        final int expectedStone26_3 = Protocol26_4To26_3.MAPPINGS.getNewBlockStateId(stone26_4);
        final ByteBuf levelEventIn = Unpooled.buffer();
        levelEventIn.writeInt(2014);
        Types.BLOCK_POSITION1_14.write(levelEventIn, new BlockPosition(0, 64, 0));
        levelEventIn.writeInt(stone26_4);
        levelEventIn.writeBoolean(false);
        final ByteBuf levelEventOut = transformPacket(
            connection, Direction.CLIENTBOUND, State.PLAY, ClientboundPackets26_4.LEVEL_EVENT.getId(), levelEventIn
        );
        Assertions.assertNotNull(levelEventOut);
        Assertions.assertEquals(ClientboundPackets26_3.LEVEL_EVENT.getId(), Types.VAR_INT.readPrimitive(levelEventOut));
        Assertions.assertEquals(2014, levelEventOut.readInt());
        Types.BLOCK_POSITION1_14.read(levelEventOut);
        Assertions.assertEquals(expectedStone26_3, levelEventOut.readInt());
    }

    private static ByteBuf buildMinimalLogin26_4(final int entityId) {
        final ByteBuf buf = Unpooled.buffer();
        buf.writeInt(entityId);
        buf.writeBoolean(false); // hardcore
        Types.STRING_ARRAY.write(buf, new String[]{"minecraft:overworld"});
        Types.VAR_INT.writePrimitive(buf, 20);
        Types.VAR_INT.writePrimitive(buf, 10);
        Types.VAR_INT.writePrimitive(buf, 10);
        buf.writeBoolean(false); // reducedDebugInfo
        buf.writeBoolean(true); // showDeathScreen
        buf.writeBoolean(false); // limitedCrafting
        Types.VAR_INT.writePrimitive(buf, 0); // dimensionType
        Types.STRING.write(buf, "minecraft:overworld");
        Types.VAR_INT.writePrimitive(buf, 0); // gameType
        Types.OPTIONAL_VAR_INT.write(buf, null); // previousGameType
        buf.writeBoolean(false); // isFlat
        buf.writeBoolean(false); // lastDeathLocation
        Types.VAR_INT.writePrimitive(buf, 0); // portalCooldown
        Types.VAR_INT.writePrimitive(buf, 63); // seaLevel
        buf.writeBoolean(false); // enforcesSecureChat
        return buf;
    }

    private static void writeDebugNode(final ByteBuf buf, final int x, final int y, final int z) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeFloat(1.0F);
        buf.writeFloat(0.0F);
        buf.writeBoolean(false);
        Types.VAR_INT.writePrimitive(buf, 0);
        buf.writeFloat(2.0F);
    }

    private static void readDebugNode(final ByteBuf buf) {
        buf.readInt();
        buf.readInt();
        buf.readInt();
        buf.readFloat();
        buf.readFloat();
        buf.readBoolean();
        Types.VAR_INT.readPrimitive(buf);
        buf.readFloat();
    }

    private static final class RecordingUserConnection extends UserConnectionImpl {

        private final List<ByteBuf> sentPackets = new ArrayList<>();
        private final EmbeddedChannel embeddedChannel;

        private RecordingUserConnection() {
            this(new EmbeddedChannel(new ChannelInboundHandlerAdapter()));
        }

        private RecordingUserConnection(final EmbeddedChannel channel) {
            super(channel);
            this.embeddedChannel = channel;
        }

        @Override
        public void sendRawPacket(final ByteBuf packet) {
            sentPackets.add(packet.retain());
        }

        void runPendingTasks() {
            embeddedChannel.runPendingTasks();
        }

        List<ByteBuf> sentPackets() {
            return sentPackets;
        }
    }
}
