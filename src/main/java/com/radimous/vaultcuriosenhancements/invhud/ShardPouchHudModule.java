package com.radimous.vaultcuriosenhancements.invhud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.radimous.vaultcuriosenhancements.ModOptions;
import com.radimous.vaultcuriosenhancements.VaultCuriosEnhancements;
import iskallia.vault.client.render.HudPosition;
import iskallia.vault.client.render.hud.InventoryHudHelper;
import iskallia.vault.client.render.hud.module.AbstractHudModule;
import iskallia.vault.client.render.hud.module.context.ModuleRenderContext;
import iskallia.vault.client.render.hud.module.settings.ModuleSetting;
import iskallia.vault.client.render.hud.module.settings.SliderSetting;
import iskallia.vault.client.render.hud.module.settings.ToggleButtonSetting;
import iskallia.vault.init.ModItems;
import iskallia.vault.item.CoinPouchItem;
import iskallia.vault.item.ItemShardPouch;
import iskallia.vault.options.VaultOption;
import iskallia.vault.options.types.InventoryHudElementOptions;
import iskallia.vault.util.Alignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.List;
import java.util.function.Supplier;

public class ShardPouchHudModule extends AbstractHudModule<ModuleRenderContext> {

    private static final int SHARD_TEXT_COLOR = 0xFFD142F5;

    private final Supplier<ItemStack> pouchSupplier;
    private final VaultOption<InventoryHudElementOptions> option;

    public ShardPouchHudModule(
        Supplier<ItemStack> pouchSupplier,
        VaultOption<InventoryHudElementOptions> option
    ) {
        super(
            "shard_pouch",
            "Soul Shards",
            "Displays the Soul Shard count from your Vault Pouch."
        );
        this.pouchSupplier = pouchSupplier;
        this.option = option;
    }

    private static boolean hasCurioSlot(Player player) {
        if (player == null) return false;
        return CuriosApi.getCuriosHelper().getCuriosHandler(player).map(handler -> {
            var pouchCurios = handler.getCurios().get("vault_pouch");
            return pouchCurios != null && pouchCurios.getSlots() > 0;
        }).orElse(false);
    }

    @Override
    protected void renderModule(ModuleRenderContext context) {
        PoseStack poseStack = context.getPoseStack();
        LocalPlayer player = Minecraft.getInstance().player;

        if (player == null || !hasCurioSlot(player)) {
            return;
        }

        InventoryHudElementOptions opts = this.option.getValue();
        ItemStack pouchStack = this.pouchSupplier.get();
        int shardCount = CoinPouchItem.getSoulShardCount(player);
        if (context.isEditing() && pouchStack.isEmpty()) {
            pouchStack = new ItemStack(ModItems.SHARD_POUCH);
            shardCount = 1337;
        }

        Font font = Minecraft.getInstance().font;
        String text;
        if (ModOptions.SHORT_SHARD_VALUE.getValue()) {
            text = VaultCuriosEnhancements.fmtNum(shardCount);
        } else {
            text = String.valueOf(shardCount);
        }


        // -------------------------------------------------
        // Icon
        // -------------------------------------------------

        int iconX = switch (opts.getTextPosition()) {
            case RIGHT -> 0;
            case LEFT -> font.width(text) + 2;
            default -> font.width(text)/2 - 8; // half - half of pouch
        };

        int iconY = switch (opts.getTextPosition()) {
            case ABOVE -> 12;
            default -> 0;
        };

        if (!pouchStack.isEmpty() && ModOptions.SHARD_ICON.getValue()) {
            InventoryHudHelper.renderScaledGuiItem(
                poseStack,
                new ItemStack(ModItems.SOUL_SHARD),
                iconX,
                iconY,
                false
            );
        }

        // -------------------------------------------------
        // Text
        // -------------------------------------------------


        poseStack.pushPose();
        poseStack.translate(0.0, 0.0, 999.0);


        float textX = switch (opts.getTextPosition()) {
            case RIGHT -> iconX + 18;
            case LEFT -> iconX - 2 - font.width(text);
            case BELOW, ABOVE -> iconX + (16 / 2f) - (font.width(text) / 2f);
            case ONTOP -> iconX + 16 - font.width(text);
        };

        float textY = switch (opts.getTextPosition()) {
            case RIGHT, LEFT -> iconY + 4;
            case BELOW -> iconY + 18;
            case ABOVE -> iconY - 10;
            case ONTOP -> 16 - 9;
        };

        font.drawShadow(
            poseStack,
            text,
            textX,
            textY,
            ModOptions.COLORED_SHARD_TEXT.getValue() ? SHARD_TEXT_COLOR : 0xFFFFFFFF
        );


        poseStack.popPose();

    }

    // ------------------------------------------------------------------------
    // HUD plumbing
    // ------------------------------------------------------------------------

