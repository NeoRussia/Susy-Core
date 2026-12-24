package supersymmetry.common.blocks;

import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import gregtech.api.items.toolitem.ToolClasses;
import gregtech.api.items.toolitem.ToolHelper;
import gregtech.client.utils.BloomEffectUtil;
import supersymmetry.common.tileentities.TileEntityLamp;

/**
 * a click rotates the horizontal facing one 90-degree step. The visible on/off state and the emitted
 * light are actual-state values, so no metadata is
 * spent on flicker phases. All animation and audio run client-side from the one-time synchronised
 * start time; the server only reacts to redstone changes.
 */
 
public class BlockLampTrofferSquare extends Block {

    public static final PropertyDirection FACING = BlockHorizontal.FACING;
    public static final PropertyBool LIT = PropertyBool.create("lit");

    private final EnumDyeColor dyeColor;
    private final boolean blacklight;
    private final int maxLight;

    public BlockLampTrofferSquare(EnumDyeColor dyeColor) {
        super(Material.REDSTONE_LIGHT);
        this.dyeColor = dyeColor;
        this.blacklight = dyeColor == EnumDyeColor.BLACK;
        this.maxLight = blacklight ? 8 : 15;
        setTranslationKey("lamp_troffer_square_" + dyeColor.getName());
        setHardness(0.3F);
        setResistance(8.0F);
        setSoundType(SoundType.GLASS);
        setCreativeTab(CreativeTabs.DECORATIONS);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(LIT, false));
        setHarvestLevel("wrench", 1);
    }

    public EnumDyeColor getDyeColor() {
        return dyeColor;
    }

    public boolean isBlacklight() {
        return blacklight;
    }

    public int getMaxLight() {
        return maxLight;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, LIT);
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex();
    }

    @Override
    public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
                                            float hitZ, int meta, EntityLivingBase placer) {
        EnumFacing placementFacing = placer == null ? EnumFacing.NORTH :
                placer.getHorizontalFacing().getOpposite();
        return getDefaultState().withProperty(FACING, placementFacing);
    }

    /** GT spray-can hook */
	
    @Override
    public boolean recolorBlock(World world, BlockPos pos, EnumFacing side, EnumDyeColor color) {
        BlockLampTrofferSquare target = SusyLamps.TROFFER_SQUARE.get(color);
        if (target == null || target == this) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        world.setBlockState(pos, target.getDefaultState()
                .withProperty(FACING, state.getValue(FACING))
                .withProperty(LIT, state.getValue(LIT)), 3);
        return true;
    }

    /** GT-style hard-hammer sound muffling */
	
    @Override
    public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = playerIn.getHeldItem(hand);
        if (held.isEmpty()) {
            return false;
        }
        Set<String> toolClasses = held.getItem().getToolClasses(held);
        if (!toolClasses.contains(ToolClasses.HARD_HAMMER)) {
            return false;
        }
        TileEntity te = worldIn.getTileEntity(pos);
        if (!(te instanceof TileEntityLamp)) {
            return false;
        }
        TileEntityLamp lamp = (TileEntityLamp) te;
        if (!worldIn.isRemote) {
            lamp.toggleMuffled(worldIn, pos);
            playerIn.sendStatusMessage(new TextComponentTranslation(lamp.isMuffled() ?
                    "gregtech.machine.muffle.on" : "gregtech.machine.muffle.off"), true);
        }
        ToolHelper.damageItem(held, playerIn);
        ToolHelper.playToolSound(held, playerIn);
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        tooltip.add(I18n.format("gregtech.tool_action.wrench.set_facing"));
        tooltip.add(I18n.format("gregtech.tool_action.hammer"));
    }

    @Override
    public String getHarvestTool(IBlockState state) {
        return "wrench";
    }

    @Override
    public int getHarvestLevel(IBlockState state) {
        return 1;
    }

    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        if (player.isCreative()) {
            return true;
        }
        ItemStack held = player.getHeldItemMainhand();
        if (held.isEmpty()) {
            return false;
        }
        return held.getItem().getHarvestLevel(held, "wrench", player, world.getBlockState(pos)) >= 1;
    }

    @Override
    public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player, World worldIn,
                                                BlockPos pos) {
        float hardness = getBlockHardness(state, worldIn, pos);
        if (hardness < 0.0F) {
            return 0.0F;
        }
        float speed = player.getDigSpeed(state, pos);
        return canHarvestBlock(worldIn, pos, player) ? speed / hardness / 30.0F : speed / hardness / 100.0F;
    }

    @Override
    @SuppressWarnings("deprecation")
    public IBlockState getActualState(IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        boolean lit = te instanceof TileEntityLamp && ((TileEntityLamp) te).isLit(world);
        return state.withProperty(LIT, lit);
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state, @NotNull IBlockAccess world, @NotNull BlockPos pos) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityLamp) {
            return Math.min(maxLight, ((TileEntityLamp) te).getLightLevel(world));
        }
        return 0;
    }

    @Override
    public int getLightValue(IBlockState state) {
        return 0;
    }

    @Override
    public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
        return layer == BlockRenderLayer.SOLID || layer == BloomEffectUtil.getEffectiveBloomLayer();
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(@NotNull World world, @NotNull IBlockState state) {
        return new TileEntityLamp();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, @NotNull World world, @NotNull BlockPos pos,
                                @NotNull Block blockIn, @NotNull BlockPos fromPos) {
        if (world.isRemote) {
            return;
        }
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityLamp) {
            ((TileEntityLamp) te).updateRedstone(world, pos, this);
        } else {
            world.scheduleUpdate(pos, this, 1);
        }
    }

    @Override
    public void updateTick(@NotNull World world, @NotNull BlockPos pos, @NotNull IBlockState state,
                           @NotNull Random rand) {
        if (world.isRemote) {
            return;
        }
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof TileEntityLamp) {
            ((TileEntityLamp) te).onScheduledUpdate(world, pos, this);
        }
    }

    @Override
    public int damageDropped(@NotNull IBlockState state) {
        return 0;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return true;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return true;
    }
}
