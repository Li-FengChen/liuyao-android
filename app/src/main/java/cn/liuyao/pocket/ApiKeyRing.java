package cn.liuyao.pocket;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

final class ApiKeyRing {
    record Entry(String id, String endpoint, String name, String encrypted, boolean active) {
        String service() {
            ApiProvider provider = ApiProvider.fromAddress(endpoint);
            return provider == ApiProvider.CUSTOM ? endpoint : provider.label;
        }
    }

    private final List<Entry> keys;

    ApiKeyRing(List<Entry> keys) { this.keys = new ArrayList<>(keys); }

    List<Entry> entries() { return Collections.unmodifiableList(keys); }

    Entry find(String id) {
        for (Entry key : keys) if (key.id().equals(id)) return key;
        return null;
    }

    Entry active(String endpoint) {
        for (Entry key : keys) if (key.active() && ApiProvider.sameAddress(key.endpoint(), endpoint)) return key;
        return null;
    }

    boolean containsAddress(String endpoint) {
        for (Entry key : keys) if (ApiProvider.sameAddress(key.endpoint(), endpoint)) return true;
        return false;
    }

    Entry add(String endpoint, String desiredName, String encrypted) {
        String requested = desiredName.trim();
        String name = requested.isEmpty() ? "密钥 1" : requested;
        String prefix = requested.isEmpty() ? "密钥" : requested;
        for (int number = 2; hasName(endpoint, name); number++) name = prefix + " " + number;
        Entry entry = new Entry(UUID.randomUUID().toString(), endpoint, name, encrypted, true);
        keys.add(entry);
        activate(entry.id());
        return entry;
    }

    boolean activate(String id) {
        Entry chosen = find(id);
        if (chosen == null) return false;
        for (int i = 0; i < keys.size(); i++) {
            Entry current = keys.get(i);
            if (!ApiProvider.sameAddress(current.endpoint(), chosen.endpoint())) continue;
            boolean active = current.id().equals(id);
            if (current.active() != active) keys.set(i, new Entry(current.id(), current.endpoint(), current.name(), current.encrypted(), active));
        }
        return true;
    }

    boolean remove(String id) { return keys.removeIf(key -> key.id().equals(id)); }

    private boolean hasName(String endpoint, String name) {
        for (Entry key : keys) if (key.name().equals(name) && ApiProvider.sameAddress(key.endpoint(), endpoint)) return true;
        return false;
    }
}
