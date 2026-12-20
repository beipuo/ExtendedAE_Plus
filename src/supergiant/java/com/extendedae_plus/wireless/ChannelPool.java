package com.extendedae_plus.wireless;

import ae2.api.networking.GridFlags;
import ae2.api.networking.GridHelper;
import ae2.api.networking.IGrid;
import ae2.api.networking.IGridConnection;
import ae2.api.networking.IGridMultiblock;
import ae2.api.networking.IGridNode;
import ae2.api.networking.pathing.ControllerState;
import ae2.tile.networking.TileController;
import net.minecraft.util.EnumFacing;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One controller face per route. Never join the inputs behind one dense node:
 * AE picks a single parent per node, so such a trunk would discard the other faces.
 * Only the connections survive a refresh. Capacity and membership are rebuilt.
 */
final class ChannelPool {
    private static final Map<IGridNode, Link> LINKS = new IdentityHashMap<>();
    private static final Map<IGridNode, RadioTile> CONNECTED = new IdentityHashMap<>();

    private record Link(IGridNode input, IGridConnection edge) {}
    private final RadioTile source;
    private final List<Input> inputs = new ArrayList<>();
    private final List<Branch> branches = new ArrayList<>();
    private int receivers;
    private int waiting;

    private static final class Input {
        final EnumFacing side;
        final IGridNode port;
        final IGridConnection wire;
        final int capacity;
        int reserved;

        Input(EnumFacing side, IGridNode port, IGridConnection wire) {
            this.side = side;
            this.port = port;
            this.wire = wire;
            this.capacity = port.getMaxChannels();
        }
    }

    private ChannelPool(RadioTile source) {
        this.source = source;
    }

    static void clear() {
        LINKS.clear();
        CONNECTED.clear();
    }

    static RadioTile connectedRadio(IGridNode node) {
        return CONNECTED.get(node);
    }

    private static IGridConnection wire(IGridNode port, EnumFacing side) {
        return port == null ? null : port.getInWorldConnections().get(side);
    }

    static boolean touchesController(RadioTile tile) {
        for (var side : EnumFacing.values()) {
            var port = tile.getGridNode(side);
            var edge = wire(port, side);
            if (edge != null && edge.getOtherSide(port).getOwner() instanceof TileController) return true;
        }
        return false;
    }

    static ChannelPool discover(RadioTile tile) {
        // A newly placed controller may still be booting, or belong to a separate
        // grid. Neither should invalidate the other five physical inputs.
        var groups = new IdentityHashMap<IGrid, ChannelPool>();
        var previous = LINKS.get(tile.getGridNode());
        ChannelPool active = null;
        ChannelPool largest = null;
        for (var side : EnumFacing.values()) {
            var port = tile.getGridNode(side);
            var edge = wire(port, side);
            if (edge == null || !(edge.getOtherSide(port).getOwner() instanceof TileController)) continue;
            if (!port.isPowered()) continue;
            var grid = port.grid();
            if (grid.getPathingService().getControllerState() != ControllerState.CONTROLLER_ONLINE) continue;

            var pool = groups.computeIfAbsent(grid, ignored -> new ChannelPool(tile));
            var input = new Input(side, port, edge);
            if (previous != null && previous.input == port) {
                // Keep the main node on its existing face when a lower-ordinal
                // face appears. Moving it would reboot every attached receiver.
                pool.inputs.addFirst(input);
            } else {
                pool.inputs.add(input);
            }
            if (previous != null && tile.getGridNode().grid() == grid) active = pool;
            if (largest == null || pool.inputs.size() > largest.inputs.size()) largest = pool;
        }
        // Never split a receiver's devices between unrelated ME networks.
        return active != null ? active : largest;
    }

    private record Branch(RadioTile radio, IGridNode root, boolean wired, int demand,
                          List<IGridNode> consumers) {}

    private static final class Load {
        int wired;
        int wireless;
        int devices;
        int waiting;
    }

