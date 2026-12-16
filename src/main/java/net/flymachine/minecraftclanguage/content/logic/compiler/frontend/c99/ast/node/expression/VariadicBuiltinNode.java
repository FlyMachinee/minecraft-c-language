package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression;

import com.mojang.datafixers.util.Either;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.constant.Constant;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.AstNode;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;

import java.io.PrintStream;

public abstract sealed class VariadicBuiltinNode extends ExpressionNode
    permits VaStartNode, VaArgNode, VaCopyNode, VaEndNode {

    public final String builtinName;

    protected VariadicBuiltinNode(SourceLocation wholeLocation, String builtinName) {
        super(wholeLocation);
        this.builtinName = builtinName;
    }

    @Override
    public final Either<Constant, SourceLocation> accept(ConstantEvalVisitor visitor,
        ConstantEvalVisitor.ConstantCategory category) {
        return Either.right(wholeLoc);
    }

    @Override
    public final void dump(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        if (indentFirstLine) {
            indent(stream, indentLevel);
        }
        stream.println(getClass().getSimpleName() + "(");
        dumpOperands(stream, indentLevel + 1);
        dumpExpType(stream, indentLevel + 1);
        indent(stream, indentLevel);
        stream.print(')');
    }

    protected abstract void dumpOperands(PrintStream stream, int indentLevel);

    protected final void dumpOperand(PrintStream stream, int indentLevel, String label, AstNode operand) {
        indent(stream, indentLevel);
        stream.print(label + "=");
        operand.dump(stream, indentLevel, false);
        stream.println(',');
    }
}
