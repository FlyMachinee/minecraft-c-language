package net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.TacDataStructure;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.TacVisitor;

import java.io.PrintStream;

public interface TacInstruction extends TacDataStructure, AbstractInstruction {
    <T> T accept(TacVisitor<T> visitor);

    @Override
    void dump(PrintStream stream, int indentLevel, boolean indentFirstLine);

    @Override
    default void dump(PrintStream stream) {
        dump(stream, 0, false);
    }

    @Override
    void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine);

    @Override
    default void dumpPretty(PrintStream stream) {
        dumpPretty(stream, 0, false);
    }
}
