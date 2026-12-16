package net.flymachine.minecraftclanguage.content.logic.compiler.common.type;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;

public abstract class Type {

    private static int tagIdCounter = 0;

    public static int nextTagId() {
        return tagIdCounter++;
    }

    abstract TypeKind kind();

    /**
     * 返回类型递归展开别名后的原始类型
     */
    public Type unwrap() { return this; }

    /**
     * 检查类型是否(递归地)包含别名
     */
    public boolean containsAlias() { return false; }

    public boolean isBasic() {
        return kind() == TypeKind.BASIC;
    }

    public boolean isVoid() {
        return kind() == TypeKind.VOID;
    }

    public boolean isFunction() {
        return kind() == TypeKind.FUNCTION;
    }

    public boolean isPointer() {
        return kind() == TypeKind.POINTER;
    }

    public boolean isArray() {
        return kind() == TypeKind.ARRAY;
    }

    public boolean isStruct() {
        return kind() == TypeKind.STRUCT;
    }

    public boolean isUnion() {
        return kind() == TypeKind.UNION;
    }

    public boolean isEnum() {
        return kind() == TypeKind.ENUM;
    }

    public final boolean isTypedef() {
        return kind() == TypeKind.TYPEDEF;
    }

    public final boolean isError() {
        return kind() == TypeKind.ERROR;
    }

    public abstract String format(String declarator);

    public String typename() {
        return this.format("");
    }

    protected final boolean isConst;

    protected Type(boolean isConst) {
        this.isConst = isConst;
    }

    /**
     * 检查该类型顶层是否被 const 修饰，要求 const 语义存在
     */
    public boolean isConst() {
        return this.isConst;
    }

    /**
     * 返回一个新的类型实例（在变化的情况下），具有相同的类型信息，但顶层 const 修饰符被设置为 isConst（要求 const 语义存在）
     */
    public abstract Type setConst(boolean isConst);

    /**
     * 返回一个新的类型实例（在有变化的情况下），具有相同的类型信息，且含有顶层的 const 修饰符（const 语义存在时）
     */
    public final Type addConst() {
        return this.setConst(true);
    }

    /**
     * 返回一个新的类型实例（在有变化的情况下），具有相同的类型信息，且不含顶层的 const 修饰符（const 语义存在时）
     */
    public final Type removeConst() {
        return this.setConst(false);
    }

    /**
     * 返回一个新的类型实例（在有变化的情况下），具有相同的类型信息，且不含顶层的所有修饰符
     */
    public final Type removeQualifiers() {
        return this.removeConst();
    }

    public abstract boolean isCompatible(Type other);

    /**
     * 合并两个类型，返回一个新的类型实例，其为两个类型的公共类型
     * <p>
     * 错误时返回 {@link ErrorType#INSTANCE}
     */
    public abstract Type merge(Type other);

    /**
     * 完整类型：在编译期内可确定大小的类型
     * <p>
     * 不完整类型包括：void、大小未知的数组、内容未知的结构体或联合体类型
     */
    public abstract boolean isComplete();

    /**
     * 算术类型：整数类型和浮点数类型
     */
    public final boolean isArithmetic() {
        return isBasic() || isEnum();
    }

    /**
     * 标量类型：算术类型和指针类型
     */
    public final boolean isScalar() {
        return isBasic() || isPointer() || isEnum();
    }

    /**
     * 整数类型：char、有符号整数类型、无符号整数类型、枚举类型
     */
    public final boolean isInteger() {
        return (isBasic() && ((BasicType) this.unwrap()).primitive() != BasicType.Primitive.DOUBLE) || isEnum();
    }

    /**
     * 实数类型：整数类型和实浮点数类型
     */
    public final boolean isReal() {
        return isBasic() || isEnum();
    }

    /**
     * 对象类型：不是函数类型、且要求完整
     */
    public final boolean isObject() {
        return !isFunction() && isComplete();
    }

    /**
     * 聚合类型：数组类型、结构体类型
     */
    public final boolean isAggregate() {
        return isArray() || isStruct();
    }

    /**
     * 非标准用词，指代结构体类型或联合体类型
     */
    public final boolean isRecord() {
        return isStruct() || isUnion();
    }

