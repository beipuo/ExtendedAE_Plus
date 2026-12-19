package com.extendedae_plus.menu;

import ae2.container.implementations.ContainerPatternProvider;
import com.extendedae_plus.ExtendedAEPlus;
import com.extendedae_plus.Content;
import com.extendedae_plus.provider.BatchSettings;
import com.extendedae_plus.upload.UploadPreferences;
import com.extendedae_plus.wireless.ChannelCard;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public final class MenuNetwork {
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(ExtendedAEPlus.ID);

    private MenuNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(MenuNetwork::handleAction, Action.class, 0, Side.SERVER);
        CHANNEL.registerMessage(MenuNetwork::handleSync, Sync.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(MenuNetwork::bindCard, BindCard.class, 2, Side.SERVER);
    }

    public static void send(Container menu, int action, NBTTagCompound data) {
        Action packet = new Action();
        packet.window = menu.windowId;
        packet.action = action;
        packet.data = data;
        CHANNEL.sendToServer(packet);
    }

    static void sync(EntityPlayerMP player, DeviceMenu<?> menu, NBTTagCompound data) {
        Sync packet = new Sync();
        packet.window = menu.windowId;
        packet.data = data;
        CHANNEL.sendTo(packet, player);
    }

    private static IMessage handleAction(Action message, MessageContext context) {
        EntityPlayerMP player = context.getServerHandler().player;
        player.getServerWorld().addScheduledTask(() -> {
            Container open = player.openContainer;
            if (open == null || open.windowId != message.window || player.isSpectator() || !open.canInteractWith(player)) return;
            if (open instanceof DeviceMenu<?> menu) {
                menu.apply(message.action, message.data);
                menu.detectAndSendChanges();
            } else if (message.action == 4 && open instanceof com.extendedae_plus.upload.UploadUndo undo) {
                undo.eaep$undoUpload();
            } else if (open instanceof UploadPreferences.Menu menu) {
                menu.eaep$change(message.action, message.data);
                open.detectAndSendChanges();
            } else if (open instanceof ContainerPatternProvider menu && menu.getPlayer() == player && !menu.getHost().isReadOnly()) {
                var logic = menu.getLogic();
                var old = BatchSettings.get(logic);
                if (message.action == 0) {
                    new BatchSettings(!old.enabled(), old.inputLimit()).apply(logic);
                } else if (message.action == 1 && message.data.hasKey("limit", 3) && message.data.getInteger("limit") >= 0) {
                    new BatchSettings(old.enabled(), message.data.getInteger("limit")).apply(logic);
                }
                menu.detectAndSendChanges();
            }
        });
        return null;
    }

    private static IMessage bindCard(BindCard message, MessageContext context) {
        EntityPlayerMP player = context.getServerHandler().player;
        player.getServerWorld().addScheduledTask(() -> {
            var stack = player.getHeldItemMainhand();
            if (!player.isSpectator() && player.isSneaking() && stack.getItem() == Content.CHANNEL_CARD) {
                ChannelCard.toggleOwner(player, stack);
            }
        });
        return null;
    }

    public static final class BindCard implements IMessage {
        @Override public void fromBytes(ByteBuf buf) {}
        @Override public void toBytes(ByteBuf buf) {}
    }

    private static IMessage handleSync(Sync message, MessageContext context) {
        receive(message);
        return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(Sync message) {
        Minecraft client = Minecraft.getMinecraft();
        client.addScheduledTask(() -> {
            if (client.player != null && client.player.openContainer instanceof DeviceMenu<?> menu
                    && menu.windowId == message.window) {
                menu.setState(message.data);
            }
        });
    }

    public static class Sync implements IMessage {
        int window;
        NBTTagCompound data;

        @Override
        public void fromBytes(ByteBuf buf) {
            window = buf.readInt();
            data = ByteBufUtils.readTag(buf);
            if (data == null) {
                throw new IllegalArgumentException("Missing device data");
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(window);
            ByteBufUtils.writeTag(buf, data);
        }
    }

    public static final class Action extends Sync {
        int action;

        @Override
        public void fromBytes(ByteBuf buf) {
            if (buf.readableBytes() > 16384) {
                throw new IllegalArgumentException("Device action exceeds 16 KiB");
            }
            action = buf.readInt();
            super.fromBytes(buf);
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(action);
            super.toBytes(buf);
        }
    }
}
