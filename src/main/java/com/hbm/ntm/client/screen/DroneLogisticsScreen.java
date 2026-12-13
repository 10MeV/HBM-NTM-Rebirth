package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.DroneLogisticsBlockEntity;
import com.hbm.ntm.menu.DroneLogisticsMenu;
import com.hbm.ntm.util.LegacyPatternMatcher;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Legacy storage GUI backgrounds, with requester filter mode exposed as source-backed tooltip text. */
public class DroneLogisticsScreen extends AbstractContainerScreen<DroneLogisticsMenu> {
    public DroneLogisticsScreen(DroneLogisticsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        // GUIDroneDock used a 185-pixel panel; provider and requester used 186 pixels.
        imageHeight = menu.getBlockEntity().kind() == DroneLogisticsBlockEntity.Kind.DOCK ? 185 : 186;
        inventoryLabelY = imageHeight - 96 + 2;
    }
    @Override protected void renderBg(GuiGraphics graphics,float partial,int mouseX,int mouseY){graphics.blit(texture(),leftPos,topPos,0,0,imageWidth,imageHeight);}
    @Override protected void renderLabels(GuiGraphics graphics,int mouseX,int mouseY){graphics.drawString(font,title,imageWidth/2-font.width(title)/2,6,0x404040,false);graphics.drawString(font,playerInventoryTitle,8,inventoryLabelY,0x404040,false);}
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partial){
        renderBackground(graphics);
        super.render(graphics,mouseX,mouseY,partial);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        int slot = hoveredSlot == null ? -1 : hoveredSlot.index;
        if (menu.getBlockEntity().kind() == DroneLogisticsBlockEntity.Kind.REQUESTER && slot >= 0 && slot < 9) {
            var filter = menu.getBlockEntity().filter(slot);
            if (filter != null) {
                return LegacyGuiElements.withPatternMode(lines, LegacyPatternMatcher.label(filter.mode()));
            }
        }
        return lines;
    }

    private ResourceLocation texture(){String file=switch(menu.getBlockEntity().kind()){case DOCK->"gui_drone_dock";case PROVIDER->"gui_drone_provider";case REQUESTER->"gui_drone_requester";};return new ResourceLocation(HbmNtm.MOD_ID,"textures/gui/storage/"+file+".png");}
}
