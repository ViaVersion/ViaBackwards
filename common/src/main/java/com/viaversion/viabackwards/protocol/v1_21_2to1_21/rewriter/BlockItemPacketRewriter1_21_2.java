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
package com.viaversion.viabackwards.protocol.v1_21_2to1_21.rewriter;

import com.viaversion.nbt.tag.ByteTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.IntTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsFullStructuredItemRewriter;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.Protocol1_21_2To1_21;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.BackwardsStorables1_21_2;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.InventoryStateIdStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.RecipeStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.SignStorage;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.MappingData;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.chunks.Chunk;
import com.viaversion.viaversion.api.minecraft.chunks.ChunkSection;
import com.viaversion.viaversion.api.minecraft.chunks.DataPalette;
import com.viaversion.viaversion.api.minecraft.chunks.PaletteType;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.DamageResistant1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.DeathProtection;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantable;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantments;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.minecraft.item.data.FoodProperties1_20_5;
import com.viaversion.viaversion.api.minecraft.item.data.Instrument1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.ItemModel;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffectData;
import com.viaversion.viaversion.api.minecraft.item.data.Repairable;
import com.viaversion.viaversion.api.minecraft.item.data.UseCooldown;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ApplyStatusEffects;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ConsumeEffect;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.packet.ServerboundPacket1_20_5;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.packet.ServerboundPackets1_20_5;
import com.viaversion.viaversion.protocols.v1_20_5to1_21.packet.ClientboundPackets1_21;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ClientboundPacket1_21_2;
import com.viaversion.viaversion.protocols.v1_21to1_21_2.packet.ClientboundPackets1_21_2;
import com.viaversion.viaversion.rewriter.SoundRewriter;
import com.viaversion.viaversion.util.Key;
import com.viaversion.viaversion.util.Limit;
import com.viaversion.viaversion.util.Unit;
import java.util.ArrayList;
import java.util.List;

import static com.viaversion.viaversion.protocols.v1_21to1_21_2.rewriter.BlockItemPacketRewriter1_21_2.downgradeItemData;
import static com.viaversion.viaversion.protocols.v1_21to1_21_2.rewriter.BlockItemPacketRewriter1_21_2.updateItemData;

public final class BlockItemPacketRewriter1_21_2 extends BackwardsFullStructuredItemRewriter<ClientboundPacket1_21_2, ServerboundPacket1_20_5, Protocol1_21_2To1_21> {

    public BlockItemPacketRewriter1_21_2(final Protocol1_21_2To1_21 protocol) {
        super(protocol);
    }

    @Override
    public void registerPackets() {
        protocol.replaceClientbound(ClientboundPackets1_21_2.LEVEL_CHUNK_WITH_LIGHT, wrapper -> {
            final Chunk chunk = protocol.getBlockRewriter().handleChunk1_18(wrapper);
            protocol.getBlockRewriter().handleBlockEntities(chunk, wrapper.user());

            if (!wrapper.user().getProtocolInfo().protocolVersion().equalTo(ProtocolVersion.v1_21)) {
                return;
            }

            final EntityTracker tracker = wrapper.user().getEntityTracker(protocol);

            final SignStorage storage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).signStorage();
            storage.removeSigns(chunk.getX(), chunk.getZ());

            for (int i = 0; i < chunk.getSections().length; i++) {
                final ChunkSection section = chunk.getSections()[i];
                if (section.getNonAirBlocksCount() == 0) {
                    continue;
                }

                final DataPalette blockPalette = section.palette(PaletteType.BLOCKS);
                final int ySection = i;
                blockPalette.forEachMatchingCoordinate(this::signBlockState, idx ->
                    storage.addSign(new BlockPosition(
                        ChunkSection.xFromIndex(idx) + (chunk.getX() << 4),
                        ChunkSection.yFromIndex(idx) + tracker.currentMinY() + (ySection << 4),
                        ChunkSection.zFromIndex(idx) + (chunk.getZ() << 4)
                    ))
                );
            }
        });

