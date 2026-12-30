package com.horror.monstervillager.client;

import net.minecraft.client.Minecraft;

public final class ManualClient {
    private ManualClient() { }

    public static void open() {
        Minecraft.getInstance().setScreen(new ManualScreen());
    }
}

