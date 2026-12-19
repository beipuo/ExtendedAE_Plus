package com.extendedae_plus.matrix;

import ae2.util.Platform;
import com.extendedae_plus.ExtendedAEPlus;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import ae2.api.networking.GridHelper;
import net.minecraft.world.World;
import net.minecraft.world.IBlockAccess;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = ExtendedAEPlus.ID)
public final class MatrixBlock extends Block {
    private static final PropertyBool CONTROLLER = PropertyBool.create("controller");
    public static final PropertyBool PORT = PropertyBool.create("port");
    private static final PropertyEnum<FrameShape> SHAPE = PropertyEnum.create("shape", FrameShape.class);
    private static final WeakHashMap<World, Long> REVISIONS = new WeakHashMap<>();
    private final MatrixStructure.Part part;

    public MatrixBlock(MatrixStructure.Part part) {
        super(part == MatrixStructure.Part.GLASS ? Material.GLASS : Material.IRON);
        this.part = part;
        setDefaultState(blockState.getBaseState().withProperty(CONTROLLER, false).withProperty(PORT, false).withProperty(SHAPE, FrameShape.BLOCK));
        setHardness(3);
        setResistance(11);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, CONTROLLER, PORT, SHAPE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(CONTROLLER, (meta & 1) != 0).withProperty(PORT, (meta & 2) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return (state.getValue(CONTROLLER) ? 1 : 0) | (state.getValue(PORT) ? 2 : 0);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (part != MatrixStructure.Part.FRAME) return state;
        int connections = 0;
        FrameShape shape = FrameShape.BLOCK;
        for (EnumFacing face : EnumFacing.VALUES) {
            if (world.getBlockState(pos.offset(face)).getBlock() == this) {
                connections |= 1 << face.getIndex();
            }
        }
        for (EnumFacing face : List.of(EnumFacing.EAST, EnumFacing.UP, EnumFacing.SOUTH)) {
            if (connections == ((1 << face.getIndex()) | (1 << face.getOpposite().getIndex()))) {
                shape = FrameShape.valueOf(face.getAxis().name());
            }
        }
        return state.withProperty(SHAPE, shape);
    }

    private enum FrameShape implements IStringSerializable {
        BLOCK, X, Y, Z;

        @Override
        public String getName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return state.getValue(PORT) || isControllerSurface() && state.getValue(CONTROLLER);
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        if (state.getValue(CONTROLLER)) return new MatrixTile();
        return state.getValue(PORT) ? new MatrixPort() : null;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block neighbor, BlockPos from) {
        super.neighborChanged(state, world, pos, neighbor, from);
        if (world.isRemote || hasTileEntity(state) || !world.isBlockLoaded(from)) return;
        if (GridHelper.getNodeHost(world, from) != null) {
            world.setBlockState(pos, state.withProperty(PORT, true), 3);
        }
    }

    private boolean isControllerSurface() {
        return part == MatrixStructure.Part.WALL || part == MatrixStructure.Part.GLASS;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return part != MatrixStructure.Part.GLASS;
    }

    @Override
    public BlockRenderLayer getRenderLayer() {
        return part == MatrixStructure.Part.GLASS ? BlockRenderLayer.TRANSLUCENT : BlockRenderLayer.SOLID;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        changed(world);
    }

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        if (!world.isRemote && placer instanceof EntityPlayer player) tryForm(world, pos, player, stack, false);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        changed(world);
        if (!world.isRemote && hasTileEntity(state) && world.getTileEntity(pos) instanceof MatrixTile tile) {
            var drops = new ArrayList<ItemStack>();
            tile.addAdditionalDrops(drops);
            tile.clearContent();
            Platform.spawnDrops(world, pos, drops);
        }
        super.breakBlock(world, pos, state);
        world.removeTileEntity(pos);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing face, float x, float y, float z) {
        if (player.isSneaking() || player.isSpectator()
                || player.getHeldItem(hand).getItem() instanceof ae2.api.parts.IPartItem<?>) return false;
        if (!world.isRemote) {
            MatrixTile controller = tryForm(world, pos, player, player.getHeldItem(hand), true);
            if (controller != null) controller.openTerminalPatternContainerGui(player);
        }
        return true;
    }

