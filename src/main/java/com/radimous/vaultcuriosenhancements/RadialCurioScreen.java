package com.radimous.vaultcuriosenhancements;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.radimous.vaultcuriosenhancements.network.C2SOpenAntiqueBookPacket;
import com.radimous.vaultcuriosenhancements.network.C2SOpenCoinPouchPacket;
import com.radimous.vaultcuriosenhancements.network.C2SOpenShardPouchPacket;
import com.radimous.vaultcuriosenhancements.network.PacketHandler;
import iskallia.vault.client.atlas.ITextureAtlas;
import iskallia.vault.client.atlas.ResourceTextureAtlasHolder;
import iskallia.vault.client.atlas.TextureAtlasRegion;
import iskallia.vault.client.gui.framework.ScreenRenderers;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.ButtonElement;
import iskallia.vault.client.gui.framework.render.ScreenTooltipRenderer;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;
import iskallia.vault.client.gui.framework.screen.AbstractElementScreen;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.framework.spatial.spi.ISpatial;
import iskallia.vault.client.gui.helper.UIHelper;
import iskallia.vault.client.gui.screen.VaultCompassScreen;
import iskallia.vault.client.gui.screen.map.FullScreenMapScreen;
import iskallia.vault.client.render.hud.module.vault.VaultMapOverlayModule;
import iskallia.vault.core.vault.ClientVaults;
import iskallia.vault.core.vault.Vault;
import iskallia.vault.core.vault.VaultUtils;
import iskallia.vault.core.vault.modifier.registry.VaultModifierRegistry;
import iskallia.vault.core.vault.stat.DiscoveredRoomStat;
import iskallia.vault.core.vault.stat.DiscoveredTunnelStat;
import iskallia.vault.core.vault.stat.StatCollector;
import iskallia.vault.gear.attribute.type.VaultGearAttributeTypeMerger;
import iskallia.vault.init.*;
import iskallia.vault.item.CompanionItem;
import iskallia.vault.item.gear.VaultCharmItem;
import iskallia.vault.network.message.OpenCardDeckMessage;
import iskallia.vault.network.message.ServerboundUseCompanionTemporalMessage;
import iskallia.vault.network.message.ServerboundUseGodCharmTemporalMessage;
import iskallia.vault.research.StageManager;
import iskallia.vault.snapshot.AttributeSnapshot;
import iskallia.vault.snapshot.AttributeSnapshotHelper;
import iskallia.vault.util.function.Memo;
import iskallia.vault.world.data.VaultPlayerCompassData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;


public class RadialCurioScreen extends AbstractElementScreen {
    private static final int CIRCLE_RADIUS = 60;
    private static final int BUTTON_SIZE = 32; //TODO: bs/2
    private String hoveredCurio = null;


    private final List<ButtonAction> actions = new ArrayList<>();

    public RadialCurioScreen() {
        super(new TextComponent("Curios"), ScreenRenderers.getBuffered(), ScreenTooltipRenderer::create);
        this.setGuiSize(Spatials.size(300, 300));
        this.setupActions();
        this.createCircularLayout();

    }

