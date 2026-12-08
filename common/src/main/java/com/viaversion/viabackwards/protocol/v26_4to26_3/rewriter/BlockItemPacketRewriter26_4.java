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

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.IntTag;
import com.viaversion.viabackwards.api.rewriters.BackwardsStructuredItemRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.Mappings;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.DeathProtection;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.minecraft.item.data.SuspiciousStewEffect;
import com.viaversion.viaversion.api.minecraft.item.data.TooltipDisplay;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ApplyStatusEffects;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ConsumeEffect;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType1_21_5;
import com.viaversion.viaversion.api.type.types.chunk.ChunkBiomesType26_4;
import com.viaversion.viaversion.libs.fastutil.ints.IntArrayList;
import com.viaversion.viaversion.libs.fastutil.ints.IntList;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.util.MathUtil;
import java.util.ArrayList;
import java.util.List;
import org.checkerframework.checker.nullness.qual.Nullable;

import static com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockItemPacketRewriter26_4.downgradeData;
import static com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockItemPacketRewriter26_4.upgradeData;

public final class BlockItemPacketRewriter26_4 extends BackwardsStructuredItemRewriter<ClientboundPacket26_4, ServerboundPacket26_3, Protocol26_4To26_3> {

    private static final int JUKEBOX_MENU_TYPE = 8;

