package fun.adibasik;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.ResourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TapeMouse implements ModInitializer {
	public static final String MOD_ID = "tape-mouse";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// TapeMouse is a client-side mod. The bulk of the logic lives in the
		// client entrypoint (see fun.adibasik.client.TapeMouseClient).
		LOGGER.info("TapeMouse loaded");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
