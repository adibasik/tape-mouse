package fun.adibasik.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the bound key of a {@link KeyMapping} so we can feed it to the static
 * {@link KeyMapping#set(InputConstants.Key, boolean)} / {@link KeyMapping#click(InputConstants.Key)}
 * methods, mirroring how the original Forge TapeMouse drove keybindings.
 */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
	@Accessor("key")
	InputConstants.Key tapemouse$getBoundKey();
}
