package supersymmetry.client.renderer.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import gregtech.client.model.lamp.LampBakedModel;
import gregtech.client.utils.BloomEffectUtil;

import org.jetbrains.annotations.Nullable;

@SideOnly(Side.CLIENT)
public final class LampTrofferBakedModel extends LampBakedModel {

    private static final float BLOOM_STRENGTH = 0.75F;

    public LampTrofferBakedModel(IBakedModel model) {
        super(model);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        List<BakedQuad> quads = super.getQuads(state, side, rand);
        if (quads.isEmpty() || MinecraftForgeClient.getRenderLayer() != BloomEffectUtil.getBloomLayer()) {
            return quads;
        }
        List<BakedQuad> scaled = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            scaled.add(scaleBloomQuad(quad));
        }
        return scaled;
    }

    private static BakedQuad scaleBloomQuad(BakedQuad quad) {
        VertexFormat format = quad.getFormat();
        if (!format.getElements().contains(DefaultVertexFormats.TEX_2S)) {
            format = new VertexFormat(format);
            format.addElement(DefaultVertexFormats.TEX_2S);
        }
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(format) {

            @Override
            public void put(int element, float... data) {
                VertexFormatElement type = getVertexFormat().getElement(element);
                if (type == DefaultVertexFormats.TEX_2S) {
                    super.put(element, 480.0F / 0xFFFF, 480.0F / 0xFFFF);
                } else if (type == DefaultVertexFormats.COLOR_4UB) {
                    super.put(element, data[0] * BLOOM_STRENGTH, data[1] * BLOOM_STRENGTH,
                            data[2] * BLOOM_STRENGTH, data[3]);
                } else {
                    super.put(element, data);
                }
            }
        };
        quad.pipe(builder);
        builder.setApplyDiffuseLighting(false);
        return builder.build();
    }
}
