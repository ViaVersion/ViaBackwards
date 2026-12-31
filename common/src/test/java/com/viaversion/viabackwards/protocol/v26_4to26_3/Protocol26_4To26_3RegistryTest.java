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
package com.viaversion.viabackwards.protocol.v26_4to26_3;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viabackwards.PlatformTestLoader;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.RegistryEntry;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import java.util.Objects;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class Protocol26_4To26_3RegistryTest {

    @BeforeAll
    static void loadPlatform() {
        PlatformTestLoader.ensureLoaded();
    }

    private static Protocol26_4To26_3 protocol() {
        return Objects.requireNonNull(Via.getManager().getProtocolManager().getProtocol(Protocol26_4To26_3.class));
    }

    private static RegistryEntry enchantmentWithPostAttack(final CompoundTag effect) {
        final CompoundTag postAttackEntry = new CompoundTag();
        postAttackEntry.put("effect", effect);

        final ListTag<CompoundTag> postAttack = new ListTag<>(CompoundTag.class);
        postAttack.add(postAttackEntry);

        final CompoundTag effects = new CompoundTag();
        effects.put("minecraft:post_attack", postAttack);

        final CompoundTag enchantment = new CompoundTag();
        enchantment.put("effects", effects);
        return new RegistryEntry("test:freezing", enchantment);
    }

    private static CompoundTag applyMobEffect(final Object toApply) {
        final CompoundTag effect = new CompoundTag();
        effect.putString("type", "minecraft:apply_mob_effect");
        if (toApply instanceof String value) {
            effect.putString("to_apply", value);
        } else if (toApply instanceof ListTag<?> listTag) {
            effect.put("to_apply", listTag);
        }
        return effect;
    }

    @Test
    void rewritesFreezingStringToSlowness() {
        final Protocol26_4To26_3 protocol = protocol();
        final UserConnection connection = new UserConnectionImpl(null);
        protocol.init(connection);

        final CompoundTag effect = applyMobEffect("minecraft:freezing");
        protocol.getRegistryDataRewriter().handle(connection, "minecraft:enchantment", new RegistryEntry[]{enchantmentWithPostAttack(effect)});

        assertEquals("minecraft:slowness", effect.getString("to_apply"));
    }

    @Test
    void rewritesUnnamespacedFreezingStringToSlowness() {
        final Protocol26_4To26_3 protocol = protocol();
        final UserConnection connection = new UserConnectionImpl(null);
        protocol.init(connection);

        final CompoundTag effect = applyMobEffect("freezing");
        protocol.getRegistryDataRewriter().handle(connection, "minecraft:enchantment", new RegistryEntry[]{enchantmentWithPostAttack(effect)});

        assertEquals("minecraft:slowness", effect.getString("to_apply"));
    }

    @Test
    void rewritesFreezingInsideListAndPreservesOtherEffects() {
        final Protocol26_4To26_3 protocol = protocol();
        final UserConnection connection = new UserConnectionImpl(null);
        protocol.init(connection);

        final ListTag<StringTag> toApply = new ListTag<>(StringTag.class);
        toApply.add(new StringTag("minecraft:freezing"));
        toApply.add(new StringTag("minecraft:weakness"));
        final CompoundTag effect = applyMobEffect(toApply);
        protocol.getRegistryDataRewriter().handle(connection, "minecraft:enchantment", new RegistryEntry[]{enchantmentWithPostAttack(effect)});

        assertEquals("minecraft:slowness", toApply.get(0).getValue());
        assertEquals("minecraft:weakness", toApply.get(1).getValue());
    }

    @Test
    void rewritesFreezingNestedInsideAllOf() {
        final Protocol26_4To26_3 protocol = protocol();
        final UserConnection connection = new UserConnectionImpl(null);
        protocol.init(connection);

        final CompoundTag innerEffect = applyMobEffect("minecraft:freezing");
        final ListTag<CompoundTag> innerEffects = new ListTag<>(CompoundTag.class);
        innerEffects.add(innerEffect);

        final CompoundTag allOf = new CompoundTag();
        allOf.putString("type", "minecraft:all_of");
        allOf.put("effects", innerEffects);

        protocol.getRegistryDataRewriter().handle(connection, "minecraft:enchantment", new RegistryEntry[]{enchantmentWithPostAttack(allOf)});

        assertEquals("minecraft:slowness", innerEffect.getString("to_apply"));
    }

    @Test
    void leavesTagsAndExistingEffectsUntouched() {
        final Protocol26_4To26_3 protocol = protocol();
        final UserConnection connection = new UserConnectionImpl(null);
        protocol.init(connection);

        final CompoundTag tagEffect = applyMobEffect("#minecraft:freezing");
        final CompoundTag shortTagEffect = applyMobEffect("#freezing");
        final CompoundTag customEffect = applyMobEffect("custom:freezing");
        final CompoundTag poisonEffect = applyMobEffect("minecraft:poison");
        protocol.getRegistryDataRewriter().handle(connection, "minecraft:enchantment", new RegistryEntry[]{
            enchantmentWithPostAttack(tagEffect),
            enchantmentWithPostAttack(shortTagEffect),
            enchantmentWithPostAttack(customEffect),
            enchantmentWithPostAttack(poisonEffect)
        });

        assertEquals("#minecraft:freezing", tagEffect.getString("to_apply"));
        assertEquals("#freezing", shortTagEffect.getString("to_apply"));
        assertEquals("custom:freezing", customEffect.getString("to_apply"));
        assertEquals("minecraft:poison", poisonEffect.getString("to_apply"));
    }
}
