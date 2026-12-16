package net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.type;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.Type;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.TypedefType;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.AstVisitor;
import net.flymachine.minecraftclanguage.content.logic.compiler.frontend.c99.ast.node.IdentifierNode;
import net.flymachine.minecraftclanguage.content.logic.errorHandle.SourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;

public final class TypedefNameNode extends TypeNode {

    public final @NotNull IdentifierNode id;
    private @Nullable TypeNode underlyingType;

    public TypedefNameNode(@NotNull IdentifierNode id) {
        super(id.wholeLoc);
        this.id = id;
    }

    public void resolve(TypeNode underlyingType) {
        if (this.underlyingType != null) {
            throw new IllegalStateException("TypedefNameNode is already resolved");
        }
        this.underlyingType = underlyingType;
    }

    public boolean resolved() {
        return underlyingType != null;
    }

    public @NotNull TypeNode underlyingType() {
        if (underlyingType == null) {
            throw new IllegalStateException("TypedefNameNode is not resolved yet");
        }
        return underlyingType;
    }

    @Override
    public Type getType() {
        return new TypedefType(id.name, underlyingType().getType(), constQualifier != null);
    }

    @Override
    public boolean containsAlias() {
        return true;
    }

    @Override
    public TypeNode unwrap() {
        TypeNode expanded = copyType(underlyingType(), wholeLoc);
        if (constQualifier != null) {
            expanded.constQualifier = constQualifier;
        }
        return expanded;
    }

    private static TypeNode copyType(TypeNode original, SourceLocation location) {
        TypeNode copy;
        if (original instanceof TypedefNameNode alias) {
            return alias.unwrap();
        } else if (original instanceof BasicTypeNode basic) {
            copy = new BasicTypeNode(location, basic.primitive);
        } else if (original instanceof VoidTypeNode) {
            copy = new VoidTypeNode(location);
        } else if (original instanceof PointerTypeNode pointer) {
            copy = new PointerTypeNode(location, copyType(pointer.referencedType, location));
        } else if (original instanceof ArrayTypeNode array) {
            // 初始化器可能补全当前对象的数组长度，别名的原始类型需要保留。
            copy = new ArrayTypeNode(location, copyType(array.elementType, location), array.size, array.constLoc);
        } else if (original instanceof FunctionTypeNode function) {
            var parameterTypes = new ArrayList<TypeNode>(function.paramTypes.size());
            for (TypeNode parameter : function.paramTypes) {
                parameterTypes.add(copyType(parameter, location));
            }
            copy = new FunctionTypeNode(location, copyType(function.retType, location), parameterTypes,
                                        function.params, function.isVariadic());
        } else if (original instanceof StructTypeNode structure) {
            var reference = new StructTypeNode(location, structure.tag, null);
            reference.resolve(structure.getType().info());
            copy = reference;
        } else if (original instanceof UnionTypeNode union) {
            var reference = new UnionTypeNode(location, union.tag, null);
            reference.resolve(union.getType().info());
            copy = reference;
        } else if (original instanceof EnumTypeNode enumeration) {
            var reference = new EnumTypeNode(location, enumeration.tag, null);
            reference.resolve(enumeration.getType().info());
            copy = reference;
        } else {
            throw new IllegalArgumentException("Unsupported typedef target: " + original.getClass().getName());
        }
        copy.constQualifier = original.constQualifier;
        return copy;
    }

    @Override
    protected String format(String declarator) {
        String name = constQualifier != null ? "const " + id.name : id.name;
        if (declarator.isEmpty()) {
            return name;
        }
        if (declarator.startsWith("[")) {
            return name + declarator;
        }
        return name + " " + declarator;
    }

    @Override
    public <T> T accept(AstVisitor<T> visitor) {
        return null;
    }
}
