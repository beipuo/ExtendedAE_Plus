package com.extendedae_plus.wireless;

import ae2.api.networking.GridFlags;
import ae2.api.orientation.BlockOrientation;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IManagedGridNode;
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

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

public class RadioTile extends AENetworkedTile {
    private UUID owner;
    private UUID radioId = UUID.randomUUID();
    private long frequency = 1;
    private boolean master;
    private boolean locked;
    private String label = "";
    private int indicator = 5;
    private boolean linked;
    private record Port(RadioTile tile, EnumFacing side) {}
    private final Map<EnumFacing, IManagedGridNode> faceNodes = new EnumMap<>(EnumFacing.class);

    public RadioTile() {
        getMainNode().setFlags(GridFlags.DENSE_CAPACITY).setIdlePowerUsage(PlusConfig.wirelessTransceiverIdlePower);
        for (EnumFacing side : EnumFacing.values()) {
            faceNodes.put(side, GridHelper.createManagedNode(new Port(this, side), (port, node) -> port.tile().saveChanges())
                    .setFlags(GridFlags.DENSE_CAPACITY)
                    .setIdlePowerUsage(0)
                    .setInWorldNode(true)
                    .setTagName("face_" + side.getName())
                    .setExposedOnSides(EnumSet.of(side)));
        }
    }

    public boolean isLabeled() {
        return false;
    }

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(isLabeled() ? Content.LABELED_RADIO : Content.RADIO);
    }

    @Override
    public EnumSet<EnumFacing> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.noneOf(EnumFacing.class);
    }

    static boolean isRadioNode(IGridNode node) {
        return node.getOwner() instanceof RadioTile || node.getOwner() instanceof Port;
    }

    record FaceUsage(int used, int capacity) {}
    record Usage(int channels, int capacity, int devices, int waiting, int wireless, int wired,
                 int receivers, boolean remote, Map<EnumFacing, FaceUsage> faces) {
        static final Usage OFFLINE = new Usage(0, 0, 0, 0, 0, 0, 0, false, Map.of());

        int local() {
            return wireless + wired;
        }
    }

    private Usage usage = Usage.OFFLINE;

    Usage usage() {
        return usage;
    }

    @Override
    public IGridNode getGridNode(EnumFacing side) {
        IManagedGridNode node = side == null ? getMainNode() : faceNodes.get(side);
        return node == null ? null : node.getNode();
    }

    @Override
    public void onReady() {
        super.onReady();
        for (IManagedGridNode node : faceNodes.values()) node.create(getWorld(), getPos());
    }

    @Override
    public void onChunkUnloaded() {
        for (IManagedGridNode node : faceNodes.values()) node.destroy();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        for (IManagedGridNode node : faceNodes.values()) node.destroy();
        super.setRemoved();
    }

    @Override
    public AECableType getCableConnectionType(EnumFacing side) {
        return AECableType.DENSE_SMART;
    }

    @Override
    public void setOwner(EntityPlayer player) {
        getMainNode().setOwningPlayer(player);
        for (var port : faceNodes.values()) port.setOwningPlayer(player);
        owner = player.getUniqueID();
        saveChanges();
    }

    UUID id() { return radioId; }

    String group() {
        return NetworkOwners.group(owner);
    }

    String namespace() {
        return Labels.namespace(world, group());
    }

    boolean accepts(UUID player) {
        return owner == null || owner.equals(player) || NetworkOwners.group(player).equals(group());
    }

    boolean mayConfigure(EntityPlayer player) {
        return accepts(player.getUniqueID())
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

    void setUsage(Usage value) {
        usage = value;
        linked = value.capacity() > 0;
        var node = getGridNode();
        int next = linked && node != null && node.isOnline() ? Math.min(4, value.channels() / 8) : 5;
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
        tag.setUniqueId("radio_id", radioId);
        for (Map.Entry<EnumFacing, IManagedGridNode> entry : faceNodes.entrySet()) {
            NBTTagCompound face = new NBTTagCompound();
            entry.getValue().saveToNBT(face);
            tag.setTag("face_" + entry.getKey().getName(), face);
        }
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
        for (Map.Entry<EnumFacing, IManagedGridNode> entry : faceNodes.entrySet()) {
            if (tag.hasKey("face_" + entry.getKey().getName(), 10))
                entry.getValue().loadFromNBT(tag.getCompoundTag("face_" + entry.getKey().getName()));
        }
        radioId = tag.hasUniqueId("radio_id") ? tag.getUniqueId("radio_id") : UUID.randomUUID();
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
