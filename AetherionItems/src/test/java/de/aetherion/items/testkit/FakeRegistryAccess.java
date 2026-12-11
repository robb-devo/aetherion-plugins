package de.aetherion.items.testkit;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import org.bukkit.Keyed;
import org.bukkit.Registry;

import static org.mockito.Mockito.mock;

/** Tests only: registries that know nothing, so Material#isAir & co. answer without a server. */
public final class FakeRegistryAccess implements RegistryAccess {
    @SuppressWarnings("unchecked")
    @Override
    public <T extends Keyed> Registry<T> getRegistry(Class<T> type) {
        return mock(Registry.class);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends Keyed> Registry<T> getRegistry(RegistryKey<T> key) {
        return mock(Registry.class);
    }
}
