package com.lion.wayfarerslandmarks.platform;

import dev.architectury.injectables.annotations.ExpectPlatform;

public final class ModPresence {
    private ModPresence() {}

    @ExpectPlatform
    public static boolean isLoaded(String modId) {
        throw new AssertionError();
    }
}
