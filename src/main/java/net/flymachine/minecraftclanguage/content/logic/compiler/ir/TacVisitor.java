package net.flymachine.minecraftclanguage.content.logic.compiler.ir;

import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.*;

public interface TacVisitor<T> {
    T visit(TacReturn inst);

    T visit(TacUnaryOperation inst);

    T visit(TacBinaryOperation inst);

    T visit(TacCopy inst);

    T visit(TacLabel inst);

    T visit(TacJump inst);

    T visit(TacJumpIfZero inst);

    T visit(TacJumpIfNotZero inst);

    T visit(TacJumpIfComparison inst);

    T visit(TacDirectCall inst);

    T visit(TacSignExtend inst);

    T visit(TacTruncate inst);

    T visit(TacZeroExtend inst);

    T visit(TacDoubleToInt inst);

    T visit(TacDoubleToUnsignedInt inst);

    T visit(TacIntToDouble inst);

    T visit(TacUnsignedIntToDouble inst);

    T visit(TacGetAddress inst);

    T visit(TacGetVaStartAddress inst);

    T visit(TacLoad inst);

    T visit(TacStore inst);

    T visit(TacAddPointer inst);

    T visit(TacCopyToOffset inst);

    T visit(TacIndirectCall inst);

    T visit(TacCopyByteArrayToOffset inst);

    T visit(TacCopyFromOffset inst);
}
