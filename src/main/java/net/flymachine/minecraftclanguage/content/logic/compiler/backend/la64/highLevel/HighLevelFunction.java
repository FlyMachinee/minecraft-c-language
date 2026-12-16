package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.CallingConvention.VariadicArea;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Placement;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Signature;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.Label;
import org.jetbrains.annotations.Nullable;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 栈帧排布如下（某一次调用前）：
 * |      参数..      |
 * |      参数9       |   <- fp
 * |-----------------|
 * | 匿名参数 GAR 保存区 |   <- a7 槽紧贴入口 sp，填充在低地址侧
 * | 返回大结构体地址槽  |   <- 可选
 * | 保存的 fp / ra   |
 * | 其他需保存的寄存器 |
 * |   局部、临时变量   |
 * |     padding     |
 * |     参数...      |   <- sp+..
 * |      参数10      |   <- sp+8
 * |      参数9       |   <- sp
 * |-----------------|
 * 注：sp/fp只会在函数的序言中设置，在整个函数中再也不会变化
 */

public class HighLevelFunction implements HighLevelTopLevel {
    public final String name;
    public final boolean global;
    public final Signature signature;
    public final @Nullable VariadicArea variadicArea;
    public List<HighLevelInstruction> insts;

    /**
     * 栈指针要求以 16 字节对齐
     */
    public static final int STACK_ALIGNMENT = 16;

    public final boolean isLeaf;

    /**
     * 保存的寄存器，默认为 $ra 和 $fp
     * 对于叶子函数，会省去 $ra 的保存
     * 在 O1/O2 优化下，可能会保存更多的寄存器
     */
    public final List<LA64Register> savedRegisters = new ArrayList<>();

    /**
     * 栈帧中用于存放临时变量、局部变量、形参所使用的栈帧大小
     */
    public long variableSize = 0;

    /**
     * 该函数的所有函数调用中，参数所占用的栈空间的最大大小值
     */
    public long maxCallStackArgSize = 0;

    public HighLevelFunction(String name, boolean global, Signature signature, boolean isLeaf,
        List<HighLevelInstruction> insts) {
        this(name, global, signature, isLeaf, insts, null);
    }

    public HighLevelFunction(String name, boolean global, Signature signature, boolean isLeaf,
        List<HighLevelInstruction> insts, @Nullable VariadicArea variadicArea) {
        this.name = name;
        this.global = global;
        this.signature = signature;
        this.variadicArea = variadicArea;
        this.insts = insts;
        this.isLeaf = isLeaf;
        this.savedRegisters.add(GeneralPurposeRegister.FP);
        if (!isLeaf) {
            this.savedRegisters.add(GeneralPurposeRegister.RA);
        }
    }

    public boolean returnBigStruct() {
        return signature.ret() instanceof Placement.ByReference;
    }

    public static long returnPointerOffset(@Nullable VariadicArea variadicArea) {
        return -(variadicArea == null ? 0 : variadicArea.saveSize()) - 8;
    }

    public long savedRegistersBaseOffset() {
        if (returnBigStruct()) {
            return returnPointerOffset(variadicArea);
        }
        return variadicArea == null ? 0 : -variadicArea.saveSize();
    }

    public long fixedFrameSize() {
        return -savedRegistersBaseOffset() + savedRegisters.size() * 8L;
    }

    public long getStackFrameSize() {
        long size = fixedFrameSize() + variableSize + maxCallStackArgSize;
        return (size + STACK_ALIGNMENT - 1) & -STACK_ALIGNMENT;
    }

    @Override
    public void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) { indent(stream, indentLevel); }
        if (global) { stream.print("global "); }
        stream.print("function #");
        stream.print(name);
        stream.println(" {");
        indent(stream, indentLevel + 1);
        stream.print("#frame=");
        stream.print(getStackFrameSize());
        stream.print(", #localVar=");
        stream.print(variableSize);
        stream.print(", #maxCallStack=");
        stream.println(maxCallStackArgSize);
        for (var instruction : insts) {
            if (instruction instanceof Label l) {
                instruction.dumpPretty(stream, indentLevel, true);
            } else {
                instruction.dumpPretty(stream, indentLevel + 1, true);
            }
            stream.println();
        }
        indent(stream, indentLevel);
        stream.print("}");
    }
}