    private void setupActions() {
        actions.add(ButtonAction.of("Shard Pouch",
            () -> getCurio(ModItems.SHARD_POUCH),
            CuriosApi.MODID + ":slot/shard_pouch",
            () -> PacketHandler.sendToServer(new C2SOpenShardPouchPacket()),
            () -> !hasEquippedCurio(ModItems.SHARD_POUCH)
        ));
        actions.add(ButtonAction.of("Coin Pouch",
            () -> getCurio(ModItems.COIN_POUCH),
            CuriosApi.MODID + ":slot/coin_pouch",
            () -> PacketHandler.sendToServer(new C2SOpenCoinPouchPacket()),
            () -> !hasEquippedCurio(ModItems.COIN_POUCH)
        ));
        actions.add(ButtonAction.of("Vault Map",
            () -> getCurio(x -> VaultMapOverlayModule.MAP_ITEMS.contains(x.getItem())),
            CuriosApi.MODID + ":slot/vault_map",
            () -> {
                Optional<Vault> vaultOpt = ClientVaults.getActive();
                if (vaultOpt.isPresent() && (StageManager.RESEARCH_TREE.isResearched("Vault Map") || VaultUtils.isRoyaleVault(vaultOpt.get()))) {
                    if (minecraft.player != null &&
                        (CuriosApi.getCuriosHelper().findFirstCurio(minecraft.player, stack -> VaultMapOverlayModule.MAP_ITEMS.contains(stack.getItem())).isPresent() ||
                            minecraft.player.getInventory().hasAnyOf(VaultMapOverlayModule.MAP_ITEMS))
                    ) {
                        Vault vault = vaultOpt.get();
                        StatCollector statCollector = vault.get(Vault.STATS).get(minecraft.player.getUUID());
                        DiscoveredRoomStat roomStat = statCollector.get(StatCollector.ROOMS_DISCOVERED);
                        DiscoveredTunnelStat tunnelStat;
                        tunnelStat = statCollector.get(StatCollector.DISCOVERED_TUNNELS);
                        minecraft.setScreen(new FullScreenMapScreen(vault, roomStat, tunnelStat));
            }}},
            () -> {
                Optional<Vault> vaultOpt = ClientVaults.getActive();
                if (vaultOpt.isPresent() && (StageManager.RESEARCH_TREE.isResearched("Vault Map") || VaultUtils.isRoyaleVault(vaultOpt.get()))) {
                    if (minecraft.player != null &&
                        (CuriosApi.getCuriosHelper().findFirstCurio(minecraft.player, stack -> VaultMapOverlayModule.MAP_ITEMS.contains(stack.getItem())).isPresent() ||
                            minecraft.player.getInventory().hasAnyOf(VaultMapOverlayModule.MAP_ITEMS))
                    ) {
                        return false;
                    }}
                return true;
            }
        ));
        actions.add(ButtonAction.of("Companion",
            () -> getCurio(ModItems.COMPANION),
            CuriosApi.MODID + ":item/empty_head_slot",
            () -> ModNetwork.CHANNEL.sendToServer(ServerboundUseCompanionTemporalMessage.INSTANCE),
            // TODO? special vault and dead companions
            () -> !hasEquippedCurio(ModItems.COMPANION) || ClientVaults.getActive().isEmpty() || CompanionItem.isOnCooldown(getCurio(ModItems.COMPANION)) || CompanionItem.hasUsedTemporalIn(getCurio(ModItems.COMPANION), ClientVaults.getActive().map( x -> x.get(Vault.ID)).orElse(null))
        ));
        actions.add(ButtonAction.of("God Charm",
            () -> getCurio(ModItems.VAULT_GOD_CHARM),
            CuriosApi.MODID + ":item/empty_charm_slot",
            () -> ModNetwork.CHANNEL.sendToServer(ServerboundUseGodCharmTemporalMessage.INSTANCE),
            () -> !hasEquippedCurio(ModItems.VAULT_GOD_CHARM) || ClientVaults.getActive().isEmpty() || VaultCharmItem.hasUsedTemporalIn(getCurio(ModItems.VAULT_GOD_CHARM), ClientVaults.getActive().map(x -> x.get(Vault.ID)).orElse(null))
        ));
        actions.add(ButtonAction.of("Card Deck",
            () -> getCurio(ModItems.CARD_DECK),
            ModSlotIcons.CURIOS_CARD_DECK_SLOT.toString(),
            () -> ModNetwork.CHANNEL.sendToServer(new OpenCardDeckMessage(0, true)),
            () -> !hasEquippedCurio(ModItems.CARD_DECK)
        ));
        actions.add(ButtonAction.of("Compass",
            () -> getCurio(ModItems.VAULT_COMPASS),
            ModSlotIcons.CURIOS_VAULT_COMPASS_SLOT.toString(),
            () -> Minecraft.getInstance().setScreen(new VaultCompassScreen()),
            () -> !hasEquippedCurio(ModItems.VAULT_COMPASS)
        ));
        actions.add(ButtonAction.of("Antique Book",
            () -> getCurio(ModItems.ANTIQUE_COLLECTOR_BOOK),
            CuriosApi.MODID + ":slot/antique_collector_book",
            () -> PacketHandler.sendToServer(new C2SOpenAntiqueBookPacket()),
            () -> !hasEquippedCurio(ModItems.ANTIQUE_COLLECTOR_BOOK)
        ));
    }


    private void createCircularLayout() {
        int centerX = 150;
        int centerY = 150;
        int slotIndex = 0;

        for (ButtonAction action : actions) {
            double angle = slotIndex * 2 * Math.PI / actions.size() - (Math.PI / 2);
            int x = (int)(centerX + CIRCLE_RADIUS * Math.cos(angle) - 16.0);
            int y = (int)(centerY + CIRCLE_RADIUS * Math.sin(angle) - 16.0);
            RadialCurioScreen.CircularModeButton button = new RadialCurioScreen.CircularModeButton(Spatials.positionXY(x, y).size(BUTTON_SIZE, BUTTON_SIZE), action);
            this.addElement(button.layout(this.translateWorldSpatial()));
            slotIndex++;

        }
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        super.render(poseStack, mouseX, mouseY, partialTick);
        this.renderCenterDisplay(poseStack, mouseX, mouseY);
    }


