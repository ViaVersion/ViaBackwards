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
package com.viaversion.viabackwards.protocol.v1_21_9to1_21_7.storage;

import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.Tag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tracks server teams, so that their settings can be copied into the per-mannequin teams used to display names.
 */
public final class MannequinTeamStorage {
    private static final int UUID_LENGTH = 36;

    private final Map<String, TeamSettings> teams = new HashMap<>();
    private final Map<String, String> teamByEntry = new HashMap<>(); // Only contains UUID entries
    private final Map<String, MannequinData> mannequins = new HashMap<>(); // Spawned mannequins by UUID

    public void addMannequin(final MannequinData mannequin) {
        mannequins.put(mannequin.uuid().toString(), mannequin);
    }

    public void removeMannequin(final MannequinData mannequin) {
        mannequins.remove(mannequin.uuid().toString(), mannequin);
    }

    public TeamSettings settings(final MannequinData mannequin) {
        final String team = teamByEntry.get(mannequin.uuid().toString());
        return team != null ? teams.getOrDefault(team, TeamSettings.DEFAULT) : TeamSettings.DEFAULT;
    }

    public void updateTeam(final String team, final TeamSettings settings) {
        teams.put(team, settings);
    }

    public List<MannequinData> removeTeam(final String team) {
        final List<MannequinData> members = mannequinsIn(team);
        teams.remove(team);
        teamByEntry.values().removeIf(team::equals);
        return members;
    }

    public List<MannequinData> addEntries(final String team, final String[] entries) {
        final List<MannequinData> changed = new ArrayList<>();
        for (final String entry : entries) {
            if (entry.length() != UUID_LENGTH) {
                continue;
            }

            teamByEntry.put(entry, team);
            addIfSpawned(changed, entry);
        }
        return changed;
    }

    public List<MannequinData> removeEntries(final String team, final String[] entries) {
        final List<MannequinData> changed = new ArrayList<>();
        for (final String entry : entries) {
            if (teamByEntry.remove(entry, team)) {
                addIfSpawned(changed, entry);
            }
        }
        return changed;
    }

    public List<MannequinData> mannequinsIn(final String team) {
        final List<MannequinData> members = new ArrayList<>();
        for (final Map.Entry<String, MannequinData> entry : mannequins.entrySet()) {
            if (team.equals(teamByEntry.get(entry.getKey()))) {
                members.add(entry.getValue());
            }
        }
        return members;
    }

    public void clear() {
        teams.clear();
        teamByEntry.clear();
        mannequins.clear();
    }

    private void addIfSpawned(final List<MannequinData> list, final String entry) {
        final MannequinData mannequin = mannequins.get(entry);
        if (mannequin != null) {
            list.add(mannequin);
        }
    }

    public record TeamSettings(byte flags, int nametagVisibility, int collisionRule, int color, Tag prefix, Tag suffix) {
        private static final TeamSettings DEFAULT = new TeamSettings((byte) 0, 0, 0, 15, new StringTag(""), new StringTag(""));
    }
}
