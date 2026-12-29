package club.heiqi.uilib.compat.mc1710;

import club.heiqi.uilib.compat.mc1710.lwjgl3ify.sdl.SceneNativeInputSupport;
import java.io.IOException;
import java.lang.reflect.Modifier;

/** 从 class 资源选择 Angelica ABI，Mixin 选择阶段不加载目标类。 */
public final class AngelicaAbi {
    private AngelicaAbi() {}

    /** 早期字体只有实例批次，没有可供延期票据绑定的 segment。 */
    public static final String IMMEDIATE = "immediate";

    /** 仅在客户端初始化时读取已选后端，SDL GPU 设备创建失败时 Angelica 可能回退 OpenGL。 */
    static Object sdlGpuBackend(ClassLoader loader) throws ReflectiveOperationException {
        String sdl = "com.gtnewhorizons.angelica.sdlgpu.SDLGPURenderBackend";
        if (loader.getResource(sdl.replace('.', '/') + ".class") == null) {
            return null;
        }
        Class<?> manager = Class.forName(
                "com.gtnewhorizons.angelica.glsm.backend.BackendManager", false, loader);
        Object backend = manager.getField("RENDER_BACKEND").get(null);
        if (backend == null) {
            throw new IllegalStateException("Angelica 尚未选定渲染后端");
        }
        return sdl.equals(backend.getClass().getName()) ? backend : null;
    }

    /** Angelica #2387 引入逐帧缓冲使用记录，后续覆写由驱动按绘制顺序排队。 */
    static boolean orderedBufferWrites(ClassLoader loader) throws IOException {
        return SceneNativeInputSupport.member(
                loader, "com/gtnewhorizons/angelica/sdlgpu/frame/ContextState.class",
                true, "clearBufferUses", "()V", Modifier.PUBLIC);
    }

    /** 2.2.43 的 MR 宿主按职责拆出静态入口；只缓存 owner，当前 ctx 仍由官方入口按次取得。 */
    public static StateProfile states(Class<?> glsm) throws ReflectiveOperationException {
        return new StateProfile(glsm);
    }

    public static final class StateProfile {
        public final Class<?> glStateManager, queries, enable, matrices, blend, depthStencilAlpha, rasterizer, textures;
        private final Class<?> vertexInput, buffers, currentAttribs, attribStack, programs, framebuffer, texEnvGen, draws;

        private StateProfile(Class<?> glsm) throws ReflectiveOperationException {
            glStateManager = glsm;
            ClassLoader loader = glsm.getClassLoader();
            String prefix = "com.gtnewhorizons.angelica.glsm.";
            boolean split = loader.getResource(prefix.replace('.', '/') + "GLSMQueries.class") != null;
            queries = split ? Class.forName(prefix + "GLSMQueries", false, loader) : glsm;
            enable = split ? Class.forName(prefix + "GLSMEnable", false, loader) : glsm;
            matrices = split ? Class.forName(prefix + "GLSMMatrices", false, loader) : glsm;
            blend = split ? Class.forName(prefix + "GLSMBlend", false, loader) : glsm;
            depthStencilAlpha = split ? Class.forName(prefix + "GLSMDepthStencilAlpha", false, loader) : glsm;
            rasterizer = split ? Class.forName(prefix + "GLSMRasterizer", false, loader) : glsm;
            textures = split ? Class.forName(prefix + "GLSMTextures", false, loader) : glsm;
            vertexInput = split ? Class.forName(prefix + "GLSMVertexInput", false, loader) : glsm;
            buffers = split ? Class.forName(prefix + "GLSMBuffers", false, loader) : glsm;
            currentAttribs = split ? Class.forName(prefix + "GLSMCurrentAttribs", false, loader) : glsm;
            attribStack = split ? Class.forName(prefix + "GLSMAttribStack", false, loader) : glsm;
            programs = split ? Class.forName(prefix + "GLSMPrograms", false, loader) : glsm;
            framebuffer = split ? Class.forName(prefix + "GLSMFramebuffer", false, loader) : glsm;
            texEnvGen = split ? Class.forName(prefix + "GLSMTexEnvGen", false, loader) : glsm;
            draws = split ? Class.forName(prefix + "GLSMDraws", false, loader) : glsm;
            // 两个已核 profile 都须具有准确 primitive/buffer ABI，未知结构在绑定处直接失败。
            method("glGetFloat", int.class, java.nio.FloatBuffer.class);
            method("glGetInteger", int.class);
            method("glGetInteger", int.class, java.nio.IntBuffer.class);
            method("glGetBoolean", int.class, java.nio.ByteBuffer.class);
            method("glIsEnabled", int.class);
            method("glMatrixMode", int.class);
            method("glLoadMatrix", java.nio.FloatBuffer.class);
        }

