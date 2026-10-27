package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelDataStructure;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.io.PrintStream;

public interface HighLevelInstruction extends HighLevelDataStructure, AbstractInstruction {
    <T> T accept(HighLevelVisitor<T> visitor);

    default void dumpBinaryLike(
        PrintStream stream, HighLevelOperand dst, HighLevelOperand lhs, HighLevelOperand rhs,
        String op, AsmType type) {

        dst.dumpPretty(stream);
        stream.print(" = ");
        lhs.dumpPretty(stream);
        stream.append(' ').append(op).append(' ');
        rhs.dumpPretty(stream);
        stream.print(" [");
        stream.print(type);
        stream.print("]");
    }

    @Override
    default void dump(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        Class<?> clazz = getClass();
        stream.print(clazz.getSimpleName());
        stream.print('(');
        for (var field : clazz.getDeclaredFields()) {
            field.setAccessible(true);
            try {
                stream.print(field.getName());
                stream.print('=');
                stream.print(field.get(this));
                stream.print(", ");
            } catch (IllegalAccessException e) {
                throw new RuntimeException(e);
            }
        }
        stream.print(')');
    }

    @Override
    void dumpPretty(PrintStream stream, int indentLevel, boolean indentFirstLine);

    @Override
    default void dumpPretty(PrintStream stream) {
        dumpPretty(stream, 0, false);
    }
}
