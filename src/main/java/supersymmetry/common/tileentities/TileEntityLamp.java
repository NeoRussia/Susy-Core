package supersymmetry.common.tileentities;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import supersymmetry.Supersymmetry;
import supersymmetry.common.blocks.BlockLampTrofferSquare;

public class TileEntityLamp extends TileEntity {

    public static final int START_OFFSET_MAX = 5;
    public static final int FLICKER_START_TICK = 12;
    public static final int HUM_START_TICK = 35;
    public static final int LIGHT_ON_TICK = 38;
    public static final int HUM_LOOP_TICKS = 40;
    public static final int FLICKER_LOOP_TICKS = 26;
    public static final float FLICKER_THRESHOLD = 0.12F;

    private static final float[] FLICKER_ENVELOPE = new float[] {
            0.0009F, 0.0067F, 0.3211F, 0.1282F, 0.3928F, 1.0F, 0.6142F, 0.0618F,
            0.03F, 0.0271F, 0.0139F, 0.0247F, 0.2682F, 0.0459F, 0.037F, 0.0437F,
            0.0479F, 0.0387F, 0.0272F, 0.0214F, 0.0246F, 0.032F, 0.0291F, 0.0482F,
            0.0268F, 0.0209F, 0.0257F, 0.0226F, 0.192F, 0.0279F, 0.0171F, 0.0215F,
            0.0304F, 0.0138F, 0.0262F, 0.0152F, 0.0276F, 0.0326F, 0.3013F, 0.0362F,
            0.0263F, 0.026F, 0.0219F, 0.0336F, 0.0219F, 0.0363F, 0.0259F, 0.0315F,
            0.0526F, 0.0543F, 0.0556F, 0.0389F, 0.0255F, 0.0325F, 0.0377F, 0.0318F,
            0.1272F, 0.9992F, 0.533F, 0.085F, 0.0374F, 0.0178F, 0.0255F, 0.0402F,
            0.0052F, 0.0048F
    };

    public static final int MODE_OFF = 0;
    public static final int MODE_FLICKER = 1;
    public static final int MODE_FULL = 2;

    private boolean initialized;
    // Redstone power 0..15: 0 = completely off, 1..7 = flicker loop, 8..15 = start sequence.
    private int signal;
    private long sequenceStart;
    private int startOffset;
    private long loopStart;
    private boolean muffled;

    @Override
    public void onLoad() {
        super.onLoad();
        World world = this.world;
        if (world == null || this.pos == null) {
            return;
        }
        if (world.isRemote) {
            Supersymmetry.proxy.onLampLoaded(this);
        } else if (!initialized) {
            initialize(world, pos);
        } else if (getSignalMode() == MODE_FULL) {
            // Re-arm the server light update on chunk load
            scheduleSteadyLightUpdate(world, pos);
        }
    }

    private void initialize(World world, BlockPos pos) {
        if (initialized) {
            return;
        }
        long now = world.getTotalWorldTime();
        signal = MathHelper.clamp(world.getRedstonePowerFromNeighbors(pos), 0, 15);
        initialized = true;
        int mode = getSignalMode();
        if (mode == MODE_FULL) {
            sequenceStart = now;
            startOffset = world.rand.nextInt(START_OFFSET_MAX + 1);
            scheduleSteadyLightUpdate(world, pos);
        } else if (mode == MODE_FLICKER) {
            loopStart = now;
            sequenceStart = 0L;
            startOffset = 0;
        } else {
            loopStart = 0L;
            sequenceStart = 0L;
            startOffset = 0;
        }
        markDirty();
    }

