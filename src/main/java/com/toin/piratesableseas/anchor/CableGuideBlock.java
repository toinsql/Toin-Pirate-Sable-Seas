package com.toin.piratesableseas.anchor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Full-block housing with a real four-pixel-wide bore between its two ports. */
public class CableGuideBlock extends Block {
    public static final BooleanProperty CONNECTED_FIRST = BooleanProperty.create("connected_first");
    public static final BooleanProperty CONNECTED_SECOND = BooleanProperty.create("connected_second");
    private static final java.util.Map<CableGuideMath.Ports, VoxelShape> SHAPES = new java.util.concurrent.ConcurrentHashMap<>();
    private final boolean elbow;

    public CableGuideBlock(Properties properties, boolean elbow) {
        super(properties);
        this.elbow = elbow;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.AXIS, Direction.Axis.Y)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BlockStateProperties.HALF, Half.TOP)
                .setValue(CONNECTED_FIRST, false).setValue(CONNECTED_SECOND, false));
    }

    public CableGuideMath.Ports ports(BlockState state) {
        Direction first = elbow ? (state.getValue(BlockStateProperties.HALF) == Half.TOP ? Direction.UP : Direction.DOWN)
                : state.getValue(BlockStateProperties.AXIS) == Direction.Axis.Z ? Direction.NORTH
                : Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(BlockStateProperties.AXIS));
        Direction second = elbow ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : first.getOpposite();
        return new CableGuideMath.Ports(face(first), face(second));
    }

    private static CableGuideMath.Face face(Direction direction) { return CableGuideMath.Face.valueOf(direction.name()); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.AXIS, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.HALF, CONNECTED_FIRST, CONNECTED_SECOND);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        CableGuideMath.Ports placement = CableGuideMath.elbowPlacement(face(clicked), face(context.getHorizontalDirection()),
                context.getClickLocation().y - context.getClickedPos().getY());
        Direction horizontal = Direction.valueOf(placement.second().name());
        boolean upper = placement.first() == CableGuideMath.Face.UP;
        BlockState state = defaultBlockState().setValue(BlockStateProperties.AXIS, clicked.getAxis())
                .setValue(BlockStateProperties.HORIZONTAL_FACING, horizontal)
                .setValue(BlockStateProperties.HALF, upper ? Half.TOP : Half.BOTTOM);
        return withConnections(state, context.getLevel(), context.getClickedPos());
    }

    private boolean connected(BlockState state, BlockGetter level, BlockPos pos, CableGuideMath.Face direction) {
        BlockState neighbor = level.getBlockState(pos.offset(direction.x, direction.y, direction.z));
        return neighbor.getBlock() instanceof CableGuideBlock guide
                && CableGuideMath.connects(ports(state), direction, guide.ports(neighbor));
    }

    private BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        var ports = ports(state);
        return state.setValue(CONNECTED_FIRST, connected(state, level, pos, ports.first()))
                .setValue(CONNECTED_SECOND, connected(state, level, pos, ports.second()));
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return withConnections(state, level, pos);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction axis = rotation.rotate(Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(BlockStateProperties.AXIS)));
        BlockState rotated = state.setValue(BlockStateProperties.AXIS, axis.getAxis())
                .setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        Direction oldFirst = Direction.valueOf(ports(state).first().name());
        return face(rotation.rotate(oldFirst)) == ports(rotated).first() ? rotated
                : rotated.setValue(CONNECTED_FIRST, state.getValue(CONNECTED_SECOND)).setValue(CONNECTED_SECOND, state.getValue(CONNECTED_FIRST));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state.setValue(BlockStateProperties.HORIZONTAL_FACING, mirror.mirror(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        Direction oldFirst = Direction.valueOf(ports(state).first().name());
        return face(mirror.mirror(oldFirst)) == ports(mirrored).first() ? mirrored
                : mirrored.setValue(CONNECTED_FIRST, state.getValue(CONNECTED_SECOND)).setValue(CONNECTED_SECOND, state.getValue(CONNECTED_FIRST));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(ports(state), CableGuideBlock::buildShape);
    }

    private static VoxelShape buildShape(CableGuideMath.Ports ports) {
        VoxelShape shape = Shapes.empty();
        int[] edges = {0, 6, 10, 16};
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            if (tunnel(x, y, z, ports.first()) || tunnel(x, y, z, ports.second())) continue;
            shape = Shapes.or(shape, box(edges[x], edges[y], edges[z], edges[x + 1], edges[y + 1], edges[z + 1]));
        }
        return shape.optimize();
    }

    private static boolean tunnel(int x, int y, int z, CableGuideMath.Face face) {
        return x == 1 + face.x && y == 1 + face.y && z == 1 + face.z || x == 1 && y == 1 && z == 1;
    }

    @Override protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        return adjacent.getBlock() instanceof CableGuideBlock guide
                && CableGuideMath.connects(ports(state), face(direction), guide.ports(adjacent));
    }
}
