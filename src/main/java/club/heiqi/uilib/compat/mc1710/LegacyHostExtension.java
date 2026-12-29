package club.heiqi.uilib.compat.mc1710;

import club.heiqi.uilib.host.client.extension.MinecraftHostExtension;
import club.heiqi.uilib.host.client.gl.*;
import club.heiqi.uilib.host.client.font.compat.OptionalFontHostBridge;
import club.heiqi.uilib.host.client.font.context.LwjglFontContextCapture;
import club.heiqi.uilib.host.client.image.ItemStateScope;
import club.heiqi.uilib.ui.host.minecraft.SceneNativeTextInput;
import club.heiqi.uilib.compat.mc1710.angelica.shared.*;
import club.heiqi.uilib.compat.mc1710.lwjgl3ify.sdl.Lwjgl3ifyTextInput;
import cpw.mods.fml.common.FMLLog;
import java.io.IOException;

/** 按目标资源选择可选端口，所需 ABI 在各绑定边界校验；目标缺席时返回空端口，由宿主使用基础路径。 */
public final class LegacyHostExtension implements MinecraftHostExtension {
    @Override
    public GlApi lwjgl3Binding(ClassLoader loader) {
        try {
            Object backend = AngelicaAbi.sdlGpuBackend(loader);
            if (backend == null) {
                return null;
            }
            boolean ordered = AngelicaAbi.orderedBufferWrites(loader);
            FMLLog.info("[Qz-UILib-Compat] Angelica SDL GPU 顶点上传采用%s",
                    ordered ? "驱动有序写入" : "逐批独立存储");
            return new SdlGpuGlApi(loader, backend, ordered);
        } catch (IOException | ReflectiveOperationException failure) {
            throw new IllegalStateException("无法确认 Angelica 渲染后端", failure);
        }
    }

    public java.util.function.IntUnaryOperator textMapping() {
        return club.heiqi.uilib.compat.mc1710.gtnh.GtnhCharacterMapping.snapshot();
    }
    public void resourcesReloaded() {
        try { club.heiqi.uilib.compat.mc1710.gtnh.GtnhCharacterMapping.reload(); }
        catch (java.io.IOException failure) { throw new IllegalStateException("GTNH字符映射配置重载失败", failure); }
    }
    private static boolean present(ClassLoader loader, String type) { return loader.getResource(type.replace('.', '/') + ".class") != null; }
    public OptionalFontHostBridge fontBridge(ClassLoader loader, GlApi gl,
            OptionalFontHostBridge.ReplaySink sink, int capacity) {
        if (!present(loader, "com.gtnewhorizons.angelica.client.font.BatchingFontRenderer")) return null;
        if (AngelicaAbi.IMMEDIATE.equals(AngelicaAbi.select(loader))) {
            // 早期 native list 由 AE2 接点负责绕开录制。已有逻辑列表的宿主仍持有 plan 和源租约。
            if (!present(loader, "com.gtnewhorizons.angelica.glsm.DisplayListManager")) return null;
            return AngelicaBridge.immediate(loader, sink, capacity);
        }
        try { return new AngelicaBridge(Class.forName("com.gtnewhorizons.angelica.client.font.BatchingFontRenderer", false, loader), loader, gl, sink, capacity); }
        catch (ClassNotFoundException error) { throw new IllegalStateException(error); }
    }
    public LwjglFontContextCapture.MatrixStateProvider matrices(ClassLoader loader, GlApi gl) {
        if (!present(loader, "com.gtnewhorizons.angelica.glsm.GLStateManager")) return null;
        if (gl instanceof SdlGpuGlApi) {
            return ((SdlGpuGlApi) gl).matrices();
        }
        return AngelicaMatrixStateProvider.optional(loader, gl);
    }
    public GlProgramProvider programs(ClassLoader loader, GlApi gl) {
        if (!present(loader, "net.coderbot.iris.Iris")) return null;
        // 旧管线不能重绑当前 pass，沿 UILib 的独立字体程序绘制并恢复原程序。
        if (AngelicaAbi.IMMEDIATE.equals(AngelicaAbi.select(loader))) return null;
        return new IrisProgramProvider(loader, gl);
    }
    public ItemStateScope.Port itemPort(ClassLoader loader) {
        if (!present(loader, "com.gtnewhorizons.angelica.glsm.GLStateManager")) return null;
        // 原生固定管线的 attrib 与客户端栈直接归驱动管理，不能把同一栈当成另一套模拟状态。
        if (!present(loader, "com.gtnewhorizons.angelica.glsm.ffp.ShaderManager")) return null;
        return new AngelicaItemPort(loader);
    }
    public Runnable captureItemContext(ClassLoader loader) {
        AngelicaItemPort.Captured captured = AngelicaItemPort.Captured.read(loader);
        return captured == null ? null : captured::restore;
    }
    public boolean nativeInputSupported(ClassLoader loader) { return Lwjgl3ifyTextInput.supported(); }
    public boolean nativeInputAvailable(ClassLoader loader) { return Lwjgl3ifyTextInput.available(); }
    public SceneNativeTextInput.Port nativeInput(ClassLoader loader) {
        return Lwjgl3ifyTextInput.available() ? new Lwjgl3ifyTextInput() : null;
    }
}
