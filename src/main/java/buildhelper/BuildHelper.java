package buildhelper;

import java.nio.file.Path;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.nbt.*;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import org.lwjgl.glfw.GLFW;

public class BuildHelper implements ClientModInitializer {
    static final Map<BlockPos, BlockState> PLAN = new LinkedHashMap<>();
    static final Map<BlockPos, BlockState> TARGET = new LinkedHashMap<>();
    static boolean running;
    private int wait;

    @Override
    public void onInitializeClient() {
        KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Open Auto Builder", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL,
                KeyBinding.Category.create(Identifier.of("autobuilder", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (open.wasPressed()) client.setScreen(new BuyScreen());
            if (client.player == null) {
                running = false;
                TARGET.clear();
                return;
            }
            if (!running || client.currentScreen != null) return;
            if (wait > 0) wait--;
            else if (placeOne(client)) wait = 4; // 5 blocks per second
        });
    }

    static void load(Path file, BlockRotation rotation) throws Exception {
        NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        NbtCompound regions = root.getCompoundOrEmpty("Regions");
        Map<BlockPos, BlockState> found = new HashMap<>();
        for (String name : regions.getKeys()) {
            NbtCompound r = regions.getCompoundOrEmpty(name);
            NbtCompound size = r.getCompoundOrEmpty("Size");
            NbtCompound pos = r.getCompoundOrEmpty("Position");
            int[] s = {size.getInt("x", 0), size.getInt("y", 0), size.getInt("z", 0)};
            int[] p = {pos.getInt("x", 0), pos.getInt("y", 0), pos.getInt("z", 0)};
            for (int i = 0; i < 3; i++) {
                if (s[i] < 0) { p[i] += s[i] + 1; s[i] = -s[i]; }
            }
            long volume = (long) s[0] * s[1] * s[2];
            if (volume > 2_000_000) throw new IllegalStateException("Schematic too big");
            NbtList palette = r.getListOrEmpty("BlockStatePalette");
            long[] data = r.getLongArray("BlockStates").orElseThrow();
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.size() - 1));
            for (int i = 0; i < volume; i++) {
                long bit = (long) i * bits;
                int at = (int) (bit >>> 6), shift = (int) (bit & 63);
                long value = data[at] >>> shift;
                if (shift + bits > 64) value |= data[at + 1] << (64 - shift);
                BlockState state = NbtHelper.toBlockState(Registries.BLOCK,
                        palette.getCompoundOrEmpty((int) (value & ((1L << bits) - 1))));
                if (state.isAir() || state.getBlock().asItem() == Items.AIR) continue;
                int x = i % s[0], z = i / s[0] % s[2], y = i / s[0] / s[2];
                found.put(new BlockPos(p[0] + x, p[1] + y, p[2] + z).rotate(rotation), state.rotate(rotation));
            }
        }
        int minX = Integer.MAX_VALUE, minY = minX, minZ = minX;
        for (BlockPos b : found.keySet()) {
            minX = Math.min(minX, b.getX());
            minY = Math.min(minY, b.getY());
            minZ = Math.min(minZ, b.getZ());
        }
        PLAN.clear();
        List<BlockPos> order = new ArrayList<>(found.keySet());
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for (BlockPos b : order) PLAN.put(b.add(-minX, -minY, -minZ), found.get(b));
    }

    static List<String> materials() {
        Map<Item, Integer> need = new HashMap<>();
        for (BlockState s : PLAN.values()) need.merge(s.getBlock().asItem(), 1, Integer::sum);
        return need.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .map(e -> e.getValue() + " x " + e.getKey().getName().getString())
                .toList();
    }

    static void start(MinecraftClient client) {
        TARGET.clear();
        BlockPos origin = client.player.getBlockPos().add(1, 0, 1);
        PLAN.forEach((p, s) -> TARGET.put(origin.add(p), s));
        running = !TARGET.isEmpty();
    }

    private boolean placeOne(MinecraftClient client) {
        var player = client.player;
        for (var entry : TARGET.entrySet()) {
            BlockPos pos = entry.getKey();
            if (player.getEyePos().distanceTo(Vec3d.ofCenter(pos)) > 4.0) continue;
            if (!client.world.getBlockState(pos).isReplaceable()) continue;
            if (player.getBoundingBox().intersects(new Box(pos))) continue;
            Item item = entry.getValue().getBlock().asItem();
            int slot = -1;
            for (int i = 0; i < 9; i++) {
                if (player.getInventory().getStack(i).isOf(item)) { slot = i; break; }
            }
            if (slot < 0) continue;
            for (Direction d : Direction.values()) {
                BlockPos next = pos.offset(d);
                if (client.world.getBlockState(next).isReplaceable()
                        || client.world.getBlockEntity(next) != null) continue;
                Vec3d hit = Vec3d.ofCenter(next).add(
                        -d.getOffsetX() * 0.5, -d.getOffsetY() * 0.5, -d.getOffsetZ() * 0.5);
                player.getInventory().setSelectedSlot(slot);
                client.interactionManager.interactBlock(player, Hand.MAIN_HAND,
                        new BlockHitResult(hit, d.getOpposite(), next, false));
                player.swingHand(Hand.MAIN_HAND);
                return true;
            }
        }
        player.sendMessage(Text.literal("Auto Builder: nothing in reach. Move closer or refill your hotbar."), true);
        return false;
    }
}
