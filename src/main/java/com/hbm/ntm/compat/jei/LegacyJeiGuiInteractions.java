package com.hbm.ntm.compat.jei;

import com.hbm.ntm.blockentity.LegacyRemoteFluidMachineBlockEntity.LegacyGuiProfile;
import com.hbm.ntm.blockentity.ProcessingMachineBlockEntity;
import com.hbm.ntm.client.screen.AnvilScreen;
import com.hbm.ntm.client.screen.ArcWelderScreen;
import com.hbm.ntm.client.screen.BasicMachineScreen;
import com.hbm.ntm.client.screen.BlackHoleCompressorScreen;
import com.hbm.ntm.client.screen.BreedingReactorScreen;
import com.hbm.ntm.client.screen.CombinationOvenScreen;
import com.hbm.ntm.client.screen.CyclotronScreen;
import com.hbm.ntm.client.screen.ElectricPressScreen;
import com.hbm.ntm.client.screen.ElectrolyserScreen;
import com.hbm.ntm.client.screen.EuvLithographyScreen;
import com.hbm.ntm.client.screen.ExposureChamberScreen;
import com.hbm.ntm.client.screen.GasCentScreen;
import com.hbm.ntm.client.screen.MixerScreen;
import com.hbm.ntm.client.screen.PneumaticStorageExporterScreen;
import com.hbm.ntm.client.screen.PneumaticStorageMonoScreen;
import com.hbm.ntm.client.screen.PneumaticTubeScreen;
import com.hbm.ntm.client.screen.ProcessingMachineScreen;
import com.hbm.ntm.client.screen.PyroOvenScreen;
import com.hbm.ntm.client.screen.RBMKOutgasserScreen;
import com.hbm.ntm.client.screen.RadiolysisScreen;
import com.hbm.ntm.client.screen.RefineryScreen;
import com.hbm.ntm.client.screen.RemoteFluidMachineScreen;
import com.hbm.ntm.client.screen.RotaryFurnaceScreen;
import com.hbm.ntm.client.screen.SemiconductorMachineScreen;
import com.hbm.ntm.client.screen.ShredderScreen;
import com.hbm.ntm.client.screen.SilexScreen;
import com.hbm.ntm.client.screen.SolderingStationScreen;
import com.hbm.ntm.menu.PneumaticFilterMenu;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

/** Restores machine recipe lookup areas from the 1.7.10 NEI handlers. */
final class LegacyJeiGuiInteractions {
    // RecipeInfo.getGuiOffset in NEI 1.0.3.74. JEI takes coordinates relative to the GUI itself.
    private static final int NEI_OFFSET_X = 5;
    private static final int NEI_OFFSET_Y = 11;

    private LegacyJeiGuiInteractions() {
    }

