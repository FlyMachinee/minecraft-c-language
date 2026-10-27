package net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction;

import java.io.PrintStream;

public interface AbstractInstruction {
    void dump(PrintStream stream, int indentLevel, boolean indentFirstLine);

    default void dump(PrintStream stream) {
        dump(stream, 0, false);
    }

    void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine);

    default void dumpPretty(PrintStream stream) {
        dumpPretty(stream, 0, false);
    }
}