    static void refresh(List<RadioTile> radios, Map<RadioTile, ChannelPool> pools,
                        Map<UUID, RadioTile> targets) {
        var bindings = AutoLinks.collect(targets);
        var loads = new IdentityHashMap<RadioTile, Load>();
        var planned = new LinkedHashMap<IGridNode, IGridNode>();
        var pending = Collections.newSetFromMap(new IdentityHashMap<IGridNode, Boolean>());
        var visited = Collections.newSetFromMap(new IdentityHashMap<IGridNode, Boolean>());
        Set<IGridConnection> managed = Collections.newSetFromMap(new IdentityHashMap<>());
        LINKS.values().forEach(link -> managed.add(link.edge));
        // Inspect wired components first so their output port is a known entry point.
        // A radio's main node is only a powered endpoint, never a transit hop.
        radios.sort(Comparator.comparing(RadioTile::id));
        for (var radio : radios) {
            loads.put(radio, new Load());
            var pool = pools.get(radio);
            if (pool == null) continue;
            if (pool.source != radio) pool.receivers++;
            planned.put(radio.getGridNode(), pool.inputs.getFirst().port);
            for (var side : EnumFacing.values()) {
                var port = radio.getGridNode(side);
                var edge = wire(port, side);
                if (edge == null || edge.getOtherSide(port).getOwner() instanceof TileController) continue;
                pool.collect(radio, port, true, bindings, pools, visited, managed);
            }
        }
        bindings.forEach((node, target) -> {
            var pool = pools.get(target.radio());
            if (target.allowed() && pool != null) {
                pool.collect(target.radio(), node, false, bindings, pools, visited, managed);
            }
        });
        for (var radio : radios) {
            var pool = pools.get(radio);
            if (pool != null && pool.source == radio) pool.allocate(planned);
        }
        reconcile(planned);
        CONNECTED.clear();

        for (var radio : radios) {
            var pool = pools.get(radio);
            if (pool != null && pool.source == radio) pool.measure(loads, pending);
        }
        bindings.forEach((node, target) -> {
            if (!node.isOnline() && pending.add(node)) loads.get(target.radio()).waiting++;
        });
        pools.forEach((radio, pool) -> pool.waiting += loads.get(radio).waiting);
        for (var radio : radios) {
            var pool = pools.get(radio);
            var load = loads.get(radio);
            if (pool == null) {
                radio.setUsage(new RadioTile.Usage(0, 0, 0, load.waiting, 0, 0, 0, false, Map.of()));
            } else {
                pool.publish(radio, load);
            }
        }
    }

    // Treat our old links as cut while inspecting the physical graph. This permits
    // retuning without traversing the upstream ME grid or counting a loop twice.
    private void collect(RadioTile radio, IGridNode root, boolean wired,
                         Map<IGridNode, AutoLinks.Target> bindings, Map<RadioTile, ChannelPool> pools,
                         Set<IGridNode> visited, Set<IGridConnection> managed) {
        if (visited.contains(root)) return;
        var connections = root.getConnections();
        if (!wired && (connections.isEmpty() || (connections.size() == 1 && managed.contains(connections.getFirst())))) {
            visited.add(root);
            boolean consumes = root.hasFlag(GridFlags.REQUIRE_CHANNEL);
            branches.add(new Branch(radio, root, false, consumes ? 1 : 0,
                    consumes ? List.of(root) : List.of()));
            return;
        }
        // A grid with its own controller must not be adopted through an
        // incidental cable or a card. Existing wireless branches are already
        // members of the source grid, so check their topology below.
        if (!LINKS.containsKey(root) && root.grid().getPathingService().getControllerState()
                != ControllerState.NO_CONTROLLER) return;
        visited.add(root);
        var queue = new ArrayDeque<IGridNode>();
        var members = new ArrayList<IGridNode>();
        var consumers = new ArrayList<IGridNode>();
        var grouped = Collections.newSetFromMap(new IdentityHashMap<IGridNode, Boolean>());
        queue.add(root);
        int limit = root.getMaxChannels();
        boolean isolated = true;

        while (!queue.isEmpty()) {
            var node = queue.removeFirst();
            if (node.getOwner() instanceof TileController || (node != root && RadioTile.isRadioNode(node))) {
                // Finish marking this whole component so a second bound node
                // cannot reconnect the other half of a rejected loop.
                isolated = false;
                continue;
            }
            var target = bindings.get(node);
            if (target != null && target.allowed() && pools.get(target.radio()) == this) members.add(node);
            if (node.hasFlag(GridFlags.REQUIRE_CHANNEL) && !grouped.contains(node)) {
                consumers.add(node);
                if (node.hasFlag(GridFlags.MULTIBLOCK)) {
                    var multi = node.getService(IGridMultiblock.class);
                    if (multi != null) multi.getMultiblockNodes().forEachRemaining(grouped::add);
                }
            }
            for (var edge : node.getConnections()) {
                if (managed.contains(edge)) continue;
                var other = edge.getOtherSide(node);
                if (wired && node == root) limit = other.getMaxChannels();
                if (visited.add(other)) queue.addLast(other);
            }
        }

        if (!isolated) return;
        // Visited deduplicates the physical scan, not the wireless uplinks.
        // Give every eligible card its own route. Count downstream demand once
        // at the nearest entry, leaving actual channel assignment to AE2.
        if (members.size() == (wired ? 0 : 1)) {
            addBranch(radio, root, wired, limit, consumers);
            return;
        }

        var entries = new LinkedHashMap<IGridNode, List<IGridNode>>();
        if (wired) entries.put(root, new ArrayList<>());
        for (var member : members) entries.put(member, new ArrayList<>());
        var nearest = new IdentityHashMap<IGridNode, IGridNode>();
        for (var entry : entries.keySet()) {
            nearest.put(entry, entry);
            queue.addLast(entry);
        }
        while (!queue.isEmpty()) {
            var node = queue.removeFirst();
            for (var edge : node.getConnections()) {
                if (managed.contains(edge)) continue;
                var other = edge.getOtherSide(node);
                if (nearest.putIfAbsent(other, nearest.get(node)) == null) queue.addLast(other);
            }
        }
        for (var consumer : consumers) entries.get(nearest.get(consumer)).add(consumer);
        if (wired) addBranch(radio, root, true, limit, entries.get(root));
        for (var member : members) {
            addBranch(bindings.get(member).radio(), member, false, member.getMaxChannels(), entries.get(member));
        }
    }