    public final boolean isInt() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.INT;
    }

    public final boolean isLong() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.LONG;
    }

    public final boolean isUnsignedInt() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.UNSIGNED_INT;
    }

    public final boolean isUnsignedLong() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.UNSIGNED_LONG;
    }

    public final boolean isDouble() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.DOUBLE;
    }

    public final boolean isCharacter() {
        if (!isBasic()) {
            return false;
        }
        BasicType.Primitive primitive = ((BasicType) this.unwrap()).primitive();
        return primitive == BasicType.Primitive.CHAR || primitive == BasicType.Primitive.SIGNED_CHAR ||
               primitive == BasicType.Primitive.UNSIGNED_CHAR;
    }

    public final boolean isChar() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.CHAR;
    }

    public final boolean isSignedChar() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.SIGNED_CHAR;
    }

    public final boolean isUnsignedChar() {
        return isBasic() && ((BasicType) this.unwrap()).primitive() == BasicType.Primitive.UNSIGNED_CHAR;
    }

    public abstract long sizeof();

    public abstract long alignof();

    public abstract AsmType toAsmType();

    public static BasicType commonRealType(Type t1, Type t2) {
        if (!t1.isArithmetic() || !t2.isArithmetic()) {
            throw new IllegalArgumentException("can only handle arithmetic types");
        }

        // typedef 处理
        t1 = t1.unwrap();
        t2 = t2.unwrap();

        // 否则，若一个操作数是 double、double complex 或 double imaginary，则会按下列方式隐式转换另一操作数：
        // 整数或实浮点数类型转换成 double
        // 复数类型转换成 double complex
        // 虚数类型转换成 double imaginary
        if (t1.isDouble() || t2.isDouble()) {
            return BasicType.DOUBLE;
        }

        // 否则两个操作数均为整数。两个操作数都会经历整数提升
        // 枚举处理
        BasicType b1 = t1 instanceof EnumType e1 ? e1.enumUnderlyingType() : (BasicType) t1;
        BasicType b2 = t2 instanceof EnumType e2 ? e2.enumUnderlyingType() : (BasicType) t2;

        // 整数提升是任何等级小于或等于 int 等级的整数类型
        // 或是 _Bool、int、signed int、unsigned int 类型的位域类型的值到 int 或 unsigned int 类型值的隐式转换
        // 若 int 能表示原类型的整个值域（或原位域的值域），则值转换成 int 类型。否则值转化成 unsigned int 类型
        if (b1.isCharacter()) {
            b1 = BasicType.INT;
        }
        if (b2.isCharacter()) {
            b2 = BasicType.INT;
        }

        // 经过整数提升后，适用于以下情况之一：
        // 若两类型相同，则该类型即为公共类型
        if (b1 == b2) {
            return b1;
        }
        // 否则，两类型不同：
        // 若两类型有相同的符号性（均为有符号或均为无符号），则拥有较低转换等级者会隐式转换为另一类型
        if (b1.isSigned() && b2.isSigned() || b1.isUnsigned() && b2.isUnsigned()) {
            if (b1.sizeof() < b2.sizeof()) {
                return b2;
            } else {
                return b1;
            }
        }
        // 否则，两者符号性不同：
        if (b1.isUnsigned()) {
            // 左为无符号类型
            // 若无符号类型的转换等级大于或等于有符号类型的等级，则有符号类型操作数会隐式转换成无符号类型
            if (b1.sizeof() >= b2.sizeof()) {
                return b1;
            }
            // 否则，无符号类型的转换等级小于有符号类型：
            // 若有符号类型可以表达无符号类型的所有值，则无无符号类型的操作数被隐式转换成有符号操作数的类型
            return b2;
        } else {
            // 右为无符号类型
            // 若无符号类型的转换等级大于或等于有符号类型的等级，则有符号类型操作数会隐式转换成无符号类型
            if (b2.sizeof() >= b1.sizeof()) {
                return b2;
            }
            // 否则，无符号类型的转换等级小于有符号类型：
            // 若有符号类型可以表达无符号类型的所有值，则无无符号类型的操作数被隐式转换成有符号操作数的类型
            return b1;
        }
    }

    public static String wrapIfPointer(String declarator) {
        String trimmed = declarator.trim();
        if (trimmed.isEmpty()) { return declarator; }
        if (trimmed.startsWith("*")) {
            return "(" + declarator + ")";
        }
        return declarator;
    }
}
