package supersymmetry.client.audio;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import supersymmetry.api.sound.SusySounds;
import supersymmetry.common.blocks.BlockLampTrofferSquare;
import supersymmetry.common.tileentities.TileEntityLamp;

@SideOnly(Side.CLIENT)
public final class LampClientManager {

    /** Audio is culled beyond this distance; vanilla linear attenuation is silent past 16 blocks. */
    private static final double AUDIO_RANGE_SQ = 32.0D * 32.0D;

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private LampClientManager() {}

    public static void register(TileEntityLamp te) {
        if (te == null || te.getWorld() == null || !te.getWorld().isRemote) {
            return;
        }
        for (int i = 0; i < ENTRIES.size(); i++) {
            if (ENTRIES.get(i).te == te) {
                return;
            }
        }
        ENTRIES.add(new Entry(te));
    }

    public static void unregister(TileEntityLamp te) {
        if (te == null) {
            return;
        }
        for (int i = ENTRIES.size() - 1; i >= 0; i--) {
            Entry entry = ENTRIES.get(i);
            if (entry.te == te) {
                entry.stopSounds();
                ENTRIES.remove(i);
            }
        }
    }

    public static void clear() {
        for (int i = 0; i < ENTRIES.size(); i++) {
            ENTRIES.get(i).stopSounds();
        }
        ENTRIES.clear();
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null) {
            if (!ENTRIES.isEmpty()) {
                clear();
            }
            return;
        }
        if (ENTRIES.isEmpty()) {
            return;
        }

        EntityPlayer player = mc.player;

        for (int i = ENTRIES.size() - 1; i >= 0; i--) {
            Entry entry = ENTRIES.get(i);
            TileEntityLamp te = entry.te;
            if (te.isInvalid() || te.getWorld() != world) {
                entry.stopSounds();
                ENTRIES.remove(i);
                continue;
            }
            BlockPos pos = te.getPos();
            IBlockState state = world.getBlockState(pos);
            if (!(state.getBlock() instanceof BlockLampTrofferSquare)) {
                entry.stopSounds();
                ENTRIES.remove(i);
                continue;
            }
            entry.tick(world, te, pos, player);
        }
    }

    private static final class Entry {

        final TileEntityLamp te;
        final List<ISound> playing = new ArrayList<>(2);

        int lastLight = -1;
        boolean lastLit = false;

        long audioKey = Long.MIN_VALUE;
        boolean startPlayed;
        boolean flickerPlayed;
        boolean humStarted;
        int lastLoopIndex = -1;

        Entry(TileEntityLamp te) {
            this.te = te;
        }

        void tick(World world, TileEntityLamp te, BlockPos pos, EntityPlayer player) {
            int light = te.getVisualLight(world);
            boolean lit = light > 0;
            if (light != lastLight || lit != lastLit) {
                boolean litChanged = lit != lastLit;
                lastLight = light;
                lastLit = lit;
                world.checkLightFor(EnumSkyBlock.BLOCK, pos);
                if (litChanged) {
                    world.markBlockRangeForRenderUpdate(pos, pos);
                }
            }

            // GT muffling
            if (te.isMuffled()) {
                if (!playing.isEmpty() || audioKey != Long.MIN_VALUE) {
                    stopSounds();
                    resetAudio();
                    audioKey = Long.MIN_VALUE;
                }
                return;
            }

            boolean near = player != null && player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D,
                    pos.getZ() + 0.5D) <= AUDIO_RANGE_SQ;
            if (!near) {
                if (audioKey != Long.MIN_VALUE) {
                    stopSounds();
                    resetAudio();
                    audioKey = Long.MIN_VALUE;
                }
                return;
            }

            long key = audioKey(te);
            if (key != audioKey) {
                stopSounds();
                resetAudio();
                audioKey = key;
            }

            int mode = te.getSignalMode();
            if (mode == TileEntityLamp.MODE_FULL) {
                tickFullSequence(world, pos);
            } else if (mode == TileEntityLamp.MODE_FLICKER) {
                tickFlickerLoop(world, pos);
            }
        }

        private void tickFullSequence(World world, BlockPos pos) {
            long elapsed = te.getSequenceTick(world);
            if (elapsed < 0L) {
                return;
            }
            if (!startPlayed && elapsed < TileEntityLamp.FLICKER_START_TICK) {
                play(SusySounds.LAMP_FLUORESCENT_START, pos);
                startPlayed = true;
            }
            if (!flickerPlayed && elapsed >= TileEntityLamp.FLICKER_START_TICK &&
                    elapsed < TileEntityLamp.LIGHT_ON_TICK) {
                play(SusySounds.LAMP_FLUORESCENT_FLICKER, pos);
                flickerPlayed = true;
            }
            if (!humStarted && elapsed >= TileEntityLamp.HUM_START_TICK) {
                play(SusySounds.LAMP_FLUORESCENT_HUM, pos, true);
                humStarted = true;
            }
        }

        private void tickFlickerLoop(World world, BlockPos pos) {
            long elapsed = world.getTotalWorldTime() - te.getLoopStart();
            if (elapsed < 0L) {
                elapsed = 0L;
            }
            int loopIndex = (int) (elapsed / TileEntityLamp.FLICKER_LOOP_TICKS);
            if (loopIndex != lastLoopIndex) {
                play(SusySounds.LAMP_FLUORESCENT_FLICKER, pos);
                lastLoopIndex = loopIndex;
            }
        }

        private static long audioKey(TileEntityLamp te) {
            long key = te.getSignalMode();
            key = key * 31L + te.getSequenceStart();
            key = key * 31L + te.getStartOffset();
            key = key * 31L + te.getLoopStart();
            return key;
        }

        private void resetAudio() {
            startPlayed = false;
            flickerPlayed = false;
            humStarted = false;
            lastLoopIndex = -1;
        }

        private void play(SoundEvent event, BlockPos pos) {
            play(event, pos, false);
        }

        private void play(SoundEvent event, BlockPos pos, boolean looping) {
            SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
            if (handler == null) {
                return;
            }
            pruneSounds();
            PositionedLampSound sound = new PositionedLampSound(event, pos.getX() + 0.5D, pos.getY() + 0.5D,
                    pos.getZ() + 0.5D, looping);
            handler.playSound(sound);
            playing.add(sound);
        }

        private void pruneSounds() {
            SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
            if (handler == null) {
                playing.clear();
                return;
            }
            for (int i = playing.size() - 1; i >= 0; i--) {
                if (!handler.isSoundPlaying(playing.get(i))) {
                    playing.remove(i);
                }
            }
        }

        void stopSounds() {
            if (playing.isEmpty()) {
                return;
            }
            SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
            if (handler != null) {
                for (int i = 0; i < playing.size(); i++) {
                    handler.stopSound(playing.get(i));
                }
            }
            playing.clear();
        }
    }
}
