package buildhelper;

import java.nio.file.*;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;

// The main menu (file name kept so the upload replaces the old one)
public class BuyScreen extends Screen {
    private static int fileIndex;
    private static BlockRotation rotation = BlockRotation.NONE;
    private static String status = "Pick a file";
    private List<Path> files = List.of();

    public BuyScreen() {
        super(Text.literal("Auto Builder"));
    }

    @Override
    protected void init() {
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("schematics");
            Files.createDirectories(dir);
            try (var s = Files.list(dir)) {
                files = s.filter(f -> f.toString().endsWith(".litematic")).sorted().toList();
            }
        } catch (Exception e) {
            status = "Cannot open the schematics folder";
        }
        int x = width / 2 - 100;
        String name = files.isEmpty() ? "No .litematic files"
                : files.get(fileIndex % files.size()).getFileName().toString();
        button(x, 40, 200, "File: " + name, () -> { fileIndex++; load(); });
        button(x, 64, 200, "Rotate: " + rotation.ordinal() * 90, () -> {
            rotation = rotation.rotate(BlockRotation.CLOCKWISE_90);
            load();
        });
        button(x, 88, 98, "Start", () -> {
            load();
            BuildHelper.start(client);
            if (BuildHelper.running) close();
        });
        button(x + 102, 88, 98, "Stop", () -> { BuildHelper.running = false; status = "Stopped"; });
    }

    private void button(int x, int y, int w, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            action.run();
            clearAndInit();
        }).dimensions(x, y, w, 20).build());
    }

    private void load() {
        BuildHelper.running = false;
        BuildHelper.PLAN.clear();
        if (files.isEmpty()) return;
        try {
            BuildHelper.load(files.get(fileIndex % files.size()), rotation);
            status = BuildHelper.PLAN.size() + " blocks";
        } catch (Exception e) {
            status = "Could not read this file";
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 20, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(status), width / 2, 116, 0xFFFFFF55);
        int y = 130;
        for (String line : BuildHelper.materials().stream().limit(8).toList()) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(line), width / 2, y, 0xFFFFFFFF);
            y += 11;
        }
    }
}
