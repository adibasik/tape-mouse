package fun.adibasik.client;

import java.util.Arrays;
import java.util.stream.Collectors;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import fun.adibasik.TapeMouse;
import fun.adibasik.mixin.KeyMappingAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * Client-side port of the original Forge TapeMouse (net.dries007.tapemouse).
 * <p>
 * A single vanilla keybinding can be "taped down" through the {@code /tapemouse}
 * command. Every client tick the mod re-asserts that keybinding so the action
 * keeps running while you are away from the keyboard:
 * <ul>
 *     <li>{@code delay == 0} &rarr; the key is held down continuously.</li>
 *     <li>{@code delay > 0} &rarr; the key is tapped once every {@code delay} ticks.</li>
 * </ul>
 * Like the original, it pauses while the title screen or chat is open; re-run the
 * command (or just keep the binding running) and ALT+TAB to actually go AFK.
 */
public class TapeMouseClient implements ClientModInitializer {
	private final Minecraft mc = Minecraft.getInstance();

	private KeyMapping keyBinding;
	private int delay;
	private int i;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.START_CLIENT_TICK.register(this::onClientTick);
		// Drawn on top of the regular HUD but underneath the chat, and inherits the
		// vanilla "hide GUI" (F1) condition from the element it is attached to.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				TapeMouse.id("overlay"), this::onHudRender);
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
				dispatcher.register(ClientCommandManager.literal("tapemouse")
						.executes(ctx -> {
							printHelp(ctx.getSource());
							return 1;
						})
						.then(ClientCommandManager.literal("off").executes(ctx -> {
							stop();
							ctx.getSource().sendFeedback(Component.literal("TapeMouse stopped."));
							return 1;
						}))
						.then(ClientCommandManager.literal("list").executes(ctx -> {
							ctx.getSource().sendFeedback(Component.literal(listKeyBindings()));
							return 1;
						}))
						.then(ClientCommandManager.argument("binding", StringArgumentType.word())
								.suggests((ctx, builder) -> {
									for (KeyMapping km : mc.options.keyMappings) {
										builder.suggest(stripKeyPrefix(km.getName()));
									}
									return builder.buildFuture();
								})
								.executes(ctx -> start(ctx.getSource(),
										StringArgumentType.getString(ctx, "binding"), 0))
								.then(ClientCommandManager.argument("delay", IntegerArgumentType.integer(0))
										.executes(ctx -> start(ctx.getSource(),
												StringArgumentType.getString(ctx, "binding"),
												IntegerArgumentType.getInteger(ctx, "delay")))))));

		TapeMouse.LOGGER.info("TapeMouse client initialized");
	}

	/** Mirrors the original: paused while on the title screen or in chat. */
	private boolean isPaused() {
		return mc.screen instanceof TitleScreen || mc.screen instanceof ChatScreen;
	}

	private InputConstants.Key boundKey(KeyMapping km) {
		return ((KeyMappingAccessor) km).tapemouse$getBoundKey();
	}

	private static String stripKeyPrefix(String name) {
		return name.replaceFirst("^key\\.", "");
	}

	private String listKeyBindings() {
		return Arrays.stream(mc.options.keyMappings)
				.map(km -> stripKeyPrefix(km.getName()))
				.sorted()
				.collect(Collectors.joining(", "));
	}

	private void onClientTick(Minecraft minecraft) {
		if (isPaused()) return;
		if (keyBinding == null) return;
		if (i++ < delay) return;
		i = 0;
		InputConstants.Key key = boundKey(keyBinding);
		if (delay == 0) {
			KeyMapping.set(key, true);
		}
		KeyMapping.click(key);
	}

	private void onHudRender(GuiGraphics graphics, DeltaTracker tickDelta) {
		if (keyBinding == null) return;
		int x = 4;
		int y = 4;
		if (isPaused()) {
			graphics.drawString(mc.font, "TapeMouse paused. To AFK, use ALT+TAB.", x, y, 0xFFFFFF55);
			return;
		}
		String action = stripKeyPrefix(keyBinding.getName());
		String key = keyBinding.getTranslatedKeyMessage().getString();
		graphics.drawString(mc.font, "TapeMouse active: " + key + " (" + action + ")", x, y, 0xFFFFFFFF);
		graphics.drawString(mc.font, "Delay: " + i + " / " + delay, x, y + 10, 0xFFFFFFFF);
	}

	private int start(FabricClientCommandSource source, String name, int newDelay) {
		KeyMapping found = null;
		for (KeyMapping km : mc.options.keyMappings) {
			if (km.getName().equals("key." + name) || km.getName().equals(name)) {
				found = km;
				break;
			}
		}
		if (found == null) {
			source.sendError(Component.literal(name + " is not a valid keybinding.")
					.withStyle(ChatFormatting.RED));
			return 0;
		}
		stop(); // release any previously held key
		this.keyBinding = found;
		this.delay = newDelay;
		this.i = 0;
		source.sendFeedback(Component.literal(
				"TapeMouse started: " + name + (newDelay == 0 ? " (held down)" : " (every " + newDelay + " ticks)")));
		return 1;
	}

	private void stop() {
		if (keyBinding != null && delay == 0) {
			KeyMapping.set(boundKey(keyBinding), false);
		}
		keyBinding = null;
	}

	private void printHelp(FabricClientCommandSource source) {
		source.sendFeedback(Component.literal("TapeMouse help:").withStyle(ChatFormatting.AQUA));
		source.sendFeedback(Component.literal("  /tapemouse list  - list available keybindings"));
		source.sendFeedback(Component.literal("  /tapemouse off  - stop TapeMouse"));
		source.sendFeedback(Component.literal("  /tapemouse <binding> [delay]  - start TapeMouse"));
		source.sendFeedback(Component.literal("    delay = ticks between key presses; 0 = hold the key down."));
	}
}