    static void register(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(PneumaticTubeScreen.class, new PatternDrops<>());
        registration.addGhostIngredientHandler(PneumaticStorageMonoScreen.class, new PatternDrops<>());
        registration.addGhostIngredientHandler(PneumaticStorageExporterScreen.class, new PatternDrops<>());

        // Keep the machine GUI rectangles from loadTransferRects, separate from recipe-page areas.
        addNeiArea(registration, AnvilScreen.class, 11, 42, 36, 18, HbmJeiPlugin.ANVIL_CONSTRUCTION);
        addNeiArea(registration, AnvilScreen.class, 65, 42, 36, 18, HbmJeiPlugin.ANVIL_CONSTRUCTION);
        addNeiArea(registration, AnvilScreen.class, 65, 15, 18, 18, HbmJeiPlugin.ANVIL_SMITHING);
        addNeiArea(registration, AnvilScreen.class, 29, 15, 18, 18, HbmJeiPlugin.ANVIL_SMITHING);
        addNeiArea(registration, ArcWelderScreen.class, 67, 26, 32, 14, HbmJeiPlugin.ARC_WELDER);
        addNeiArea(registration, ProcessingMachineScreen.class, 63, 7, 80, 38, HbmJeiPlugin.CENTRIFUGE,
                screen -> screen.getMenu().getBlockEntity().kind() == ProcessingMachineBlockEntity.Kind.CENTRIFUGE);
        addNeiArea(registration, ProcessingMachineScreen.class, 75, 36, 27, 12, HbmJeiPlugin.CRYSTALLIZER,
                screen -> screen.getMenu().getBlockEntity().kind() == ProcessingMachineBlockEntity.Kind.CRYSTALLIZER);
        addNeiArea(registration, RemoteFluidMachineScreen.class, 55, 15, 36, 18, HbmJeiPlugin.COKER,
                screen -> screen.getMenu().getProfile() == LegacyGuiProfile.COKER);
        addNeiArea(registration, CombinationOvenScreen.class, 49, 44, 18, 18, HbmJeiPlugin.COMBINATION_OVEN);
        addNeiArea(registration, CyclotronScreen.class, 43, 16, 34, 34, HbmJeiPlugin.CYCLOTRON);
        addNeiArea(registration, ElectrolyserScreen.class, 57, 15, 12, 40, HbmJeiPlugin.ELECTROLYSER_FLUID,
                screen -> !screen.getMenu().isMetalMode());
        addNeiArea(registration, ElectrolyserScreen.class, 2, 35, 22, 25, HbmJeiPlugin.ELECTROLYSER_METAL,
                screen -> screen.getMenu().isMetalMode());
        addNeiArea(registration, ExposureChamberScreen.class, 31, 28, 41, 10, HbmJeiPlugin.EXPOSURE_CHAMBER);
        addNeiArea(registration, GasCentScreen.class, 65, 25, 36, 12, HbmJeiPlugin.GAS_CENT);
        addNeiArea(registration, MixerScreen.class, 66, 20, 52, 44, HbmJeiPlugin.MIXER);
        addNeiArea(registration, RBMKOutgasserScreen.class, 75, 26, 16, 32, HbmJeiPlugin.OUTGASSER);
        addNeiArea(registration, BasicMachineScreen.class, 98, 23, 24, 18, HbmJeiPlugin.PRESS);
        addNeiArea(registration, ElectricPressScreen.class, 37, 23, 24, 18, HbmJeiPlugin.PRESS);
        addNeiArea(registration, PyroOvenScreen.class, 50, 35, 28, 14, HbmJeiPlugin.PYRO_OVEN);
        addNeiArea(registration, RadiolysisScreen.class, 66, 25, 25, 14, HbmJeiPlugin.RADIOLYSIS);
        addNeiArea(registration, RefineryScreen.class, 34, 34, 14, 34, HbmJeiPlugin.REFINERY);
        addNeiArea(registration, RotaryFurnaceScreen.class, 58, 19, 32, 10, HbmJeiPlugin.ROTARY_FURNACE);
        addNeiArea(registration, ShredderScreen.class, 60, 78, 34, 18, HbmJeiPlugin.SHREDDER);
        addNeiArea(registration, SilexScreen.class, 39, 60, 60, 50, HbmJeiPlugin.SILEX);
        addNeiArea(registration, SolderingStationScreen.class, 67, 17, 32, 14, HbmJeiPlugin.SOLDERING_STATION);

        // Modern-only areas already use GUI coordinates.
        registration.addRecipeClickArea(BreedingReactorScreen.class, 53, 32, 70, 20,
                HbmJeiPlugin.BREEDING_REACTOR);
        registration.addGuiContainerHandler(BlackHoleCompressorScreen.class, blackHoleCompressorRecipeClickArea());
        registration.addRecipeClickArea(EuvLithographyScreen.class, 121, 34, 8, 13, HbmJeiPlugin.EUV_LITHOGRAPHY);
        registration.addGuiContainerHandler(SemiconductorMachineScreen.class, semiconductorRecipeClickArea());
    }

    private static <T extends AbstractContainerScreen<?>> void addNeiArea(IGuiHandlerRegistration registration,
            Class<T> screenClass, int x, int y, int width, int height, RecipeType<?> type) {
        addNeiArea(registration, screenClass, x, y, width, height, type, screen -> true);
    }

