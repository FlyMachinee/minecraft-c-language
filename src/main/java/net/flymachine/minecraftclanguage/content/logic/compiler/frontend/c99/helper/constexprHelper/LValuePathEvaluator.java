package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.helper.constexprHelper;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.BinaryOperator;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.constant.ConstantPointer;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.constant.ConstantSymbolPointer;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.constant.PointerConstant;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.staticInit.StringInit;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.ArrayType;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.RecordType;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.record.Field;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.SymbolTable;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.IdentifierNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.type.TypeNode;

import java.util.Optional;

public final class LValuePathEvaluator implements ExpressionVisitor<Optional<LValuePath>> {

    private final SymbolTable symbolTable;
    private final ConstantEvaluator constantEvaluator;

    public LValuePathEvaluator(SymbolTable symbolTable, ConstantEvaluator constantEvaluator) {
        this.symbolTable = symbolTable;
        this.constantEvaluator = constantEvaluator;
    }

    public Optional<LValuePath> tryEvalPath(ExpressionNode exp) {
        if (exp.expType == null || exp.expType.isError()) {
            return Optional.empty();
        }
        return exp.accept(this);
    }

    public PointerConstant pathToAddress(LValuePath path) {
        if (path instanceof LValuePath.Root root) {
            return new ConstantSymbolPointer(root.symbol(), root.type());
        }
        if (path instanceof LValuePath.Dereference deref) {
            return deref.addr();
        }
        if (path instanceof LValuePath.Member member) {
            PointerConstant baseAddr = pathToAddress(member.base());
            return withOffset(baseAddr, member.member().offset).toPointer(member.member().type);
        }
        throw new IllegalStateException("Unknown LValuePath type: " + path.getClass().getName());
    }

    private PointerConstant withOffset(PointerConstant base, long extra) {
        if (base instanceof ConstantSymbolPointer sp) {
            return new ConstantSymbolPointer(sp.symbol(), sp.offset() + extra, sp.referencedType());
        }
        if (base instanceof ConstantPointer cp) {
            return new ConstantPointer(cp.value() + extra, cp.referencedType());
        }
        throw new IllegalStateException("Unknown PointerConstant: " + base.getClass().getName());
    }

    @Override
    public Optional<LValuePath> visit(VariableNode variable) {
        SymbolTable.Entry entry = symbolTable.get(variable.id.name);
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.attr instanceof SymbolTable.Entry.StaticAttr || entry.attr instanceof SymbolTable.Entry.FuncAttr) {
            return Optional.of(new LValuePath.Root(variable.id.name, variable.expType));
        } else {
            return Optional.empty();
        }
    }

    @Override
    public Optional<LValuePath> visit(DereferenceNode deref) {
        var addr = constantEvaluator.tryEvalAddressConstant(deref.exp);
        return addr.right().isPresent() ? Optional.empty() :
            Optional.of(new LValuePath.Dereference((PointerConstant) addr.orThrow()));
    }

    @Override
    public Optional<LValuePath> visit(SubscriptNode subscript) {
        // 注意在类型检查中已经进行了类型衰减
        // 指针[整数] 或 整数[指针]
        ExpressionNode pointer;
        ExpressionNode index;
        if (subscript.lhs.expType.isPointer()) {
            pointer = subscript.lhs;
            index = subscript.rhs;
        } else {
            pointer = subscript.rhs;
            index = subscript.lhs;
        }
        var ptrRes = constantEvaluator.tryEvalAddressConstant(pointer);
        if (ptrRes.right().isPresent()) {
            return Optional.empty();
        }
        var idxRes = constantEvaluator.tryEvalArithmeticConstant(index);
        if (idxRes.right().isPresent()) {
            return Optional.empty();
        }

        return Optional.of(
            new LValuePath.Dereference((PointerConstant) ptrRes.orThrow().apply(BinaryOperator.ADD, idxRes.orThrow())));
    }

    private int stringCounter = 0;

    @Override
    public Optional<LValuePath> visit(StringLiteralNode string) {
        // 字符串字面量是静态左值，其地址作为地址常量
        // 新增静态符号至符号表中
        String name = "string_constexpr." + (stringCounter++);
        ArrayType t = (ArrayType) string.expType;
        symbolTable.put(name,
                        new SymbolTable.Entry(
                            new IdentifierNode(null, name), TypeNode.fromType(t), t,
                            new SymbolTable.Entry.ConstantAttr(new StringInit(string.literal, true))));
        return Optional.of(new LValuePath.Root(".L" + name, t));
    }

    @Override
    public Optional<LValuePath> visit(SizeOfNode sizeof) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(SizeOfTypeNode sizeofType) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(CommaExpressionNode commaExp) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(MemberAccessNode memberAccess) {
        Optional<LValuePath> basePath = tryEvalPath(memberAccess.base);
        if (basePath.isEmpty()) {
            return Optional.empty();
        }

        if (!(memberAccess.base.expType.unwrap() instanceof RecordType<?> rt)) {
            return Optional.empty();
        }

        Field member = rt.getField(memberAccess.member.name).orElse(null);
        if (member == null) {
            return Optional.empty();
        }
        return Optional.of(new LValuePath.Member(basePath.get(), member));
    }

    @Override
    public Optional<LValuePath> visit(PointerMemberAccessNode ptrMemberAccess) {
        var addrRes = constantEvaluator.tryEvalAddressConstant(ptrMemberAccess.pointer);
        if (addrRes.right().isPresent()) {
            return Optional.empty();
        }

        PointerConstant addr = (PointerConstant) addrRes.orThrow();
        if (!(addr.referencedType().unwrap() instanceof RecordType<?> rt)) {
            return Optional.empty();
        }

        Field member = rt.getField(ptrMemberAccess.member.name).orElse(null);
        if (member == null) {
            return Optional.empty();
        }

        return Optional.of(new LValuePath.Member(new LValuePath.Dereference(addr), member));
    }

    @Override
    public Optional<LValuePath> visit(ConstantNode constant) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(UnaryExpressionNode unaryExp) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(BinaryExpressionNode binaryExp) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(AssignmentNode assignment) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(IncrementDecrementNode incrementDecrement) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(ConditionalExpressionNode condExp) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(FunctionCallNode funcCall) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(CastExpressionNode castExp) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(AddressOfNode addrOf) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(VaStartNode vaStart) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(VaArgNode vaArg) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(VaCopyNode vaCopy) {
        return Optional.empty();
    }

    @Override
    public Optional<LValuePath> visit(VaEndNode vaEnd) {
        return Optional.empty();
    }

}
