package net.flymachine.minecraftclanguage.content.logic.compiler.common.type;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import org.jetbrains.annotations.NotNull;

public final class PointerType extends Type {

    private final @NotNull Type referencedType;

    public PointerType(@NotNull Type referencedType) {
        super(false);
        this.referencedType = referencedType;
    }

    public PointerType(@NotNull Type referencedType, boolean isConst) {
        super(isConst);
        this.referencedType = referencedType;
    }

    public @NotNull Type referencedType() {
        return this.referencedType;
    }

    @Override
    TypeKind kind() {
        return TypeKind.POINTER;
    }

    @Override
    public String format(String declarator) {
        String newDeclarator = "*" + (isConst() ? " const" : "") + declarator;
        return referencedType.format(newDeclarator);
    }

    @Override
    public PointerType setConst(boolean isConst) {
        if (this.isConst == isConst) {
            return this;
        } else {
            return new PointerType(referencedType, isConst);
        }
    }

    @Override
    public boolean isCompatible(Type other) {
        other = other.unwrap();
        if (!(other instanceof PointerType o)) {
            return false;
        }
        return referencedType.isCompatible(o.referencedType) && this.isConst == o.isConst;
    }

    private PointerType unwrapCache;

    @Override
    public PointerType unwrap() {
        if (unwrapCache == null) {
            unwrapCache = new PointerType(referencedType.unwrap(), this.isConst());
        }
        return unwrapCache;
    }

    @Override
    public boolean containsAlias() {
        return referencedType.containsAlias();
    }

    @Override
    public Type merge(Type other) {
        if (!this.isCompatible(other)) {
            return ErrorType.INSTANCE;
        }
        PointerType o = (PointerType) other.unwrap();
        return new PointerType(referencedType.merge(o.referencedType), this.isConst());
    }

    @Override
    public boolean isComplete() {
        return true;
    }

    @Override
    public long sizeof() {
        return 8;
    }

    @Override
    public long alignof() {
        return 8;
    }

    @Override
    public AsmType toAsmType() {
        return AsmType.DWORD;
    }
}
