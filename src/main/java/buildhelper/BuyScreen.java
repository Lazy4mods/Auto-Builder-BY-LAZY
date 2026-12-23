package buildhelper;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class BuyScreen extends Screen {
    private static String command = "shop buy {item} {amount}";
    private static String item = "stone";
    private static String amount = "64";

    public BuyScreen() {
        super(Text.literal("Auto Builder"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        field(x, 50, "Shop command", command, s -> command = s);
        field(x, 80, "Item", item, s -> item = s);
        field(x, 110, "Amount", amount, s -> amount = s);
        addDrawableChild(ButtonWidget.builder(Text.literal("Buy"), b -> buy())
                .dimensions(x, 140, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Stop"), b -> BuildHelper.QUEUE.clear())
                .dimensions(x + 102, 140, 98, 20).build());
    }

    private void field(int x, int y, String name, String value, java.util.function.Consumer<String> save) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, 200, 20, Text.literal(name));
        f.setMaxLength(100);
        f.setText(value);
        f.setChangedListener(save);
        addDrawableChild(f);
    }

    private void buy() {
        int left;
        try {
            left = Math.min(Integer.parseInt(amount.trim()), 2304); // max one inventory
        } catch (NumberFormatException e) {
            return;
        }
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        while (left > 0) {
            int n = Math.min(left, 64);
            BuildHelper.QUEUE.add(cmd.replace("{item}", item.trim()).replace("{amount}", String.valueOf(n)));
            left -= n;
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 25, 0xFFFFFFFF);
    }
}
