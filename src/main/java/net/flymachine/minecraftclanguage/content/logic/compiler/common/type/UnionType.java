package net.flymachine.minecraftclanguage.content.logic.compiler.common.type;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.type.record.UnionInfo;
import org.jetbrains.annotations.Nullable;

public final class UnionType extends RecordType<UnionInfo> {

    public UnionType(@Nullable String tag, boolean isConst) {
        super(new UnionInfo(tag), isConst);
    }

    public UnionType(UnionInfo info, boolean isConst) {
        super(info, isConst);
    }

    @Override
    TypeKind kind() {
        return TypeKind.UNION;
    }

    @Override
    public String format(String declarator) {
        return format(declarator, "union");
    }

    @Override
    public Type setConst(boolean isConst) {
        return this.isConst == isConst ? this : new UnionType(info, isConst);
    }
}
