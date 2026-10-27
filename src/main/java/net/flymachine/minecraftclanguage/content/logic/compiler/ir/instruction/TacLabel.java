package net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction;

import net.flymachine.minecraftclanguage.content.logic.compiler.ir.TacVisitor;

import java.io.PrintStream;

public class TacLabel implements TacInstruction {
    public String name;

    public TacLabel(String name) {
        this.name = name;
    }

    @Override
    public void dump(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        stream.append("Label(").append(name).append(")");
    }

    @Override
    public void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel - 1);
        }
        stream.append(name).append(":");
    }

    @Override
    public <T> T accept(TacVisitor<T> visitor) {
        return visitor.visit(this);
    }
}
