package club.heiqi.uilib.compat.mc1710.angelica.shared;

import club.heiqi.uilib.compat.mc1710.lwjgl3ify.sdl.SceneNativeInputSupport;
import java.io.IOException;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** 仅补齐 GLSM 缺失的查询。入口按需绑定，渲染线程每次读取当前上下文。 */
final class SdlGpuState {
    private static final String GLSM = "com/gtnewhorizons/angelica/glsm/";
    private final Object backend;
    private final boolean queryScissor;
    private final boolean querySampler;
    private MethodHandle currentContext;
    private MethodHandle[] scissorGetters;
    private MethodHandle activeTextureUnit;
    private MethodHandle boundSamplers;
    private MethodHandle renderbuffer;
    private MethodHandle attributes;

    SdlGpuState(Object backend) {
        this.backend = backend;
        ClassLoader loader = backend.getClass().getClassLoader();
        try {
            queryScissor = !SceneNativeInputSupport.member(
                    loader, GLSM + "GLContextState.class", false, "scissorState",
                    "L" + GLSM + "stacks/ScissorStateStack;", Modifier.PUBLIC);
            querySampler = !SceneNativeInputSupport.member(
                    loader, GLSM + "GLContextState.class", false, "samplerUnits",
                    "L" + GLSM + "states/SamplerUnitArray;", Modifier.PUBLIC);
        } catch (IOException error) {
            throw new IllegalStateException("无法读取 Angelica GLSM 状态接口", error);
        }
    }

    boolean needsScissorQuery() {
        return queryScissor;
    }

    boolean needsSamplerQuery() {
        return querySampler;
    }

    private Object context() throws Throwable {
        if (currentContext == null) {
            Method method = backend.getClass().getDeclaredMethod("s");
            method.setAccessible(true);
            currentContext = AngelicaMatrixStateProvider.bind(method, Object.class);
        }
        return (Object) currentContext.invokeExact();
    }

    private static MethodHandle getter(Object context, String name, Class<?> type)
            throws ReflectiveOperationException {
        return MethodHandles.publicLookup().findGetter(context.getClass(), name, type)
                .asType(MethodType.methodType(type, Object.class));
    }

    void scissor(int[] values) {
        if (values.length < 4) {
            throw new IllegalArgumentException("裁剪框需要四个分量");
        }
        try {
            Object state = context();
            if (scissorGetters == null) {
                scissorGetters = new MethodHandle[] {
                    getter(state, "scissorX", int.class),
                    getter(state, "scissorY", int.class),
                    getter(state, "scissorW", int.class),
                    getter(state, "scissorH", int.class)
                };
            }
            for (int i = 0; i < scissorGetters.length; i++) {
                values[i] = (int) scissorGetters[i].invokeExact(state);
            }
        } catch (Throwable error) {
            throw failure("裁剪框", error);
        }
    }

    int samplerBinding() {
        try {
            Object state = context();
            if (boundSamplers == null) {
                activeTextureUnit = getter(state, "activeTextureUnit", int.class);
                boundSamplers = getter(state, "boundSamplerObjects", int[].class);
            }
            int unit = (int) activeTextureUnit.invokeExact(state);
            int[] samplers = (int[]) boundSamplers.invokeExact(state);
            return unit >= 0 && unit < samplers.length ? samplers[unit] : 0;
        } catch (Throwable error) {
            throw failure("采样器绑定", error);
        }
    }

    int renderbufferBinding() {
        try {
            if (renderbuffer == null) {
                Field field = backend.getClass().getDeclaredField("boundRenderbufferId");
                field.setAccessible(true);
                renderbuffer = MethodHandles.lookup().unreflectGetter(field).bindTo(backend);
            }
            return (int) renderbuffer.invokeExact();
        } catch (Throwable error) {
            throw failure("渲染缓冲绑定", error);
        }
    }

    void currentAttribute(int location, float[] values) {
        try {
            Object state = context();
            if (attributes == null) {
                attributes = getter(state, "attribDefaults", float[].class);
            }
            // registerState 将位置 1 初始化为白色，其他位置为 (0, 0, 0, 1)。
            // 脏标记只描述待上传内容，Iris 显式写入的全零同样有效。
            float[] current = (float[]) attributes.invokeExact(state);
            if (location < 0 || location >= current.length / 4 || values.length < 4) {
                throw new IllegalArgumentException("顶点属性位置越界或输出不足四个分量，位置 " + location);
            }
            System.arraycopy(current, location * 4, values, 0, 4);
        } catch (Throwable error) {
            throw failure("当前顶点属性", error);
        }
    }

    private static IllegalStateException failure(String state, Throwable error) {
        return new IllegalStateException(
                "无法读取 SDL GPU " + state, AngelicaMatrixStateProvider.checkedFailure(error));
    }
}
