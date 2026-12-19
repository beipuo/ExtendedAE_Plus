package com.extendedae_plus.wireless;

import ae2.api.networking.GridFlags;
import ae2.api.util.AECableType;
import ae2.tile.grid.AENetworkedTile;
import ae2.util.SettingsFrom;
import com.extendedae_plus.Content;
import com.extendedae_plus.PlusConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

import java.util.UUID;

public class RadioTile extends AENetworkedTile {
    private UUID owner;
    private long frequency = 1;
    private boolean master;
    private boolean locked;
    private String label = "";
    private int indicator = 5;
    private boolean linked;

    public RadioTile() {
        getMainNode().setFlags(GridFlags.DENSE_CAPACITY).setIdlePowerUsage(PlusConfig.wirelessTransceiverIdlePower);
    }

    public boolean isLabeled() {
        return false;
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(isLabeled() ? Content.LABELED_RADIO : Content.RADIO);
    }

    @Override
    public AECableType getCableConnectionType(EnumFacing side) {
        return AECableType.DENSE_SMART;
    }

    @Override
    public void setOwner(EntityPlayer player) {
        getMainNode().setOwningPlayer(player);
        owner = player.getUniqueID();
        saveChanges();
    }

    String group() {
        return NetworkOwners.group(owner);
    }

    String namespace() {
        return Labels.namespace(world, group());
    }

    boolean mayConfigure(EntityPlayer player) {
        return owner == null || player.getUniqueID().equals(owner) || NetworkOwners.group(player.getUniqueID()).equals(group())
                || player.canUseCommand(2, "extendedae_plus");
    }

    long frequency() {
        return frequency;
    }

    boolean master() {
        return master;
    }

    String label() {
        return label;
    }

    boolean locked() {
        return locked;
    }

    boolean linked() {
        return linked;
    }

    int indicator() {
        return indicator;
    }

    void setLinkState(boolean value) {
        linked = value;
        var node = getGridNode();
        int next = node != null && node.isActive() ? Math.min(4, node.getUsedChannels() / 8) : 5;
        if (isLabeled()) {
            next = linked && next != 5 ? 0 : 5;
        }
        if (indicator != next) {
            indicator = next;
            markForUpdate();
        }
    }

    void tune(long value, boolean primary) {
        if (!locked && !isLabeled()) {
            frequency = Math.max(0, value);
            master = primary;
            changed();
        }
    }

    void lock(boolean value) {
        locked = value;
        saveChanges();
    }

    void setLabel(String name, long number) {
        label = name;
        frequency = number;
        changed();
    }

    private void changed() {
        WirelessService.requestRefresh();
        saveChanges();
    }

    @Override
    public void saveAdditional(NBTTagCompound tag) {
        super.saveAdditional(tag);
        if (owner != null) {
            tag.setUniqueId("owner", owner);
        }
        tag.setBoolean("locked", locked);
        writeSettings(tag);
    }

    private void writeSettings(NBTTagCompound tag) {
        tag.setBoolean("master", master);
        tag.setLong("frequency", frequency);
        tag.setString("label", label);
    }

    @Override
    public void loadTag(NBTTagCompound tag) {
        super.loadTag(tag);
        owner = tag.hasUniqueId("owner") ? tag.getUniqueId("owner") : null;
        locked = tag.getBoolean("locked");
        master = tag.getBoolean("master");
        frequency = Math.max(0, tag.getLong("frequency"));
        label = tag.getString("label");
    }

    @Override
    public void exportSettings(SettingsFrom mode, NBTTagCompound tag) {
        super.exportSettings(mode, tag);
        writeSettings(tag);
    }

    @Override
    public void importSettings(SettingsFrom mode, NBTTagCompound tag, EntityPlayer player) {
        super.importSettings(mode, tag, player);
        if (!tag.hasKey("frequency") || world == null || world.isRemote || locked || player == null || !mayConfigure(player)) {
            return;
        }
        if (isLabeled()) {
            String key = tag.getString("label");
            setLabel(key, Labels.get(world).create(namespace(), key));
        } else {
            tune(tag.getLong("frequency"), tag.getBoolean("master"));
        }
    }

    @Override
    protected void writeToStream(ByteBuf data) {
        super.writeToStream(data);
        data.writeByte(indicator);
    }

    @Override
    protected boolean readFromStream(ByteBuf data) {
        boolean changed = super.readFromStream(data);
        int previous = indicator;
        indicator = data.readUnsignedByte();
        return changed || indicator != previous;
    }
}
