package club.heiqi.uilib.compat.mc1710.angelica.shared;

import static club.heiqi.uilib.compat.mc1710.angelica.shared.AngelicaMatrixStateProvider.bind;
import static club.heiqi.uilib.host.client.gl.GlTokens.*;

import club.heiqi.uilib.compat.mc1710.AngelicaAbi;
import club.heiqi.uilib.host.client.font.context.FontRenderContext.MatrixState;
import club.heiqi.uilib.host.client.font.context.LwjglFontContextCapture;
import club.heiqi.uilib.host.client.gl.GlApi;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** 即时字体宿主通过静态 GLSM 读取矩阵。早期模拟管线的 normal 也由同一查询返回，
 * 不在 core profile 直接调用固定管线。光栅状态沿平台的实际驱动查询。 */
final class ImmediateMatrixStateProvider implements LwjglFontContextCapture.MatrixStateProvider {
    private final GlApi gl;
    private final FloatBuffer scratch = ByteBuffer.allocateDirect(16 * Float.BYTES)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
    private final MethodHandle getFloat, isEnabled, getAlpha, function, reference;
    private final MethodHandle textures, binding, textureId, textureState, textureEnabled;
    private final MethodHandle textureMatrix, copyMatrix, brightnessX, brightnessY;
    private final MethodHandle blockEntity;

    ImmediateMatrixStateProvider(Class<?> glsm, ClassLoader loader, GlApi gl) {
        this.gl = java.util.Objects.requireNonNull(gl, "gl");
        try {
            AngelicaAbi.StateProfile abi = AngelicaAbi.states(glsm);
            getFloat = bind(abi.method("glGetFloat", int.class, FloatBuffer.class),
                    void.class, int.class, FloatBuffer.class);
            isEnabled = bind(abi.method("glIsEnabled", int.class), boolean.class, int.class);
            Method alpha = glsm.getMethod("getAlphaState");
            getAlpha = bind(alpha, Object.class);
            function = bind(alpha.getReturnType().getMethod("getFunction"), int.class, Object.class);
            reference = bind(alpha.getReturnType().getMethod("getReference"), float.class, Object.class);

            Method units = glsm.getMethod("getTextures");
            textures = bind(units, Object.class);
            Class<?> array = units.getReturnType();
            Method bindings = array.getMethod("getTextureUnitBindings", int.class);
            binding = bind(bindings, Object.class, Object.class, int.class);
            textureId = bind(bindings.getReturnType().getMethod("getBinding"), int.class, Object.class);
            Method states = array.getMethod("getTextureUnitStates", int.class);
            textureState = bind(states, Object.class, Object.class, int.class);
            textureEnabled = bind(states.getReturnType().getMethod("isEnabled"), boolean.class, Object.class);
            Method matrix = array.getMethod("getTextureUnitMatrix", int.class);
            textureMatrix = bind(matrix, Object.class, Object.class, int.class);
            copyMatrix = bind(matrix.getReturnType().getMethod("get", FloatBuffer.class),
                    FloatBuffer.class, Object.class, FloatBuffer.class);

            String config = "com.gtnewhorizons.angelica.glsm.hooks.GLSMConfig";
            String owner = loader.getResource(config.replace('.', '/') + ".class") != null
                    ? config : "net.minecraft.client.renderer.OpenGlHelper";
            Class<?> lightmap = Class.forName(owner, false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            brightnessX = lookup.findStaticGetter(lightmap, "lastBrightnessX", float.class);
            brightnessY = lookup.findStaticGetter(lightmap, "lastBrightnessY", float.class);
            Class<?> captured = Class.forName("net.coderbot.iris.uniforms.CapturedRenderingState", false, loader);
            blockEntity = bind(captured.getMethod("getCurrentRenderedBlockEntity"), int.class, Object.class)
                    .bindTo(captured.getField("INSTANCE").get(null));
        } catch (ReflectiveOperationException | LinkageError error) {
            throw new IllegalStateException("Angelica 即时字体状态接口不匹配", error);
        }
    }

    @Override public GlApi gl() {
        return gl;
    }

    @Override public MatrixState capture() {
        try {
            float[] projection = vector(GL_PROJECTION_MATRIX, 16);
            float[] modelView = vector(GL_MODELVIEW_MATRIX, 16);
            float[] color = vector(GL_CURRENT_COLOR, 4);
            float[] normal = vector(GL_CURRENT_NORMAL, 3);
            Object alpha = (Object) getAlpha.invokeExact();
            int texture = 0;
            int packed = 0;
            float u = 0;
            float v = 0;
            if (projection[15] == 0) {
                Object units = (Object) textures.invokeExact();
                Object state = (Object) textureState.invokeExact(units, 1);
                if ((boolean) textureEnabled.invokeExact(state)) {
                    texture = (int) textureId.invokeExact((Object) binding.invokeExact(units, 1));
                }
                if (texture != 0) {
                    Object matrix = (Object) textureMatrix.invokeExact(units, 1);
                    scratch.clear();
                    FloatBuffer m = (FloatBuffer) copyMatrix.invokeExact(matrix, scratch);
                    float x = (float) brightnessX.invokeExact();
                    float y = (float) brightnessY.invokeExact();
                    u = m.get(0) * x + m.get(4) * y + m.get(12);
                    v = m.get(1) * x + m.get(5) * y + m.get(13);
                    packed = ((int) x & 0xFFFF) | ((int) y << 16);
                }
            }
            return new MatrixState(projection, modelView, color,
                    (boolean) isEnabled.invokeExact(GL_ALPHA_TEST),
                    (int) function.invokeExact(alpha), (float) reference.invokeExact(alpha),
                    texture != 0, texture, u, v, packed, normal, new float[] {1, 1, 1},
                    (int) blockEntity.invokeExact());
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Throwable failure) {
            throw new IllegalStateException("Angelica 即时字体状态读取失败", failure);
        }
    }

    private float[] vector(int token, int size) throws Throwable {
        scratch.clear();
        getFloat.invokeExact(token, scratch);
        float[] result = new float[size];
        for (int i = 0; i < size; i++) result[i] = scratch.get(i);
        return result;
    }
}