    private void scheduleSteadyLightUpdate(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof BlockLampTrofferSquare) {
            long tick = getSequenceTick(world);
            int delay = tick >= LIGHT_ON_TICK ? 1 : (int) (LIGHT_ON_TICK - tick + 1L);
            world.scheduleUpdate(pos, state.getBlock(), delay);
        }
    }

    /**
     * Called on the server when a neighbour changes. The three states are off (0), flicker loop
     * (1..7) and the start sequence (8..15). Changes inside either band keep the same behaviour
     * and send no packet
     */
    public void updateRedstone(World world, BlockPos pos, Block block) {
        if (world.isRemote) {
            return;
        }
        if (!initialized) {
            initialize(world, pos);
            return;
        }
        int newSignal = MathHelper.clamp(world.getRedstonePowerFromNeighbors(pos), 0, 15);
        int oldMode = getSignalMode();
        int newMode = modeForSignal(newSignal);
        if (newMode == oldMode) {
            return;
        }
        long now = world.getTotalWorldTime();
        signal = newSignal;
        if (newMode == MODE_FULL) {
            sequenceStart = now;
            startOffset = world.rand.nextInt(START_OFFSET_MAX + 1);
            world.scheduleUpdate(pos, block, startOffset + LIGHT_ON_TICK + 1);
        } else if (newMode == MODE_FLICKER) {
            loopStart = now;
            sequenceStart = 0L;
            startOffset = 0;
        } else {
            loopStart = 0L;
            sequenceStart = 0L;
            startOffset = 0;
        }
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
        world.checkLightFor(EnumSkyBlock.BLOCK, pos);
    }

    public void onScheduledUpdate(World world, BlockPos pos, Block block) {
        if (world.isRemote || getSignalMode() != MODE_FULL) {
            return;
        }
        long tick = getSequenceTick(world);
        if (tick < LIGHT_ON_TICK) {
            world.scheduleUpdate(pos, block, (int) Math.max(1L, LIGHT_ON_TICK - tick + 1L));
            return;
        }
        world.checkLightFor(EnumSkyBlock.BLOCK, pos);
    }

    public boolean isInitialized() {
        return initialized;
    }

    public boolean isMuffled() {
        return muffled;
    }

    // Toggle hard-hammer sound muffling on the server and client sync

    public void toggleMuffled(World world, BlockPos pos) {
        if (world == null || world.isRemote) {
            return;
        }
        muffled = !muffled;
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 3);
    }

    /**
     * Recolouring a lamp swaps the block id (one block per chemical dye). Keep this tile entity across
     * that swap so the synchronised timing, redstone state and client audio/light entry survive.
     */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return !(oldState.getBlock() instanceof BlockLampTrofferSquare)
                || !(newState.getBlock() instanceof BlockLampTrofferSquare);
    }

    public int getSignal() {
        return signal;
    }

    public int getSignalMode() {
        return modeForSignal(signal);
    }

    private static int modeForSignal(int power) {
        if (power <= 0) {
            return MODE_OFF;
        }
        return power >= 8 ? MODE_FULL : MODE_FLICKER;
    }

    public boolean isFullSignal() {
        return getSignalMode() == MODE_FULL;
    }

    public boolean isOff() {
        return getSignalMode() == MODE_OFF;
    }

    public long getSequenceStart() {
        return sequenceStart;
    }

    public int getStartOffset() {
        return startOffset;
    }

    public long getLoopStart() {
        return loopStart;
    }

    /** Ticks elapsed since the full-signal sequence actually started (negative during the offset). */
    public long getSequenceTick(World world) {
        return world.getTotalWorldTime() - sequenceStart - startOffset;
    }

    /** Ticks elapsed in the flicker loop, wrapped to the 26-tick visual flicker period. */
    public int getLoopTick(World world) {
        if (getSignalMode() != MODE_FLICKER) {
            return 0;
        }
        long elapsed = world.getTotalWorldTime() - loopStart;
        if (elapsed < 0L) {
            elapsed = 0L;
        }
        return (int) (elapsed % FLICKER_LOOP_TICKS);
    }

    public int getLightLevel(IBlockAccess worldAccess) {
        World world = worldAccess instanceof World ? (World) worldAccess : this.world;
        if (world == null || !initialized) {
            return 0;
        }
        int maxLight = getMaxLight(world);
        if (!world.isRemote) {
            // Server-side block light only reflects the steady state
            return getSignalMode() == MODE_FULL && getSequenceTick(world) >= LIGHT_ON_TICK ? maxLight : 0;
        }
        return getVisualLight(world, maxLight);
    }

    public boolean isLit(IBlockAccess worldAccess) {
        World world = worldAccess instanceof World ? (World) worldAccess : this.world;
        if (world == null || !initialized) {
            return false;
        }
        return getVisualLight(world, getMaxLight(world)) > 0;
    }

    public int getVisualLight(World world) {
        if (world == null || !initialized) {
            return 0;
        }
        return getVisualLight(world, getMaxLight(world));
    }

    private int getVisualLight(World world, int maxLight) {
        int mode = getSignalMode();
        if (mode == MODE_OFF) {
            return 0;
        }
        if (mode == MODE_FULL) {
            long tick = getSequenceTick(world);
            if (tick < FLICKER_START_TICK) {
                return 0;
            }
            if (tick >= LIGHT_ON_TICK) {
                return maxLight;
            }
            return envelopeLight((int) (tick - FLICKER_START_TICK), maxLight);
        }
        return envelopeLight(getLoopTick(world), maxLight);
    }

    private int getMaxLight(World world) {
        if (pos != null) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BlockLampTrofferSquare) {
                return ((BlockLampTrofferSquare) state.getBlock()).getMaxLight();
            }
        }
        return 15;
    }

    public static float envelopeGain(double milliseconds) {
        if (milliseconds <= 0.0D) {
            return FLICKER_ENVELOPE[0];
        }
        int last = FLICKER_ENVELOPE.length - 1;
        if (milliseconds >= last * 20.0D) {
            return FLICKER_ENVELOPE[last];
        }
        double position = milliseconds / 20.0D;
        int index = (int) position;
        float fraction = (float) (position - index);
        return FLICKER_ENVELOPE[index] + (FLICKER_ENVELOPE[index + 1] - FLICKER_ENVELOPE[index]) * fraction;
    }

    private static int envelopeLight(int flickerTick, int maxLight) {
        if (flickerTick < 0) {
            return 0;
        }
        int clampedTick = MathHelper.clamp(flickerTick, 0, FLICKER_LOOP_TICKS - 1);
        float gain = envelopeGain(clampedTick * 50.0D);
        if (gain < FLICKER_THRESHOLD) {
            return 0;
        }
        int level = Math.round(gain * maxLight);
        return Math.max(1, level);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setBoolean("Initialized", initialized);
        compound.setInteger("Signal", signal);
        compound.setLong("SequenceStart", sequenceStart);
        compound.setInteger("StartOffset", startOffset);
        compound.setLong("LoopStart", loopStart);
        compound.setBoolean("Muffled", muffled);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        initialized = compound.getBoolean("Initialized");
        if (compound.hasKey("Signal", 3)) {
            signal = MathHelper.clamp(compound.getInteger("Signal"), 0, 15);
        } else if (compound.hasKey("FullSignal")) {
            signal = compound.getBoolean("FullSignal") ? 15 : 1;
        } else {
            signal = 0;
        }
        sequenceStart = compound.getLong("SequenceStart");
        startOffset = MathHelper.clamp(compound.getInteger("StartOffset"), 0, START_OFFSET_MAX);
        loopStart = compound.getLong("LoopStart");
        muffled = compound.getBoolean("Muffled");
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 1, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        readFromNBT(tag);
    }

    @Override
    public void invalidate() {
        if (world != null && world.isRemote) {
            Supersymmetry.proxy.onLampInvalidated(this);
        }
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        if (world != null && world.isRemote) {
            Supersymmetry.proxy.onLampInvalidated(this);
        }
        super.onChunkUnload();
    }
}