        /** 只路由现有 consumer 已核的操作，不枚举 owner 或换用 driver。 */
        public java.lang.reflect.Method method(String name, Class<?>... parameters) throws NoSuchMethodException {
            Class<?> owner;
            switch (name) {
                case "glGetFloat": case "glGetInteger": case "glGetBoolean": owner = queries; break;
                case "glIsEnabled": case "glEnable": case "glDisable": owner = enable; break;
                case "glMatrixMode": case "glLoadMatrix": case "glPopMatrix":
                case "getMatrixStack": case "getMatrixStackDepth": owner = matrices; break;
                case "glBindTexture": case "glActiveTexture": case "glClientActiveTexture": owner = textures; break;
                case "glBindVertexArray": case "glVertexAttribPointer": case "glVertexAttribIPointer":
                case "glEnableVertexAttribArray": case "glDisableVertexAttribArray":
                case "glDisableClientState": owner = vertexInput; break;
                case "glBindBuffer": owner = buffers; break;
                case "glColor4f": case "glNormal3f": owner = currentAttribs; break;
                case "glPushAttrib": case "glPopAttrib": case "glPushClientAttrib":
                case "glPopClientAttrib": case "getAttribDepth": owner = attribStack; break;
                case "glUseProgram": owner = programs; break;
                case "glBindFramebuffer":
                case "glClear":
                    owner = framebuffer;
                    break;
                case "glClearColor":
                    owner = blend;
                    break;
                case "glTexEnvi": owner = texEnvGen; break;
                case "glAlphaFunc":
                case "glClearDepth":
                case "glClearStencil":
                    owner = depthStencilAlpha;
                    break;
                case "preDraw": owner = draws; break;
                default: throw new NoSuchMethodException("未声明的Angelica状态操作: " + name);
            }
            java.lang.reflect.Method method = owner.getMethod(name, parameters);
            String result = "glIsEnabled".equals(name) ? "boolean"
                    : "glGetInteger".equals(name) && parameters.length == 1
                            || "getAttribDepth".equals(name) || "getMatrixStackDepth".equals(name) ? "int"
                    : "getMatrixStack".equals(name) ? "org.joml.Matrix4fStack" : "void";
            if (!java.lang.reflect.Modifier.isStatic(method.getModifiers())
                    || !result.equals(method.getReturnType().getName()))
                throw new NoSuchMethodException("Angelica状态入口签名不匹配: " + method);
            return method;
        }
    }
    public static boolean staticDrawState(ClassLoader loader) {
        try {
            return SceneNativeInputSupport.member(loader, "com/gtnewhorizons/angelica/glsm/GLStateManager.class",
                    true, "preDraw", "(I)V", 0x0009);
        } catch (java.io.IOException failure) {
            throw new IllegalStateException("无法读取 Angelica 绘制入口", failure);
        }
    }

    public static String select(ClassLoader loader) {
        String owner = "com/gtnewhorizons/angelica/client/font/BatchingFontRenderer";
        if (loader.getResource(owner + ".class") == null) return null;
        String args = "(L" + owner + ";[L" + owner + "$FontDrawCmd;IIIFFF)";
        try {
            if (SceneNativeInputSupport.member(loader, owner + ".class", true, "emitRangeThroughPipeline", args + "Z", 0x0008)) return "v2210";
            if (SceneNativeInputSupport.member(loader, owner + ".class", true, "emitRangeThroughPipeline", args + "V", 0x0008)) return "v2228";
            String resource = owner + ".class";
            if (!SceneNativeInputSupport.member(loader, resource, true, "sealBatchSegment", "()V", 0)
                    && SceneNativeInputSupport.member(loader, resource, true, "beginBatch", "()V", 0x0001)
                    && SceneNativeInputSupport.member(loader, resource, true, "endBatch", "()V", 0x0001)
                    && SceneNativeInputSupport.member(loader, resource, true, "flushBatch", "()V", 0x0002)
                    && SceneNativeInputSupport.member(loader, resource, true, "drawString",
                            "(FFIZZLjava/lang/CharSequence;II)F", 0x0001)) {
                return IMMEDIATE;
            }
        } catch (java.io.IOException failure) { throw new IllegalStateException("无法读取Angelica ABI", failure); }
        throw new IllegalStateException("Angelica存在但pipeline helper ABI不受支持");
    }
}
