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
import java.nio.file.Files;
import java.util.concurrent.CompletionException;

final class PlatformTestBase {

    private static boolean initialized;

    private PlatformTestBase() {
    }

    static synchronized void ensureLoaded(final File dataFolder) throws InterruptedException {
        if (initialized) {
            return;
        }

        ViaManagerImpl.initAndLoad(new TestViaVersionPlatform(), new NoopInjector(), new ViaCommandHandler(false), ViaPlatformLoader.NOOP);
        new TestViaBackwardsPlatform(dataFolder).init(new File(dataFolder, "config.yml"));

        try {
            while (!Via.getManager().getProtocolManager().checkForMappingCompletion(true)) {
                Thread.sleep(100);
            }
        } catch (final CompletionException e) {
            throw new AssertionError("Protocol or mapping loading failed", e.getCause());
        }
        initialized = true;
    }

    static void ensureLoaded() throws InterruptedException, IOException {
        if (initialized) {
            return;
        }
        final File tempDir = Files.createTempDirectory("viabackwards-test").toFile();
        tempDir.deleteOnExit();
        ensureLoaded(tempDir);
    }
}
