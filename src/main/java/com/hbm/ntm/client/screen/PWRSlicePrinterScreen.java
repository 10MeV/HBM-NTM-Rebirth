package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.network.packet.PWRPrinterSnapshotPacket;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public class PWRSlicePrinterScreen extends Screen {
    private static final DateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss");
    private static final int BACKGROUND = 0xFFFF00FF;
    // The previous screen may have been closed while its last image was still being written.
    private static CompletableFuture<?> lastWrite = CompletableFuture.completedFuture(null);

    private final BlockPos min;
    private final BlockPos max;
    private final Direction direction;
    private final List<BlockState> states;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private String directoryName;
    private int yIndex;
    private CompletableFuture<Path> pendingWrite;
    private boolean closing;

    public PWRSlicePrinterScreen(PWRPrinterSnapshotPacket packet) {
        super(Component.translatable("screen.hbm_ntm_rebirth.pwr_printer"));
        if (!PWRPrinterSnapshotPacket.isValidSnapshot(packet)) {
            throw new IllegalArgumentException("Invalid PWR printer snapshot");
        }
        this.min = new BlockPos(Math.min(packet.min().getX(), packet.max().getX()),
                Math.min(packet.min().getY(), packet.max().getY()),
                Math.min(packet.min().getZ(), packet.max().getZ()));
        this.max = new BlockPos(Math.max(packet.min().getX(), packet.max().getX()),
                Math.max(packet.min().getY(), packet.max().getY()),
                Math.max(packet.min().getZ(), packet.max().getZ()));
        this.direction = packet.direction();
        this.states = packet.states();
        this.sizeX = this.max.getX() - this.min.getX() + 1;
        this.sizeY = this.max.getY() - this.min.getY() + 1;
        this.sizeZ = this.max.getZ() - this.min.getZ() + 1;
        this.directoryName = DATE_FORMAT.format(new Date());
    }

    public static void open(PWRPrinterSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PWRSlicePrinterScreen || !PWRPrinterSnapshotPacket.isValidSnapshot(packet)) {
            return;
        }
        minecraft.setScreen(new PWRSlicePrinterScreen(packet));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (closing || minecraft == null) {
            return;
        }
        if (pendingWrite != null && pendingWrite.isDone()) {
            try {
                directoryName = pendingWrite.join().getFileName().toString();
            } catch (CompletionException exception) {
                File output = sliceFile();
                HbmNtm.LOGGER.error("Failed to save PWR slice {}", output, exception.getCause());
                if (minecraft.player != null) {
                    minecraft.player.displayClientMessage(Component.translatable(
                            "text.hbm_ntm_rebirth.636972ba7147", output.getPath()), false);
                }
                closing = true;
                onClose();
                return;
            }
            pendingWrite = null;
            yIndex++;
        }
        if (yIndex >= sizeY) {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable("text.hbm_ntm_rebirth.6868fb53a5ef", directoryName), false);
            }
            closing = true;
            onClose();
            return;
        }
        if (pendingWrite == null && lastWrite.isDone()) {
            graphics.fill(0, 0, width, height, BACKGROUND);
            renderSlice(graphics);
            graphics.flush();
            // Read back on the render thread. Never queue another full image until
            // the worker has finished and closed this one, even at high resolutions.
            pendingWrite = saveSlice(Screenshot.takeScreenshot(minecraft.getMainRenderTarget()), sliceFile(), yIndex == 0);
            lastWrite = pendingWrite;
        }
        // Keep the chroma key out of the visible progress display and the text out of the PNG.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 900);
        graphics.fill(0, 0, width, height, 0xFF101010);
        graphics.drawCenteredString(font, getTitle().copy().append(" " + (yIndex + 1) + "/" + sizeY),
                width / 2, (height - font.lineHeight) / 2, 0xFFFFFF);
        graphics.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void renderSlice(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = minecraft.getBlockRenderer();
        graphics.pose().pushPose();
        // Project the single layer at the legacy 225° yaw and -30° pitch.
        // Keep the legacy scale unless the current GUI scale would crop it.
        double span = (sizeX + sizeZ) / Math.sqrt(2.0D);
        double projectedHeight = span * 0.5D + Math.sqrt(0.75D);
        float scale = (float) Math.min(24.0D, Math.min(width / span, height / projectedHeight));
        graphics.pose().translate(width / 2.0F, height / 2.0F, 400.0F);
        graphics.pose().scale(-scale, -scale, -scale * 0.5F);
        LegacyPoseRotations.rotateXDegrees(graphics.pose(), -30.0F);
        LegacyPoseRotations.rotateYDegrees(graphics.pose(), 225.0F);
        // Each exported layer is one block high. The coordinate swizzle below
        // exchanges the horizontal extents only for east/west controllers.
        boolean swap = direction.getAxis() == Direction.Axis.X;
        graphics.pose().translate((swap ? sizeZ : sizeX) / -2.0D, -0.5D, (swap ? sizeX : sizeZ) / -2.0D);
        Rotation rotation = switch (direction) {
            case WEST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };

        RenderSystem.enableDepthTest();
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                BlockState state = stateAt(x, yIndex, z);
                if (state.isAir()) {
                    continue;
                }
                int dx = x;
                int dz = z;
                if (direction == Direction.WEST) {
                    dx = sizeZ - 1 - z;
                    dz = x;
                } else if (direction == Direction.SOUTH) {
                    dx = sizeX - 1 - x;
                    dz = sizeZ - 1 - z;
                } else if (direction == Direction.EAST) {
                    dx = z;
                    dz = sizeX - 1 - x;
                }
                graphics.pose().pushPose();
                graphics.pose().translate(dx, 0.0D, dz);
                dispatcher.renderSingleBlock(state.rotate(rotation), graphics.pose(), graphics.bufferSource(),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                graphics.pose().popPose();
            }
        }
        graphics.pose().popPose();
    }

    private BlockState stateAt(int x, int y, int z) {
        int index = (x * sizeY + y) * sizeZ + z;
        return index >= 0 && index < states.size() ? states.get(index) : Blocks.AIR.defaultBlockState();
    }

    private File sliceFile() {
        File directory = new File(new File(minecraft.gameDirectory, "printer"), directoryName);
        return new File(directory, "slice_" + yIndex + ".png");
    }

    private static CompletableFuture<Path> saveSlice(NativeImage image, File output, boolean firstLayer) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                try (image) {
                    Path directory = output.toPath().getParent();
                    if (firstLayer) {
                        directory = createPrintDirectory(directory);
                    }
                    // GUIScreenWikiRender.saveScreenshot keyed out only exact opaque magenta.
                    image.applyToAllPixels(pixel -> pixel == BACKGROUND ? 0 : pixel);
                    image.writeToFile(directory.resolve(output.getName()));
                    return directory;
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            }, Util.ioPool());
        } catch (RejectedExecutionException exception) {
            image.close();
            return CompletableFuture.failedFuture(exception);
        }
    }

    private static Path createPrintDirectory(Path requested) throws IOException {
        Files.createDirectories(requested.getParent());
        Path directory = requested;
        for (int copy = 2; ; copy++) {
            try {
                return Files.createDirectory(directory);
            } catch (FileAlreadyExistsException occupied) {
                // Legacy timestamps have only second precision. Never overwrite a previous print.
                directory = requested.resolveSibling(requested.getFileName() + "_" + copy);
            }
        }
    }
}
