package de.aetherion.aethermobs.pet;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class PetRegistry {

    private final Map<String, PetDefinition> definitions;

    /** Pets that load and play like any other but are in no list: no spawn table, catalog, parade or shop (Neko). */
    private final Map<String, PetDefinition> hidden = new LinkedHashMap<>();

    public PetRegistry() {
        this.definitions = new LinkedHashMap<>();
    }

    public void register(
            PetDefinition definition
    ) {
        definitions.put(
                definition.getId(),
                definition
        );
    }

    public void registerHidden(
            PetDefinition definition
    ) {
        hidden.put(
                definition.getId(),
                definition
        );
    }

    public PetDefinition get(
            String id
    ) {
        if (id == null) {
            return null;
        }
        PetDefinition secret = hidden.get(id.toLowerCase(java.util.Locale.ROOT));
        if (secret != null) {
            return secret;
        }
        PetDefinition direct = definitions.get(id);
        if (direct != null) {
            return direct;
        }
        // Legacy save id → Mining Dragon
        if ("poison_dragon".equalsIgnoreCase(id)) {
            return definitions.get("mining_dragon");
        }
        return null;
    }

    /** Every pet that can be found, listed or spawned. Hidden pets are not in it. */
    public Collection<PetDefinition> getAll() {
        return definitions.values();
    }
}