        protocol.replaceClientbound(ClientboundPackets1_21_2.BLOCK_UPDATE, wrapper -> {
            final BlockPosition position = wrapper.passthrough(Types.BLOCK_POSITION1_14);

            final int blockId = wrapper.read(Types.VAR_INT);
            final int mappedBlockId = protocol.getMappingData().getNewBlockStateId(blockId);
            wrapper.write(Types.VAR_INT, mappedBlockId);

            if (!wrapper.user().getProtocolInfo().protocolVersion().equalTo(ProtocolVersion.v1_21)) {
                return;
            }

            final SignStorage storage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).signStorage();
            storage.removeSign(position);
            if (signBlockState(mappedBlockId)) {
                storage.addSign(position);
            }
        });

        protocol.replaceClientbound(ClientboundPackets1_21_2.SECTION_BLOCKS_UPDATE, wrapper -> {
            final long position = wrapper.passthrough(Types.LONG);

            final int chunkX = (int) (position >> 42);
            final int chunkY = (int) (position << 44 >> 44);
            final int chunkZ = (int) (position << 22 >> 42);

            final SignStorage signStorage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).signStorage();

            final boolean equalToV1_21 = wrapper.user().getProtocolInfo().protocolVersion().equalTo(ProtocolVersion.v1_21);

            for (final BlockChangeRecord record : wrapper.passthrough(Types.VAR_LONG_BLOCK_CHANGE_ARRAY)) {
                record.setBlockId(protocol.getMappingData().getNewBlockStateId(record.getBlockId()));

                if (!equalToV1_21) {
                    continue;
                }

                final int x = record.getSectionX() + (chunkX << 4);
                final int y = record.getSectionY() + (chunkY << 4);
                final int z = record.getSectionZ() + (chunkZ << 4);
                final BlockPosition pos = new BlockPosition(x, y, z);
                if (signBlockState(record.getBlockId())) {
                    signStorage.addSign(pos);
                } else {
                    signStorage.removeSign(pos);
                }
            }
        });

        protocol.registerClientbound(ClientboundPackets1_21_2.OPEN_SIGN_EDITOR, wrapper -> {
            if (!wrapper.user().getProtocolInfo().protocolVersion().equalTo(ProtocolVersion.v1_21)) {
                return;
            }

            final BlockPosition position = wrapper.passthrough(Types.BLOCK_POSITION1_14);
            if (!wrapper.user().<BackwardsStorables1_21_2>storables(protocol).signStorage().isSign(position)) {
                wrapper.cancel();
            }
        });

        protocol.replaceClientbound(ClientboundPackets1_21_2.COOLDOWN, wrapper -> {
            final MappingData mappingData = protocol.getMappingData();
            final String itemIdentifier = wrapper.read(Types.STRING);
            final int id = mappingData.getFullItemMappings().id(itemIdentifier);
            if (id != -1) {
                final int mappedId = mappingData.getFullItemMappings().getNewId(id);
                wrapper.write(Types.VAR_INT, mappedId);
            } else {
                wrapper.cancel();
            }
        });

        protocol.registerClientbound(ClientboundPackets1_21_2.SET_CURSOR_ITEM, ClientboundPackets1_21.CONTAINER_SET_SLOT, wrapper -> {
            wrapper.write(Types.BYTE, (byte) -1); // Player inventory
            wrapper.write(Types.VAR_INT, wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().stateId()); // State id; re-use the last known one
            wrapper.write(Types.SHORT, (short) -1); // Cursor
            passthroughClientboundItem(wrapper);
        });

        protocol.replaceClientbound(ClientboundPackets1_21_2.OPEN_SCREEN, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Id

            final int containerType = wrapper.passthrough(Types.VAR_INT);
            if (containerType == 21) {
                // Track smithing table to remove new data
                wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().setSmithingTableOpen(true);
            }

            protocol.getComponentRewriter().passthroughAndProcess(wrapper);
        });

        protocol.replaceClientbound(ClientboundPackets1_21_2.CONTAINER_SET_CONTENT, wrapper -> {
            varIntToUnsignedByte(wrapper);

            final int stateId = wrapper.passthrough(Types.VAR_INT);
            wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().setStateId(stateId);

            final Item[] items = wrapper.read(itemArrayType());
            wrapper.write(mappedItemArrayType(), items);
            for (int i = 0; i < items.length; i++) {
                items[i] = handleItemToClient(wrapper.user(), items[i]);
            }
            passthroughClientboundItem(wrapper);
        });
        protocol.replaceClientbound(ClientboundPackets1_21_2.CONTAINER_SET_SLOT, wrapper -> {
            final int containerId = wrapper.read(Types.VAR_INT);
            wrapper.write(Types.BYTE, (byte) containerId);

            final int stateId = wrapper.passthrough(Types.VAR_INT);
            wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().setStateId(stateId);

            final short slotId = wrapper.passthrough(Types.SHORT);
            final Item item = handleItemToClient(wrapper.user(), wrapper.read(itemType()));

            if (containerId == 0 && slotId >= 5 && slotId <= 8) {
                wrapper.write(mappedItemType(), item.copy());

                // 1.21.2+ servers use set slot packets to update equipment while inside containers, 1.21 only expects
                // it for hotbar/offhand
                final EntityTracker tracker = wrapper.user().getEntityTracker(protocol);
                final PacketWrapper equipment = PacketWrapper.create(ClientboundPackets1_21.SET_EQUIPMENT, wrapper.user());
                equipment.write(Types.VAR_INT, tracker.clientEntityId());
                // helmet-boots is 5-8 in container but 5-2 in equipment
                equipment.write(Types.BYTE, (byte) (10 - slotId));
                equipment.write(mappedItemType(), item);
                equipment.send(Protocol1_21_2To1_21.class);
            } else {
                wrapper.write(mappedItemType(), item);
            }
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.CONTAINER_SET_DATA, wrapper -> {
            varIntToUnsignedByte(wrapper);

            if (wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().smithingTableOpen()) {
                // Cancel new data for smithing table
                wrapper.cancel();
            }
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.CONTAINER_CLOSE, wrapper -> {
            varIntToUnsignedByte(wrapper);
            wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().setSmithingTableOpen(false);
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.SET_HELD_SLOT, ClientboundPackets1_21.SET_CARRIED_ITEM);
        protocol.registerClientbound(ClientboundPackets1_21_2.HORSE_SCREEN_OPEN, this::varIntToUnsignedByte);
        protocol.registerServerbound(ServerboundPackets1_20_5.CONTAINER_CLOSE, wrapper -> {
            byteToVarInt(wrapper);
            wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage().setSmithingTableOpen(false);
        });
        protocol.replaceServerbound(ServerboundPackets1_20_5.CONTAINER_CLICK, wrapper -> {
            byteToVarInt(wrapper);
            if (ignore1_20_5ClickItems(wrapper, itemType(), StructuredItem::empty)) {
                return;
            }

            wrapper.passthrough(Types.VAR_INT); // State id
            wrapper.passthrough(Types.SHORT); // Slot
            wrapper.passthrough(Types.BYTE); // Button
            wrapper.passthrough(Types.VAR_INT); // Mode
            final int length = Limit.max(wrapper.passthrough(Types.VAR_INT), 128);
            for (int i = 0; i < length; i++) {
                wrapper.passthrough(Types.SHORT); // Slot
                wrapper.write(itemType(), handleItemToServer(wrapper.user(), wrapper.read(mappedItemType())));
            }
            wrapper.write(itemType(), handleItemToServer(wrapper.user(), wrapper.read(mappedItemType())));
        });
        protocol.replaceServerbound(ServerboundPackets1_20_5.SET_CREATIVE_MODE_SLOT, wrapper -> {
            if (protocol.getEntityRewriter() != null && !protocol.getEntityRewriter().tracker(wrapper.user()).canInstaBuild()) {
                wrapper.cancel();
                return;
            }

            final short slot = wrapper.passthrough(Types.SHORT);
            final Item item = wrapper.read(mappedItemType());

            // Clearing the inventory via the destroy item slot is the only creative action old clients don't
            // apply locally, but 1.21.2+ servers do not send back the empty contents.
            // Detect the action by checking for linear slot clears and leave other actions alone.
            final InventoryStateIdStorage storage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).inventoryStateIdStorage();
            final boolean empty = Item.isEmpty(item);
            if (empty && slot == storage.nextClearedSlot()) {
                if (slot == 45) {
                    storage.setNextClearedSlot(0);
                    sendEmptyInventorySlots(wrapper.user());
                } else {
                    storage.setNextClearedSlot(slot + 1);
                }
            } else {
                storage.setNextClearedSlot(empty && slot == 0 ? 1 : 0);
            }

            wrapper.write(itemType(), handleItemToServer(wrapper.user(), item));
        });

        protocol.registerServerbound(ServerboundPackets1_20_5.USE_ITEM_ON, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Hand
            wrapper.passthrough(Types.BLOCK_POSITION1_14); // Block position
            wrapper.passthrough(Types.VAR_INT); // Direction
            wrapper.passthrough(Types.FLOAT); // X
            wrapper.passthrough(Types.FLOAT); // Y
            wrapper.passthrough(Types.FLOAT); // Z
            wrapper.passthrough(Types.BOOLEAN); // Inside
            wrapper.write(Types.BOOLEAN, false); // World border hit
        });
        protocol.replaceClientbound(ClientboundPackets1_21_2.EXPLODE, wrapper -> {
            wrapper.passthrough(Types.DOUBLE); // Center X
            wrapper.passthrough(Types.DOUBLE); // Center Y
            wrapper.passthrough(Types.DOUBLE); // Center Z

            // The server will already send block changes separately
            wrapper.write(Types.FLOAT, 0F); // Power
            wrapper.write(Types.VAR_INT, 0); // No blocks affected

            double knockbackX = 0;
            double knockbackY = 0;
            double knockbackZ = 0;
            if (wrapper.read(Types.BOOLEAN)) {
                knockbackX = wrapper.read(Types.DOUBLE);
                knockbackY = wrapper.read(Types.DOUBLE);
                knockbackZ = wrapper.read(Types.DOUBLE);
            }
            wrapper.write(Types.FLOAT, (float) knockbackX);
            wrapper.write(Types.FLOAT, (float) knockbackY);
            wrapper.write(Types.FLOAT, (float) knockbackZ);

            wrapper.write(Types.VAR_INT, 0); // Block interaction type

            final Particle explosionParticle = wrapper.read(VersionedTypes.V1_21.particle());
            protocol.getParticleRewriter().rewriteParticle(wrapper.user(), explosionParticle);
            // As small and large explosion particle
            wrapper.write(VersionedTypes.V1_21_2.particle(), explosionParticle);
            wrapper.write(VersionedTypes.V1_21_2.particle(), explosionParticle);

            new SoundRewriter<>(protocol).soundHolderHandler().handle(wrapper);
        });

        protocol.registerClientbound(ClientboundPackets1_21_2.RECIPE_BOOK_ADD, null, wrapper -> {
            final RecipeStorage recipeStorage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).recipeStorage();
            final int size = wrapper.read(Types.VAR_INT);
            for (int i = 0; i < size; i++) {
                recipeStorage.readRecipe(wrapper);
            }

            final boolean replace = wrapper.read(Types.BOOLEAN);
            if (replace) {
                recipeStorage.clearRecipes();
            }

            recipeStorage.sendRecipes(wrapper.user());
            wrapper.cancel();
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.RECIPE_BOOK_REMOVE, ClientboundPackets1_21.RECIPE, wrapper -> {
            final RecipeStorage recipeStorage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).recipeStorage();
            final int[] ids = wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE);
            recipeStorage.lockRecipes(wrapper, ids);
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.RECIPE_BOOK_SETTINGS, null, wrapper -> {
            final RecipeStorage recipeStorage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).recipeStorage();
            final boolean[] settings = new boolean[RecipeStorage.RECIPE_BOOK_SETTINGS];
            for (int i = 0; i < RecipeStorage.RECIPE_BOOK_SETTINGS; i++) {
                settings[i] = wrapper.read(Types.BOOLEAN);
            }
            recipeStorage.setRecipeBookSettings(settings);

            wrapper.cancel();
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.UPDATE_RECIPES, wrapper -> {
            // Inputs for furnaces etc. Old clients get these from the full recipes
            final int size = wrapper.passthrough(Types.VAR_INT);
            for (int i = 0; i < size; i++) {
                wrapper.read(Types.STRING); // Recipe group
                wrapper.read(Types.VAR_INT_ARRAY_PRIMITIVE); // Items
            }

            final RecipeStorage recipeStorage = wrapper.user().<BackwardsStorables1_21_2>storables(protocol).recipeStorage();
            recipeStorage.readStoneCutterRecipes(wrapper);

            // Send later with the recipe book init
            wrapper.cancel();
        });
        protocol.registerClientbound(ClientboundPackets1_21_2.PLACE_GHOST_RECIPE, wrapper -> {
            this.varIntToByte(wrapper);
            wrapper.cancel(); // Full recipe display, this doesn't look mappable
        });
        protocol.registerServerbound(ServerboundPackets1_20_5.PLACE_RECIPE, wrapper -> {
            this.byteToVarInt(wrapper);

            final String recipe = Key.stripMinecraftNamespace(wrapper.read(Types.STRING));
            wrapper.write(Types.VAR_INT, Integer.parseInt(recipe));
        });
        protocol.registerServerbound(ServerboundPackets1_20_5.RECIPE_BOOK_SEEN_RECIPE, wrapper -> {
            final String recipe = Key.stripMinecraftNamespace(wrapper.read(Types.STRING));
            wrapper.write(Types.VAR_INT, Integer.parseInt(recipe));
        });

        protocol.registerClientbound(ClientboundPackets1_21_2.SET_PLAYER_INVENTORY, ClientboundPackets1_21.CONTAINER_SET_SLOT, wrapper -> {
            wrapper.write(Types.BYTE, (byte) -2); // Player inventory
            wrapper.write(Types.VAR_INT, 0); // 0 state id
            final int slot = wrapper.read(Types.VAR_INT);
            wrapper.write(Types.SHORT, (short) slot);
            passthroughClientboundItem(wrapper);
        });
    }

    private void sendEmptyInventorySlots(final UserConnection connection) {
        final BackwardsStorables1_21_2 storables = connection.storables(protocol);
        final int stateId = storables.inventoryStateIdStorage().stateId();
        for (int slot = 1; slot <= 45; slot++) {
            final PacketWrapper setSlotPacket = PacketWrapper.create(ClientboundPackets1_21.CONTAINER_SET_SLOT, connection);
            setSlotPacket.write(Types.BYTE, (byte) 0); // Player inventory
            setSlotPacket.write(Types.VAR_INT, stateId); // State id; re-use the last known one
            setSlotPacket.write(Types.SHORT, (short) slot);
            setSlotPacket.write(mappedItemType(), StructuredItem.empty());
            setSlotPacket.send(Protocol1_21_2To1_21.class);
        }
    }

    private void varIntToUnsignedByte(final PacketWrapper wrapper) {
        final int containerId = wrapper.read(Types.VAR_INT);
        wrapper.write(Types.UNSIGNED_BYTE, (short) containerId);
    }

    private void varIntToByte(final PacketWrapper wrapper) {
        final int containerId = wrapper.read(Types.VAR_INT);
        wrapper.write(Types.BYTE, (byte) containerId);
    }

    private void byteToVarInt(final PacketWrapper wrapper) {
        final byte containerId = wrapper.read(Types.BYTE);
        wrapper.write(Types.VAR_INT, (int) containerId);
    }

    private boolean signBlockState(final int blockStateId) {
        return (blockStateId >= 4302 && blockStateId <= 4589) // Normal signs
            || (blockStateId >= 4762 && blockStateId <= 5625) // Wall & Hanging signs
            || (blockStateId >= 19276 && blockStateId <= 19355); // Warped & Crimson signs
    }

    @Override
    protected void handleItemDataComponentsToClient(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToClient(connection, item, container);
        downgradeItemData(item);
    }

    @Override
    protected void handleItemDataComponentsToServer(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToServer(connection, item, container);

        // Handle food properties item manually here - the only protocol that has it
        // The other way around it's handled by the super handleItemToClient method
        final FoodProperties1_20_5 food = container.get(StructuredDataKey.FOOD1_21);
        if (food != null && food.usingConvertsTo() != null) {
            this.handleItemToServer(connection, food.usingConvertsTo());
        }

        updateItemData(item);
    }

    @Override
    protected void backupInconvertibleData(final UserConnection connection, final Item item, final StructuredDataContainer dataContainer, final CompoundTag backupTag) {
        backupInconvertibleData(item);
        super.backupInconvertibleData(connection, item, dataContainer, backupTag);
    }

    @Override
    public Item handleItemToServer(final UserConnection connection, Item item) {
        item = super.handleItemToServer(connection, item);

        restoreInconvertibleData(item);

        // Enchantments with level 0 are not supported anymore, if an older client for some reason sends it (for example
        // using stored items in the hotbar lists), we need to remove it.
        final StructuredDataContainer data = item.dataContainer();
        final Enchantments enchantments = data.get(StructuredDataKey.ENCHANTMENTS1_20_5);
        if (enchantments != null) {
            // The enchantments might be used to create a glint, set glint override to true if the enchantments are empty after filtering
            final boolean removed = enchantments.enchantments().values().removeIf(level -> level == 0);
            if (removed && enchantments.size() == 0) {
                data.set(StructuredDataKey.ENCHANTMENT_GLINT_OVERRIDE, true);
            }
        }
        final Enchantments storedEnchantments = data.get(StructuredDataKey.STORED_ENCHANTMENTS1_20_5);
        if (storedEnchantments != null) {
            storedEnchantments.enchantments().values().removeIf(level -> level == 0);
        }
        return item;
    }

    // Backup inconvertible data and later restore to prevent data loss for creative mode clients
    private void backupInconvertibleData(final Item item) {
        final StructuredDataContainer data = item.dataContainer();
        data.setIdLookup(protocol, true);

        final CompoundTag backupTag = new CompoundTag();

        final Holder<Instrument1_21_2> instrument = data.get(StructuredDataKey.INSTRUMENT1_21_2);
        if (instrument != null && instrument.isDirect()) {
            backupTag.put("instrument_description", instrument.value().description());
        }

        final Repairable repairable = data.get(StructuredDataKey.REPAIRABLE);
        if (repairable != null) {
            backupTag.put("repairable", holderSetToTag(repairable.items()));
        }

        final Enchantable enchantable = data.get(StructuredDataKey.ENCHANTABLE);
        if (enchantable != null) {
            backupTag.putInt("enchantable", enchantable.value());
        }

        final UseCooldown useCooldown = data.get(StructuredDataKey.USE_COOLDOWN);
        if (useCooldown != null) {
            final CompoundTag tag = new CompoundTag();
            tag.putFloat("seconds", useCooldown.seconds());
            if (useCooldown.cooldownGroup() != null) {
                tag.putString("cooldown_group", useCooldown.cooldownGroup());
            }
            backupTag.put("use_cooldown", tag);
        }

        final ItemModel itemModel = data.get(StructuredDataKey.ITEM_MODEL);
        if (itemModel != null) {
            backupTag.putString("item_model", itemModel.key().original());
        }

        final Equippable equippable = data.get(StructuredDataKey.EQUIPPABLE1_21_2);
        if (equippable != null) {
            final CompoundTag tag = new CompoundTag();

            tag.putInt("equipment_slot", equippable.equipmentSlot());
            saveSoundEventHolder(tag, equippable.soundEvent());
            final String model = equippable.model();
            if (model != null) {
                tag.putString("model", model);
            }
            final String cameraOverlay = equippable.cameraOverlay();
            if (cameraOverlay != null) {
                tag.putString("camera_overlay", cameraOverlay);
            }
            if (equippable.allowedEntities() != null) {
                tag.put("allowed_entities", holderSetToTag(equippable.allowedEntities()));
            }
            tag.putBoolean("dispensable", equippable.dispensable());
            tag.putBoolean("swappable", equippable.swappable());
            tag.putBoolean("damage_on_hurt", equippable.damageOnHurt());

            backupTag.put("equippable", tag);
        }

        final Unit glider = data.get(StructuredDataKey.GLIDER);
        if (glider != null) {
            backupTag.putBoolean("glider", true);
        }

        final Key tooltipStyle = data.get(StructuredDataKey.TOOLTIP_STYLE);
        if (tooltipStyle != null) {
            backupTag.putString("tooltip_style", tooltipStyle.original());
        }

        final DeathProtection deathProtection = data.get(StructuredDataKey.DEATH_PROTECTION1_21_2);
        if (deathProtection != null) {
            final ListTag<CompoundTag> tag = new ListTag<>(CompoundTag.class);
            for (final ConsumeEffect<?> effect : deathProtection.deathEffects()) {
                final CompoundTag effectTag = new CompoundTag();
                convertConsumableEffect(effectTag, effect);
                tag.add(effectTag);
            }
            backupTag.put("death_protection", tag);
        }

        final Consumable1_21_2 consumable = data.get(StructuredDataKey.CONSUMABLE1_21_2);
        if (consumable != null) {
            final CompoundTag tag = new CompoundTag();
            tag.putFloat("consume_seconds", consumable.consumeSeconds());
            tag.putInt("animation", consumable.animationType());
            saveSoundEventHolder(tag, consumable.sound());
            tag.putBoolean("has_consume_particles", consumable.hasConsumeParticles());

            final ListTag<CompoundTag> effects = new ListTag<>(CompoundTag.class);
            for (final ConsumeEffect<?> effect : consumable.consumeEffects()) {
                final CompoundTag effectTag = new CompoundTag();
                convertConsumableEffect(effectTag, effect);
                effects.add(effectTag);
            }
            tag.put("consume_effects", effects);
            backupTag.put("consumable", tag);
        }

        final DamageResistant1_21_2 damageResistant = data.get(StructuredDataKey.DAMAGE_RESISTANT1_21_2);
        if (damageResistant != null) {
            backupTag.putString("damage_resistant", damageResistant.typesTagKey().original());
        }

        final PotionContents potionContents = data.get(StructuredDataKey.POTION_CONTENTS1_21_2);
        if (potionContents != null && potionContents.customName() != null) {
            backupTag.putString("potion_custom_name", potionContents.customName());
        }

        if (!backupTag.isEmpty()) {
            saveTag(createCustomTag(item), backupTag, "inconvertible_data");
        }
    }

    private void convertConsumableEffect(final CompoundTag tag, ConsumeEffect<?> effect) {
        tag.putInt("id", effect.id());
        if (effect.type() == ApplyStatusEffects.TYPE && effect.value() instanceof ApplyStatusEffects value) {
            tag.putString("type", "apply_effects");

            final ListTag<CompoundTag> effects = new ListTag<>(CompoundTag.class);
            for (final PotionEffect potionEffect : value.effects()) {
                final CompoundTag effectTag = new CompoundTag();
                effectTag.putInt("effect", potionEffect.effect());
                convertPotionEffectData(effectTag, potionEffect.effectData());
                effects.add(effectTag);
            }
            tag.put("effects", effects);
            tag.putFloat("probability", value.probability());
        } else if (effect.type() == Types.HOLDER_SET && effect.value() instanceof HolderSet set) {
            tag.putString("type", "remove_effects");

            tag.put("remove_effects", holderSetToTag(set));
        } else if (effect.type() == Types.EMPTY) {
            tag.putString("type", "clear_all_effects");
        } else if (effect.type() == Types.FLOAT) {
            tag.putString("type", "teleport_randomly");

            tag.putFloat("probability", (Float) effect.value());
        } else if (effect.type() == Types.SOUND_EVENT && effect.value() instanceof Holder sound) {
            tag.putString("type", "play_sound");

            saveSoundEventHolder(tag, sound);
        }
    }

    private void convertPotionEffectData(final CompoundTag tag, final PotionEffectData data) {
        tag.putInt("amplifier", data.amplifier());
        tag.putInt("duration", data.duration());
        tag.putBoolean("ambient", data.ambient());
        tag.putBoolean("show_particles", data.showParticles());
        tag.putBoolean("show_icon", data.showIcon());
        if (data.hiddenEffect() != null) {
            final CompoundTag hiddenEffect = new CompoundTag();
            convertPotionEffectData(hiddenEffect, data.hiddenEffect());
            tag.put("hidden_effect", hiddenEffect);
        }
    }

    private ConsumeEffect<?> convertConsumableEffect(final CompoundTag tag) {
        final int id = tag.getInt("id");
        final String type = tag.getString("type");
        if ("apply_effects".equals(type)) {
            final ListTag<CompoundTag> effects = tag.getListTag("effects", CompoundTag.class);
            final List<PotionEffect> potionEffects = new ArrayList<>();
            for (int i = 0; i < effects.size(); i++) {
                final CompoundTag effectTag = effects.get(i);
                final int effect = effectTag.getInt("effect");
                final PotionEffectData data = convertPotionEffectData(effectTag);
                potionEffects.add(new PotionEffect(effect, data));
            }
            final float probability = tag.getFloat("probability");
            return new ConsumeEffect<>(id, ApplyStatusEffects.TYPE, new ApplyStatusEffects(potionEffects.toArray(PotionEffect[]::new), probability));
        } else if ("remove_effects".equals(type)) {
            final HolderSet set = restoreHolderSet(tag, "remove_effects");
            return new ConsumeEffect<>(id, Types.HOLDER_SET, set);
        } else if ("clear_all_effects".equals(type)) {
            return new ConsumeEffect<>(id, Types.EMPTY, Unit.INSTANCE);
        } else if ("teleport_randomly".equals(type)) {
            final float probability = tag.getFloat("probability");
            return new ConsumeEffect<>(id, Types.FLOAT, probability);
        } else if ("play_sound".equals(type)) {
            final Holder<SoundEvent> sound = restoreSoundEventHolder(tag);
            return new ConsumeEffect<>(id, Types.SOUND_EVENT, sound);
        }
        return null;
    }

    private PotionEffectData convertPotionEffectData(final CompoundTag tag) {
        final int amplifier = tag.getInt("amplifier");
        final int duration = tag.getInt("duration");
        final boolean ambient = tag.getBoolean("ambient");
        final boolean showParticles = tag.getBoolean("show_particles");
        final boolean showIcon = tag.getBoolean("show_icon");
        final CompoundTag hiddenEffect = tag.getCompoundTag("hidden_effect");
        return new PotionEffectData(amplifier, duration, ambient, showParticles, showIcon, hiddenEffect != null ? convertPotionEffectData(hiddenEffect) : null);
    }

    private void restoreInconvertibleData(final Item item) {
        final StructuredDataContainer data = item.dataContainer();
        final CompoundTag customData = data.get(StructuredDataKey.CUSTOM_DATA);
        if (customData == null || !(customData.remove(nbtTagName("inconvertible_data")) instanceof CompoundTag backupTag)) {
            return;
        }

        final Holder<Instrument1_21_2> instrument = data.get(StructuredDataKey.INSTRUMENT1_21_2);
        if (instrument != null && instrument.isDirect()) {
            final Tag description = backupTag.get("instrument_description");
            if (description != null) {
                final Instrument1_21_2 delegate = instrument.value();
                data.set(StructuredDataKey.INSTRUMENT1_21_2, Holder.of(new Instrument1_21_2(delegate.soundEvent(), delegate.useDuration(), delegate.range(), description)));
            }
        }

        if (backupTag.contains("repairable")) {
            data.set(StructuredDataKey.REPAIRABLE, new Repairable(restoreHolderSet(backupTag, "repairable")));
        }

        final IntTag enchantable = backupTag.getIntTag("enchantable");
        if (enchantable != null) {
            data.set(StructuredDataKey.ENCHANTABLE, new Enchantable(enchantable.asInt()));
        }

        final CompoundTag useCooldown = backupTag.getCompoundTag("use_cooldown");
        if (useCooldown != null) {
            final float seconds = useCooldown.getFloat("seconds");
            final String cooldownGroup = useCooldown.getString("cooldown_group");
            data.set(StructuredDataKey.USE_COOLDOWN, new UseCooldown(seconds, cooldownGroup));
        }

        final String itemModel = backupTag.getString("item_model");
        if (itemModel != null) {
            data.set(StructuredDataKey.ITEM_MODEL, new ItemModel(Key.of(itemModel)));
        }

        final CompoundTag equippable = backupTag.getCompoundTag("equippable");
        if (equippable != null) {
            final int equipmentSlot = equippable.getInt("equipment_slot");
            final Holder<SoundEvent> soundEvent = restoreSoundEventHolder(equippable);
            final String model = equippable.getString("model");
            final String cameraOverlay = equippable.getString("camera_overlay");
            final HolderSet allowedEntities = equippable.contains("allowed_entities") ? restoreHolderSet(equippable, "allowed_entities") : null;
            final boolean dispensable = equippable.getBoolean("dispensable");
            final boolean swappable = equippable.getBoolean("swappable");
            final boolean damageOnHurt = equippable.getBoolean("damage_on_hurt");
            data.set(StructuredDataKey.EQUIPPABLE1_21_2, new Equippable(equipmentSlot, soundEvent, model, cameraOverlay, allowedEntities, dispensable, swappable, damageOnHurt));
        }

        final ByteTag glider = backupTag.getByteTag("glider");
        if (glider != null) {
            data.set(StructuredDataKey.GLIDER, Unit.INSTANCE);
        }

        final String tooltipStyle = backupTag.getString("tooltip_style");
        if (tooltipStyle != null) {
            data.set(StructuredDataKey.TOOLTIP_STYLE, Key.of(tooltipStyle));
        }

        final ListTag<CompoundTag> deathProtection = backupTag.getListTag("death_protection", CompoundTag.class);
        if (deathProtection != null) {
            final List<ConsumeEffect<?>> effects = new ArrayList<>();
            for (int i = 0; i < deathProtection.size(); i++) {
                final ConsumeEffect<?> effect = convertConsumableEffect(deathProtection.get(i));
                if (effect != null) {
                    effects.add(effect);
                }
            }
            data.set(StructuredDataKey.DEATH_PROTECTION1_21_2, new DeathProtection(effects.toArray(ConsumeEffect[]::new)));
        }

        final CompoundTag consumable = backupTag.getCompoundTag("consumable");
        if (consumable != null) {
            final List<ConsumeEffect<?>> effects = new ArrayList<>();
            for (final CompoundTag effectTag : consumable.getListTag("consume_effects", CompoundTag.class)) {
                final ConsumeEffect<?> effect = convertConsumableEffect(effectTag);
                if (effect != null) {
                    effects.add(effect);
                }
            }
            data.set(StructuredDataKey.CONSUMABLE1_21_2, new Consumable1_21_2(
                consumable.getFloat("consume_seconds"),
                consumable.getInt("animation"),
                restoreSoundEventHolder(consumable),
                consumable.getBoolean("has_consume_particles"),
                effects.toArray(ConsumeEffect[]::new)
            ));
        }

        final String damageResistant = backupTag.getString("damage_resistant");
        if (damageResistant != null) {
            data.set(StructuredDataKey.DAMAGE_RESISTANT1_21_2, new DamageResistant1_21_2(Key.of(damageResistant)));
        }

        final String potionCustomName = backupTag.getString("potion_custom_name");
        if (potionCustomName != null) {
            data.replace(StructuredDataKey.POTION_CONTENTS1_21_2, potionContents -> new PotionContents(potionContents.potion(), potionContents.customColor(), potionContents.customEffects(), potionCustomName));
        }

        removeCustomTag(data, customData);
    }
}
