package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction;

import java.io.PrintStream;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Signature;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;

/**
 * 如有需要，会将 funcPtr 加载至 T0
 * <p>
 * 可能使用的临时寄存器：T0
 */
public class CallIndirect implements HighLevelInstruction {
    /**
     * 如有需要，会将 funcPtr 加载至 T0
     */
    public HighLevelOperand funcPtr;
    public final Signature signature;

    public CallIndirect(HighLevelOperand funcPtr) {
        this(funcPtr, Signature.DUMMY);
    }

    public CallIndirect(HighLevelOperand funcPtr, Signature signature) {
        this.funcPtr = funcPtr;
        this.signature = signature;
    }

    @Override
    public void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        stream.print("call *");
        funcPtr.dumpPretty(stream);
    }

    @Override
    public <T> T accept(HighLevelVisitor<T> visitor) {
        return visitor.visit(this);
    }
}
