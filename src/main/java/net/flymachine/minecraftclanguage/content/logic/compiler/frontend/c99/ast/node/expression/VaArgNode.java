package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression;

import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.AstVisitor;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.type.TypeNode;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;

import java.io.PrintStream;

public final class VaArgNode extends VariadicBuiltinNode {
    public ExpressionNode ap;
    public TypeNode argType;

    public VaArgNode(SourceLocation wholeLocation, ExpressionNode ap, TypeNode argType) {
        super(wholeLocation, "__builtin_va_arg");
        this.ap = ap;
        this.argType = argType;
    }

    @Override
    public <T> T accept(AstVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public <T> T accept(ExpressionVisitor<T> visitor) {
        return visitor.visit(this);
    }

    @Override
    public ExpressionBoolVisitor.BoolGenResult accept(
        ExpressionBoolVisitor visitor, String jumpTarget, boolean inverse) {
        return visitor.visit(this, jumpTarget, inverse);
    }

    @Override
    protected void dumpOperands(PrintStream stream, int indentLevel) {
        dumpOperand(stream, indentLevel, "ap", ap);
        dumpOperand(stream, indentLevel, "argType", argType);
    }
}
