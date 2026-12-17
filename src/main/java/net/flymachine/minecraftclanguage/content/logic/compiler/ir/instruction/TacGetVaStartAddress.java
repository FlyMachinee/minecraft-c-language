package net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction;

import net.flymachine.minecraftclanguage.content.logic.compiler.ir.TacVisitor;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.operand.TacVariable;

import java.io.PrintStream;

public class TacGetVaStartAddress implements TacInstruction {
    public TacVariable dst;

    public TacGetVaStartAddress(TacVariable dst) {
        this.dst = dst;
    }

    @Override
    public <T> T accept(TacVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public void dump(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        stream.print("GetVaStartAddress(dst=");
        dst.dump(stream);
        stream.print(')');
    }

    @Override
    public void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        dst.dumpPretty(stream);
        stream.print(" = va_start_address()");
    }
}