    @Override
    public HudPosition getPosition() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!hasCurioSlot(player)) {
            return null;
        }
        return this.option.getValue().getHudPosition();
    }

    @Override
    public void setPosition(HudPosition pos) {
        InventoryHudElementOptions opts = this.option.getValue();
        opts.setHudPosition(pos);
        this.option.setValue(opts);
    }

    @Override
    public float getScale() {
        return this.option.getValue().getSize();
    }

    @Override
    public void resetToDefaultPosition() {
        InventoryHudElementOptions def = this.option.getDefaultValue();
        InventoryHudElementOptions current = this.option.getValue();
        current.setHudPosition(def.getHudPosition());
        this.option.setValue(current);
    }

    @Override
    public List<ModuleSetting> getSettings() {
        InventoryHudElementOptions opts = this.option.getValue();
        return List.of(
            new ToggleButtonSetting(
                    "shard_enabled",
                    new TextComponent("Enabled"),
                    new TextComponent("Enabled"),
                    () -> opts.getDisplayMode() != InventoryHudElementOptions.DisplayMode.NEVER ? "On" : "Off",
                    () -> {
                        boolean enabled = opts.getDisplayMode() != InventoryHudElementOptions.DisplayMode.NEVER;
                        opts.setDisplayMode(enabled ? InventoryHudElementOptions.DisplayMode.NEVER : InventoryHudElementOptions.DisplayMode.ALWAYS);
                        this.option.setValue(opts);
                    }
            ),
            new SliderSetting(
                "size",
                new TextComponent("Size"),
                new TextComponent("Controls the size of the shard pouch in the inventory HUD."),
                () -> new TextComponent("Size"),
                () -> opts.getSize() - 0.5F,
                (value) -> this.option.setValue(opts.setSize(value + 0.5F))
            ),
            new ToggleButtonSetting(
                "text_position",
                new TextComponent("Text Position"),
                new TextComponent("Controls the position of the text relative to the item."),
                () -> opts.getTextPosition().name(),
                () -> this.option.setValue(opts.setTextPosition(opts.getTextPosition().next()))
            ),
            new ToggleButtonSetting(
                "short_shard_value",
                new TextComponent("Format"),
                new TextComponent("1.23M instead of 1234567\""),
                () -> ModOptions.SHORT_SHARD_VALUE.getValue() ? "Short (1.23M)" : "Full (1234567)",
                () -> ModOptions.SHORT_SHARD_VALUE.setValue(!ModOptions.SHORT_SHARD_VALUE.getValue())
            ),
            new ToggleButtonSetting(
                "colored_shard_text",
                new TextComponent("Colored Text"),
                new TextComponent("Colored Text"),
                () -> ModOptions.COLORED_SHARD_TEXT.getValue() ? "On" : "Off",
                () -> ModOptions.COLORED_SHARD_TEXT.setValue(!ModOptions.COLORED_SHARD_TEXT.getValue())
            ),
            new ToggleButtonSetting(
                    "shard_icon",
                    new TextComponent("Icon"),
                    new TextComponent("Icon"),
                    () -> ModOptions.SHARD_ICON.getValue() ? "On" : "Off",
                    () -> ModOptions.SHARD_ICON.setValue(!ModOptions.SHARD_ICON.getValue())
            )
        );
    }

    // ------------------------------------------------------------------------
    // Editor bounds
    // ------------------------------------------------------------------------

    @Override
    protected int baseWidth(ModuleRenderContext context) {
        InventoryHudElementOptions opts = this.option.getValue();
        Font font = Minecraft.getInstance().font;
        int textWidth;

        var player = Minecraft.getInstance().player;
        if (player != null) {
            int shardCount = CoinPouchItem.getSoulShardCount(player);
            if (context.isEditing() && shardCount == 0) {
                shardCount = 1337;
            }

            String text;
            if (ModOptions.SHORT_SHARD_VALUE.getValue()) {
                text = VaultCuriosEnhancements.fmtNum(shardCount);
            } else {
                text = String.valueOf(shardCount);
            }
            textWidth = font.width(text);
        } else {
            textWidth = font.width("9999");
        }


        return switch (opts.getTextPosition()) {
            case LEFT, RIGHT -> 16 + 2 + textWidth;
            default -> Math.max(16, textWidth);
        };
    }

    @Override
    protected int baseHeight(ModuleRenderContext context) {
        InventoryHudElementOptions opts = this.option.getValue();
        Font font = Minecraft.getInstance().font;

        return switch (opts.getTextPosition()) {
            case ABOVE, BELOW -> 16 + font.lineHeight + 2;
            default -> 16;
        };
    }

    @Override
    public boolean isHidden(ModuleRenderContext context) {
        return pouchSupplier.get().isEmpty() || this.option.getValue()
            .getDisplayMode()
            .equals(InventoryHudElementOptions.DisplayMode.NEVER);
    }
}