    public BlockItemPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);
    }

    @Override
    protected void registerPackets() {
        protocol.replaceClientbound(ClientboundPackets26_4.EXPLODE, wrapper -> {
            wrapper.passthrough(Types.DOUBLE); // Center X
            wrapper.passthrough(Types.DOUBLE); // Center Y
            wrapper.passthrough(Types.DOUBLE); // Center Z
            wrapper.passthrough(Types.FLOAT); // Radius
            wrapper.passthrough(Types.INT); // Block count

            // Knockback is sent via ADD_ENTITY_MOTION in 26.4
            wrapper.write(Types.BOOLEAN, false);

            final Particle explosionParticle;
            if (wrapper.read(Types.BOOLEAN)) {
                explosionParticle = wrapper.read(protocol.getParticleRewriter().particleType());
                protocol.getParticleRewriter().rewriteParticle(wrapper.user(), explosionParticle);
            } else {
                explosionParticle = invisibleAirParticle();
            }
            wrapper.write(protocol.getParticleRewriter().mappedParticleType(), explosionParticle);

            final boolean playSound;
            final Holder<SoundEvent> mappedSound;
            if (wrapper.read(Types.BOOLEAN)) {
                final Holder<SoundEvent> rewritten = protocol.getParticleRewriter().rewriteOptionalSound(wrapper.read(Types.SOUND_EVENT));
                if (rewritten != null) {
                    mappedSound = rewritten;
                    playSound = true;
                } else {
                    mappedSound = intentionallyEmptySoundHolder();
                    playSound = false;
                }
            } else {
                mappedSound = intentionallyEmptySoundHolder();
                playSound = false;
            }
            wrapper.write(Types.SOUND_EVENT, mappedSound);

            final int blockParticleCount = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < blockParticleCount; i++) {
                final Particle particle = wrapper.read(protocol.getParticleRewriter().particleType());
                protocol.getParticleRewriter().rewriteParticle(wrapper.user(), particle);
                wrapper.write(protocol.getParticleRewriter().mappedParticleType(), particle);
                wrapper.passthrough(Types.FLOAT); // Scaling
                wrapper.passthrough(Types.FLOAT); // Speed
                wrapper.passthrough(Types.VAR_INT); // Weight
            }

            wrapper.write(Types.BOOLEAN, playSound);
        });

        protocol.registerClientbound(ClientboundPackets26_4.ADD_ENTITY_MOTION, ClientboundPackets26_3.EXPLODE, wrapper -> {
            final int entityId = wrapper.read(Types.VAR_INT);
            final Vector3d impulse = wrapper.read(Types.LOW_PRECISION_VECTOR);
            if (entityId != protocol.getEntityRewriter().tracker(wrapper.user()).clientEntityId()) {
                // 26.3 has no additive entity motion packet for non-player entities
                wrapper.cancel();
                return;
            }

            // Use a silent, particle-less explosion with playerKnockback to add velocity to the local player
            wrapper.write(Types.DOUBLE, 0D); // Center X
            wrapper.write(Types.DOUBLE, -1000D); // Center Y
            wrapper.write(Types.DOUBLE, 0D); // Center Z
            wrapper.write(Types.FLOAT, 0F); // Radius
            wrapper.write(Types.INT, 0); // Block count
            wrapper.write(Types.BOOLEAN, true); // Has player knockback
            wrapper.write(Types.DOUBLE, impulse.x());
            wrapper.write(Types.DOUBLE, impulse.y());
            wrapper.write(Types.DOUBLE, impulse.z());
            wrapper.write(protocol.getParticleRewriter().mappedParticleType(), invisibleAirParticle());
            wrapper.write(Types.SOUND_EVENT, intentionallyEmptySoundHolder());
            wrapper.write(Types.VAR_INT, 0); // Empty block particles
            wrapper.write(Types.BOOLEAN, false); // Play sound
        });

        protocol.registerClientbound(ClientboundPackets26_4.CHUNKS_BIOMES, wrapper -> {
            final EntityTracker tracker = protocol.getEntityRewriter().tracker(wrapper.user());
            final int globalPaletteBiomeBits = MathUtil.ceilLog2(tracker.biomesSent());
            final Type<DataPalette[]> biomesType = new ChunkBiomesType26_4(tracker.currentWorldSectionHeight(), globalPaletteBiomeBits);
            final Type<DataPalette[]> mappedBiomesType = new ChunkBiomesType1_21_5(tracker.currentWorldSectionHeight(), globalPaletteBiomeBits);

            final int size = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < size; i++) {
                wrapper.passthrough(Types.CHUNK_POSITION);
                final DataPalette[] biomes = wrapper.read(biomesType);
                for (int s = 0; s < biomes.length; s++) {
                    biomes[s] = BlockPacketRewriter26_4.downsampleBiomePalette(biomes[s]);
                }
                wrapper.write(mappedBiomesType, biomes);
            }
        });

        protocol.replaceClientbound(ClientboundPackets26_4.OPEN_SCREEN, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final int unmappedMenuType = wrapper.read(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            storables.setJukeboxContainerId(unmappedMenuType == JUKEBOX_MENU_TYPE ? containerId : -1);

            final Mappings menuMappings = protocol.getMappingData().getMenuMappings();
            final int mappedMenuType = menuMappings != null ? menuMappings.getNewId(unmappedMenuType) : unmappedMenuType;
            if (mappedMenuType == -1) {
                wrapper.cancel();
                return;
            }
            wrapper.write(Types.VAR_INT, mappedMenuType);
            if (protocol.getComponentRewriter() != null) {
                protocol.getComponentRewriter().passthroughAndProcess(wrapper);
            }
        });

        protocol.registerClientbound(ClientboundPackets26_4.CONTAINER_SET_DATA, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            if (storables.jukeboxContainerId() == containerId) {
                // JukeboxMenu (mapped to generic_9x3) has 1 data slot (playingNextPos), whereas ChestMenu has 0
                wrapper.cancel();
            }
        });

        protocol.registerClientbound(ClientboundPackets26_4.CONTAINER_CLOSE, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            if (storables.jukeboxContainerId() == containerId) {
                storables.setJukeboxContainerId(-1);
            }
        });

        protocol.registerServerbound(ServerboundPackets26_3.CONTAINER_CLOSE, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            if (storables.jukeboxContainerId() == containerId) {
                storables.setJukeboxContainerId(-1);
            }
        });
    }

    private Particle invisibleAirParticle() {
        final int blockParticleId = protocol.getMappingData().getParticleMappings().mappedId("block");
        final Particle particle = new Particle(blockParticleId);
        particle.add(Types.VAR_INT, 0); // minecraft:air renders no terrain particle on the client
        return particle;
    }

    private static Holder<SoundEvent> intentionallyEmptySoundHolder() {
        final int id = Protocol26_3To26_4.MAPPINGS.intentionallyEmptySoundId();
        return id != -1 ? Holder.of(id) : Holder.of(new SoundEvent("minecraft:intentionally_empty", null));
    }

    @Override
    protected void handleItemDataComponentsToClient(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToClient(connection, item, container);
        downgradeData(container);
        filterUnsupportedPotionsAndEffects(container);
    }

    @Override
    protected void handleItemDataComponentsToServer(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToServer(connection, item, container);
        upgradeData(container);
    }

    @Override
    protected void backupInconvertibleData(final UserConnection connection, final Item item, final StructuredDataContainer dataContainer, final CompoundTag backupTag) {
        super.backupInconvertibleData(connection, item, dataContainer, backupTag);

        final TooltipDisplay tooltipDisplay = dataContainer.get(StructuredDataKey.TOOLTIP_DISPLAY26_4);
        if (tooltipDisplay != null && !tooltipDisplay.splitLines()) {
            backupTag.putBoolean("tooltip_split_lines", false);
        }

        final PotionContents potionContents = dataContainer.get(StructuredDataKey.POTION_CONTENTS1_21_2);
        final Mappings potionMappings = protocol.getMappingData().getPotionMappings();
        if (potionContents != null && potionContents.potion() != null && potionMappings != null && potionMappings.getNewId(potionContents.potion()) == -1) {
            backupTag.putInt("potion", potionContents.potion());
        }
    }

    @Override
    protected void restoreBackupData(final Item item, final StructuredDataContainer container, final CompoundTag customData) {
        super.restoreBackupData(item, container, customData);
        if (!(customData.remove(nbtTagName("backup")) instanceof final CompoundTag backupTag)) {
            return;
        }

        if (backupTag.contains("tooltip_split_lines")) {
            final boolean splitLines = backupTag.getBoolean("tooltip_split_lines");
            container.replace(StructuredDataKey.TOOLTIP_DISPLAY, display ->
                new TooltipDisplay(splitLines, display.hideTooltip(), display.hiddenComponents()));
        }

        final IntTag potionTag = backupTag.getIntTag("potion");
        if (potionTag != null) {
            container.replace(StructuredDataKey.POTION_CONTENTS1_21_2, contents ->
                new PotionContents(potionTag.asInt(), contents.customColor(), contents.customEffects(), contents.customName()));
        }
    }

    private void filterUnsupportedPotionsAndEffects(final StructuredDataContainer container) {
        final Mappings potionMappings = protocol.getMappingData().getPotionMappings();
        final Mappings mobEffectMappings = protocol.getMappingData().getMobEffectMappings();

        final PotionContents potionContents = container.get(StructuredDataKey.POTION_CONTENTS1_21_2);
        if (potionContents != null) {
            Integer potion = potionContents.potion();
            if (potion != null && potionMappings != null) {
                final int mappedPotion = potionMappings.getNewId(potion);
                potion = mappedPotion == -1 ? null : mappedPotion;
            }
            final PotionEffect[] filteredEffects = filterPotionEffects(potionContents.customEffects(), mobEffectMappings);
            if (potion != potionContents.potion() || filteredEffects != potionContents.customEffects()) {
                container.set(StructuredDataKey.POTION_CONTENTS1_21_2, new PotionContents(potion, potionContents.customColor(), filteredEffects, potionContents.customName()));
            }
        }

        if (mobEffectMappings == null) {
            return;
        }

        final SuspiciousStewEffect[] stewEffects = container.get(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS);
        if (stewEffects != null) {
            final SuspiciousStewEffect[] filteredStew = filterStewEffects(stewEffects, mobEffectMappings);
            if (filteredStew != stewEffects) {
                container.set(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, filteredStew);
            }
        }

        final Consumable1_21_2 consumable = container.get(StructuredDataKey.CONSUMABLE26_3);
        if (consumable != null) {
            final ConsumeEffect<?>[] filteredConsume = filterConsumeEffects(consumable.consumeEffects(), mobEffectMappings);
            if (filteredConsume != consumable.consumeEffects()) {
                container.set(StructuredDataKey.CONSUMABLE26_3, new Consumable1_21_2(
                    consumable.consumeSeconds(),
                    consumable.animationType(),
                    consumable.sound(),
                    consumable.hasConsumeParticles(),
                    filteredConsume
                ));
            }
        }

        final DeathProtection deathProtection = container.get(StructuredDataKey.DEATH_PROTECTION26_3);
        if (deathProtection != null) {
            final ConsumeEffect<?>[] filteredDeath = filterConsumeEffects(deathProtection.deathEffects(), mobEffectMappings);
            if (filteredDeath != deathProtection.deathEffects()) {
                container.set(StructuredDataKey.DEATH_PROTECTION26_3, new DeathProtection(filteredDeath));
            }
        }
    }

    private static PotionEffect[] filterPotionEffects(final PotionEffect[] effects, @Nullable final Mappings mobEffectMappings) {
        if (mobEffectMappings == null || effects.length == 0) {
            return effects;
        }
        List<PotionEffect> filtered = null;
        for (int i = 0; i < effects.length; i++) {
            final PotionEffect effect = effects[i];
            final int mappedId = mobEffectMappings.getNewId(effect.effect());
            if (mappedId == -1 || mappedId != effect.effect()) {
                if (filtered == null) {
                    filtered = new ArrayList<>(effects.length);
                    for (int j = 0; j < i; j++) {
                        filtered.add(effects[j]);
                    }
                }
                if (mappedId != -1) {
                    filtered.add(new PotionEffect(mappedId, effect.effectData()));
                }
            } else if (filtered != null) {
                filtered.add(effect);
            }
        }
        return filtered != null ? filtered.toArray(new PotionEffect[0]) : effects;
    }

    private static SuspiciousStewEffect[] filterStewEffects(final SuspiciousStewEffect[] effects, final Mappings mobEffectMappings) {
        if (effects.length == 0) {
            return effects;
        }
        List<SuspiciousStewEffect> filtered = null;
        for (int i = 0; i < effects.length; i++) {
            final SuspiciousStewEffect effect = effects[i];
            final int mappedId = mobEffectMappings.getNewId(effect.mobEffect());
            if (mappedId == -1 || mappedId != effect.mobEffect()) {
                if (filtered == null) {
                    filtered = new ArrayList<>(effects.length);
                    for (int j = 0; j < i; j++) {
                        filtered.add(effects[j]);
                    }
                }
                if (mappedId != -1) {
                    filtered.add(new SuspiciousStewEffect(mappedId, effect.duration()));
                }
            } else if (filtered != null) {
                filtered.add(effect);
            }
        }
        return filtered != null ? filtered.toArray(new SuspiciousStewEffect[0]) : effects;
    }

    @SuppressWarnings("unchecked")
    private static ConsumeEffect<?>[] filterConsumeEffects(final ConsumeEffect<?>[] effects, final Mappings mobEffectMappings) {
        if (effects.length == 0) {
            return effects;
        }
        ConsumeEffect<?>[] updated = effects;
        for (int i = 0; i < effects.length; i++) {
            final ConsumeEffect<?> effect = effects[i];
            if (effect.value() instanceof final ApplyStatusEffects apply) {
                final PotionEffect[] filtered = filterPotionEffects(apply.effects(), mobEffectMappings);
                if (filtered != apply.effects()) {
                    if (updated == effects) {
                        updated = effects.clone();
                    }
                    updated[i] = new ConsumeEffect<>(effect.id(), ApplyStatusEffects.TYPE, new ApplyStatusEffects(filtered, apply.probability()));
                }
            } else if (effect.value() instanceof final HolderSet holderSet && holderSet.hasIds()) {
                final int[] ids = holderSet.ids();
                final IntList mapped = new IntArrayList(ids.length);
                boolean changed = false;
                for (final int id : ids) {
                    final int mappedId = mobEffectMappings.getNewId(id);
                    if (mappedId == -1) {
                        changed = true;
                    } else {
                        if (mappedId != id) {
                            changed = true;
                        }
                        mapped.add(mappedId);
                    }
                }
                if (changed) {
                    if (updated == effects) {
                        updated = effects.clone();
                    }
                    updated[i] = new ConsumeEffect<>(effect.id(), (Type<HolderSet>) effect.type(), HolderSet.of(mapped.toIntArray()));
                }
            }
        }
        return updated;
    }
}
