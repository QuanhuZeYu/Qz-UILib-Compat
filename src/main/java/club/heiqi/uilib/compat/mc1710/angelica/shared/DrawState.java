package club.heiqi.uilib.compat.mc1710.angelica.shared;

import club.heiqi.uilib.compat.mc1710.AngelicaAbi;

/** 每次操作读取所属 draw 的当前上下文，使短 scope 跟随有效 GLContextState。 */
public interface DrawState {
    void beforeDraw(int mode) throws ReflectiveOperationException;
    void stabilizeHost() throws ReflectiveOperationException;
    void suspendHost() throws ReflectiveOperationException;
    void resumeHost() throws ReflectiveOperationException;
    void refreshUniforms(int program) throws ReflectiveOperationException;
    int vertexFlags() throws ReflectiveOperationException;
    static DrawState bind(ClassLoader loader) throws ReflectiveOperationException {
        String abi = AngelicaAbi.select(loader);
        if (abi == null || AngelicaAbi.IMMEDIATE.equals(abi)) {
            throw new IllegalStateException("Angelica 不提供延期字体绘制入口");
        }
        // 2.2.19 已改用 void 字体 helper，draw、VAO 和亮度仍是静态入口。
        if (AngelicaAbi.staticDrawState(loader)) return new club.heiqi.uilib.compat.mc1710.angelica.v2210.DrawState2210(loader);
        return new club.heiqi.uilib.compat.mc1710.angelica.v2228.DrawState2228(loader);
    }
}
