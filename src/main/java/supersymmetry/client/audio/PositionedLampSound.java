package supersymmetry.client.audio;

import net.minecraft.client.audio.PositionedSound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class PositionedLampSound extends PositionedSound {

    public PositionedLampSound(SoundEvent sound, double x, double y, double z) {
        this(sound, x, y, z, false);
    }

    public PositionedLampSound(SoundEvent sound, double x, double y, double z, boolean looping) {
        super(sound, SoundCategory.BLOCKS);
        this.xPosF = (float) x;
        this.yPosF = (float) y;
        this.zPosF = (float) z;
        this.volume = 0.49F;
        this.pitch = 1.0F;
        this.repeat = looping;
        this.repeatDelay = 0;
    }
}