    private void renderCenterDisplay(PoseStack poseStack, int mouseX, int mouseY) {
        int centerX = this.getGuiLeft() + this.getGuiSpatial().width() / 2;
        int centerY = this.getGuiTop() + this.getGuiSpatial().height() / 2;
        if (this.hoveredCurio != null) {
            VaultPlayerCompassData.CompassInfo compassInfo = VaultPlayerCompassData.CLIENT.get(Minecraft.getInstance().player.getUUID());
            boolean isUnlocked = true;
            int totalHeight = 0;
            if (!isUnlocked) {
                totalHeight += 15;
            }

            String modeName = this.hoveredCurio;
            int maxWidth = 95;
            List<FormattedText> wrappedText = Minecraft.getInstance().font.getSplitter().splitLines(new TextComponent(modeName), maxWidth, Style.EMPTY);

            for (int i = 0; i < wrappedText.size(); i++) {
                boolean isLast = i == wrappedText.size() - 1;
                totalHeight += isLast ? 15 : 12;
            }


            int currentY = centerY - totalHeight / 2;
            for (int i = 0; i < wrappedText.size(); i++) {
                FormattedText line = wrappedText.get(i);
                boolean isLast = i == wrappedText.size() - 1;
                int textWidth = Minecraft.getInstance().font.width(line);
                Minecraft.getInstance().font.drawShadow(poseStack, line.getString(), centerX - textWidth / 2.0F, currentY, 16777215);
                currentY += isLast ? 15 : 12;
            }

            if ("Companion".equals(hoveredCurio)) {
                renderTemporal(poseStack, centerX, centerY, currentY, ModItems.COMPANION,
                    (player, is) -> CompanionItem.getTemporalModifier(is).orElse(null),
                    (player, is) -> CompanionItem.getTemporalDuration(is));
                return;
            }

            if ("God Charm".equals(hoveredCurio)) {
                renderTemporal(poseStack, centerX, centerY, currentY, ModItems.VAULT_GOD_CHARM,  (player, is) -> {
                    AttributeSnapshot playerAttributeSnapshot = AttributeSnapshotHelper.getInstance().getSnapshot(player);
                    var godModifierAttribute = playerAttributeSnapshot.getAttributeValue(ModGearAttributes.RANDOM_VAULT_GOD_MODIFIER, VaultGearAttributeTypeMerger.firstNonNull());
                    if (godModifierAttribute == null) return null;
                    return godModifierAttribute.getModifier();
                }, (player, is) -> {
                    AttributeSnapshot playerAttributeSnapshot = AttributeSnapshotHelper.getInstance().getSnapshot(player);
                    var godModifierAttribute = playerAttributeSnapshot.getAttributeValue(ModGearAttributes.RANDOM_VAULT_GOD_MODIFIER, VaultGearAttributeTypeMerger.firstNonNull());
                    if (godModifierAttribute == null) return 0;
                    return godModifierAttribute.getTime();
                });
                return;
            }
        }
    }

