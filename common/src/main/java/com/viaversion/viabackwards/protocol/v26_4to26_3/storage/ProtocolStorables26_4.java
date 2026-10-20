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
package com.viaversion.viabackwards.protocol.v26_4to26_3.storage;

import com.viaversion.viaversion.connection.ProtocolStorablesBase;

public final class ProtocolStorables26_4 extends ProtocolStorablesBase {

    private int compressionThreshold = -1;
    private boolean compressedLoginAcknowledgement;
    private boolean pendingOutboundCompression;

    public int compressionThreshold() {
        return compressionThreshold;
    }

    public void setCompressionThreshold(final int compressionThreshold) {
        this.compressionThreshold = compressionThreshold;
    }

    public boolean compressedLoginAcknowledgement() {
        return compressedLoginAcknowledgement;
    }

    public void setCompressedLoginAcknowledgement(final boolean compressedLoginAcknowledgement) {
        this.compressedLoginAcknowledgement = compressedLoginAcknowledgement;
    }

    public boolean pendingOutboundCompression() {
        return pendingOutboundCompression;
    }

    public void setPendingOutboundCompression(final boolean pendingOutboundCompression) {
        this.pendingOutboundCompression = pendingOutboundCompression;
    }
}
