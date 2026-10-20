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
package com.viaversion.viabackwards.velocity;

import com.viaversion.viabackwards.protocol.v26_4to26_3.provider.ConnectionOptionsProvider;
import com.viaversion.viaversion.api.connection.UserConnection;
import io.netty.channel.ChannelHandler;
import java.lang.reflect.Method;

/**
 * Enables compression on Velocity's backend connections to 26.4+ servers.
 */
public final class VelocityConnectionOptionsProvider implements ConnectionOptionsProvider {

    private static final String MINECRAFT_CONNECTION_HANDLER = "handler";
    private Method setCompressionThreshold;

    @Override
    public void applyOutbound(final UserConnection connection, final byte options, final int compressionThreshold) {
        if ((options & COMPRESSION) == 0) {
            return;
        }

        // Enables both directions at once, which is fine since the server waits for the acknowledgement before sending anything else.
        // Also fires the compression event, moving the Via handlers back into place
        final ChannelHandler minecraftConnection = connection.getChannel().pipeline().get(MINECRAFT_CONNECTION_HANDLER);
        try {
            if (setCompressionThreshold == null) {
                setCompressionThreshold = minecraftConnection.getClass().getMethod("setCompressionThreshold", int.class);
            }
            setCompressionThreshold.invoke(minecraftConnection, compressionThreshold);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to enable compression", e);
        }
    }
}
