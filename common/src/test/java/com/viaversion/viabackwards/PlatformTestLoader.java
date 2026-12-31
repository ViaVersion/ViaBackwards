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

import com.viaversion.viaversion.ViaManagerImpl;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.platform.ViaPlatformLoader;
import com.viaversion.viaversion.commands.ViaCommandHandler;
import com.viaversion.viaversion.platform.NoopInjector;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.concurrent.CompletionException;

public final class PlatformTestLoader {

    private static boolean loaded;
    private static Throwable failure;

    public static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        if (failure != null) {
            throw new AssertionError("Platform bootstrap previously failed", failure);
        }

        try {
            if (!Via.isLoaded()) {
                final File dataFolder = Files.createTempDirectory("viabackwards-test").toFile();
                dataFolder.deleteOnExit();
                final File configFile = new File(dataFolder, "config.yml");
                configFile.deleteOnExit();
                ViaManagerImpl.initAndLoad(new TestViaVersionPlatform(), new NoopInjector(), new ViaCommandHandler(false), ViaPlatformLoader.NOOP, () -> {
                    new TestViaBackwardsPlatform(dataFolder).init(configFile);
                    awaitMappings();
                });
            }
            loaded = true;
        } catch (final IOException e) {
            failure = e;
            throw new UncheckedIOException("Failed to create test data folder", e);
        } catch (final CompletionException e) {
            failure = e.getCause();
            throw new AssertionError("Protocol or mapping loading failed", e.getCause());
        } catch (final Throwable t) {
            failure = t;
            throw t;
        }
    }

    private static void awaitMappings() {
        while (!Via.getManager().getProtocolManager().checkForMappingCompletion(true)) {
            try {
                Thread.sleep(100);
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }
}
