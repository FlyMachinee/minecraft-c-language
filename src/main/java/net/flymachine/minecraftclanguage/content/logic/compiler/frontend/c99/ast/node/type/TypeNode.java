package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.type;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.AstNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.IdentifierNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.expression.ConstantNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.type.qualifier.ConstQualifierNode;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;

public abstract class TypeNode extends AstNode {
    public ConstQualifierNode constQualifier = null;

    protected TypeNode(SourceLocation wholeLoc) {
        super(wholeLoc);
    }

    public abstract Type getType();

    public static TypeNode fromType(Type type) {
        if (type instanceof ErrorType) {
            throw new IllegalArgumentException("Cannot create TypeNode from ErrorType");
        }
        if (type instanceof BasicType bt) {
            BasicTypeNode node = new BasicTypeNode(null, bt.primitive());
            if (bt.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            return node;
        }
        if (type instanceof FunctionType ft) {
            return new FunctionTypeNode(
                null, fromType(ft.returnType()),
                ft.parameterTypes().stream().map(TypeNode::fromType).toList(),
                new ArrayList<>(Collections.nCopies(ft.parameterTypes().size(), null)), ft.isVariadic());
        }
        if (type instanceof PointerType pt) {
            PointerTypeNode node = new PointerTypeNode(null, fromType(pt.referencedType()));
            if (pt.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            return node;
        }
        if (type instanceof ArrayType at) {
            return new ArrayTypeNode(null, fromType(at.elementType()), new ConstantNode(null, at.size()));
        }
        if (type instanceof VoidType vt) {
            VoidTypeNode node = new VoidTypeNode(null);
            if (vt.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            return node;
        }
        if (type instanceof StructType st) {
            StructTypeNode node = new StructTypeNode(null, new IdentifierNode(null, st.tag()), null);
            if (st.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            node.resolve(st.info());
            return node;
        }
        if (type instanceof UnionType ut) {
            UnionTypeNode node = new UnionTypeNode(null, new IdentifierNode(null, ut.tag()), null);
            if (ut.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            node.resolve(ut.info());
            return node;
        }
        if (type instanceof EnumType et) {
            EnumTypeNode node = new EnumTypeNode(null, new IdentifierNode(null, et.tag()), null);
            if (et.isConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            node.resolve(et.info());
            return node;
        }
        if (type instanceof TypedefType tt) {
            TypedefNameNode node = new TypedefNameNode(new IdentifierNode(null, tt.typename));
            if (tt.hasExplicitConst()) {
                node.constQualifier = new ConstQualifierNode(null);
            }
            node.resolve(fromType(tt.underlyingType));
            return node;
        }
        throw new IllegalArgumentException("Unknown Type " + type);
    }

    public boolean containsAlias() {
        return false;
    }

    /**
     * 对于数组类型、指针类型、函数类型和 typedef 名，返回的是其原始类型的副本
     */
    public TypeNode unwrap() {
        return this;
    }

    public boolean isConst() {
        return constQualifier != null;
    }

    protected abstract String format(String declarator);

    public String typename() {
        return format("");
    }

    @Override
    public void dump(PrintStream stream, int indentLevel, boolean indentFirstLine) {
        stream.print(typename());
    }
}
