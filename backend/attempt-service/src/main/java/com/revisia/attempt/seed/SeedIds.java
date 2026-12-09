package com.revisia.attempt.seed;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class SeedIds {

    private SeedIds() {
    }

    public static UUID id(String entity, int index) {
        return id(entity, Integer.toString(index));
    }

    public static UUID id(String entity, String key) {
        return UUID.nameUUIDFromBytes(("revisia:" + entity + ":" + key).getBytes(StandardCharsets.UTF_8));
    }
}
