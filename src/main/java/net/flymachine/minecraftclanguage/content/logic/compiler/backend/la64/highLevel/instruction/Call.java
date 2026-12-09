package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Signature;

import java.io.PrintStream;

/**
 * {@link Call#name}，并且将 ra 寄存器设为下一条指令（返回地址）的值
 */
public class Call implements HighLevelInstruction {
    public final String name;
    public final Signature signature;

    public Call(String name) {
        this.name = name;
        this.signature = Signature.DUMMY;
    }

    public Call(String name, Signature signature) {
        this.name = name;
        this.signature = signature;
    }

    @Override
    public void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        stream.print("call #");
        stream.print(name);
    }

    @Override
    public <T> T accept(HighLevelVisitor<T> visitor) {
        return visitor.visit(this);
    }
}
