package com.lion.wayfarerslandmarks.platform;

import dev.architectury.injectables.annotations.ExpectPlatform;

import java.nio.file.Path;

public final class ConfigDirectory {
    private ConfigDirectory() {}

    @ExpectPlatform
    public static Path get() {
        throw new AssertionError();
    }
}
