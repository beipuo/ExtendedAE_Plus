package com.extendedae_plus.matrix;

import ae2.api.networking.GridHelper;
import ae2.api.networking.IGridConnection;
import ae2.api.orientation.BlockOrientation;
import ae2.tile.ServerTickingTile;
import ae2.tile.grid.AENetworkedTile;
import com.extendedae_plus.Content;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

import java.util.EnumSet;
import java.util.Set;

public final class MatrixPort extends AENetworkedTile implements ServerTickingTile {
    private final EnumSet<EnumFacing> exposed = EnumSet.noneOf(EnumFacing.class);
    private MatrixTile controller;
    private IGridConnection connection;
    private long revision = Long.MIN_VALUE;

    @Override
    public ItemStack getItemFromTile() {
        return new ItemStack(Content.MATRIX_PARTS.get(MatrixStructure.Part.WALL));
    }

    @Override
    public Set<EnumFacing> getGridConnectableSides(BlockOrientation orientation) {
        return exposed == null ? EnumSet.noneOf(EnumFacing.class) : exposed;
    }

    @Override
    protected void writeToStream(io.netty.buffer.ByteBuf data) {
        super.writeToStream(data);
        int mask = 0;
        for (EnumFacing side : exposed) mask |= 1 << side.getIndex();
        data.writeByte(mask);
    }

    @Override
    protected boolean readFromStream(io.netty.buffer.ByteBuf data) {
        boolean changed = super.readFromStream(data);
        int mask = data.readUnsignedByte();
        var sides = EnumSet.noneOf(EnumFacing.class);
        for (EnumFacing side : EnumFacing.VALUES) {
            if ((mask & 1 << side.getIndex()) != 0) sides.add(side);
        }
        if (exposed.equals(sides)) return changed;
        exposed.clear();
        exposed.addAll(sides);
        return true;
    }

    @Override
    public ae2.api.util.AECableType getCableConnectionType(EnumFacing side) {
        return exposed.contains(side) ? ae2.api.util.AECableType.COVERED : ae2.api.util.AECableType.NONE;
    }

    @Override
    public void serverTick() {
        var node = getGridNode();
        if (node == null) return;
        long current = MatrixBlock.revision(world);
        if (revision != current || controller == null || controller.isInvalid()) {
            if (controller == null && revision == current && world.getTotalWorldTime() % 20 != 0) return;
            revision = current;
            controller = null;
            for (var tile : world.loadedTileEntityList) {
                if (tile instanceof MatrixTile matrix && matrix.surfaceSides(pos).size() > 0) {
                    controller = matrix;
                    break;
                }
            }
        }
        var sides = controller == null ? EnumSet.noneOf(EnumFacing.class) : controller.surfaceSides(pos);
        var target = sides.isEmpty() ? null : controller.getGridNode();
        if (connection != null && (!node.getConnections().contains(connection) || connection.getOtherSide(node) != target)) {
            if (node.getConnections().contains(connection)) connection.destroy();
            connection = null;
        }
        if (!exposed.equals(sides)) {
            exposed.clear();
            exposed.addAll(sides);
            onGridConnectableSidesChanged();
            markForUpdate();
        }
        if (target != null && connection == null) connection = GridHelper.createConnection(node, target);
    }
}
