package buildhelper;

import java.util.ArrayDeque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class BuildHelper implements ClientModInitializer {
    static final ArrayDeque<String> QUEUE = new ArrayDeque<>();
    private int wait;

    @Override
    public void onInitializeClient() {
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Open Auto Builder", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL,
                KeyBinding.Category.create(Identifier.of("autobuilder", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) client.setScreen(new BuyScreen());
            if (client.player == null) {
                QUEUE.clear(); // never carry purchases to another server
                return;
            }
            if (wait > 0) wait--;
            else if (!QUEUE.isEmpty()) {
                client.player.networkHandler.sendChatCommand(QUEUE.poll());
                wait = 20; // one command per second, avoids spam kicks
            }
        });
    }
}
