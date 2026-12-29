package club.heiqi.uilib.compat.mc1710.angelica.shared;

import club.heiqi.uilib.compat.mc1710.AngelicaAbi;
import club.heiqi.uilib.host.client.font.context.LwjglFontContextCapture;
import club.heiqi.uilib.host.client.gl.GlTokens;
import club.heiqi.uilib.host.client.gl.GlVertexProducer;
import club.heiqi.uilib.host.client.gl.Lwjgl3GlApi;
import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;

/** SDL GPU 只模拟部分 GL 查询。回放时从 GLSM 重新读取进入态，不能复用提交时的旧快照。 */
public final class SdlGpuGlApi extends Lwjgl3GlApi implements GlVertexProducer.StreamDriver {
    private static final int GL_COLOR_BUFFER_BIT = 0x4000;
    private static final int GL_DEPTH_BUFFER_BIT = 0x0100;
    private static final int GL_STENCIL_BUFFER_BIT = 0x0400;

    private final AngelicaMatrixStateProvider matrices;
    private final SdlGpuState state;
    private final boolean orderedBufferWrites;
    private final MethodHandle getBoolean, pushAttrib, popAttrib, clearColor, clearDepth, clearStencil, clear;

    public SdlGpuGlApi(ClassLoader loader, Object backend, boolean orderedBufferWrites) {
        state = new SdlGpuState(backend);
        this.orderedBufferWrites = orderedBufferWrites;
        try {
            Class<?> glsm = Class.forName("com.gtnewhorizons.angelica.glsm.GLStateManager", false, loader);
            matrices = new AngelicaMatrixStateProvider(glsm, loader, this, state);
            AngelicaAbi.StateProfile abi = matrices.abi;
            getBoolean = bind(abi, "glGetBoolean", int.class, ByteBuffer.class);
            pushAttrib = bind(abi, "glPushAttrib", int.class);
            popAttrib = bind(abi, "glPopAttrib");
            clearColor = bind(abi, "glClearColor", float.class, float.class, float.class, float.class);
            clearDepth = bind(abi, "glClearDepth", double.class);
            clearStencil = bind(abi, "glClearStencil", int.class);
            clear = bind(abi, "glClear", int.class);
        } catch (ReflectiveOperationException | LinkageError error) {
            throw new IllegalStateException("Angelica SDL GPU 查询或清除入口不匹配", error);
        }
    }

    private static MethodHandle bind(AngelicaAbi.StateProfile abi, String name, Class<?>... parameters)
            throws ReflectiveOperationException {
        return AngelicaMatrixStateProvider.bind(abi.method(name, parameters), void.class, parameters);
    }

    public LwjglFontContextCapture.MatrixStateProvider matrices() {
        return matrices;
    }

    @Override
    public boolean requiresFreshVertexStorage() {
        return !orderedBufferWrites;
    }

    @Override
    public void glGetBooleanv(int name, ByteBuffer values) {
        try {
            getBoolean.invokeExact(name, values);
        } catch (Throwable error) {
            throw new IllegalStateException("SDL GPU 布尔状态查询失败", AngelicaMatrixStateProvider.checkedFailure(error));
        }
    }

    // GlHostItemCapture 只绑定一个 RGBA8 颜色附件，已关闭裁剪并开放写掩码。
    // glClear 会清除全部启用的颜色附件，不能把此路径扩展到多目标绘制。
    @Override
    public void glClearBufferfv(int buffer, int drawbuffer, float[] values) {
        if (buffer != GlTokens.GL_COLOR || drawbuffer != 0) {
            throw new UnsupportedOperationException("SDL GPU 离屏颜色清除只支持 GL_COLOR 的第 0 个绘制缓冲");
        }
        if (values.length < 4) {
            throw new IllegalArgumentException("离屏颜色清除需要四个分量");
        }
        try {
            pushAttrib.invokeExact(GL_COLOR_BUFFER_BIT);
            try {
                clearColor.invokeExact(values[0], values[1], values[2], values[3]);
                clear.invokeExact(GL_COLOR_BUFFER_BIT);
            } finally {
                popAttrib.invokeExact();
            }
        } catch (Throwable error) {
            throw new IllegalStateException("SDL GPU 离屏颜色清除失败", AngelicaMatrixStateProvider.checkedFailure(error));
        }
    }

    @Override
    public void glClearBufferfi(int buffer, int drawbuffer, float depth, int stencil) {
        if (buffer != GlTokens.GL_DEPTH_STENCIL || drawbuffer != 0) {
            throw new UnsupportedOperationException("SDL GPU 离屏深度模板清除只支持 GL_DEPTH_STENCIL 和索引 0");
        }
        int mask = GL_DEPTH_BUFFER_BIT | GL_STENCIL_BUFFER_BIT;
        try {
            pushAttrib.invokeExact(mask);
            try {
                clearDepth.invokeExact((double) depth);
                clearStencil.invokeExact(stencil);
                clear.invokeExact(mask);
            } finally {
                popAttrib.invokeExact();
            }
        } catch (Throwable error) {
            throw new IllegalStateException("SDL GPU 离屏深度模板清除失败", AngelicaMatrixStateProvider.checkedFailure(error));
        }
    }

    @Override
    public void glGetVertexAttribfv(int location, int name, float[] values) {
        if (name != GlTokens.GL_CURRENT_VERTEX_ATTRIB) {
            throw new UnsupportedOperationException("SDL GPU 只支持读取当前顶点属性");
        }
        state.currentAttribute(location, values);
    }

    @Override
    public void glGetIntegerv(int name, int[] values) {
        if (name == GlTokens.GL_SCISSOR_BOX && state.needsScissorQuery()) {
            state.scissor(values);
            return;
        }
        if (name != GlTokens.GL_COLOR_WRITEMASK) {
            super.glGetIntegerv(name, values);
            return;
        }
        // #85：整数查询会得到全零，恢复这个掩码会让下一次绘制失去所有颜色通道。
        boolean[] mask = matrices.booleans(name, 4);
        for (int i = 0; i < mask.length; i++) {
            values[i] = mask[i] ? 1 : 0;
        }
    }

    @Override
    public int glGetInteger(int name) {
        if (name == GlTokens.GL_RENDERBUFFER_BINDING) {
            return state.renderbufferBinding();
        }
        if (state.needsSamplerQuery()) {
            if (name == GlTokens.GL_SAMPLER_BINDING) {
                return state.samplerBinding();
            }
            // 早期 SDL GPU 的 2D 和数组纹理共用一个绑定槽，恢复时两次绑定必须一致。
            if (name == GlTokens.GL_TEXTURE_BINDING_2D_ARRAY) {
                return matrices.integer(GlTokens.GL_TEXTURE_BINDING_2D);
            }
        }
        return matrices.integer(name);
    }

    @Override
    public float glGetFloat(int name) {
        if (name == GlTokens.GL_POLYGON_OFFSET_FACTOR || name == GlTokens.GL_POLYGON_OFFSET_UNITS) {
            return matrices.floats(name, 1)[0];
        }
        return super.glGetFloat(name);
    }
}
