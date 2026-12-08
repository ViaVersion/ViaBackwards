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

import com.viaversion.nbt.tag.ByteArrayTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsStructuredItemRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.DeathProtection;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.minecraft.item.data.SuspiciousStewEffect;
import com.viaversion.viaversion.api.minecraft.item.data.TooltipDisplay;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ApplyStatusEffects;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ConsumeEffect;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.util.Key;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import org.checkerframework.checker.nullness.qual.Nullable;

public final class BlockItemPacketRewriter26_4 extends BackwardsStructuredItemRewriter<ClientboundPacket26_4, ServerboundPacket26_3, Protocol26_4To26_3> {

    static final String FREEZING = "freezing";
    private static final String LONG_FREEZING = "long_freezing";
    private static final String EMPTY_SOUND = "intentionally_empty";
    private static final int FREEZING_EFFECT = 40;
    private static final int FREEZING_POTION = 46;
    private static final int LONG_FREEZING_POTION = 47;
    private static final int FREEZING_COLOR = 0x9EEEEE;
    private static final int JUKEBOX_MENU_TYPE = 8;

    public BlockItemPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);
    }

    @Override
    public void registerPackets() {
        protocol.replaceClientbound(ClientboundPackets26_4.OPEN_SCREEN, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final int menuType = wrapper.read(Types.VAR_INT);
            final int mappedMenuType = protocol.getMappingData().getMenuMappings().getNewId(menuType);
            if (mappedMenuType == -1) {
                wrapper.cancel();
                return;
            }

            wrapper.write(Types.VAR_INT, mappedMenuType);
            protocol.getComponentRewriter().passthroughAndProcess(wrapper);

            // Jukeboxes are sent as chests, which don't have any data slots
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            storables.setJukeboxContainerId(menuType == JUKEBOX_MENU_TYPE ? containerId : -1);
        });

        protocol.registerClientbound(ClientboundPackets26_4.CONTAINER_SET_DATA, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            if (storables.jukeboxContainerId() == containerId) {
                // Remove the playlist position
                wrapper.cancel();
            }
        });
    }

    @Override
    protected void handleItemDataComponentsToClient(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToClient(connection, item, container);

        container.replaceKey(StructuredDataKey.TOOLTIP_DISPLAY26_4, StructuredDataKey.TOOLTIP_DISPLAY);
        // Absent sounds are no longer played, older versions use an empty sound instead
        container.replace(StructuredDataKey.CONSUMABLE26_4, StructuredDataKey.CONSUMABLE26_3, consumable -> new Consumable1_21_2(
            consumable.consumeSeconds(), consumable.animationType(), soundOrEmpty(consumable.sound()), consumable.hasConsumeParticles(), consumable.consumeEffects()
        ));
        container.replace(StructuredDataKey.EQUIPPABLE26_4, StructuredDataKey.EQUIPPABLE1_21_6, equippable -> new Equippable(
            equippable.equipmentSlot(), soundOrEmpty(equippable.soundEvent()), equippable.model(), equippable.cameraOverlay(), equippable.allowedEntities(),
            equippable.dispensable(), equippable.swappable(), equippable.damageOnHurt(), equippable.equipOnInteract(), equippable.canBeSheared(),
            soundOrEmpty(equippable.shearingSound())
        ));
    }

    @Override
    protected void handleRewritablesToServer(final UserConnection connection, final StructuredDataContainer container) {
        // Has to happen before the sounds are remapped, as the empty sound no longer exists
        container.replace(StructuredDataKey.CONSUMABLE26_3, StructuredDataKey.CONSUMABLE26_4, consumable -> new Consumable1_21_2(
            consumable.consumeSeconds(), consumable.animationType(), soundOrAbsent(consumable.sound()), consumable.hasConsumeParticles(), consumable.consumeEffects()
        ));
        container.replace(StructuredDataKey.EQUIPPABLE1_21_6, StructuredDataKey.EQUIPPABLE26_4, equippable -> new Equippable(
            equippable.equipmentSlot(), soundOrAbsent(equippable.soundEvent()), equippable.model(), equippable.cameraOverlay(), equippable.allowedEntities(),
            equippable.dispensable(), equippable.swappable(), equippable.damageOnHurt(), equippable.equipOnInteract(), equippable.canBeSheared(),
            soundOrAbsent(equippable.shearingSound())
        ));
        super.handleRewritablesToServer(connection, container);
    }

    @Override
    protected void handleItemDataComponentsToServer(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToServer(connection, item, container);
        container.replaceKey(StructuredDataKey.TOOLTIP_DISPLAY, StructuredDataKey.TOOLTIP_DISPLAY26_4);
    }

    @Override
    protected void backupInconvertibleData(final UserConnection connection, final Item item, final StructuredDataContainer dataContainer, final CompoundTag backupTag) {
        super.backupInconvertibleData(connection, item, dataContainer, backupTag);

        final Tag dispenseBehavior = dataContainer.get(StructuredDataKey.DISPENSE_BEHAVIOR);
        if (dispenseBehavior != null) {
            backupTag.put("dispense_behavior", dispenseBehavior.copy());
        }

        final TooltipDisplay tooltipDisplay = dataContainer.get(StructuredDataKey.TOOLTIP_DISPLAY26_4);
        if (tooltipDisplay != null && !tooltipDisplay.splitLines()) {
            backupTag.putBoolean("tooltip_no_split_lines", true);
        }

        // Freezing potions and effects don't exist in 26.3, keep the original data and remove them
        final PotionContents potionContents = dataContainer.get(StructuredDataKey.POTION_CONTENTS1_21_2);
        if (potionContents != null) {
            final boolean freezingPotion = potionContents.potion() != null && (potionContents.potion() == FREEZING_POTION || potionContents.potion() == LONG_FREEZING_POTION);
            final PotionEffect[] customEffects = withoutFreezingEffects(potionContents.customEffects());
            if (freezingPotion || customEffects != null) {
                saveRawData(backupTag, "potion_contents", PotionContents.TYPE1_21_2, potionContents);
                dataContainer.set(StructuredDataKey.POTION_CONTENTS1_21_2, new PotionContents(
                    freezingPotion ? null : potionContents.potion(),
                    freezingPotion && potionContents.customColor() == null ? Integer.valueOf(FREEZING_COLOR) : potionContents.customColor(),
                    customEffects != null ? customEffects : potionContents.customEffects(),
                    potionContents.customName()
                ));
            }
            if (freezingPotion && !dataContainer.has(StructuredDataKey.CUSTOM_NAME)) {
                // The name is taken from the potion
                final String itemIdentifier = protocol.getMappingData().getFullItemMappings().identifier(item.identifier());
                final CompoundTag name = new CompoundTag();
                name.putString("translate", "item.minecraft." + Key.stripMinecraftNamespace(itemIdentifier) + ".effect." + FREEZING);
                name.putBoolean("italic", false);
                dataContainer.set(StructuredDataKey.CUSTOM_NAME, name);
                createCustomTag(item).putBoolean(nbtTagName("added_custom_name"), true);
            }
        }

        final SuspiciousStewEffect[] stewEffects = dataContainer.get(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS);
        if (stewEffects != null && Arrays.stream(stewEffects).anyMatch(effect -> effect.mobEffect() == FREEZING_EFFECT)) {
            saveRawData(backupTag, "suspicious_stew_effects", SuspiciousStewEffect.ARRAY_TYPE, stewEffects);
            dataContainer.set(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, Arrays.stream(stewEffects)
                .filter(effect -> effect.mobEffect() != FREEZING_EFFECT).toArray(SuspiciousStewEffect[]::new));
        }

        final Consumable1_21_2 consumable = dataContainer.get(StructuredDataKey.CONSUMABLE26_4);
        final ConsumeEffect<?>[] consumeEffects = consumable != null ? withoutFreezingEffects(consumable.consumeEffects()) : null;
        if (consumeEffects != null) {
            saveRawData(backupTag, "consumable", Consumable1_21_2.TYPE26_4, consumable);
            dataContainer.set(StructuredDataKey.CONSUMABLE26_4, new Consumable1_21_2(
                consumable.consumeSeconds(), consumable.animationType(), consumable.sound(), consumable.hasConsumeParticles(), consumeEffects
            ));
        }

        final DeathProtection deathProtection = dataContainer.get(StructuredDataKey.DEATH_PROTECTION26_3);
        final ConsumeEffect<?>[] deathEffects = deathProtection != null ? withoutFreezingEffects(deathProtection.deathEffects()) : null;
        if (deathEffects != null) {
            saveRawData(backupTag, "death_protection", DeathProtection.TYPE26_3, deathProtection);
            dataContainer.set(StructuredDataKey.DEATH_PROTECTION26_3, new DeathProtection(deathEffects));
        }
    }

    @Override
    protected void restoreBackupData(final Item item, final StructuredDataContainer container, final CompoundTag customData) {
        super.restoreBackupData(item, container, customData);
        if (!(customData.remove(nbtTagName("backup")) instanceof final CompoundTag backupTag)) {
            return;
        }

        final Tag dispenseBehavior = backupTag.get("dispense_behavior");
        if (dispenseBehavior != null) {
            container.set(StructuredDataKey.DISPENSE_BEHAVIOR, dispenseBehavior);
        }

        if (backupTag.contains("tooltip_no_split_lines")) {
            container.replace(StructuredDataKey.TOOLTIP_DISPLAY, tooltipDisplay -> new TooltipDisplay(false, tooltipDisplay.hideTooltip(), tooltipDisplay.hiddenComponents()));
        }

        restoreRawData(backupTag, "potion_contents", PotionContents.TYPE1_21_2, container, StructuredDataKey.POTION_CONTENTS1_21_2);
        restoreRawData(backupTag, "suspicious_stew_effects", SuspiciousStewEffect.ARRAY_TYPE, container, StructuredDataKey.SUSPICIOUS_STEW_EFFECTS);
        restoreRawData(backupTag, "consumable", Consumable1_21_2.TYPE26_4, container, StructuredDataKey.CONSUMABLE26_4);
        restoreRawData(backupTag, "death_protection", DeathProtection.TYPE26_3, container, StructuredDataKey.DEATH_PROTECTION26_3);
    }

    private Holder<SoundEvent> soundOrEmpty(@Nullable final Holder<SoundEvent> sound) {
        if (sound != null) {
            return sound;
        }

        final int emptySoundId = protocol.getMappingData().getFullSoundMappings().mappedId(EMPTY_SOUND);
        return emptySoundId != -1 ? Holder.of(emptySoundId) : Protocol26_4To26_3.EMPTY_SOUND;
    }

    private @Nullable Holder<SoundEvent> soundOrAbsent(@Nullable final Holder<SoundEvent> sound) {
        if (sound == null) {
            return null;
        }
        if (sound.isDirect()) {
            return Key.equals(sound.value().identifier(), EMPTY_SOUND) ? null : sound;
        }
        return sound.id() == protocol.getMappingData().getFullSoundMappings().mappedId(EMPTY_SOUND) ? null : sound;
    }

    private PotionEffect @Nullable [] withoutFreezingEffects(final PotionEffect[] effects) {
        if (Arrays.stream(effects).noneMatch(effect -> effect.effect() == FREEZING_EFFECT)) {
            return null;
        }
        return Arrays.stream(effects).filter(effect -> effect.effect() != FREEZING_EFFECT).toArray(PotionEffect[]::new);
    }

    private ConsumeEffect<?> @Nullable [] withoutFreezingEffects(final ConsumeEffect<?>[] effects) {
        ConsumeEffect<?>[] updatedEffects = null;
        for (int i = 0; i < effects.length; i++) {
            if (!(effects[i].value() instanceof final ApplyStatusEffects applyEffects)) {
                continue;
            }

            final PotionEffect[] potionEffects = withoutFreezingEffects(applyEffects.effects());
            if (potionEffects == null) {
                continue;
            }

            if (updatedEffects == null) {
                updatedEffects = effects.clone();
            }
            updatedEffects[i] = new ConsumeEffect<>(effects[i].id(), ApplyStatusEffects.TYPE, new ApplyStatusEffects(potionEffects, applyEffects.probability()));
        }
        return updatedEffects;
    }

    private <T> void saveRawData(final CompoundTag backupTag, final String key, final Type<T> type, final T value) {
        // Stored in its network format, as it has to be restored exactly as the server sent it
        final ByteBuf buf = Unpooled.buffer();
        try {
            type.write(buf, value);
            final byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            backupTag.put(key, new ByteArrayTag(data));
        } finally {
            buf.release();
        }
    }

    private <T> void restoreRawData(final CompoundTag backupTag, final String key, final Type<T> type, final StructuredDataContainer container, final StructuredDataKey<T> dataKey) {
        final ByteArrayTag data = backupTag.getByteArrayTag(key);
        if (data == null) {
            return;
        }

        final ByteBuf buf = Unpooled.wrappedBuffer(data.getValue());
        try {
            container.set(dataKey, type.read(buf));
        } finally {
            buf.release();
        }
    }

    static boolean isFreezingPotion(final String potion) {
        return potion.equals(FREEZING) || potion.equals(LONG_FREEZING);
    }
}
