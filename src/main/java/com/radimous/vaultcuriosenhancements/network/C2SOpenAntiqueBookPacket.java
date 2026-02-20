package com.radimous.vaultcuriosenhancements.network;

import iskallia.vault.init.ModItems;
import iskallia.vault.item.AntiqueStampCollectorBook;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.function.Supplier;

public class C2SOpenAntiqueBookPacket {
    public static void encode(C2SOpenAntiqueBookPacket msg, FriendlyByteBuf packetBuffer) {
    }

    public static C2SOpenAntiqueBookPacket decode(FriendlyByteBuf packetBuffer) {
        return new C2SOpenAntiqueBookPacket();
    }

    public static void handle(C2SOpenAntiqueBookPacket pkt, Supplier<Context> contextSupplier) {
        Context context = contextSupplier.get();
        context.enqueueWork(
            () -> {
                ServerPlayer sender = context.getSender();
                if (sender != null) {
                    CuriosApi.getCuriosHelper().findFirstCurio(sender, ModItems.ANTIQUE_COLLECTOR_BOOK)
                        .ifPresent(antiqueSlot -> AntiqueStampCollectorBook.openBook(sender, -1, antiqueSlot.stack()));
                }
            }
        );
        context.setPacketHandled(true);
    }
}