    private void addBranch(RadioTile radio, IGridNode root, boolean wired, int limit, List<IGridNode> consumers) {
        int demand = limit > 0 ? Math.min(limit, consumers.size()) : consumers.size();
        branches.add(new Branch(radio, root, wired, demand, consumers));
    }

    private void allocate(Map<IGridNode, IGridNode> planned) {
        // Pack large cable branches first. Keep existing routes whenever they fit
        // so an unrelated block placement does not reboot all the other devices.
        branches.sort(Comparator.comparingInt(Branch::demand).reversed()
                .thenComparing(branch -> !LINKS.containsKey(branch.root)));
        for (var branch : branches) {
            var old = LINKS.get(branch.root);
            Input best = null;
            for (var input : inputs) {
                if (input.capacity - input.reserved < branch.demand) continue;
                if (old != null && old.input == input.port) {
                    best = input;
                    break;
                }
                if (best == null || input.reserved < best.reserved) best = input;
            }
            // A cable tree cannot be split across two AE parents. Give the
            // remaining capacity to a partial branch and let AE queue its
            // excess consumers. A single consumer still waits at a full pool.
            if (best == null && (branch.wired || branch.consumers.size() > 1)) {
                for (var input : inputs) {
                    if (best == null || input.reserved < best.reserved) best = input;
                }
            }
            if (best == null) continue;
            best.reserved += Math.min(branch.demand, best.capacity - best.reserved);
            planned.put(branch.root, best.port);
        }
    }

    private static void reconcile(Map<IGridNode, IGridNode> planned) {
        var stale = new ArrayList<IGridConnection>();
        LINKS.entrySet().removeIf(entry -> {
            var root = entry.getKey();
            var link = entry.getValue();
            if (!root.getConnections().contains(link.edge)) return true;
            if (planned.get(root) == link.input) return false;
            stale.add(link.edge);
            return true;
        });
        stale.forEach(IGridConnection::destroy);
        // Grid callbacks can transfer bindings synchronously. Never iterate
        // the live registry here, and wait for a split before reconnecting.
        planned.forEach((root, input) -> {
            if (LINKS.containsKey(root)) return;
            // The first uplink merges the whole component. Same-grid siblings
            // still need their own edge, otherwise the first machine caps all at 8.
            if (root.grid() != input.grid() && root.grid().getPathingService().getControllerState()
                    != ControllerState.NO_CONTROLLER) return;
            if (root.getConnections().stream().anyMatch(edge -> edge.getOtherSide(root) == input)) return;
            LINKS.put(root, new Link(input, GridHelper.createConnection(root, input)));
        });
    }

    private void measure(Map<RadioTile, Load> loads, Set<IGridNode> pending) {
        for (var branch : branches) {
            var link = LINKS.get(branch.root);
            var load = loads.get(branch.radio);
            for (var consumer : branch.consumers) {
                if (!consumer.isOnline() && pending.add(consumer)) load.waiting++;
            }
            if (link == null) continue;
            if (branch.wired) {
                load.wired += link.edge.getUsedChannels();
            } else {
                load.wireless += link.edge.getUsedChannels();
                if (branch.root.isOnline()) {
                    CONNECTED.put(branch.root, branch.radio);
                    load.devices++;
                }
            }
        }
    }

    private void publish(RadioTile radio, Load load) {
        var faces = new EnumMap<EnumFacing, RadioTile.FaceUsage>(EnumFacing.class);
        long capacity = 0;
        int used = 0;
        for (var input : inputs) {
            int channels = input.wire.getUsedChannels();
            used += channels;
            capacity += input.capacity;
            faces.put(input.side, new RadioTile.FaceUsage(channels, input.capacity));
        }
        radio.setUsage(new RadioTile.Usage(used, (int) Math.min(capacity, Integer.MAX_VALUE),
                load.devices, source == radio ? waiting : load.waiting, load.wireless, load.wired,
                receivers, source != radio, Map.copyOf(faces)));
    }
}