    private static <T extends AbstractContainerScreen<?>> void addNeiArea(IGuiHandlerRegistration registration,
            Class<T> screenClass, int x, int y, int width, int height, RecipeType<?> type, Predicate<T> active) {
        IGuiClickableArea area = IGuiClickableArea.createBasic(x + NEI_OFFSET_X, y + NEI_OFFSET_Y, width, height, type);
        List<IGuiClickableArea> normal = List.of(area);
        List<IGuiClickableArea> carrying = List.of(new ClickOnlyArea(area));
        registration.addGuiContainerHandler(screenClass, new IGuiContainerHandler<T>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(T screen, double guiMouseX, double guiMouseY) {
                if (!active.test(screen)) {
                    return List.of();
                }
                return screen.getMenu().getCarried().isEmpty() ? normal : carrying;
            }
        });
    }

    /** Adapt GuiInfoContainer.handleDragNDrop without granting access to real inventories. */
    private static final class PatternDrops<T extends AbstractContainerScreen<? extends PneumaticFilterMenu>>
            implements IGhostIngredientHandler<T> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(T screen, ITypedIngredient<I> ingredient, boolean doStart) {
            if (ingredient.getItemStack().isEmpty()) return List.of();
            var menu = screen.getMenu();
            List<Target<I>> targets = new ArrayList<>();
            for (var slot : menu.slots) {
                if (!menu.acceptsPattern(slot.index)) continue;
                Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
                targets.add(new Target<>() {
                    @Override public Rect2i getArea() { return area; }

                    @Override
                    public void accept(I value) {
                        if (!(value instanceof ItemStack stack) || !menu.acceptsPattern(slot.index)) return;
                        var data = HbmInventoryMenuHelper.legacyPatternDropTag(menu.slots, slot.index, stack);
                        if (data != null) ModMessages.sendMenuAction(PneumaticFilterMenu.ACTION_SET_PATTERN, menu.containerId, data);
                    }
                });
            }
            return targets;
        }

        @Override public void onComplete() { }
    }

    // Legacy NEI suppressed only the "Recipes" hint while carrying a stack.
    private record ClickOnlyArea(IGuiClickableArea delegate) implements IGuiClickableArea {
        @Override
        public Rect2i getArea() {
            return delegate.getArea();
        }

        @Override
        public boolean isTooltipEnabled() {
            return false;
        }

        @Override
        public void onClick(IFocusFactory focusFactory, IRecipesGui recipesGui) {
            delegate.onClick(focusFactory, recipesGui);
        }
    }

    private static IGuiContainerHandler<BlackHoleCompressorScreen> blackHoleCompressorRecipeClickArea() {
        IGuiClickableArea area = IGuiClickableArea.createBasic(45, 81, 117, 15, HbmJeiPlugin.BLACK_HOLE_COMPRESSOR);
        List<IGuiClickableArea> normal = List.of(area);
        List<IGuiClickableArea> clickOnly = List.of(new ClickOnlyArea(area));
        return new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(BlackHoleCompressorScreen screen,
                    double guiMouseX, double guiMouseY) {
                return screen.getMenu().machine().getProcessMillis() > 0 || !screen.getMenu().getCarried().isEmpty()
                        ? clickOnly : normal;
            }
        };
    }

    private static IGuiContainerHandler<SemiconductorMachineScreen> semiconductorRecipeClickArea() {
        return new IGuiContainerHandler<>() {
            private final List<IGuiClickableArea> grower = List.of(IGuiClickableArea.createBasic(64, 27, 11, 35,
                    HbmJeiPlugin.SILICON_CRYSTAL_GROWER));
            private final List<IGuiClickableArea> saw = List.of(IGuiClickableArea.createBasic(64, 33, 24, 19,
                    HbmJeiPlugin.WAFER_SAW));
            private final List<IGuiClickableArea> dicer = List.of(IGuiClickableArea.createBasic(64, 31, 23, 24,
                    HbmJeiPlugin.WAFER_DICER));
            private final List<IGuiClickableArea> water = List.of(IGuiClickableArea.createBasic(52, 57, 18, 12,
                    HbmJeiPlugin.ULTRAPURE_WATER_MACHINE));
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(SemiconductorMachineScreen screen,
                    double guiMouseX, double guiMouseY) {
                return switch (screen.getMenu().machine().kind()) {
                    case SILICON_CRYSTAL_GROWER -> grower;
                    case WAFER_SAW -> saw;
                    case WAFER_DICER -> dicer;
                    case ULTRAPURE_WATER_MACHINE -> water;
                };
            }
        };
    }
}