    private static MatrixTile tryForm(World world, BlockPos start, EntityPlayer player, ItemStack stack,
                                     boolean allowUltimateSearch) {
        if (world.getTileEntity(start) instanceof MatrixTile tile) return tile;
        MatrixStructure ultimate = allowUltimateSearch ? UltimateBlueprint.get().findFromMember(world, start)
                : UltimateBlueprint.get().findAtUploadCore(world, start);
        MatrixStructure structure = ultimate == null ? MatrixStructure.find(world, start) : ultimate;
        return structure == null ? null : form(world, structure, start, ultimate != null, player, stack);
    }

    static MatrixTile form(World world, MatrixStructure structure, BlockPos preferred, boolean ultimate,
                           EntityPlayer player, ItemStack stack) {
        MatrixTile existing = findController(world, structure, null);
        if (existing != null) return existing;
        BlockPos controller = canActivate(world, preferred, player, stack) ? preferred : null;
        for (BlockPos member : BlockPos.getAllInBoxMutable(structure.min(), structure.max())) {
            if (!canActivate(world, member, player, stack)) continue;
            boolean wired = java.util.Arrays.stream(EnumFacing.VALUES).anyMatch(face -> {
                BlockPos adjacent = member.offset(face);
                return !MatrixStructure.inside(adjacent, structure.min(), structure.max())
                        && world.isBlockLoaded(adjacent)
                        && GridHelper.getExposedNode(world, adjacent, face.getOpposite()) != null;
            });
            if (wired) {
                controller = member.toImmutable();
                break;
            }
        }
        if (controller == null) {
            for (BlockPos pos : BlockPos.getAllInBoxMutable(structure.min(), structure.max())) {
                if (canActivate(world, pos, player, stack)) {
                    controller = pos.toImmutable();
                    break;
                }
            }
        }
        if (controller == null) return null;
        var original = world.getBlockState(controller);
        if (original.getValue(PORT)) world.removeTileEntity(controller);
        if (!world.setBlockState(controller, original.withProperty(PORT, false).withProperty(CONTROLLER, true), 3)) return null;
        if (!(world.getTileEntity(controller) instanceof MatrixTile tile)) {
            world.setBlockState(controller, original, 3);
            return null;
        }
        changed(world);
        tile.form(structure, ultimate);
        return tile;
    }

    private static boolean canActivate(World world, BlockPos pos, EntityPlayer player, ItemStack stack) {
        return world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() instanceof MatrixBlock block
                && block.isControllerSurface() && world.isBlockModifiable(player, pos)
                && player.canPlayerEdit(pos, EnumFacing.UP, stack);
    }

    static void enableExistingPorts(MatrixTile controller, MatrixStructure structure) {
        World world = controller.getWorld();
        for (BlockPos pos : BlockPos.getAllInBoxMutable(structure.min(), structure.max())) {
            var sides = controller.surfaceSides(pos);
            if (sides.isEmpty()) continue;
            var state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof MatrixBlock block) || block.hasTileEntity(state)) continue;
            for (EnumFacing side : sides) {
                BlockPos neighbor = pos.offset(side);
                if (world.isBlockLoaded(neighbor) && GridHelper.getNodeHost(world, neighbor) != null) {
                    world.setBlockState(pos.toImmutable(), state.withProperty(PORT, true), 3);
                    break;
                }
            }
        }
    }

    static MatrixTile findController(World world, MatrixStructure structure, BlockPos except) {
        for (var pos : BlockPos.getAllInBoxMutable(structure.min(), structure.max())) {
            if (pos.equals(except) || !world.isBlockLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (state.getBlock() instanceof MatrixBlock && state.getValue(CONTROLLER)
                    && world.getTileEntity(pos) instanceof MatrixTile tile) return tile;
        }
        return null;
    }

    static long revision(World world) {
        return REVISIONS.getOrDefault(world, 0L);
    }

    private static void changed(World world) {
        if (!world.isRemote) REVISIONS.merge(world, 1L, Long::sum);
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        changed(event.getWorld());
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        changed(event.getWorld());
    }
}
