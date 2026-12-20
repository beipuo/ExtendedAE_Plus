package com.extendedae_plus.wireless;

import ae2.api.networking.GridFlags;
import ae2.api.networking.IGridConnection;
import ae2.api.networking.pathing.ControllerState;
import ae2.api.orientation.BlockOrientation;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridNode;
import ae2.api.networking.IManagedGridNode;
import ae2.api.util.AECableType;
import ae2.me.GridNode;
import ae2.me.GridConnection;
import ae2.tile.grid.AENetworkedTile;
import ae2.tile.networking.TileController;
import ae2.util.SettingsFrom;
import com.extendedae_plus.Content;
import com.extendedae_plus.PlusConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

import java.util.UUID;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.IdentityHashMap;
import java.util.HashSet;

public class RadioTile extends AENetworkedTile {
    private UUID owner;
    private UUID radioId = UUID.randomUUID();
    private long frequency = 1;
    private boolean master;
    private boolean locked;
    private String label = "";
    private int indicator = 5;
    private boolean linked;
    private IGridConnection uplink;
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

    // Only one port feeds the legacy master/slave network. Never bridge two wired inputs.
    void refreshUplink() {
        var main = getGridNode();
        if (uplink != null && !main.getConnections().contains(uplink)) uplink = null;
        IGridNode chosen = null;
        for (var port : faceNodes.values()) {
            var node = port.getNode();
            if (node == null || node.getConnectedSides().isEmpty()) continue;
            if (chosen == null || (!chosen.isPowered() && node.isPowered())) chosen = node;
            if (uplink != null && uplink.getOtherSide(main) == node && node.isPowered()) return;
        }
        if (uplink != null) {
            if (uplink.getOtherSide(main) == chosen) return;
            uplink.destroy();
            uplink = null;
        }
        if (chosen != null) uplink = GridHelper.createConnection(main, chosen);
    }

    boolean available(IGridNode port) {
        return port == getGridNode() ? uplink == null && port.isPowered()
                : port.isPowered() && !port.getConnectedSides().isEmpty();
    }

    static boolean isRadioNode(IGridNode node) {
        return node.getOwner() instanceof RadioTile || node.getOwner() instanceof Port;
    }

    boolean isInput(IGridNode node) {
        if (node == getGridNode()) return uplink == null;
        return !node.getConnectedSides().isEmpty();
    }

    private static int faceCapacity(IGridNode port, IGridConnection wire) {
        var upstream = wire.getOtherSide(port);
        if (!reachesController(upstream, port)) return 0;
        int capacity = port.getMaxChannels();
        // A controller is a route root, not a transit node.
        if (!(upstream.getOwner() instanceof TileController)) {
            capacity = Math.min(capacity, upstream.getMaxChannels());
        }
        var pathing = port.grid().getPathingService();
        return pathing.getControllerState() == ControllerState.NO_CONTROLLER
                ? Math.min(capacity, pathing.channelMode().getAdHocNetworkChannels()) : capacity;
    }

    private static boolean reachesController(IGridNode start, IGridNode origin) {
        var visited = java.util.Collections.newSetFromMap(new IdentityHashMap<IGridNode, Boolean>());
        IGridNode current = start;
        while (current != null && visited.add(current)) {
            if (current.getOwner() instanceof TileController) return true;
            if (!(current instanceof GridNode node) || node.getControllerRoute() == null) return false;
            var route = node.getControllerRoute();
            if (route == origin) return false;
            current = route;
        }
        return false;
    }

    IGridNode selectPort(Map<IGridNode, Integer> reserved) {
        IGridNode best = null;
        int lowest = Integer.MAX_VALUE;
        for (var face : faceNodes.values()) {
            var port = face.getNode();
            if (port == null || !available(port) || !port.hasGridBooted()) continue;
            var wire = port.getInWorldConnections().get(((Port) port.getOwner()).side());
            if (wire == null) continue;
            int capacity = faceCapacity(port, wire);
            int load = wire.getUsedChannels() + reserved.getOrDefault(port, 0);
            if (load < capacity && load < lowest) {
                best = port;
                lowest = load;
            }
        }
        var main = getGridNode();
        if (best == null && available(main) && main.hasGridBooted()
                && main.getUsedChannels() + reserved.getOrDefault(main, 0) < main.getMaxChannels()) return main;
        return best;
    }

