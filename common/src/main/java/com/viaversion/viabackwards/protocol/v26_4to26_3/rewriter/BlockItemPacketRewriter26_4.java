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
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viabackwards.api.rewriters.BackwardsStructuredItemRewriter;
import com.viaversion.viabackwards.protocol.v26_4to26_3.Protocol26_4To26_3;
import com.viaversion.viabackwards.protocol.v26_4to26_3.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.TooltipDisplay;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.fastutil.ints.IntSortedSets;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;

import static com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockItemPacketRewriter26_4.downgradeData;
import static com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockItemPacketRewriter26_4.upgradeData;

public final class BlockItemPacketRewriter26_4 extends BackwardsStructuredItemRewriter<ClientboundPacket26_4, ServerboundPacket26_3, Protocol26_4To26_3> {

    private static final int JUKEBOX_MENU_TYPE = 8;

    public BlockItemPacketRewriter26_4(final Protocol26_4To26_3 protocol) {
        super(protocol);
    }

    @Override
    public void registerPackets() {
        // Jukebox menu -> chest
        protocol.replaceClientbound(ClientboundPackets26_4.OPEN_SCREEN, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final int menuType = wrapper.read(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            storables.setJukeboxContainerId(menuType == JUKEBOX_MENU_TYPE ? containerId : -1);

            wrapper.write(Types.VAR_INT, protocol.getMappingData().getMenuMappings().getNewId(menuType));
            protocol.getComponentRewriter().passthroughAndProcess(wrapper);
        });

        protocol.registerClientbound(ClientboundPackets26_4.CONTAINER_SET_DATA, wrapper -> {
            final int containerId = wrapper.passthrough(Types.VAR_INT);
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            if (storables.jukeboxContainerId() == containerId) {
                wrapper.cancel();
            }
        });
    }

    @Override
    protected void handleItemDataComponentsToClient(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToClient(connection, item, container);
        downgradeData(container);
    }

    @Override
    protected void handleItemDataComponentsToServer(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        super.handleItemDataComponentsToServer(connection, item, container);
        upgradeData(container);
    }

    @Override
    protected void restoreBackupData(final Item item, final StructuredDataContainer container, final CompoundTag customData) {
        super.restoreBackupData(item, container, customData);
        if (!(customData.remove(nbtTagName("backup")) instanceof final CompoundTag backupTag)) {
            return;
        }

        if (backupTag.contains("tooltip_display_split_lines")) {
            final TooltipDisplay tooltipDisplay = container.get(StructuredDataKey.TOOLTIP_DISPLAY1_21_5);
            if (tooltipDisplay != null) {
                container.set(StructuredDataKey.TOOLTIP_DISPLAY1_21_5, new TooltipDisplay(false, tooltipDisplay.hideTooltip(), tooltipDisplay.hiddenComponents()));
            } else if (!container.has(StructuredDataKey.TOOLTIP_DISPLAY1_21_5)) {
                container.set(StructuredDataKey.TOOLTIP_DISPLAY1_21_5, new TooltipDisplay(false, false, IntSortedSets.EMPTY_SET));
            }
        }

        final Tag dispenseBehavior = backupTag.get("dispense_behavior");
        if (dispenseBehavior != null) {
            container.set(StructuredDataKey.DISPENSE_BEHAVIOR, dispenseBehavior);
        }
    }

    @Override
    protected void backupInconvertibleData(final UserConnection connection, final Item item, final StructuredDataContainer dataContainer, final CompoundTag backupTag) {
        super.backupInconvertibleData(connection, item, dataContainer, backupTag);

        final TooltipDisplay tooltipDisplay = dataContainer.get(StructuredDataKey.TOOLTIP_DISPLAY26_4);
        if (tooltipDisplay != null && !tooltipDisplay.splitLines()) {
            backupTag.putBoolean("tooltip_display_split_lines", false);
        }

        final Tag dispenseBehavior = dataContainer.get(StructuredDataKey.DISPENSE_BEHAVIOR);
        if (dispenseBehavior != null) {
            backupTag.put("dispense_behavior", dispenseBehavior.copy());
        }
    }
}
