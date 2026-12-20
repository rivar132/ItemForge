package com.itemforge;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ItemForgeClient implements ClientModInitializer {
	public static KeyBinding OPEN;

	@Override
	public void onInitializeClient() {
		OPEN = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.itemforge.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyBinding.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN.wasPressed()) {
				if (client.player != null && client.currentScreen == null) {
					client.setScreen(new ForgeScreen());
				}
			}
		});
	}
}