    private static void renderTemporal(PoseStack poseStack, int centerX, int centerY, int currentY, Item temporalItem, BiFunction<Player, ItemStack, ResourceLocation> getModiferFn, BiFunction<Player, ItemStack, Integer> durationFn) {
        var player = Minecraft.getInstance().player;
        if (player == null){return;}
        var itemStack = CuriosApi.getCuriosHelper().findFirstCurio(player, temporalItem).map(SlotResult::stack).orElse(ItemStack.EMPTY);
        if (itemStack.isEmpty()) {return;}
        var temporal = getModiferFn.apply(player, itemStack);
        if (temporal == null) return;
        var modifier = VaultModifierRegistry.getOpt(temporal).orElse(null);
        if (modifier != null && modifier.getIcon().isPresent()) {
            var icon = modifier.getIcon().orElse(null);
            if (icon != null) {
                TextureAtlasSprite textureatlassprite = ModTextureAtlases.MODIFIERS.get().getSprite(icon);
                RenderSystem.setShaderTexture(0, ModTextureAtlases.MODIFIERS.get().getAtlasResourceLocation());
                blit(poseStack, centerX - 8, centerY - 8 - 20, 200, 16,16, textureatlassprite);
            }

            var nameComponent = modifier.getNameComponent();
            int textWidth = Minecraft.getInstance().font.width(nameComponent);
            Minecraft.getInstance().font.drawShadow(poseStack, nameComponent, centerX - textWidth / 2.0F, currentY, 16777215);
            currentY += 12;

        }


        var durationComponent = new TextComponent(UIHelper.formatTimeString(durationFn.apply(player, itemStack))).withStyle(ChatFormatting.GRAY);
        int textWidth = Minecraft.getInstance().font.width(durationComponent);
        Minecraft.getInstance().font.drawShadow(poseStack, durationComponent, centerX - textWidth / 2.0F, currentY, 16777215);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Key key = InputConstants.getKey(keyCode, scanCode);
        if (keyCode != 256 && !Minecraft.getInstance().options.keyInventory.isActiveAndMatches(key)) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        } else {
            this.onClose();
            return true;
        }
    }

    private TextureAtlasRegion getCurioTexture(String texture) {
        Supplier<ITextureAtlas> atlas = Memo.of(() -> {
            TextureManager textureManager = Minecraft.getInstance().textureManager;
            ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();
            return new ResourceTextureAtlasHolder(textureManager, resourceManager, InventoryMenu.BLOCK_ATLAS, InventoryMenu.BLOCK_ATLAS);
        });
        return TextureAtlasRegion.of(atlas, ResourceLocation.parse(texture));
    }


    public record ButtonAction(
        String name,
        Supplier<ItemStack> item,
        String disabledTexture,
        Runnable onClick,
        Supplier<Boolean> isDisabled
    ){
        public static ButtonAction of(String name, Supplier<ItemStack> texture, String disabledTexture, Runnable onClick, Supplier<Boolean> isDisabled) {
            return new ButtonAction(name, texture, disabledTexture, onClick, isDisabled);
        }
    }

    private static boolean hasEquippedCurio(Item item) {
       return !getCurio(item).isEmpty();
    }

    private static ItemStack getCurio(Item item) {
        var player = Minecraft.getInstance().player;
        if (player == null) return ItemStack.EMPTY;
        return CuriosApi.getCuriosHelper().findFirstCurio(player, item).map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }

    private static ItemStack getCurio(Predicate<ItemStack> predicate) {
        var player = Minecraft.getInstance().player;
        if (player == null) return ItemStack.EMPTY;
        return CuriosApi.getCuriosHelper().findFirstCurio(player, predicate).map(SlotResult::stack).orElse(ItemStack.EMPTY);
    }

    public class CircularModeButton extends ButtonElement<RadialCurioScreen.CircularModeButton> {
        private final ButtonAction action;

        public CircularModeButton(ISpatial spatial, ButtonAction action) {
            super(
                spatial,
                ScreenTextures.COMPASS_TARGET_FRAME_TEXTURES,
                () -> {}
            );
            this.action = action;
            this.setDisabled(action.isDisabled);
        }

        @Override
        public void render(IElementRenderer renderer, PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            if (this.containsMouse(mouseX, mouseY)) {
                RadialCurioScreen.this.hoveredCurio = this.action.name();
            }

            super.render(renderer, poseStack, mouseX, mouseY, partialTick);
            int centerX = this.worldSpatial.x() + this.worldSpatial.width() / 2;
            int centerY = this.worldSpatial.y() + this.worldSpatial.height() / 2;


            poseStack.pushPose();
            int regionSize = 16;

            poseStack.translate(this.x(), this.y(), 0);
            poseStack.translate(this.worldSpatial.width() / 2 - regionSize / 2, this.worldSpatial.height() / 2 - regionSize / 2, 0.0);

            ItemStack stack = this.action.item().get();
            if (!stack.isEmpty()) {
                Minecraft.getInstance().getItemRenderer().renderAndDecorateItem(
                    stack,
                    this.x() + this.worldSpatial.width() / 2 - regionSize / 2,
                    this.y() + this.worldSpatial.height() / 2 - regionSize / 2
                );
            } else {
                ResourceLocation texture = ResourceLocation.parse(this.action.disabledTexture);
                TextureAtlasSprite textureatlassprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
                RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
                blit(poseStack, 0,0, 200, 16,16, textureatlassprite);
            }

            poseStack.popPose();
        }

        @Override
        public boolean onMouseReleased(double mouseX, double mouseY, int buttonIndex) {
            boolean res = super.onMouseReleased(mouseX, mouseY, buttonIndex);
            if (!this.isDisabled() && this.containsMouse(mouseX, mouseY) && buttonIndex == 0) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.0F, 0.6F));
                RadialCurioScreen.this.onClose();
                action.onClick.run();
            }

            return res;
        }

        public List<Component> getTooltip() {
            return List.of(
                new TextComponent(this.action.name).withStyle(ChatFormatting.WHITE)
            );
        }
    }
}