    record FaceUsage(int used, int capacity) {}
    record Usage(int channels, int capacity, int devices, int waiting, int raw, int required, Map<EnumFacing, FaceUsage> faces) {}
    private Usage usage = new Usage(0, 0, 0, 0, 0, 0, Map.of());

    Usage usage() {
        return usage;
    }

    // Reserve spare capacity once along each shared upstream path. Independent controller
    // faces terminate at the controller and do not share its transit limit of zero.
    private static int spare(IGridNode port, int free, Map<Object, Integer> allocated) {
        if (free <= 0 || !port.isPowered() || !port.hasGridBooted()) return 0;
        var pathing = port.grid().getPathingService();
        if (pathing.getControllerState() == ControllerState.NO_CONTROLLER) {
            int remaining = pathing.channelMode().getAdHocNetworkChannels() - pathing.getUsedChannels();
            int extra = Math.max(0, Math.min(free, remaining - allocated.getOrDefault(pathing, 0)));
            allocated.merge(pathing, extra, Integer::sum);
            return extra;
        }
        if (pathing.getControllerState() != ControllerState.CONTROLLER_ONLINE) return 0;
        var route = new HashSet<IGridNode>();
        IGridNode current = port;
        while (!(current.getOwner() instanceof TileController)) {
            if (!(current instanceof GridNode node) || current.getConnections().isEmpty()
                    || !(node.getControllerRoute() instanceof GridConnection edge)
                    || edge.getControllerRoute() == current || !route.add(current)) return 0;
            free = Math.min(free, current.getMaxChannels() - current.getUsedChannels()
                    - allocated.getOrDefault(current, 0));
            if (free <= 0) return 0;
            current = edge.getControllerRoute();
        }
        for (var hop : route) allocated.merge(hop, free, Integer::sum);
        return free;
    }

    Usage probeUsage() {
        updateUsage(usage.waiting());
        return usage;
    }

    void updateUsage(int waiting) {
        int devices = 0, raw = 0, required = 0;
        var faces = new EnumMap<EnumFacing, FaceUsage>(EnumFacing.class);
        var allocated = new IdentityHashMap<Object, Integer>();
        int used = 0;
        long capacity = 0;
        boolean infinite = false;
        for (var entry : faceNodes.entrySet()) {
            var port = entry.getValue().getNode();
            if (port == null) continue;
            var wire = port.getInWorldConnections().get(entry.getKey());
            var traffic = AutoLinks.traffic(this, port);
            devices += traffic.devices();
            raw += traffic.raw();
            required += traffic.required();
            int load = traffic.used();
            if (wire == null) {
                used += load;
                continue;
            }
            int limit = faceCapacity(port, wire);
            if (port.grid().getPathingService().getControllerState() == ControllerState.CONTROLLER_ONLINE) {
                load = wire.getUsedChannels();
            }
            faces.put(entry.getKey(), new FaceUsage(load, limit));
            used += load;
            if (limit == Integer.MAX_VALUE) infinite = true;
            else capacity += load + spare(port, limit - load, allocated);
        }
        var main = getGridNode();
        if (main != null) {
            var traffic = AutoLinks.traffic(this, main);
            devices += traffic.devices();
            raw += traffic.raw();
            required += traffic.required();
            if (uplink == null && main.isPowered()) {
                int load = traffic.used();
                used += load;
                int limit = main.getMaxChannels();
                if (limit == Integer.MAX_VALUE) infinite = true;
                else capacity += load + spare(main, limit - load, allocated);
            }
        }
        usage = new Usage(used, infinite ? Integer.MAX_VALUE : (int) Math.min(capacity, Integer.MAX_VALUE),
                devices, waiting, raw, required, faces);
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
        uplink = null;
        for (IManagedGridNode node : faceNodes.values()) node.destroy();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        uplink = null;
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

    void setLinkState(boolean value) {
        linked = value;
        var node = getGridNode();
        int next = node != null && node.isActive() ? Math.min(4, usage().channels() / 8) : 5;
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
